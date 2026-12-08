package com.example.as_sz

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.as_sz.ui.theme.AS_SZTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotificationNavigationTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun notificationPayloadOpensMatchingDetailAndIsConsumedOnce() {
        val profile = UserProfile("Peter", 0)
        val result = QuizResultEntity("record-game", 100L, 17, "Science", "easy", "boolean", "marathon", 1_000L, 1, 0, 1)
        val reader = object : QuizHistoryReader {
            override fun observeCategories() = MutableStateFlow(listOf("Science"))
            override fun observeResults(filters: HistoryFilters) = MutableStateFlow(listOf(result))
            override suspend fun getQuiz(id: String) = if (id == result.id) QuizWithAnswers(result, emptyList()) else null
        }
        val source = object : QuizDataSource {
            override suspend fun getCategories() = emptyList<TriviaCategory>()
            override suspend fun getQuestions(config: QuizConfig) = emptyList<QuizQuestion>()
        }
        val quiz = QuizViewModel(source)
        val history = HistoryViewModel(reader)
        val challenge = ChallengeViewModel(object : ChallengeDataSource {
            override fun observeChallengeGames(sinceMillis: Long) = MutableStateFlow<List<ChallengeGame>>(emptyList())
        })
        val record = MarathonRecordViewModel(object : MarathonRecordDataSource {
            override fun observeMarathonBest() = MutableStateFlow(0)
        })
        val pendingId = mutableStateOf<String?>("record-game")
        var handled = 0
        composeRule.setContent {
            AS_SZTheme {
                BottomNavigation(
                    ProfileUiState(profile, false), profile, { _, _ -> }, quiz, history, challenge, record,
                    notificationQuizId = pendingId.value,
                    onNotificationHandled = { handled++; pendingId.value = null }
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) { history.uiState.value.detail != null }
        composeRule.onNodeWithText("Detail hry").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals("record-game", history.uiState.value.detail!!.result.id)
            assertEquals(1, handled)
        }
        composeRule.onNodeWithText("Späť na históriu").performClick()
        composeRule.onNodeWithText("Detail hry").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(1, handled) }
    }
}
