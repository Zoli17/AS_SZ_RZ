package com.example.as_sz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class QuizUiState(
    val categories: List<TriviaCategory> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val questions: List<QuizQuestion> = emptyList(),
    val isLoadingQuestions: Boolean = false,
    val questionsError: String? = null,
    val config: QuizConfig? = null,
    val currentQuestionIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val correctAnswers: Int = 0,
    val incorrectAnswers: Int = 0,
    val isQuizFinished: Boolean = false,
    val timeRemainingSeconds: Int = 15,
    val isTimeExpired: Boolean = false,
    val answerDurationsMillis: List<Long> = emptyList(),
    val elapsedGameMillis: Long = 0,
    val isLoadingMoreQuestions: Boolean = false,
    val moreQuestionsError: String? = null
) {
    val hasAnswered: Boolean
        get() = selectedOptionIndex != null || isTimeExpired
}

class QuizViewModel(
    private val repository: QuizDataSource,
    private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000 }
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState = _uiState.asStateFlow()

    private var questionsJob: Job? = null //okdaz na spustenu ulohu
    private var questionTimerJob: Job? = null
    private var questionStartedAtMillis: Long? = null
    private var gameStartedAtMillis: Long? = null
    private var moreQuestionsJob: Job? = null
    private var lastQuestionsRequestAtMillis: Long? = null

    private fun stopQuestionTimer() {
        questionTimerJob?.cancel()
        questionTimerJob = null
        questionStartedAtMillis = null
    }

    init {
        loadCategories()
    }

    fun loadCategories() {
        if (_uiState.value.isLoading) {
            return
        }

        _uiState.update {
            it.copy(isLoading = true, error = null)
        }

        viewModelScope.launch { //korutina
            try {
                val categories = repository.getCategories()

                _uiState.update {
                    it.copy(
                        categories = categories,
                        isLoading = false
                    )
                }
            } catch (exception: IOException) {
                showError("Nepodarilo sa pripojiť. Skontroluj internet.")
            } catch (exception: HttpException) {
                showError("Server vrátil chybu ${exception.code()}.")
            } catch (exception: JsonParseException) {
                showError("Odpoveď servera sa nepodarilo spracovať.")
            }
        }
    }

    private fun showError(message: String) {
        _uiState.update {
            it.copy(isLoading = false, error = message)
        }
    }

    fun startQuiz(config: QuizConfig) {
        if (_uiState.value.isLoadingQuestions) {
            return
        }

        stopQuestionTimer()
        moreQuestionsJob?.cancel()
        moreQuestionsJob = null
        gameStartedAtMillis = null
        _uiState.update {
            it.copy(
                config = config,
                questions = emptyList(),
                isLoadingQuestions = true,
                questionsError = null,
                currentQuestionIndex = 0,
                selectedOptionIndex = null,
                correctAnswers = 0,
                incorrectAnswers = 0,
                isQuizFinished = false,
                timeRemainingSeconds = 15,
                isTimeExpired = false,
                answerDurationsMillis = emptyList(),
                elapsedGameMillis = 0,
                isLoadingMoreQuestions = false,
                moreQuestionsError = null
            )
        }

        questionsJob = viewModelScope.launch {
            try {
                lastQuestionsRequestAtMillis = nowMillis()
                val questions = repository.getQuestions(config)
                currentCoroutineContext().ensureActive()

                _uiState.update {
                    it.copy(
                        questions = questions,
                        isLoadingQuestions = false
                    )
                }
            } catch (exception: IOException) {
                showQuestionsError("Otázky sa nepodarilo načítať. Skontroluj internet.")
            } catch (exception: HttpException) {
                showQuestionsError("Server vrátil chybu ${exception.code()}.")
            } catch (exception: JsonParseException) {
                showQuestionsError("Odpoveď s otázkami sa nepodarilo spracovať.")
            } catch (exception: QuizApiException) {
                showQuestionsError(exception.message ?: "Otázky nie sú dostupné.")
            }
        }
    }

    fun retryQuestions() {
        val config = _uiState.value.config ?: return
        startQuiz(config)
    }

    fun retryMoreQuestions() {
        loadMoreQuestions()
    }

    private fun loadMoreQuestions() {
        val state = _uiState.value
        val config = state.config ?: return
        if (config.gameMode != "marathon" || state.isQuizFinished ||
            state.isLoadingQuestions || state.isLoadingMoreQuestions || state.questions.isEmpty()
        ) return

        _uiState.update { it.copy(isLoadingMoreQuestions = true, moreQuestionsError = null) }
        moreQuestionsJob = viewModelScope.launch {
            try {
                val previousRequest = lastQuestionsRequestAtMillis
                if (previousRequest != null) {
                    val waitMillis = (REQUEST_INTERVAL_MILLIS - (nowMillis() - previousRequest))
                        .coerceAtLeast(0)
                    delay(waitMillis)
                }
                lastQuestionsRequestAtMillis = nowMillis()
                val questions = repository.getQuestions(config)
                currentCoroutineContext().ensureActive()
                if (questions.isEmpty()) throw QuizApiException("Server nevrátil ďalšie otázky.")
                _uiState.update {
                    it.copy(
                        questions = it.questions + questions,
                        isLoadingMoreQuestions = false
                    )
                }
            } catch (exception: IOException) {
                showMoreQuestionsError("Ďalšie otázky sa nepodarilo načítať. Skontroluj internet.")
            } catch (exception: HttpException) {
                showMoreQuestionsError("Server vrátil chybu ${exception.code()} pri dočítavaní.")
            } catch (exception: JsonParseException) {
                showMoreQuestionsError("Odpoveď s ďalšími otázkami sa nepodarilo spracovať.")
            } catch (exception: QuizApiException) {
                showMoreQuestionsError(exception.message ?: "Ďalšie otázky nie sú dostupné.")
            }
        }
    }

    private suspend fun showMoreQuestionsError(message: String) {
        currentCoroutineContext().ensureActive()
        _uiState.update { it.copy(isLoadingMoreQuestions = false, moreQuestionsError = message) }
    }

    fun onQuestionDisplayed() {
        val state = _uiState.value
        if (state.config == null || state.isLoadingQuestions ||
            state.questionsError != null || state.isQuizFinished || state.hasAnswered ||
            state.questions.getOrNull(state.currentQuestionIndex) == null ||
            questionStartedAtMillis != null
        ) return

        val startedAt = nowMillis()
        questionStartedAtMillis = startedAt
        if (gameStartedAtMillis == null) gameStartedAtMillis = startedAt

        if (state.config.gameMode == "marathon" && state.moreQuestionsError == null &&
            state.questions.size - state.currentQuestionIndex <= PREFETCH_THRESHOLD
        ) {
            loadMoreQuestions()
        }

        questionTimerJob = viewModelScope.launch {
            while (true) {
                val now = nowMillis()
                val remainingMillis = (QUESTION_LIMIT_MILLIS - (now - startedAt)).coerceAtLeast(0)
                _uiState.update {
                    it.copy(
                        timeRemainingSeconds = ((remainingMillis + 999) / 1_000).toInt(),
                        elapsedGameMillis = now - (gameStartedAtMillis ?: now)
                    )
                }
                if (remainingMillis == 0L) {
                    completeQuestion(optionIndex = null, timedOut = true)
                    break
                }
                delay(minOf(100L, remainingMillis))
            }
        }
    }

    fun selectAnswer(optionIndex: Int) {
        val state = _uiState.value
        val question = state.questions.getOrNull(state.currentQuestionIndex) ?: return
        if (optionIndex !in question.options.indices) return
        completeQuestion(optionIndex, timedOut = false)
    }

    private fun completeQuestion(optionIndex: Int?, timedOut: Boolean) {
        val state = _uiState.value
        val question = state.questions.getOrNull(state.currentQuestionIndex) ?: return
        val startedAt = questionStartedAtMillis ?: return
        if (state.config == null || state.isLoadingQuestions ||
            state.questionsError != null || state.isQuizFinished || state.hasAnswered
        ) return

        val now = nowMillis()
        val duration = (now - startedAt).coerceIn(0L, QUESTION_LIMIT_MILLIS)
        val expired = timedOut || now - startedAt >= QUESTION_LIMIT_MILLIS
        val isCorrect = !expired && optionIndex == question.correctOptionIndex
        val finishMarathon = state.config.gameMode == "marathon" && !isCorrect
        stopQuestionTimer()
        if (finishMarathon) {
            moreQuestionsJob?.cancel()
            moreQuestionsJob = null
        }
        _uiState.update {
            it.copy(
                selectedOptionIndex = if (expired) null else optionIndex,
                isTimeExpired = expired,
                timeRemainingSeconds = ((QUESTION_LIMIT_MILLIS - duration + 999) / 1_000).toInt(),
                correctAnswers = it.correctAnswers + if (isCorrect) 1 else 0,
                incorrectAnswers = it.incorrectAnswers + if (isCorrect) 0 else 1,
                answerDurationsMillis = it.answerDurationsMillis + duration,
                elapsedGameMillis = now - (gameStartedAtMillis ?: now),
                isQuizFinished = finishMarathon,
                isLoadingMoreQuestions = if (finishMarathon) false else it.isLoadingMoreQuestions,
                moreQuestionsError = if (finishMarathon) null else it.moreQuestionsError
            )
        }
    }

    fun nextQuestion() {
        val current = _uiState.value
        if (current.config?.gameMode == "marathon") {
            if (current.isLoadingQuestions || current.isQuizFinished || !current.hasAnswered) return
            _uiState.update {
                it.copy(
                    currentQuestionIndex = it.currentQuestionIndex + 1,
                    selectedOptionIndex = null,
                    isTimeExpired = false,
                    timeRemainingSeconds = 15
                )
            }
            if (_uiState.value.currentQuestionIndex >= _uiState.value.questions.size &&
                _uiState.value.moreQuestionsError == null
            ) loadMoreQuestions()
            return
        }
        _uiState.update { state ->
            if (state.config == null || state.isLoadingQuestions ||
                state.questionsError != null || state.isQuizFinished ||
                !state.hasAnswered || state.questions.isEmpty()
            ) {
                return@update state
            }

            if (state.currentQuestionIndex == state.questions.lastIndex) {
                state.copy(
                    isQuizFinished = true,
                    elapsedGameMillis = nowMillis() - (gameStartedAtMillis ?: nowMillis())
                )
            } else {
                state.copy(
                    currentQuestionIndex = state.currentQuestionIndex + 1,
                    selectedOptionIndex = null,
                    isTimeExpired = false,
                    timeRemainingSeconds = 15
                )
            }
        }
    }

    fun returnToLobby() {
        stopQuestionTimer()
        moreQuestionsJob?.cancel()
        moreQuestionsJob = null
        gameStartedAtMillis = null
        questionsJob?.cancel()
        questionsJob = null
        _uiState.update {
            it.copy(
                config = null,
                questions = emptyList(),
                isLoadingQuestions = false,
                questionsError = null,
                currentQuestionIndex = 0,
                selectedOptionIndex = null,
                correctAnswers = 0,
                incorrectAnswers = 0,
                isQuizFinished = false,
                timeRemainingSeconds = 15,
                isTimeExpired = false,
                answerDurationsMillis = emptyList(),
                elapsedGameMillis = 0,
                isLoadingMoreQuestions = false,
                moreQuestionsError = null
            )
        }
    }

    private suspend fun showQuestionsError(message: String) {
        currentCoroutineContext().ensureActive()
        _uiState.update {
            it.copy(isLoadingQuestions = false, questionsError = message)
        }
    }

    companion object {
        private const val QUESTION_LIMIT_MILLIS = 15_000L
        private const val PREFETCH_THRESHOLD = 10
        private const val REQUEST_INTERVAL_MILLIS = 5_000L

        fun factory(repository: QuizDataSource) = viewModelFactory {
            initializer {
                QuizViewModel(repository)
            }
        }
    }
}
