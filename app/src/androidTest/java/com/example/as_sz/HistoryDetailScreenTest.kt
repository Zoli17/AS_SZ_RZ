package com.example.as_sz

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import com.example.as_sz.ui.theme.AS_SZTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HistoryDetailScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun wrongAnswerShowsChosenAndCorrectOptionsWithResponseTime() {
        val answer = answer(selected = 0, timedOut = false)
        composeRule.setContent {
            AS_SZTheme {
                HistoryDetailScreen(
                    HistoryUiState(detail = QuizWithAnswers(result("game"), listOf(answer))), {}, {}
                )
            }
        }
        composeRule.onNodeWithText("Trvanie hry: 2:05").assertIsDisplayed()
        composeRule.onNodeWithText("Nesprávne zodpovedaná.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Čas odpovede: 1,25 s").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tvoja odpoveď").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Správna odpoveď").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun timeoutHasNoChosenOptionAndStillShowsCorrectAnswer() {
        composeRule.setContent {
            AS_SZTheme {
                HistoryDetailScreen(
                    HistoryUiState(detail = QuizWithAnswers(result("game"), listOf(answer(null, true)))), {}, {}
                )
            }
        }
        composeRule.onNodeWithText("Čas vypršal – bez odpovede.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Správna odpoveď").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tvoja odpoveď").assertDoesNotExist()
    }

    @Test
    fun loadingErrorRetryAndCloseAreAvailable() {
        val state = mutableStateOf(HistoryUiState(isLoadingDetail = true))
        var retries = 0
        var closed = 0
        composeRule.setContent {
            AS_SZTheme { HistoryDetailScreen(state.value, { retries++ }, { closed++ }) }
        }
        composeRule.onNodeWithText("Načítavam detail hry…").assertIsDisplayed()
        composeRule.runOnIdle {
            state.value = HistoryUiState(detailError = "Chyba detailu.")
        }
        composeRule.onNodeWithText("Chyba detailu.").assertIsDisplayed()
        composeRule.onNodeWithText("Načítať detail znova").performClick()
        composeRule.onNodeWithText("Späť na históriu").performClick()
        composeRule.runOnIdle {
            assertEquals(1, retries)
            assertEquals(1, closed)
        }
    }

    @Test
    fun storedGameOpensFromListAndBackPreservesSelectedSort() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, QuizHistoryDatabase::class.java).build()
        try {
            val repository = QuizHistoryRepository(database.quizHistoryDao())
            val question = QuizQuestion("Science", "easy", "multiple", "Stored question", listOf("Wrong", "Right"), 1)
            runBlocking {
                repository.saveQuiz(CompletedQuiz(
                    "game", 100L, QuizConfig(17, "easy", "multiple", "classic"), "Science", 125_000L,
                    listOf(QuizAnswerRecord(question, 0, false, 1_250L))
                ))
            }
            val model = HistoryViewModel(repository)
            composeRule.setContent { AS_SZTheme { HistoryScreen(model) } }
            composeRule.waitUntil(timeoutMillis = 5_000) { !model.uiState.value.isLoading }
            composeRule.onNodeWithText("Najkratší čas").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) { !model.uiState.value.isLoading }
            composeRule.onNodeWithTag("history_result_game").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) { model.uiState.value.detail != null }
            composeRule.onNodeWithText("Detail hry").assertIsDisplayed()
            composeRule.onNodeWithText("Stored question").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Späť na históriu").performClick()
            composeRule.onNodeWithTag("history_result_game").assertIsDisplayed()
            composeRule.runOnIdle { assertEquals(HistorySort.FASTEST, model.uiState.value.filters.sort) }
            composeRule.onNodeWithTag("history_result_game").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) { model.uiState.value.detail != null }
            pressBack()
            composeRule.onNodeWithTag("history_result_game").assertIsDisplayed()
            composeRule.onNodeWithText("Detail hry").assertDoesNotExist()
        } finally {
            database.close()
        }
    }

    @Test
    fun returningFromDetailKeepsScrolledListPosition() {
        val results = (0 until 20).map { result("game-$it") }
        val reader = object : QuizHistoryReader {
            override fun observeCategories() = MutableStateFlow(listOf("Science"))
            override fun observeResults(filters: HistoryFilters) = MutableStateFlow(results)
            override suspend fun getQuiz(id: String) = QuizWithAnswers(results.first { it.id == id }, emptyList())
        }
        val model = HistoryViewModel(reader)
        composeRule.setContent { AS_SZTheme { HistoryScreen(model) } }
        composeRule.waitUntil(timeoutMillis = 5_000) { !model.uiState.value.isLoading }
        composeRule.onNodeWithTag("history_list")
            .performScrollToNode(hasTestTag("history_result_game-15"))
        composeRule.onNodeWithTag("history_result_game-15").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { model.uiState.value.detail != null }
        composeRule.onNodeWithText("Späť na históriu").performClick()
        composeRule.onNodeWithTag("history_result_game-15").assertIsDisplayed()
    }

    private fun result(id: String) = QuizResultEntity(
        id, 100L, 17, "Science", "easy", "multiple", "classic", 125_000L, 1, 0, 1
    )

    private fun answer(selected: Int?, timedOut: Boolean) = QuizAnswerEntity(
        quizId = "game", position = 0, category = "Science", difficulty = "easy", questionType = "multiple",
        questionText = "Stored question", options = listOf("Wrong", "Right"), selectedOptionIndex = selected,
        correctOptionIndex = 1, durationMillis = 1_250L, timedOut = timedOut
    )
}
