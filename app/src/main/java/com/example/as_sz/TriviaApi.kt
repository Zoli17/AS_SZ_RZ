package com.example.as_sz

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

data class TriviaCategory(
    val id: Int,
    val name: String
)

data class CategoriesResponse(
    @SerializedName("trivia_categories")
    val categories: List<TriviaCategory>
)

interface TriviaApi {

    @GET("api_category.php")
    suspend fun getCategories(): CategoriesResponse

    @GET("api.php")
    suspend fun getQuestions(
        @Query("amount") amount: Int,
        @Query("category") categoryId: Int?,
        @Query("difficulty") difficulty: String?,
        @Query("type") questionType: String
    ): QuestionsResponse

}