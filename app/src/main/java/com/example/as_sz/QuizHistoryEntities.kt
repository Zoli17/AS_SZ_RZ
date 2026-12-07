package com.example.as_sz

import androidx.room.Embedded
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "quiz_results", indices = [Index("finishedAtMillis"), Index("categoryId")])
data class QuizResultEntity(
    @PrimaryKey val id: String,
    val finishedAtMillis: Long,
    val categoryId: Int?,
    val categoryName: String,
    val difficulty: String,
    val questionType: String,
    val gameMode: String,
    val durationMillis: Long,
    val totalQuestions: Int,
    val correctAnswers: Int,
    val incorrectAnswers: Int,
    @ColumnInfo(defaultValue = "0") val isMarathonRecord: Boolean = false
)

@Entity(
    tableName = "quiz_answers",
    foreignKeys = [ForeignKey(
        entity = QuizResultEntity::class,
        parentColumns = ["id"],
        childColumns = ["quizId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["quizId", "position"], unique = true)]
)
data class QuizAnswerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quizId: String,
    val position: Int,
    val category: String,
    val difficulty: String,
    val questionType: String,
    val questionText: String,
    val options: List<String>,
    val selectedOptionIndex: Int?,
    val correctOptionIndex: Int,
    val durationMillis: Long,
    val timedOut: Boolean
)

data class QuizWithAnswers(
    @Embedded val result: QuizResultEntity,
    @Relation(parentColumn = "id", entityColumn = "quizId")
    val answers: List<QuizAnswerEntity>
)
