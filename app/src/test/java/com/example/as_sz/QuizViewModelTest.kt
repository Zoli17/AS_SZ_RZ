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
        model.startQuiz(config.copy(gameMode = "classic"))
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
        model.startQuiz(config.copy(gameMode = "classic"))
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
        model.startQuiz(config.copy(gameMode = "classic"))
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
        model.startQuiz(config.copy(gameMode = "classic"))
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
        model.startQuiz(config.copy(gameMode = "classic"))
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
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(5_000)
        model.returnToLobby()
        model.startQuiz(config.copy(gameMode = "classic"))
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
        model.startQuiz(config.copy(gameMode = "classic"))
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

    @Test
    fun marathonEndsImmediatelyAfterFirstWrongAnswer() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { marathonQuestions(0) }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        advanceTimeBy(2_000)
        model.selectAnswer(0)
        model.nextQuestion()
        model.selectAnswer(1)

        assertTrue(model.uiState.value.isQuizFinished)
        assertEquals(1, model.uiState.value.incorrectAnswers)
        assertEquals(0, model.uiState.value.correctAnswers)
        assertEquals(0, model.uiState.value.currentQuestionIndex)
        assertEquals(2_000L, model.uiState.value.elapsedGameMillis)
    }

    @Test
    fun marathonTimeoutAlsoEndsGameImmediately() = runTest {
        val model = QuizViewModel(FakeQuizDataSource { marathonQuestions(0) }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(15_000)
        runCurrent()
        assertTrue(model.uiState.value.isQuizFinished)
        assertTrue(model.uiState.value.isTimeExpired)
        assertEquals(1, model.uiState.value.incorrectAnswers)
        assertEquals(listOf(15_000L), model.uiState.value.answerDurationsMillis)
    }

    @Test
    fun marathonPrefetchesAtTenRemainingAndRespectsRequestInterval() = runTest {
        val source = FakeQuizDataSource { marathonQuestions(0) }
        val model = QuizViewModel(source) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        repeat(40) { answerAndContinue(model) }
        assertEquals(1, source.requests.size)
        model.onQuestionDisplayed()
        model.onQuestionDisplayed()
        runCurrent()
        assertTrue(model.uiState.value.isLoadingMoreQuestions)
        advanceTimeBy(4_999)
        runCurrent()
        assertEquals(1, source.requests.size)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(config, config), source.requests)
        assertEquals(100, model.uiState.value.questions.size)
        assertEquals(40, model.uiState.value.currentQuestionIndex)
        assertEquals(40, model.uiState.value.correctAnswers)
        assertFalse(model.uiState.value.isLoadingMoreQuestions)
        model.returnToLobby()
    }

    @Test
    fun marathonWaitsAtBatchBoundaryAndContinuesWithQuestionFiftyOne() = runTest {
        val nextBatch = CompletableDeferred<List<QuizQuestion>>()
        var calls = 0
        val source = FakeQuizDataSource {
            calls++
            if (calls == 1) marathonQuestions(0) else nextBatch.await()
        }
        val model = QuizViewModel(source) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        repeat(50) { answerAndContinue(model) }
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(50, model.uiState.value.currentQuestionIndex)
        assertFalse(model.uiState.value.isQuizFinished)
        assertTrue(model.uiState.value.isLoadingMoreQuestions)
        assertEquals(50, model.uiState.value.correctAnswers)
        model.onQuestionDisplayed()
        assertFalse(model.uiState.value.hasAnswered)

        nextBatch.complete(marathonQuestions(50))
        runCurrent()
        assertEquals("Marathon question 50", model.uiState.value.questions[50].text)
        assertEquals(100, model.uiState.value.questions.size)
        assertEquals(50, model.uiState.value.answerDurationsMillis.size)
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        assertEquals(51, model.uiState.value.correctAnswers)
        assertFalse(model.uiState.value.isQuizFinished)
        model.returnToLobby()
    }

    @Test
    fun prefetchFailureAndRetryKeepAllExistingProgress() = runTest {
        var calls = 0
        val source = FakeQuizDataSource {
            calls++
            when (calls) {
                1 -> marathonQuestions(0)
                2 -> throw IOException("offline")
                else -> marathonQuestions(50)
            }
        }
        val model = QuizViewModel(source) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        repeat(50) { answerAndContinue(model) }
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertFalse(model.uiState.value.isLoadingMoreQuestions)
        assertTrue(model.uiState.value.moreQuestionsError!!.contains("internet"))
        assertEquals(50, model.uiState.value.correctAnswers)
        assertEquals(50, model.uiState.value.currentQuestionIndex)

        model.retryMoreQuestions()
        model.retryMoreQuestions()
        assertNull(model.uiState.value.moreQuestionsError)
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(3, source.requests.size)
        assertEquals(100, model.uiState.value.questions.size)
        assertEquals(50, model.uiState.value.currentQuestionIndex)
        assertEquals(50, model.uiState.value.correctAnswers)
        assertEquals(50, model.uiState.value.answerDurationsMillis.size)
        model.returnToLobby()
    }

    @Test
    fun finishingMarathonRejectsLatePrefetchResponse() = runTest {
        val delayedBatch = CompletableDeferred<List<QuizQuestion>>()
        var calls = 0
        val model = QuizViewModel(FakeQuizDataSource {
            calls++
            if (calls == 1) marathonQuestions(0)
            else withContext(NonCancellable) { delayedBatch.await() }
        }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        repeat(40) { answerAndContinue(model) }
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        model.selectAnswer(0)
        assertTrue(model.uiState.value.isQuizFinished)
        assertFalse(model.uiState.value.isLoadingMoreQuestions)
        delayedBatch.complete(marathonQuestions(50))
        runCurrent()
        assertEquals(50, model.uiState.value.questions.size)
        assertEquals(40, model.uiState.value.correctAnswers)
        assertEquals(1, model.uiState.value.incorrectAnswers)
    }

    @Test
    fun returningToLobbyRejectsOldPrefetchEvenAfterStartingNewGame() = runTest {
        val delayedBatch = CompletableDeferred<List<QuizQuestion>>()
        var calls = 0
        val model = QuizViewModel(FakeQuizDataSource {
            calls++
            when (calls) {
                1 -> marathonQuestions(0)
                2 -> withContext(NonCancellable) { delayedBatch.await() }
                else -> listOf(question.copy(text = "New classic game"))
            }
        }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        repeat(40) { answerAndContinue(model) }
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        model.returnToLobby()
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        delayedBatch.complete(marathonQuestions(50))
        runCurrent()
        assertEquals(1, model.uiState.value.questions.size)
        assertEquals("New classic game", model.uiState.value.questions.single().text)
        assertEquals(0, model.uiState.value.correctAnswers)
        assertNull(model.uiState.value.moreQuestionsError)
        assertFalse(model.uiState.value.isLoadingMoreQuestions)
    }

    @Test
    fun classicGameDoesNotPrefetchOrFinishOnFirstMistake() = runTest {
        val source = FakeQuizDataSource { listOf(question, question) }
        val model = QuizViewModel(source) { testScheduler.currentTime }
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(0)
        model.nextQuestion()
        runCurrent()
        assertFalse(model.uiState.value.isQuizFinished)
        assertEquals(1, model.uiState.value.currentQuestionIndex)
        assertEquals(1, source.requests.size)
        model.returnToLobby()
    }

    @Test
    fun finishedClassicQuizSavesCompleteAnswerSnapshotOnlyOnce() = runTest {
        val saved = mutableListOf<CompletedQuiz>()
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz): QuizSaveResult {
                saved += quiz
                return QuizSaveResult(quiz.id)
            }
        }
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }, history) { testScheduler.currentTime }
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(2_345)
        model.selectAnswer(1)
        assertTrue(saved.isEmpty())
        model.nextQuestion()
        model.nextQuestion()
        assertTrue(model.uiState.value.isSavingResult)
        runCurrent()
        model.retrySaveResult()
        runCurrent()

        assertEquals(1, saved.size)
        val snapshot = saved.single()
        assertEquals("General Knowledge", snapshot.categoryName)
        assertEquals(config.copy(gameMode = "classic"), snapshot.config)
        assertEquals(question, snapshot.answers.single().question)
        assertEquals(1, snapshot.answers.single().selectedOptionIndex)
        assertTrue(snapshot.answers.single().isCorrect)
        assertEquals(2_345L, snapshot.answers.single().durationMillis)
        assertEquals(2_345L, snapshot.durationMillis)
        assertEquals(snapshot.id, model.uiState.value.savedResultId)
        assertFalse(model.uiState.value.isSavingResult)
    }

    @Test
    fun timedOutMarathonSavesOnlyAskedQuestionAndNullSelection() = runTest {
        val saved = mutableListOf<CompletedQuiz>()
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz): QuizSaveResult {
                saved += quiz
                return QuizSaveResult(quiz.id)
            }
        }
        val model = QuizViewModel(FakeQuizDataSource { marathonQuestions(0) }, history) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        runCurrent()
        advanceTimeBy(15_000)
        runCurrent()
        assertEquals(1, saved.size)
        assertEquals(1, saved.single().answers.size)
        val answer = saved.single().answers.single()
        assertTrue(answer.timedOut)
        assertNull(answer.selectedOptionIndex)
        assertFalse(answer.isCorrect)
        assertEquals(15_000L, answer.durationMillis)
    }

    @Test
    fun failedSaveCanRetryWithSameIdAndUnchangedSnapshot() = runTest {
        val attempts = mutableListOf<CompletedQuiz>()
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz): QuizSaveResult {
                attempts += quiz
                if (attempts.size == 1) throw IOException("disk unavailable")
                return QuizSaveResult(quiz.id)
            }
        }
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }, history) { testScheduler.currentTime }
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.nextQuestion()
        runCurrent()
        assertEquals("Výsledok sa nepodarilo uložiť.", model.uiState.value.resultSaveError)
        assertNull(model.uiState.value.savedResultId)
        model.retrySaveResult()
        model.retrySaveResult()
        runCurrent()
        assertEquals(2, attempts.size)
        assertEquals(attempts[0], attempts[1])
        assertEquals(attempts[0].id, model.uiState.value.savedResultId)
        assertNull(model.uiState.value.resultSaveError)
        assertEquals(1, model.uiState.value.correctAnswers)
    }

    @Test
    fun leavingUnfinishedQuizDoesNotStoreAResult() = runTest {
        var saves = 0
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz): QuizSaveResult {
                saves++
                return QuizSaveResult(quiz.id)
            }
        }
        val model = QuizViewModel(FakeQuizDataSource { listOf(question, question) }, history) { testScheduler.currentTime }
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.returnToLobby()
        model.retrySaveResult()
        runCurrent()
        assertEquals(0, saves)
    }

    @Test
    fun oldSaveCompletesWithoutChangingNewGameState() = runTest {
        val stored = CompletableDeferred<Unit>()
        var saves = 0
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz): QuizSaveResult {
                saves++
                stored.await()
                return QuizSaveResult(quiz.id)
            }
        }
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }, history) { testScheduler.currentTime }
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.nextQuestion()
        runCurrent()
        assertTrue(model.uiState.value.isSavingResult)
        model.returnToLobby()
        model.startQuiz(config)
        runCurrent()
        stored.complete(Unit)
        runCurrent()
        assertEquals(1, saves)
        assertNull(model.uiState.value.savedResultId)
        assertNull(model.uiState.value.resultSaveError)
        assertFalse(model.uiState.value.isSavingResult)
        assertFalse(model.uiState.value.isQuizFinished)
        assertTrue(model.uiState.value.recordedAnswers.isEmpty())
    }

    @Test
    fun newRecordIsShownOnlyAfterSaveAndClearedForNextGame() = runTest {
        val saved = CompletableDeferred<QuizSaveResult>()
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz): QuizSaveResult = saved.await()
        }
        val model = QuizViewModel(FakeQuizDataSource { listOf(question, question) }, history) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.nextQuestion()
        model.onQuestionDisplayed()
        model.selectAnswer(0)
        runCurrent()
        assertTrue(model.uiState.value.isSavingResult)
        assertFalse(model.uiState.value.isNewMarathonRecord)
        saved.complete(QuizSaveResult("record-game", true))
        runCurrent()
        assertTrue(model.uiState.value.isNewMarathonRecord)
        assertEquals("record-game", model.uiState.value.savedResultId)
        model.returnToLobby()
        assertFalse(model.uiState.value.isNewMarathonRecord)
        model.startQuiz(config)
        runCurrent()
        assertFalse(model.uiState.value.isNewMarathonRecord)
    }

    @Test
    fun notificationWaitsForConfirmedSaveAndIsNotRepeated() = runTest {
        val saved = CompletableDeferred<QuizSaveResult>()
        val events = mutableListOf<Pair<String, Int>>()
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz) = saved.await()
        }
        val sender = RecordNotificationSender { id, score -> events += id to score }
        val model = QuizViewModel(FakeQuizDataSource { listOf(question, question) }, history, sender) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.nextQuestion()
        model.onQuestionDisplayed()
        model.selectAnswer(0)
        runCurrent()
        assertTrue(events.isEmpty())
        saved.complete(QuizSaveResult("record", true))
        runCurrent()
        model.retrySaveResult()
        model.nextQuestion()
        runCurrent()
        assertEquals(listOf("record" to 1), events)
    }

    @Test
    fun notificationFailureDoesNotTurnSavedGameIntoStorageError() = runTest {
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz) = QuizSaveResult(quiz.id, true)
        }
        val sender = RecordNotificationSender { _, _ -> throw IllegalStateException("notification failed") }
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }, history, sender) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(0)
        runCurrent()
        assertTrue(model.uiState.value.savedResultId != null)
        assertNull(model.uiState.value.resultSaveError)
        assertFalse(model.uiState.value.isSavingResult)
    }

    @Test
    fun failedSaveAndOrdinaryResultDoNotSendNotification() = runTest {
        var sends = 0
        var fail = true
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz): QuizSaveResult {
                if (fail) throw IOException("storage failed")
                return QuizSaveResult(quiz.id, false)
            }
        }
        val model = QuizViewModel(FakeQuizDataSource { listOf(question) }, history,
            RecordNotificationSender { _, _ -> sends++ }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(0)
        runCurrent()
        assertEquals(0, sends)
        fail = false
        model.retrySaveResult()
        runCurrent()
        assertEquals(0, sends)
    }

    @Test
    fun oldSaveNotifiesUsingOldSnapshotAfterNewGameStarts() = runTest {
        val saved = CompletableDeferred<QuizSaveResult>()
        val events = mutableListOf<Pair<String, Int>>()
        val history = object : QuizHistoryDataSource {
            override suspend fun saveQuiz(quiz: CompletedQuiz) = saved.await()
        }
        val model = QuizViewModel(FakeQuizDataSource { listOf(question, question) }, history,
            RecordNotificationSender { id, score -> events += id to score }) { testScheduler.currentTime }
        model.startQuiz(config)
        runCurrent()
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.nextQuestion()
        model.onQuestionDisplayed()
        model.selectAnswer(0)
        runCurrent()
        model.returnToLobby()
        model.startQuiz(config.copy(gameMode = "classic"))
        runCurrent()
        saved.complete(QuizSaveResult("old-record", true))
        runCurrent()
        assertEquals(listOf("old-record" to 1), events)
        assertNull(model.uiState.value.savedResultId)
        assertFalse(model.uiState.value.isQuizFinished)
    }

    private fun marathonQuestions(start: Int) = (start until start + 50).map {
        question.copy(text = "Marathon question $it")
    }

    private fun answerAndContinue(model: QuizViewModel) {
        model.onQuestionDisplayed()
        model.selectAnswer(1)
        model.nextQuestion()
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
