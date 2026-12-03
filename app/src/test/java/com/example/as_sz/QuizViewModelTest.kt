package com.example.as_sz

import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class QuizViewModelTest {
    private val config = QuizConfig(9, "hard", "boolean", "marathon")
    private val categories = listOf(TriviaCategory(9, "General Knowledge"))
    private val question = QuizQuestion(
        category = "General Knowledge",
        difficulty = "hard",
        type = "boolean",
        text = "Is the Earth a planet?",
        options = listOf("False", "True"),
        correctOptionIndex = 1
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startQuizForwardsFiltersAndKeepsCategories() = runTest {
        val source = FakeQuizDataSource { listOf(question) }
        val model = QuizViewModel(source)
        runCurrent()

        model.startQuiz(config)

        assertTrue(model.uiState.value.isLoadingQuestions)
        assertEquals(config, model.uiState.value.config)
        runCurrent()

        assertEquals(listOf(config), source.requests)
        assertEquals(listOf(question), model.uiState.value.questions)
        assertEquals(categories, model.uiState.value.categories)
        assertFalse(model.uiState.value.isLoadingQuestions)
        assertNull(model.uiState.value.questionsError)
    }

    @Test
    fun repeatedStartWhileLoadingMakesOnlyOneRequest() = runTest {
        val result = CompletableDeferred<List<QuizQuestion>>()
        val source = FakeQuizDataSource { result.await() }
        val model = QuizViewModel(source)
        runCurrent()

        model.startQuiz(config)
        runCurrent()
        model.startQuiz(config.copy(difficulty = "easy"))
        runCurrent()

        assertEquals(listOf(config), source.requests)
        result.complete(listOf(question))
        runCurrent()
        assertEquals(config, model.uiState.value.config)
    }

    @Test
    fun offlineErrorStopsLoadingAndKeepsConfigForRetry() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { throw IOException("offline") })
        runCurrent()

        model.startQuiz(config)
        runCurrent()

        assertFalse(model.uiState.value.isLoadingQuestions)
        assertEquals(config, model.uiState.value.config)
        assertTrue(model.uiState.value.questions.isEmpty())
        assertEquals(
            "Otázky sa nepodarilo načítať. Skontroluj internet.",
            model.uiState.value.questionsError
        )
    }

    @Test
    fun apiErrorShowsTheRepositoryMessage() = runTest {
        val model = QuizViewModel(FakeQuizDataSource {
            throw QuizApiException("Pre túto kombináciu nie je dosť otázok.")
        })
        runCurrent()

        model.startQuiz(config)
        runCurrent()

        assertFalse(model.uiState.value.isLoadingQuestions)
        assertEquals(
            "Pre túto kombináciu nie je dosť otázok.",
            model.uiState.value.questionsError
        )
    }

    @Test
    fun httpErrorShowsStatusCode() = runTest {
        val model = QuizViewModel(FakeQuizDataSource {
            throw HttpException(Response.error<Any>(503, "Unavailable".toResponseBody()))
        })
        runCurrent()

        model.startQuiz(config)
        runCurrent()

        assertFalse(model.uiState.value.isLoadingQuestions)
        assertEquals("Server vrátil chybu 503.", model.uiState.value.questionsError)
    }

    @Test
    fun invalidJsonShowsReadableError() = runTest {
        val model = QuizViewModel(FakeQuizDataSource {
            throw JsonParseException("invalid JSON")
        })
        runCurrent()

        model.startQuiz(config)
        runCurrent()

        assertFalse(model.uiState.value.isLoadingQuestions)
        assertEquals(
            "Odpoveď s otázkami sa nepodarilo spracovať.",
            model.uiState.value.questionsError
        )
    }

    @Test
    fun retryUsesTheOriginalConfigAndClearsError() = runTest {
        var fail = true
        val source = FakeQuizDataSource {
            if (fail) throw IOException("offline")
            listOf(question)
        }
        val model = QuizViewModel(source)
        runCurrent()
        model.startQuiz(config)
        runCurrent()

        fail = false
        model.retryQuestions()
        assertTrue(model.uiState.value.isLoadingQuestions)
        assertNull(model.uiState.value.questionsError)
        runCurrent()

        assertEquals(listOf(config, config), source.requests)
        assertEquals(listOf(question), model.uiState.value.questions)
        assertFalse(model.uiState.value.isLoadingQuestions)
    }

    @Test
    fun returningToLobbyPreventsLateResponseFromReplacingNewQuiz() = runTest {
        val oldResult = CompletableDeferred<List<QuizQuestion>>()
        var firstRequest = true
        val newerQuestion = question.copy(text = "A new question")
        val source = FakeQuizDataSource {
            if (firstRequest) {
                firstRequest = false
                withContext(NonCancellable) { oldResult.await() }
            } else {
                listOf(newerQuestion)
            }
        }
        val model = QuizViewModel(source)
        runCurrent()
        model.startQuiz(config)
        runCurrent()

        model.returnToLobby()
        assertNull(model.uiState.value.config)
        assertTrue(model.uiState.value.questions.isEmpty())
        assertFalse(model.uiState.value.isLoadingQuestions)
        assertNull(model.uiState.value.questionsError)
        assertEquals(categories, model.uiState.value.categories)

        val newConfig = config.copy(difficulty = "easy")
        model.startQuiz(newConfig)
        runCurrent()
        oldResult.complete(listOf(question))
        runCurrent()

        assertEquals(newConfig, model.uiState.value.config)
        assertEquals(listOf(newerQuestion), model.uiState.value.questions)
        assertNull(model.uiState.value.questionsError)
    }

    @Test
    fun firstAnswerLocksQuestionAndCountsOnlyOnce() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) })
        runCurrent()
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()

        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.onQuestionDisplayed()
        model.selectAnswer(0)

        assertEquals(1, model.uiState.value.selectedOptionIndex)
        assertEquals(1, model.uiState.value.correctAnswers)
        assertEquals(0, model.uiState.value.incorrectAnswers)
        assertEquals(0, model.uiState.value.currentQuestionIndex)
        assertFalse(model.uiState.value.isQuizFinished)
    }

    @Test
    fun wrongAnswerCountsOnceAndWaitsForNext() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question, question) })
        runCurrent()
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()

        model.onQuestionDisplayed()
        model.selectAnswer(0)

        assertEquals(0, model.uiState.value.correctAnswers)
        assertEquals(1, model.uiState.value.incorrectAnswers)
        assertEquals(0, model.uiState.value.currentQuestionIndex)
        assertEquals(0, model.uiState.value.selectedOptionIndex)
    }

    @Test
    fun invalidOptionAndNextWithoutAnswerDoNothing() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question, question) })
        runCurrent()
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()

        model.onQuestionDisplayed()
        model.selectAnswer(-1)
        model.onQuestionDisplayed()
        model.selectAnswer(2)
        model.nextQuestion()

        assertNull(model.uiState.value.selectedOptionIndex)
        assertEquals(0, model.uiState.value.currentQuestionIndex)
        assertEquals(0, model.uiState.value.correctAnswers)
        assertEquals(0, model.uiState.value.incorrectAnswers)
    }

    @Test
    fun nextQuestionClearsSelectionAndKeepsScore() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question, question) })
        runCurrent()
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)

        model.nextQuestion()
        model.nextQuestion()

        assertEquals(1, model.uiState.value.currentQuestionIndex)
        assertNull(model.uiState.value.selectedOptionIndex)
        assertEquals(1, model.uiState.value.correctAnswers)
        assertFalse(model.uiState.value.isQuizFinished)
    }

    @Test
    fun lastAnsweredQuestionFinishesWithoutMovingOutsideList() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) })
        runCurrent()
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)

        model.nextQuestion()
        model.nextQuestion()
        model.onQuestionDisplayed()
        model.selectAnswer(0)

        assertTrue(model.uiState.value.isQuizFinished)
        assertEquals(0, model.uiState.value.currentQuestionIndex)
        assertEquals(1, model.uiState.value.correctAnswers)
        assertEquals(0, model.uiState.value.incorrectAnswers)
    }

    @Test
    fun returningAndStartingAgainClearsTheWholeGameProgress() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) })
        runCurrent()
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(0)
        model.nextQuestion()

        model.returnToLobby()

        assertNull(model.uiState.value.config)
        assertNull(model.uiState.value.selectedOptionIndex)
        assertEquals(0, model.uiState.value.correctAnswers)
        assertEquals(0, model.uiState.value.incorrectAnswers)
        assertEquals(0, model.uiState.value.currentQuestionIndex)
        assertFalse(model.uiState.value.isQuizFinished)

        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        assertNull(model.uiState.value.selectedOptionIndex)
        assertEquals(0, model.uiState.value.correctAnswers)
        assertEquals(0, model.uiState.value.incorrectAnswers)
        assertFalse(model.uiState.value.isQuizFinished)
    }

    @Test
    fun selectionBeforeQuestionsArriveIsIgnored() = runTest {
        val result = CompletableDeferred<List<QuizQuestion>>()
        val model = QuizViewModel(FakeQuizDataSource { result.await() })
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()

        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.nextQuestion()
        assertNull(model.uiState.value.selectedOptionIndex)
        assertEquals(0, model.uiState.value.correctAnswers)

        result.complete(listOf(question))
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        assertEquals(1, model.uiState.value.correctAnswers)
    }

    @Test
    fun countdownStartsOnlyWhenQuestionIsDisplayed() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        advanceTimeBy(20_000)
        runCurrent()
        assertEquals(15, model.uiState.value.timeRemainingSeconds)
        assertFalse(model.uiState.value.hasAnswered)

        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(14, model.uiState.value.timeRemainingSeconds)
        model.returnToLobby()
    }

    @Test
    fun expiryCountsOneWrongAnswerAndAllowsNextQuestion() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question, question) }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(15_000)
        runCurrent()

        assertEquals(0, model.uiState.value.timeRemainingSeconds)
        assertTrue(model.uiState.value.isTimeExpired)
        assertTrue(model.uiState.value.hasAnswered)
        assertNull(model.uiState.value.selectedOptionIndex)
        assertEquals(1, model.uiState.value.incorrectAnswers)
        assertEquals(listOf(15_000L), model.uiState.value.answerDurationsMillis)
        model.selectAnswer(1)
        model.onQuestionDisplayed()
        advanceTimeBy(20_000)
        runCurrent()
        assertEquals(1, model.uiState.value.incorrectAnswers)
        assertEquals(0, model.uiState.value.correctAnswers)

        model.nextQuestion()
        assertEquals(1, model.uiState.value.currentQuestionIndex)
        assertEquals(15, model.uiState.value.timeRemainingSeconds)
        assertFalse(model.uiState.value.hasAnswered)
        model.returnToLobby()
    }

    @Test
    fun answerStopsTimerAndRecordsPreciseDuration() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(2_345)
        model.selectAnswer(1)
        advanceTimeBy(30_000)
        runCurrent()

        assertEquals(listOf(2_345L), model.uiState.value.answerDurationsMillis)
        assertEquals(1, model.uiState.value.correctAnswers)
        assertEquals(0, model.uiState.value.incorrectAnswers)
        assertFalse(model.uiState.value.isTimeExpired)
    }

    @Test
    fun repeatedDisplayDoesNotRestartCountdown() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(5_000)
        model.onQuestionDisplayed()
        advanceTimeBy(10_000)
        runCurrent()
        assertTrue(model.uiState.value.isTimeExpired)
        assertEquals(listOf(15_000L), model.uiState.value.answerDurationsMillis)
    }

    @Test
    fun lateClickExpiresEvenIfTimerCoroutineHasNotResumed() = runTest {
        var clock = 0L
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }) { clock }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()

        clock = 15_000L
        model.selectAnswer(1)
        runCurrent()
        assertTrue(model.uiState.value.isTimeExpired)
        assertEquals(0, model.uiState.value.correctAnswers)
        assertEquals(1, model.uiState.value.incorrectAnswers)
        assertNull(model.uiState.value.selectedOptionIndex)
    }

    @Test
    fun leavingAndRestartingCancelsOldTimerAndResetsTiming() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(5_000)
        model.returnToLobby()
        model.startQuiz(config)
        runCurrent()
        advanceTimeBy(20_000)
        runCurrent()

        assertFalse(model.uiState.value.hasAnswered)
        assertEquals(15, model.uiState.value.timeRemainingSeconds)
        assertEquals(0L, model.uiState.value.elapsedGameMillis)
        assertTrue(model.uiState.value.answerDurationsMillis.isEmpty())
        assertEquals(0, model.uiState.value.incorrectAnswers)
    }

    @Test
    fun totalDurationIncludesTimeBetweenQuestionsAndStopsAtFinish() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { listOf(question, question) }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(2_000)
        model.selectAnswer(1)
        advanceTimeBy(3_000)
        model.nextQuestion()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(5_000)
        model.selectAnswer(0)
        advanceTimeBy(1_000)
        model.nextQuestion()
        assertTrue(model.uiState.value.isQuizFinished)
        assertEquals(listOf(2_000L, 5_000L), model.uiState.value.answerDurationsMillis)
        assertEquals(11_000L, model.uiState.value.elapsedGameMillis)
        advanceTimeBy(30_000)
        runCurrent()
        assertEquals(11_000L, model.uiState.value.elapsedGameMillis)
    }

    private inner class FakeQuizDataSource(
        val loadQuestions: suspend (QuizConfig) -> List<QuizQuestion>
    ) : QuizDataSource {
        val requests = mutableListOf<QuizConfig>()

        override suspend fun getCategories(): List<TriviaCategory> = categories

        override suspend fun getQuestions(config: QuizConfig): List<QuizQuestion> {
            requests += config
            return loadQuestions(config)
        }
    }
}
