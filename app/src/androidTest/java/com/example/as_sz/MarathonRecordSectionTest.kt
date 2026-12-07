package com.example.as_sz

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.as_sz.ui.theme.AS_SZTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MarathonRecordSectionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun emptyLoadingAndErrorStatesAreHandled() {
        val state = mutableStateOf(MarathonRecordUiState())
        var retries = 0
        composeRule.setContent { AS_SZTheme { MarathonRecordCard(state.value, { retries++ }) } }
        composeRule.onNodeWithText("Načítavam rekord…").assertIsDisplayed()
        composeRule.runOnIdle { state.value = MarathonRecordUiState(isLoading = false) }
        composeRule.onNodeWithText("Zahraj maratón a získaj svoj prvý rekord.").assertIsDisplayed()
        composeRule.runOnIdle { state.value = MarathonRecordUiState(isLoading = false, error = "Chyba rekordu.") }
        composeRule.onNodeWithText("Obnoviť rekord").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun savedMarathonUpdatesRecordButClassicGameDoesNot() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, QuizHistoryDatabase::class.java).build()
        try {
            val repository = QuizHistoryRepository(database.quizHistoryDao())
            val model = MarathonRecordViewModel(repository)
            composeRule.setContent { AS_SZTheme { MarathonRecordSection(model) } }
            composeRule.waitUntil(timeoutMillis = 5_000) { !model.uiState.value.isLoading }
            val question = QuizQuestion("Science", "easy", "boolean", "Question", listOf("True", "False"), 0)
            val quiz = CompletedQuiz("record", 100L, QuizConfig(17, "easy", "boolean", "marathon"), "Science", 1_000L,
                List(2) { QuizAnswerRecord(question, 0, false, 100L) } + QuizAnswerRecord(question, 1, false, 100L))
            runBlocking { repository.saveQuiz(quiz) }
            composeRule.waitUntil(timeoutMillis = 5_000) { model.uiState.value.bestScore == 2 }
            composeRule.onNodeWithText("Rekord: 2 správnych odpovedí").assertIsDisplayed()
            runBlocking {
                repository.saveQuiz(quiz.copy(id = "classic", config = quiz.config.copy(gameMode = "classic"),
                    answers = List(10) { QuizAnswerRecord(question, 0, false, 100L) }))
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Rekord: 2 správnych odpovedí").assertIsDisplayed()
        } finally {
            database.close()
        }
    }

    @Test
    fun finishedQuizShowsRecordOnlyAfterSuccessfulSave() {
        val state = mutableStateOf(QuizUiState(
            config = QuizConfig(null, "", "boolean", "marathon"), isQuizFinished = true,
            correctAnswers = 6, incorrectAnswers = 1, isSavingResult = true
        ))
        composeRule.setContent {
            AS_SZTheme {
                QuizQuestionScreen(
                    state = state.value, onQuestionDisplayed = {}, onSelectAnswer = {}, onNextQuestion = {},
                    onRetry = {}, onRetryMoreQuestions = {}, onRetrySaveResult = {}, onReturnToLobby = {}
                )
            }
        }
        composeRule.onNodeWithText("Nový osobný rekord maratónu: 6!").assertDoesNotExist()
        composeRule.runOnIdle {
            state.value = state.value.copy(isSavingResult = false, savedResultId = "record", isNewMarathonRecord = true)
        }
        composeRule.onNodeWithText("Nový osobný rekord maratónu: 6!").assertIsDisplayed()
    }
}
