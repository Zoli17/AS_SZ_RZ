package com.example.as_sz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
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
    val isQuizFinished: Boolean = false
)

class QuizViewModel(
    private val repository: QuizDataSource
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState = _uiState.asStateFlow()

    private var questionsJob: Job? = null //okdaz na spustenu ulohu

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
                isQuizFinished = false
            )
        }

        questionsJob = viewModelScope.launch {
            try {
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

    fun selectAnswer(optionIndex: Int) {
        _uiState.update { state ->
            val question = state.questions.getOrNull(state.currentQuestionIndex)
            if (state.config == null || state.isLoadingQuestions ||
                state.questionsError != null || state.isQuizFinished ||
                state.selectedOptionIndex != null || question == null ||
                optionIndex !in question.options.indices
            ) {
                return@update state
            }

            val isCorrect = optionIndex == question.correctOptionIndex
            state.copy(
                selectedOptionIndex = optionIndex,
                correctAnswers = state.correctAnswers + if (isCorrect) 1 else 0,
                incorrectAnswers = state.incorrectAnswers + if (isCorrect) 0 else 1
            )
        }
    }

    fun nextQuestion() {
        _uiState.update { state ->
            if (state.config == null || state.isLoadingQuestions ||
                state.questionsError != null || state.isQuizFinished ||
                state.selectedOptionIndex == null || state.questions.isEmpty()
            ) {
                return@update state
            }

            if (state.currentQuestionIndex == state.questions.lastIndex) {
                state.copy(isQuizFinished = true)
            } else {
                state.copy(
                    currentQuestionIndex = state.currentQuestionIndex + 1,
                    selectedOptionIndex = null
                )
            }
        }
    }

    fun returnToLobby() {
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
                isQuizFinished = false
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
        fun factory(repository: QuizDataSource) = viewModelFactory {
            initializer {
                QuizViewModel(repository)
            }
        }
    }
}
