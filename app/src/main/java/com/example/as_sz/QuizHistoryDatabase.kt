package com.example.as_sz

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [QuizResultEntity::class, QuizAnswerEntity::class], version = 2)
@TypeConverters(QuizHistoryConverters::class)
abstract class QuizHistoryDatabase : RoomDatabase() {
    abstract fun quizHistoryDao(): QuizHistoryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE quiz_results ADD COLUMN isMarathonRecord INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile private var instance: QuizHistoryDatabase? = null

        fun getInstance(context: Context): QuizHistoryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuizHistoryDatabase::class.java,
                    "quiz_history.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
