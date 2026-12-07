package com.example.as_sz

import kotlinx.coroutines.flow.Flow

data class MarathonRecordUiState(
    val bestScore: Int = 0,
    val isLoading: Boolean = true,
    val error: String? = null
)

interface MarathonRecordDataSource {
    fun observeMarathonBest(): Flow<Int>
}
