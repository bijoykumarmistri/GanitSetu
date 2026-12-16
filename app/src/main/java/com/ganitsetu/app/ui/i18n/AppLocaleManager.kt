package com.ganitsetu.app.ui.i18n

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.ganitsetu.app.data.preferences.AppLanguage

/**
 * Coordinates Android 13–17 per-app language (LocaleManager) and API 26–32 AppCompatDelegate
 * so language changes stay synchronized between in-app controls and Android System Settings.
 */
object AppLocaleManager {

    fun applyAppLanguage(context: Context, language: AppLanguage) {
        val desiredTag = language.languageTag
        val currentApplied = readAppliedSystemLanguage(context)
        if (currentApplied == language) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            localeManager?.applicationLocales = LocaleList.forLanguageTags(desiredTag)
        } else {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(desiredTag),
            )
        }
    }

    fun readAppliedSystemLanguage(context: Context): AppLanguage? {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val locales = localeManager?.applicationLocales
            if (locales != null && !locales.isEmpty) locales.get(0)?.toLanguageTag() else null
        } else {
            val locales = AppCompatDelegate.getApplicationLocales()
            if (!locales.isEmpty) locales.get(0)?.toLanguageTag() else null
        }
        return tag?.let { AppLanguage.fromLanguageTag(it) }
    }
}
