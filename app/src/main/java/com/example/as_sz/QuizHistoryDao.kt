package com.example.as_sz

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class QuizHistoryDao {
    @Query("SELECT COALESCE(MAX(correctAnswers), 0) FROM quiz_results WHERE gameMode = 'marathon'")
    abstract fun observeMarathonBest(): Flow<Int>

    @Query("SELECT COALESCE(MAX(correctAnswers), 0) FROM quiz_results WHERE gameMode = 'marathon'")
    protected abstract suspend fun findMarathonBest(): Int

    @Query("""
        SELECT finishedAtMillis, totalQuestions, correctAnswers
        FROM quiz_results WHERE finishedAtMillis >= :sinceMillis
        ORDER BY finishedAtMillis DESC
    """)
    abstract fun observeChallengeGames(sinceMillis: Long): Flow<List<ChallengeGame>>

    @Query("""
        SELECT * FROM quiz_results
        WHERE (:categoryName IS NULL OR categoryName = :categoryName)
        ORDER BY
            CASE WHEN :sortOrder = 'score' THEN correctAnswers END DESC,
            CASE WHEN :sortOrder = 'time' THEN durationMillis END ASC,
            finishedAtMillis DESC, id DESC
    """)
    abstract fun observeResults(
        categoryName: String? = null,
        sortOrder: String = "newest"
    ): Flow<List<QuizResultEntity>>

    @Query("SELECT DISTINCT categoryName FROM quiz_results ORDER BY categoryName COLLATE NOCASE")
    abstract fun observeCategories(): Flow<List<String>>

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
    open suspend fun saveQuiz(result: QuizResultEntity, answers: List<QuizAnswerEntity>): QuizSaveResult {
        val existing = findResult(result.id)
        if (existing != null) return QuizSaveResult(existing.id, existing.isMarathonRecord)
        val isRecord = result.gameMode == "marathon" && result.correctAnswers > findMarathonBest()
        insertResult(result.copy(isMarathonRecord = isRecord))
        insertAnswers(answers)
        return QuizSaveResult(result.id, isRecord)
    }
}
