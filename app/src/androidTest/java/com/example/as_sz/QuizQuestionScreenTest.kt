package com.example.as_sz

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.as_sz.ui.theme.AS_SZTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class QuizQuestionScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val question = QuizQuestion(
        category = "General Knowledge",
        difficulty = "easy",
        type = "multiple",
        text = "Which number is even?",
        options = listOf("3", "4", "5", "7"),
        correctOptionIndex = 1
    )

    @Test
    fun loadingHasAWorkingReturnButton() {
        var returned = false
        composeRule.setContent {
            AS_SZTheme {
                QuizQuestionScreen(
                    state = QuizUiState(isLoadingQuestions = true),
                    onRetry = {},
                    onReturnToLobby = { returned = true }
                )
            }
        }

        composeRule.onNodeWithText("Načítavam otázky…").assertIsDisplayed()
        composeRule.onNodeWithText("Späť na nastavenia").performClick()
        composeRule.runOnIdle { assertEquals(true, returned) }
    }

    @Test
    fun errorOffersRetry() {
        var retries = 0
        composeRule.setContent {
            AS_SZTheme {
                QuizQuestionScreen(
                    state = QuizUiState(questionsError = "Skontroluj internet."),
                    onRetry = { retries++ },
                    onReturnToLobby = {}
                )
            }
        }

        composeRule.onNodeWithText("Skontroluj internet.").assertIsDisplayed()
        composeRule.onNodeWithText("Skúsiť znova").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun readyStateDisplaysOnlyTheFirstQuestionAndItsOptions() {
        composeRule.setContent {
            AS_SZTheme {
                QuizQuestionScreen(
                    state = QuizUiState(
                        questions = listOf(question, question.copy(text = "Second question"))
                    ),
                    onRetry = {},
                    onReturnToLobby = {}
                )
            }
        }

        composeRule.onNodeWithText("Otázka 1 z 2").assertIsDisplayed()
        composeRule.onNodeWithText(question.text).assertIsDisplayed()
        composeRule.onNodeWithText("1. 3").assertIsDisplayed()
        composeRule.onNodeWithText("2. 4").assertIsDisplayed()
        composeRule.onNodeWithText("3. 5").assertIsDisplayed()
        composeRule.onNodeWithText("4. 7").assertIsDisplayed()
        composeRule.onNodeWithText("Second question").assertDoesNotExist()
    }

    @Test
    fun lobbyStartsQuizWithCurrentSettingsAndCanReturn() {
        val requests = mutableListOf<QuizConfig>()
        val source = object : QuizDataSource {
            override suspend fun getCategories() = listOf(TriviaCategory(9, "General Knowledge"))

            override suspend fun getQuestions(config: QuizConfig): List<QuizQuestion> {
                requests += config
                return listOf(question)
            }
        }
        val model = QuizViewModel(source)
        composeRule.setContent {
            AS_SZTheme {
                QuizScreen(viewModel = model, onNavigateBack = {})
            }
        }

        composeRule.onNodeWithText("General Knowledge").performClick()
        composeRule.onNodeWithText("Začať kvíz").performClick()
        composeRule.onNodeWithText(question.text).assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(listOf(QuizConfig(9, "", "multiple", "classic")), requests)
        }

        composeRule.onNodeWithText("Späť na nastavenia").performClick()
        composeRule.onNodeWithText("Kategórie kvízu").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(null, model.uiState.value.config)
            assertEquals(1, requests.size)
        }
    }
}
