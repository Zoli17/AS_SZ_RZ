package com.example.as_sz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.gson.JsonParseException
import java.io.IOException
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
    val config: QuizConfig? = null
)

class QuizViewModel(
    private val repository: QuizRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState = _uiState.asStateFlow()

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

        viewModelScope.launch {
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

    companion object {
        fun factory(repository: QuizRepository) = viewModelFactory {
            initializer {
                QuizViewModel(repository)
            }
        }
    }
}