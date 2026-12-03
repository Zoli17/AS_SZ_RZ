package com.example.as_sz

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
                    onQuestionDisplayed = {},
                    onSelectAnswer = {},
                    onNextQuestion = {},
                    onRetryMoreQuestions = {},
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
                    onQuestionDisplayed = {},
                    onSelectAnswer = {},
                    onNextQuestion = {},
                    onRetryMoreQuestions = {},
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
                    onQuestionDisplayed = {},
                    onSelectAnswer = {},
                    onNextQuestion = {},
                    onRetryMoreQuestions = {},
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
        composeRule.onNodeWithText("4. 7").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Second question").assertDoesNotExist()
    }

    @Test
    fun answersProgressAndFinishWithCorrectScore() {
        val secondQuestion = question.copy(text = "Which number is odd?", correctOptionIndex = 0)
        val model = modelWithQuestions(listOf(question, secondQuestion))
        composeRule.setContent {
            AS_SZTheme { QuizScreen(viewModel = model, onNavigateBack = {}) }
        }

        composeRule.onNodeWithText("Začať kvíz").performClick()
        composeRule.onNodeWithText("Ďalšia otázka").assertDoesNotExist()
        composeRule.onNodeWithText("2. 4").performClick()
        composeRule.onNodeWithText("2. 4").assertIsNotEnabled()
        composeRule.onNodeWithText("Správna odpoveď").assertIsDisplayed()
        composeRule.onNodeWithText("Správne: 1, nesprávne: 0").assertIsDisplayed()

        composeRule.onNodeWithText("Ďalšia otázka").performClick()
        composeRule.onNodeWithText("Otázka 2 z 2").assertIsDisplayed()
        composeRule.onNodeWithText(secondQuestion.text).assertIsDisplayed()
        composeRule.onNodeWithText("Správna odpoveď").assertDoesNotExist()
        composeRule.onNodeWithText("2. 4").performClick()
        composeRule.onNodeWithText("Dokončiť kvíz").performClick()

        composeRule.onNodeWithText("Kvíz dokončený").assertIsDisplayed()
        composeRule.onNodeWithText("Správne: 1").assertIsDisplayed()
        composeRule.onNodeWithText("Nesprávne: 1").assertIsDisplayed()
        composeRule.onNodeWithText(secondQuestion.text).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(true, model.uiState.value.isQuizFinished) }
    }

    @Test
    fun wrongAnswerRevealsCorrectOptionAndLocksTheChoice() {
        val model = modelWithQuestions(listOf(question))
        composeRule.setContent {
            AS_SZTheme { QuizScreen(viewModel = model, onNavigateBack = {}) }
        }

        composeRule.onNodeWithText("Začať kvíz").performClick()
        composeRule.onNodeWithText("Správna odpoveď").assertDoesNotExist()
        composeRule.onNodeWithText("1. 3").performClick()

        composeRule.onNodeWithText("Tvoja odpoveď").assertIsDisplayed()
        composeRule.onNodeWithText("Správna odpoveď").assertIsDisplayed()
        composeRule.onNodeWithText("1. 3").assertIsNotEnabled()
        composeRule.onNodeWithText("2. 4").assertIsNotEnabled()
        composeRule.onNodeWithText("Správne: 0, nesprávne: 1").assertIsDisplayed()
    }

    @Test
    fun expiredQuestionShowsFeedbackAndAllowsFinishing() {
        composeRule.setContent {
            AS_SZTheme {
                QuizQuestionScreen(
                    state = QuizUiState(
                        questions = listOf(question),
                        timeRemainingSeconds = 0,
                        isTimeExpired = true,
                        incorrectAnswers = 1,
                        answerDurationsMillis = listOf(15_000L)
                    ),
                    onQuestionDisplayed = {},
                    onSelectAnswer = {},
                    onNextQuestion = {},
                    onRetryMoreQuestions = {},
                    onRetry = {},
                    onReturnToLobby = {}
                )
            }
        }
        composeRule.onNodeWithText("Zostávajúci čas: 0 s").assertIsDisplayed()
        composeRule.onNodeWithText("1. 3").assertIsNotEnabled()
        composeRule.onNodeWithText("2. 4").assertIsNotEnabled()
        composeRule.onNodeWithText("Správna odpoveď").assertIsDisplayed()
        composeRule.onNodeWithText("Tvoja odpoveď").assertDoesNotExist()
        composeRule.onNodeWithText("Čas vypršal. Otázka sa počíta ako nesprávna.")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Dokončiť kvíz").assertIsDisplayed()
    }

    @Test
    fun marathonWrongAnswerOpensResultImmediately() {
        val model = modelWithQuestions(listOf(question, question.copy(text = "Second question")))
        composeRule.setContent {
            AS_SZTheme { QuizScreen(viewModel = model, onNavigateBack = {}) }
        }
        composeRule.onNodeWithText("Maratón").performClick()
        composeRule.onNodeWithText("Začať kvíz").performClick()
        composeRule.onNodeWithText("1. 3").performScrollTo().performClick()
        composeRule.onNodeWithText("Kvíz dokončený").assertIsDisplayed()
        composeRule.onNodeWithText("Maratón ukončila nesprávna odpoveď.").assertIsDisplayed()
        composeRule.onNodeWithText("Nesprávne: 1").assertIsDisplayed()
        composeRule.onNodeWithText("Ďalšia otázka").assertDoesNotExist()
    }

    @Test
    fun marathonBoundaryShowsLoadingAndPreservedScore() {
        composeRule.setContent {
            AS_SZTheme {
                QuizQuestionScreen(
                    state = QuizUiState(
                        config = QuizConfig(null, "", "multiple", "marathon"),
                        questions = listOf(question),
                        currentQuestionIndex = 1,
                        correctAnswers = 1,
                        isLoadingMoreQuestions = true
                    ),
                    onQuestionDisplayed = {},
                    onSelectAnswer = {},
                    onNextQuestion = {},
                    onRetry = {},
                    onRetryMoreQuestions = {},
                    onReturnToLobby = {}
                )
            }
        }
        composeRule.onNodeWithText("Načítavam ďalšie otázky…").assertIsDisplayed()
        composeRule.onNodeWithText("Skóre zostáva zachované: 1 správnych odpovedí.").assertIsDisplayed()
        composeRule.onNodeWithText("Kvíz dokončený").assertDoesNotExist()
        composeRule.onNodeWithText("Dokončiť kvíz").assertDoesNotExist()
    }

    @Test
    fun marathonBoundaryErrorOffersRetryInsteadOfRestartingGame() {
        var retries = 0
        composeRule.setContent {
            AS_SZTheme {
                QuizQuestionScreen(
                    state = QuizUiState(
                        config = QuizConfig(null, "", "multiple", "marathon"),
                        questions = listOf(question),
                        currentQuestionIndex = 1,
                        correctAnswers = 1,
                        moreQuestionsError = "Výpadok siete."
                    ),
                    onQuestionDisplayed = {},
                    onSelectAnswer = {},
                    onNextQuestion = {},
                    onRetry = {},
                    onRetryMoreQuestions = { retries++ },
                    onReturnToLobby = {}
                )
            }
        }
        composeRule.onNodeWithText("Výpadok siete.").assertIsDisplayed()
        composeRule.onNodeWithText("Načítať ďalšie otázky znova").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
        composeRule.onNodeWithText("Kvíz dokončený").assertDoesNotExist()
    }

    private fun modelWithQuestions(questions: List<QuizQuestion>) = QuizViewModel(
        object : QuizDataSource {
            override suspend fun getCategories() = listOf(TriviaCategory(9, "General Knowledge"))

            override suspend fun getQuestions(config: QuizConfig): List<QuizQuestion> = questions
        }
    )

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
