package com.example.as_sz

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.as_sz.ui.theme.AS_SZTheme
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ChallengeSectionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun unsuccessfulTodayIsDifferentFromQualifiedToday() {
        val state = mutableStateOf(ChallengeUiState(
            progress = ChallengeProgress(3, qualifiedToday = false, hasPlayedToday = true), isLoading = false
        ))
        composeRule.setContent { AS_SZTheme { ChallengeCard(state.value, {}) } }
        composeRule.onNodeWithText("Postup: 3 / 7 dní").assertIsDisplayed()
        composeRule.onNodeWithText("Dnes si už hral. Na splnenie dňa potrebuješ aspoň 80 %.").assertIsDisplayed()
        composeRule.runOnIdle {
            state.value = ChallengeUiState(ChallengeProgress(4, true, true), isLoading = false)
        }
        composeRule.onNodeWithText("Dnešný deň máš splnený.").assertIsDisplayed()
        composeRule.onNodeWithText("Postup: 4 / 7 dní").assertIsDisplayed()
    }

    @Test
    fun seventhDayShowsCompletion() {
        composeRule.setContent {
            AS_SZTheme { ChallengeCard(ChallengeUiState(ChallengeProgress(7, true, true), false), {}) }
        }
        composeRule.onNodeWithText("Výzva splnená!").assertIsDisplayed()
        composeRule.onNodeWithText("Postup: 7 / 7 dní").assertIsDisplayed()
    }

    @Test
    fun loadingAndFailureOfferRetry() {
        val state = mutableStateOf(ChallengeUiState())
        var retries = 0
        composeRule.setContent { AS_SZTheme { ChallengeCard(state.value, { retries++ }) } }
        composeRule.onNodeWithText("Načítavam výzvu…").assertIsDisplayed()
        composeRule.runOnIdle { state.value = ChallengeUiState(isLoading = false, error = "Chyba výzvy.") }
        composeRule.onNodeWithText("Chyba výzvy.").assertIsDisplayed()
        composeRule.onNodeWithText("Obnoviť výzvu").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun homeChallengeUpdatesAfterQualifyingGameIsSavedToRoom() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, QuizHistoryDatabase::class.java).build()
        try {
            val repository = QuizHistoryRepository(database.quizHistoryDao())
            val instant = Instant.parse("2026-12-07T12:00:00Z")
            val model = ChallengeViewModel(repository, { instant }, { ZoneId.of("UTC") })
            val recordModel = MarathonRecordViewModel(repository)
            composeRule.setContent {
                AS_SZTheme {
                    HomeScreen(UserProfile("Peter", 0), onStartQuiz = {}, challengeViewModel = model,
                        marathonRecordViewModel = recordModel)
                }
            }
            composeRule.waitUntil(timeoutMillis = 5_000) { !model.uiState.value.isLoading }
            composeRule.onNodeWithText("Postup: 0 / 7 dní").performScrollTo().assertIsDisplayed()
            val question = QuizQuestion("Science", "easy", "boolean", "Question", listOf("True", "False"), 0)
            runBlocking {
                repository.saveQuiz(CompletedQuiz(
                    "challenge-game", instant.toEpochMilli(), QuizConfig(17, "easy", "boolean", "classic"),
                    "Science", 20_000L,
                    List(10) { index -> QuizAnswerRecord(question, if (index < 8) 0 else 1, false, 1_000L) }
                ))
            }
            composeRule.waitUntil(timeoutMillis = 5_000) { model.uiState.value.progress.qualifiedToday }
            composeRule.onNodeWithText("Postup: 1 / 7 dní").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Dnešný deň máš splnený.").performScrollTo().assertIsDisplayed()
        } finally {
            database.close()
        }
    }
}
