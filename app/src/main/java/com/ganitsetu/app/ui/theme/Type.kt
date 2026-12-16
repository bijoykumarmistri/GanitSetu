package com.ganitsetu.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ganitsetu.app.data.preferences.AppLanguage

val GanitSetuTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.25.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
)

/**
 * Expands lineHeight slightly when Bengali is active so Bengali matras (আ-কার, ই-কার, উ-কার)
 * and stacked conjuncts (যুক্তাক্ষর) never clip vertically inside Material 3 chips, buttons, or cards.
 */
fun ganitSetuTypography(language: AppLanguage): Typography {
    if (language != AppLanguage.BENGALI) return GanitSetuTypography
    return GanitSetuTypography.copy(
        displaySmall = GanitSetuTypography.displaySmall.copy(lineHeight = 52.sp),
        headlineMedium = GanitSetuTypography.headlineMedium.copy(lineHeight = 42.sp),
        headlineSmall = GanitSetuTypography.headlineSmall.copy(lineHeight = 38.sp),
        titleLarge = GanitSetuTypography.titleLarge.copy(lineHeight = 34.sp),
        titleMedium = GanitSetuTypography.titleMedium.copy(lineHeight = 28.sp),
        bodyLarge = GanitSetuTypography.bodyLarge.copy(lineHeight = 28.sp),
        bodyMedium = GanitSetuTypography.bodyMedium.copy(lineHeight = 24.sp),
        labelLarge = GanitSetuTypography.labelLarge.copy(lineHeight = 24.sp),
        labelMedium = GanitSetuTypography.labelMedium.copy(lineHeight = 20.sp),
        labelSmall = GanitSetuTypography.labelSmall.copy(lineHeight = 18.sp),
    )
}
