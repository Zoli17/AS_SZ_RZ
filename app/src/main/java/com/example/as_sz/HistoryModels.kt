package com.example.as_sz

import kotlinx.coroutines.flow.Flow

enum class HistorySort(val label: String, val queryValue: String) {
    NEWEST("Najnovšie", "newest"),
    BEST_SCORE("Najlepšie skóre", "score"),
    FASTEST("Najkratší čas", "time")
}

data class HistoryFilters(
    val categoryName: String? = null,
    val sort: HistorySort = HistorySort.NEWEST
)

data class HistoryUiState(
    val results: List<QuizResultEntity> = emptyList(),
    val categories: List<String> = emptyList(),
    val filters: HistoryFilters = HistoryFilters(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val categoriesError: String? = null,
    val selectedQuizId: String? = null,
    val detail: QuizWithAnswers? = null,
    val isLoadingDetail: Boolean = false,
    val detailError: String? = null
)

interface QuizHistoryReader {
    fun observeResults(filters: HistoryFilters): Flow<List<QuizResultEntity>>
    fun observeCategories(): Flow<List<String>>
    suspend fun getQuiz(id: String): QuizWithAnswers?
}
