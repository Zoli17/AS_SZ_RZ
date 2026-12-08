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

class MarathonRecordViewModel(private val repository: MarathonRecordDataSource) : ViewModel() {
    private val _uiState = MutableStateFlow(MarathonRecordUiState())
    val uiState = _uiState.asStateFlow()
    private var recordJob: Job? = null

    init { loadRecord() }

    fun loadRecord() {
        recordJob?.cancel()
        _uiState.update { it.copy(isLoading = true, error = null) }
        recordJob = viewModelScope.launch {
            try {
                repository.observeMarathonBest().collect { best ->
                    currentCoroutineContext().ensureActive()
                    _uiState.update { it.copy(bestScore = best, isLoading = false) }
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(isLoading = false, error = "Rekord sa nepodarilo načítať.") }
            }
        }
    }

    companion object {
        fun factory(repository: MarathonRecordDataSource) = viewModelFactory {
            initializer { MarathonRecordViewModel(repository) }
        }
    }
}
