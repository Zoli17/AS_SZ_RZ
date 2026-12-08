package com.example.as_sz

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
import kotlinx.coroutines.flow.first

private val Context.reminderDataStore by preferencesDataStore(name = "reminders")

class DailyReminderRepository internal constructor(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.reminderDataStore)

    suspend fun lastReminderDay(): String? = dataStore.data.first()[LAST_REMINDER_DAY]

    suspend fun markSent(day: LocalDate) {
        dataStore.edit { it[LAST_REMINDER_DAY] = day.toString() }
    }

    suspend fun activity(): ReminderActivity {
        val preferences = dataStore.data.first()
        return ReminderActivity(preferences[LAST_APP_USE], preferences[LAST_INACTIVITY_REMINDER])
    }

    suspend fun markAppUsed(nowMillis: Long) {
        dataStore.edit { it[LAST_APP_USE] = nowMillis }
    }

    suspend fun markInactivityReminderSent(nowMillis: Long, day: LocalDate) {
        dataStore.edit {
            it[LAST_INACTIVITY_REMINDER] = nowMillis
            it[LAST_REMINDER_DAY] = day.toString()
        }
    }

    companion object {
        private val LAST_REMINDER_DAY = stringPreferencesKey("last_daily_reminder_day")
        private val LAST_APP_USE = longPreferencesKey("last_app_use_millis")
        private val LAST_INACTIVITY_REMINDER = longPreferencesKey("last_inactivity_reminder_millis")
    }
}
