package com.example.as_sz

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class QuizHistoryDao {
    @Query("SELECT * FROM quiz_results ORDER BY finishedAtMillis DESC, id DESC")
    abstract fun observeResults(): Flow<List<QuizResultEntity>>

    @Transaction
    @Query("SELECT * FROM quiz_results WHERE id = :id")
    abstract suspend fun getQuizWithAnswers(id: String): QuizWithAnswers?

    @Query("SELECT * FROM quiz_results WHERE id = :id")
    protected abstract suspend fun findResult(id: String): QuizResultEntity?

    @Insert
    protected abstract suspend fun insertResult(result: QuizResultEntity)

    @Insert
    protected abstract suspend fun insertAnswers(answers: List<QuizAnswerEntity>)

    @Transaction
    open suspend fun saveQuiz(result: QuizResultEntity, answers: List<QuizAnswerEntity>) {
        if (findResult(result.id) != null) return
        insertResult(result)
        insertAnswers(answers)
    }
}
