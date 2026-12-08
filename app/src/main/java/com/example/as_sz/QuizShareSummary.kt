package com.example.as_sz

data class QuizShareSummary(
    val correctAnswers: Int,
    val totalQuestions: Int,
    val categoryName: String,
    val gameMode: String,
    val durationMillis: Long
)

fun QuizUiState.shareSummary(): QuizShareSummary? {
    val config = config ?: return null
    if (!isQuizFinished) return null
    val categoryName = if (config.categoryId == null) "Všetky kategórie" else {
        categories.find { it.id == config.categoryId }?.name
            ?: recordedAnswers.firstOrNull()?.question?.category
            ?: questions.firstOrNull()?.category
            ?: "Kategória ${config.categoryId}"
    }
    return QuizShareSummary(
        correctAnswers = correctAnswers,
        totalQuestions = correctAnswers + incorrectAnswers,
        categoryName = categoryName,
        gameMode = config.gameMode,
        durationMillis = elapsedGameMillis
    )
}

fun formatQuizShareText(summary: QuizShareSummary): String {
    val mode = if (summary.gameMode == "marathon") "Maratón" else "Klasický kvíz"
    return """
        MOBV Quiz – môj výsledok
        Režim: $mode
        Kategória: ${summary.categoryName}
        Skóre: ${summary.correctAnswers}/${summary.totalQuestions}
        Nesprávne odpovede: ${summary.totalQuestions - summary.correctAnswers}
        Čas: ${formatHistoryDuration(summary.durationMillis)}
    """.trimIndent()
}
