package com.example.as_sz

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
import kotlinx.coroutines.flow.first

private val Context.reminderDataStore by preferencesDataStore(name = "reminders")

class DailyReminderRepository(context: Context) {
    private val dataStore = context.applicationContext.reminderDataStore

    suspend fun lastReminderDay(): String? = dataStore.data.first()[LAST_REMINDER_DAY]

    suspend fun markSent(day: LocalDate) {
        dataStore.edit { it[LAST_REMINDER_DAY] = day.toString() }
    }

    companion object {
        private val LAST_REMINDER_DAY = stringPreferencesKey("last_daily_reminder_day")
    }
}
