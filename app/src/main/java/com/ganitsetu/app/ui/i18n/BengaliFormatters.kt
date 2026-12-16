package com.ganitsetu.app.ui.i18n

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.preferences.AppLanguage

private val BENGALI_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

/**
 * Converts ASCII digits `0-9` to Bengali digits `০-৯` ONLY when:
 * - active language is [AppLanguage.BENGALI],
 * - [useBengaliNumerals] is enabled, and
 * - [tier] is [AcademicTier.FOUNDATIONAL].
 *
 * Higher math tiers (High School, Undergraduate, Research/PhD) and LaTeX strings always keep ASCII `0-9`.
 */
fun formatNumberForTier(
    value: String,
    language: AppLanguage,
    tier: AcademicTier,
    useBengaliNumerals: Boolean,
): String {
    if (language != AppLanguage.BENGALI || !useBengaliNumerals || tier != AcademicTier.FOUNDATIONAL) {
        return value
    }
    return buildString(value.length) {
        for (ch in value) {
            if (ch in '0'..'9') {
                append(BENGALI_DIGITS[ch - '0'])
            } else {
                append(ch)
            }
        }
    }
}

fun formatIntForTier(
    value: Int,
    language: AppLanguage,
    tier: AcademicTier,
    useBengaliNumerals: Boolean,
): String = formatNumberForTier(value.toString(), language, tier, useBengaliNumerals)

/**
 * Normalizes Bengali digits (`০-৯`) and unicode minus signs to ASCII (`0-9`, `-`)
 * so NumericInputStep accepts both English and Bengali keyboard input seamlessly.
 */
fun normalizeDigitsToAscii(input: String): String {
    val trimmed = input.trim()
    return buildString(trimmed.length) {
        for (ch in trimmed) {
            when {
                ch in '০'..'৯' -> append(('0'.code + (ch - '০')).toChar())
                ch == '−' || ch == '–' -> append('-')
                ch == '।' -> append('.')
                else -> append(ch)
            }
        }
    }
}
