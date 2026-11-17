package com.example.as_sz

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.profileDataStore by preferencesDataStore(
    name = "user_profile"
)

class ProfileRepository(context: Context) {

    private val dataStore = context.applicationContext.profileDataStore

    private object Keys {
        val NAME = stringPreferencesKey("name")
        val AVATAR_ID = intPreferencesKey("avatar_id")
    }

    val profile: Flow<UserProfile> = dataStore.data.map { preferences ->
        UserProfile(
            name = preferences[Keys.NAME] ?: "",
            avatarId = preferences[Keys.AVATAR_ID] ?: 0
        )
    }

    suspend fun saveProfile(name: String, avatarId: Int) {
        dataStore.edit { preferences ->
            preferences[Keys.NAME] = name.trim()
            preferences[Keys.AVATAR_ID] = avatarId
        }
    }
}