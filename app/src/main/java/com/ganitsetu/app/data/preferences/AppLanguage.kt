package com.ganitsetu.app.data.preferences

/**
 * Supported in-app and Android per-app languages for GanitSetu.
 */
enum class AppLanguage(
    val languageTag: String,
    val nativeLabel: String,
    val shortBadge: String,
) {
    ENGLISH(
        languageTag = "en",
        nativeLabel = "English",
        shortBadge = "EN",
    ),
    BENGALI(
        languageTag = "bn",
        nativeLabel = "বাংলা",
        shortBadge = "বাংলা",
    );

    companion object {
        fun fromStoredValue(value: String?): AppLanguage =
            entries.firstOrNull { it.name == value } ?: ENGLISH

        fun fromLanguageTag(tag: String?): AppLanguage {
            val normalized = tag?.trim()?.lowercase().orEmpty()
            return if (normalized.startsWith("bn")) BENGALI else ENGLISH
        }
    }
}
