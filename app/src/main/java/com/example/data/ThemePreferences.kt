package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.belfosaThemeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "belfosa_appearance_prefs"
)

class ThemePreferences(private val context: Context) {
    private val isDarkKey = booleanPreferencesKey("is_dark_theme")

    val isDarkTheme: Flow<Boolean> = context.belfosaThemeDataStore.data.map { prefs ->
        prefs[isDarkKey] ?: false
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.belfosaThemeDataStore.edit { prefs ->
            prefs[isDarkKey] = enabled
        }
    }
}
