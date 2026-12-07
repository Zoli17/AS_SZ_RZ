package com.example.as_sz

data class QuizAnswerRecord(
    val question: QuizQuestion,
    val selectedOptionIndex: Int?,
    val timedOut: Boolean,
    val durationMillis: Long
) {
    val isCorrect: Boolean
        get() = !timedOut && selectedOptionIndex == question.correctOptionIndex
}

data class CompletedQuiz(
    val id: String,
    val finishedAtMillis: Long,
    val config: QuizConfig,
    val categoryName: String,
    val durationMillis: Long,
    val answers: List<QuizAnswerRecord>
)

interface QuizHistoryDataSource {
    suspend fun saveQuiz(quiz: CompletedQuiz): QuizSaveResult
}

data class QuizSaveResult(
    val id: String,
    val isNewMarathonRecord: Boolean = false
)
