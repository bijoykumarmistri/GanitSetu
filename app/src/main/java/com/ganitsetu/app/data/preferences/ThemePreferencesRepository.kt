package com.ganitsetu.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ganitsetu_theme_preferences",
)

class ThemePreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val USE_BENGALI_NUMERALS_FOUNDATIONAL = booleanPreferencesKey("use_bengali_numerals_foundational")
    }

    val themePreferencesFlow: Flow<ThemePreferences> = context.themeDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            ThemePreferences(
                themeMode = ThemeMode.fromStoredValue(preferences[Keys.THEME_MODE]),
                useDynamicColor = preferences[Keys.USE_DYNAMIC_COLOR] ?: true,
                hapticsEnabled = preferences[Keys.HAPTICS_ENABLED] ?: true,
                appLanguage = AppLanguage.fromStoredValue(preferences[Keys.APP_LANGUAGE]),
                useBengaliNumeralsInFoundational =
                    preferences[Keys.USE_BENGALI_NUMERALS_FOUNDATIONAL] ?: true,
            )
        }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.themeDataStore.edit { preferences ->
            preferences[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.themeDataStore.edit { preferences ->
            preferences[Keys.USE_DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.themeDataStore.edit { preferences ->
            preferences[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.themeDataStore.edit { preferences ->
            preferences[Keys.APP_LANGUAGE] = language.name
        }
    }

    suspend fun setUseBengaliNumeralsInFoundational(enabled: Boolean) {
        context.themeDataStore.edit { preferences ->
            preferences[Keys.USE_BENGALI_NUMERALS_FOUNDATIONAL] = enabled
        }
    }
}
