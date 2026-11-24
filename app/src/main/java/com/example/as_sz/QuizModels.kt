package com.example.as_sz

import com.google.gson.annotations.SerializedName

data class QuizConfig(
    val categoryId: Int?,
    val difficulty: String,
    val questionType: String,
    val gameMode: String
)

data class QuestionsResponse(
    @SerializedName("response_code")
    val responseCode: Int,
    val results: List<TriviaQuestionDto>
)

data class TriviaQuestionDto(
    val category: String,
    val difficulty: String,
    val type: String,
    val question: String,

    @SerializedName("correct_answer")
    val correctAnswer: String,

    @SerializedName("incorrect_answers")
    val incorrectAnswers: List<String>
)

data class QuizQuestion(
    val category: String,
    val difficulty: String,
    val type: String,
    val text: String,
    val options: List<String>,
    val correctOptionIndex: Int
)