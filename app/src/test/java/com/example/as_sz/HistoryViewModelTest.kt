package com.example.as_sz

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    @Before
    fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }

    @After
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun loadsResultsAndReactsToNewSavedGame() = runTest {
        val source = FakeHistoryReader()
        val model = HistoryViewModel(source)
        assertTrue(model.uiState.value.isLoading)
        runCurrent()
        assertFalse(model.uiState.value.isLoading)
        assertTrue(model.uiState.value.results.isEmpty())
        source.resultsFor(HistoryFilters()).value = listOf(result("new"))
        source.categories.value = listOf("Science")
        runCurrent()
        assertEquals("new", model.uiState.value.results.single().id)
        assertEquals(listOf("Science"), model.uiState.value.categories)
    }

    @Test
    fun selectingCategoryKeepsSortAndSelectingSortKeepsCategory() = runTest {
        val source = FakeHistoryReader()
        val model = HistoryViewModel(source)
        runCurrent()
        model.selectCategory("Science")
        runCurrent()
        model.selectSort(HistorySort.BEST_SCORE)
        runCurrent()
        assertEquals(HistoryFilters("Science", HistorySort.BEST_SCORE), source.requests.last())
        model.selectCategory(null)
        runCurrent()
        assertEquals(HistoryFilters(null, HistorySort.BEST_SCORE), source.requests.last())
    }

    @Test
    fun repeatedSelectionDoesNotRestartCollection() = runTest {
        val source = FakeHistoryReader()
        val model = HistoryViewModel(source)
        runCurrent()
        model.selectCategory(null)
        model.selectSort(HistorySort.NEWEST)
        runCurrent()
        assertEquals(1, source.requests.size)
        model.selectCategory("Science")
        runCurrent()
        model.selectCategory("Science")
        runCurrent()
        assertEquals(2, source.requests.size)
    }

    @Test
    fun previousFilterCannotReplaceCurrentFilterResults() = runTest {
        val source = FakeHistoryReader()
        source.resultsFor(HistoryFilters()).value = listOf(result("all"))
        val scienceFilter = HistoryFilters("Science")
        source.resultsFor(scienceFilter).value = listOf(result("science"))
        val model = HistoryViewModel(source)
        runCurrent()
        model.selectCategory("Science")
        runCurrent()
        source.resultsFor(HistoryFilters()).value = listOf(result("late old result"))
        runCurrent()
        assertEquals("science", model.uiState.value.results.single().id)
        assertEquals(scienceFilter, model.uiState.value.filters)
    }

    @Test
    fun failedQueryCanRetryWithoutLosingSelectedFilters() = runTest {
        val source = FakeHistoryReader()
        source.failResults = true
        val model = HistoryViewModel(source)
        runCurrent()
        model.selectCategory("Science")
        model.selectSort(HistorySort.FASTEST)
        runCurrent()
        assertEquals("Históriu sa nepodarilo načítať.", model.uiState.value.error)
        assertFalse(model.uiState.value.isLoading)
        val filter = HistoryFilters("Science", HistorySort.FASTEST)
        source.resultsFor(filter).value = listOf(result("recovered"))
        source.failResults = false
        model.retry()
        runCurrent()
        assertNull(model.uiState.value.error)
        assertEquals(filter, model.uiState.value.filters)
        assertEquals("recovered", model.uiState.value.results.single().id)
    }

    @Test
    fun categoryFailureIsNotHiddenBySuccessfulResultQuery() = runTest {
        val source = FakeHistoryReader()
        source.failCategories = true
        source.resultsFor(HistoryFilters()).value = listOf(result("saved"))
        val model = HistoryViewModel(source)
        runCurrent()
        assertEquals("saved", model.uiState.value.results.single().id)
        assertNull(model.uiState.value.error)
        assertEquals("Kategórie histórie sa nepodarilo načítať.", model.uiState.value.categoriesError)
        source.failCategories = false
        model.retry()
        runCurrent()
        assertNull(model.uiState.value.categoriesError)
    }

    private fun result(id: String) = QuizResultEntity(
        id, 100L, 17, "Science", "easy", "multiple", "classic", 10_000L, 10, 8, 2
    )

    private class FakeHistoryReader : QuizHistoryReader {
        val categories = MutableStateFlow<List<String>>(emptyList())
        val requests = mutableListOf<HistoryFilters>()
        private val streams = mutableMapOf<HistoryFilters, MutableStateFlow<List<QuizResultEntity>>>()
        var failResults = false
        var failCategories = false

        fun resultsFor(filters: HistoryFilters) =
            streams.getOrPut(filters) { MutableStateFlow(emptyList()) }

        override fun observeResults(filters: HistoryFilters): Flow<List<QuizResultEntity>> {
            requests += filters
            return if (failResults) flow { throw IOException("query failed") } else resultsFor(filters)
        }

        override fun observeCategories(): Flow<List<String>> =
            if (failCategories) flow { throw IOException("categories failed") } else categories
    }
}
