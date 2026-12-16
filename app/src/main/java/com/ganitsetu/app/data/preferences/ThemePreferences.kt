package com.ganitsetu.app.data.preferences

data class ThemePreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val useBengaliNumeralsInFoundational: Boolean = true,
)
