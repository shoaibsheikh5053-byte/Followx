package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "followx_prefs")

class UserPreferencesStore(private val context: Context) {
    private val demoPreviewKey = booleanPreferencesKey("demo_instagram_preview")
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")

    val demoInstagramPreview: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[demoPreviewKey] ?: true }

    val darkModeEnabled: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[darkModeKey] ?: true }

    suspend fun setDemoInstagramPreview(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[demoPreviewKey] = enabled
        }
    }

    suspend fun setDarkModeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }
}
