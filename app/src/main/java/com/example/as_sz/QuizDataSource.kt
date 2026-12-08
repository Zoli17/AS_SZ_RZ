package com.example.as_sz

interface QuizDataSource {
    suspend fun getCategories(): List<TriviaCategory>
    suspend fun getQuestions(config: QuizConfig): List<QuizQuestion>
}
