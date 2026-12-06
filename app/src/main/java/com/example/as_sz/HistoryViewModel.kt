package com.example.as_sz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HistoryViewModel(private val repository: QuizHistoryReader) : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState = _uiState.asStateFlow()

    private var resultsJob: Job? = null
    private var categoriesJob: Job? = null
    private var detailJob: Job? = null

    init {
        loadCategories()
        loadResults()
    }

    fun selectCategory(categoryName: String?) {
        if (_uiState.value.filters.categoryName == categoryName) return
        _uiState.update { it.copy(filters = it.filters.copy(categoryName = categoryName)) }
        loadResults()
    }

    fun selectSort(sort: HistorySort) {
        if (_uiState.value.filters.sort == sort) return
        _uiState.update { it.copy(filters = it.filters.copy(sort = sort)) }
        loadResults()
    }

    fun retry() {
        loadCategories()
        loadResults()
    }

    fun openQuiz(id: String) {
        val state = _uiState.value
        if (state.selectedQuizId == id && (state.isLoadingDetail || state.detail != null)) return
        detailJob?.cancel()
        _uiState.update {
            it.copy(selectedQuizId = id, detail = null, isLoadingDetail = true, detailError = null)
        }
        detailJob = viewModelScope.launch {
            try {
                val detail = repository.getQuiz(id)
                currentCoroutineContext().ensureActive()
                _uiState.update {
                    it.copy(
                        detail = detail,
                        isLoadingDetail = false,
                        detailError = if (detail == null) "Táto hra už nie je v histórii." else null
                    )
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                currentCoroutineContext().ensureActive()
                _uiState.update {
                    it.copy(isLoadingDetail = false, detailError = "Detail hry sa nepodarilo načítať.")
                }
            }
        }
    }

    fun retryDetail() {
        val id = _uiState.value.selectedQuizId ?: return
        openQuiz(id)
    }

    fun closeQuiz() {
        detailJob?.cancel()
        detailJob = null
        _uiState.update {
            it.copy(selectedQuizId = null, detail = null, isLoadingDetail = false, detailError = null)
        }
    }

    private fun loadResults() {
        resultsJob?.cancel()
        val filters = _uiState.value.filters
        _uiState.update { it.copy(isLoading = true, error = null, results = emptyList()) }
        resultsJob = viewModelScope.launch {
            try {
                repository.observeResults(filters).collect { results ->
                    currentCoroutineContext().ensureActive()
                    _uiState.update { it.copy(results = results, isLoading = false) }
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(isLoading = false, error = "Históriu sa nepodarilo načítať.") }
            }
        }
    }

    private fun loadCategories() {
        categoriesJob?.cancel()
        _uiState.update { it.copy(categoriesError = null) }
        categoriesJob = viewModelScope.launch {
            try {
                repository.observeCategories().collect { categories ->
                    currentCoroutineContext().ensureActive()
                    _uiState.update { it.copy(categories = categories) }
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(categoriesError = "Kategórie histórie sa nepodarilo načítať.") }
            }
        }
    }

    companion object {
        fun factory(repository: QuizHistoryReader) = viewModelFactory {
            initializer { HistoryViewModel(repository) }
        }
    }
}
