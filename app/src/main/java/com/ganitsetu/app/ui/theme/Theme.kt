package com.ganitsetu.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.ganitsetu.app.data.preferences.AppLanguage

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }
val LocalUseBengaliNumerals = staticCompositionLocalOf { true }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GanitSetuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useDynamicColor: Boolean = true,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    useBengaliNumeralsInFoundational: Boolean = true,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> GanitSetuDarkColorScheme
        else -> GanitSetuLightColorScheme
    }

    CompositionLocalProvider(
        LocalAppLanguage provides appLanguage,
        LocalUseBengaliNumerals provides useBengaliNumeralsInFoundational,
        LocalHapticsEnabled provides hapticsEnabled,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = GanitSetuShapes,
            typography = ganitSetuTypography(appLanguage),
            content = content,
        )
    }
}
