package com.example.as_sz

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [QuizResultEntity::class, QuizAnswerEntity::class], version = 1)
@TypeConverters(QuizHistoryConverters::class)
abstract class QuizHistoryDatabase : RoomDatabase() {
    abstract fun quizHistoryDao(): QuizHistoryDao

    companion object {
        @Volatile private var instance: QuizHistoryDatabase? = null

        fun getInstance(context: Context): QuizHistoryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuizHistoryDatabase::class.java,
                    "quiz_history.db"
                ).build().also { instance = it }
            }
    }
}
