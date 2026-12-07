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
class MarathonRecordViewModelTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun loadsInitialBestAndReceivesNewMaximum() = runTest {
        val source = FakeSource()
        val model = MarathonRecordViewModel(source)
        assertTrue(model.uiState.value.isLoading)
        runCurrent()
        assertFalse(model.uiState.value.isLoading)
        assertEquals(0, model.uiState.value.bestScore)
        source.best.value = 12
        runCurrent()
        assertEquals(12, model.uiState.value.bestScore)
    }

    @Test
    fun failedReadCanRetry() = runTest {
        val source = FakeSource()
        source.fail = true
        val model = MarathonRecordViewModel(source)
        runCurrent()
        assertEquals("Rekord sa nepodarilo načítať.", model.uiState.value.error)
        source.fail = false
        source.best.value = 7
        model.loadRecord()
        runCurrent()
        assertNull(model.uiState.value.error)
        assertEquals(7, model.uiState.value.bestScore)
    }

    private class FakeSource : MarathonRecordDataSource {
        val best = MutableStateFlow(0)
        var fail = false
        override fun observeMarathonBest(): Flow<Int> =
            if (fail) flow { throw IOException("query failed") } else best
    }
}
