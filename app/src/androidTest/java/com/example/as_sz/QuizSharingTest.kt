package com.example.as_sz

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import com.example.as_sz.ui.theme.AS_SZTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class QuizSharingTest {
    @get:Rule val composeRule = createComposeRule()

    private val question = QuizQuestion("General Knowledge", "easy", "multiple", "Question", listOf("A", "B"), 0)
    private fun finished() = QuizUiState(
        config = QuizConfig(9, "easy", "multiple", "classic"),
        categories = listOf(TriviaCategory(9, "General Knowledge")),
        correctAnswers = 8, incorrectAnswers = 2, isQuizFinished = true,
        elapsedGameMillis = 65_000, resultSaveError = "Výsledok sa nepodarilo uložiť."
    )

    @Before fun interceptChooser() {
        Intents.init()
        Intents.intending(hasAction(Intent.ACTION_CHOOSER))
            .respondWith(ActivityResult(Activity.RESULT_CANCELED, null))
    }

    @After fun cleanup() { Intents.release() }

    @Composable
    private fun SharingTestScreen(state: QuizUiState) {
        QuizQuestionScreen(
            state = state, onQuestionDisplayed = {}, onSelectAnswer = {}, onNextQuestion = {},
            onRetry = {}, onRetryMoreQuestions = {}, onRetrySaveResult = {}, onReturnToLobby = {}
        )
    }

    @Test fun finishedResultOpensPlainTextChooserAndKeepsResultAfterCancellation() {
        composeRule.setContent { AS_SZTheme { SharingTestScreen(finished()) } }
        composeRule.onNodeWithText("Zdieľať výsledok").performScrollTo().performClick()
        val chooser = Intents.getIntents().single { it.action == Intent.ACTION_CHOOSER }
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(send)
        assertEquals(Intent.ACTION_SEND, send!!.action)
        assertEquals("text/plain", send.type)
        assertEquals("Môj výsledok v AS Quiz", send.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(formatQuizShareText(finished().shareSummary()!!), send.getStringExtra(Intent.EXTRA_TEXT))
        composeRule.onNodeWithText("Kvíz dokončený").assertIsDisplayed()
        composeRule.onNodeWithText("Správne: 8").assertIsDisplayed()
        composeRule.onNodeWithText("Výsledok sa nepodarilo uložiť.").assertIsDisplayed()
    }

    @Test fun activeQuestionDoesNotOfferSharing() {
        val state = finished().copy(isQuizFinished = false, questions = listOf(question), resultSaveError = null)
        composeRule.setContent { AS_SZTheme { SharingTestScreen(state) } }
        composeRule.onNodeWithText("Zdieľať výsledok").assertDoesNotExist()
        assertTrue(Intents.getIntents().none { it.action == Intent.ACTION_CHOOSER })
    }

    @Test fun marathonSharesAnsweredCountAndAllCategories() {
        val state = finished().copy(
            config = QuizConfig(null, "", "multiple", "marathon"),
            questions = List(50) { question }, correctAnswers = 3, incorrectAnswers = 1
        )
        composeRule.setContent { AS_SZTheme { SharingTestScreen(state) } }
        composeRule.onNodeWithText("Zdieľať výsledok").performScrollTo().performClick()
        val chooser = Intents.getIntents().single { it.action == Intent.ACTION_CHOOSER }
        val text = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!.getStringExtra(Intent.EXTRA_TEXT)!!
        assertTrue(text.contains("Skóre: 3/4"))
        assertTrue(text.contains("Kategória: Všetky kategórie"))
        assertTrue(text.contains("Režim: Maratón"))
    }

    @Test fun missingChooserShowsErrorWithoutLosingResult() {
        composeRule.setContent {
            val activityContext = LocalContext.current
            val context = remember(activityContext) {
                object : ContextWrapper(activityContext) {
                    override fun startActivity(intent: Intent) { throw ActivityNotFoundException("Test") }
                }
            }
            AS_SZTheme {
                CompositionLocalProvider(LocalContext provides context) { SharingTestScreen(finished()) }
            }
        }
        composeRule.onNodeWithText("Zdieľať výsledok").performScrollTo().performClick()
        composeRule.onNodeWithText("Zdieľanie sa nepodarilo otvoriť. Skús to znova.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Správne: 8").performScrollTo().assertIsDisplayed()
    }
}
