package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tubequeue_prefs")

data class UserPreferences(
    val isLightTheme: Boolean = false,
    val language: AppLanguage = AppLanguage.TH,
    val customApiKey: String = "",
    val currentQueueIndex: Int = -1,
    val resumeTimeSeconds: Float = 0f,
    val lastQuery: String = ""
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val IS_LIGHT_THEME = booleanPreferencesKey("is_light_theme")
        val LANGUAGE = stringPreferencesKey("language")
        val CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val CURRENT_QUEUE_INDEX = intPreferencesKey("current_queue_index")
        val RESUME_TIME_SECONDS = floatPreferencesKey("resume_time_seconds")
        val LAST_QUERY = stringPreferencesKey("last_query")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            isLightTheme = prefs[Keys.IS_LIGHT_THEME] ?: false,
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            customApiKey = prefs[Keys.CUSTOM_API_KEY] ?: "",
            currentQueueIndex = prefs[Keys.CURRENT_QUEUE_INDEX] ?: -1,
            resumeTimeSeconds = prefs[Keys.RESUME_TIME_SECONDS] ?: 0f,
            lastQuery = prefs[Keys.LAST_QUERY] ?: ""
        )
    }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setLightTheme(isLight: Boolean) {
        context.dataStore.edit { it[Keys.IS_LIGHT_THEME] = isLight }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setCustomApiKey(apiKey: String) {
        context.dataStore.edit { it[Keys.CUSTOM_API_KEY] = apiKey.trim() }
    }

    suspend fun setCurrentQueueIndex(index: Int) {
        context.dataStore.edit { it[Keys.CURRENT_QUEUE_INDEX] = index }
    }

    suspend fun setResumeTimeSeconds(seconds: Float) {
        context.dataStore.edit { it[Keys.RESUME_TIME_SECONDS] = seconds.coerceAtLeast(0f) }
    }

    suspend fun setLastQuery(query: String) {
        context.dataStore.edit { it[Keys.LAST_QUERY] = query }
    }
}
