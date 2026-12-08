package com.example.as_sz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ChallengeViewModel(
    private val repository: ChallengeDataSource,
    private val now: () -> Instant = { Instant.now() },
    private val currentZone: () -> ZoneId = { ZoneId.systemDefault() }
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChallengeUiState())
    val uiState = _uiState.asStateFlow()
    private var gamesJob: Job? = null
    private var activeDay: LocalDate? = null
    private var activeZone: ZoneId? = null

    init { refresh() }

    fun refreshIfNeeded() {
        val zone = currentZone()
        if (activeDay != now().atZone(zone).toLocalDate() || activeZone != zone) refresh()
    }

    fun refresh() {
        gamesJob?.cancel()
        val zone = currentZone()
        val today = now().atZone(zone).toLocalDate()
        activeDay = today
        activeZone = zone
        val sinceMillis = today.minusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        _uiState.update { it.copy(isLoading = true, error = null) }
        gamesJob = viewModelScope.launch {
            try {
                repository.observeChallengeGames(sinceMillis).collect { games ->
                    currentCoroutineContext().ensureActive()
                    val progress = calculateChallengeProgress(games, today, zone)
                    _uiState.update { it.copy(progress = progress, isLoading = false) }
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(isLoading = false, error = "Výzvu sa nepodarilo načítať.") }
            }
        }
    }

    companion object {
        fun factory(repository: ChallengeDataSource) = viewModelFactory {
            initializer { ChallengeViewModel(repository) }
        }
    }
}
