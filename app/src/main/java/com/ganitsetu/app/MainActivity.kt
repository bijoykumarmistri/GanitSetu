package com.ganitsetu.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ganitsetu.app.data.preferences.AppLanguage
import com.ganitsetu.app.data.preferences.ThemeMode
import com.ganitsetu.app.ui.GanitSetuApp
import com.ganitsetu.app.ui.i18n.AppLocaleManager
import com.ganitsetu.app.ui.state.LearningViewModel
import com.ganitsetu.app.ui.theme.GanitSetuTheme
import com.ganitsetu.app.ui.theme.ThemeViewModel

class MainActivity : AppCompatActivity() {

    private val themeViewModel: ThemeViewModel by viewModels {
        val app = application as GanitSetuApplication
        ThemeViewModel.provideFactory(app.themePreferencesRepository)
    }

    private val learningViewModel: LearningViewModel by viewModels {
        val app = application as GanitSetuApplication
        LearningViewModel.provideFactory(
            curriculumRepository = app.curriculumRepository,
            progressRepository = app.progressRepository,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as GanitSetuApplication
        val initialSystemLanguage = AppLocaleManager.readAppliedSystemLanguage(this)

        setContent {
            val themePreferences by themeViewModel.themePreferences.collectAsStateWithLifecycle()
            val isPreferencesLoaded by themeViewModel.isPreferencesLoaded.collectAsStateWithLifecycle()
            val learningUiState by learningViewModel.uiState.collectAsStateWithLifecycle()

            val darkTheme = when (themePreferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // Reconcile per-app OS locale and DataStore only after DataStore finishes loading,
            // preventing initialValue (ENGLISH) from overwriting a persisted/OS Bengali locale.
            LaunchedEffect(isPreferencesLoaded, initialSystemLanguage) {
                if (!isPreferencesLoaded) return@LaunchedEffect
                if (initialSystemLanguage != null) {
                    if (themePreferences.appLanguage != initialSystemLanguage) {
                        themeViewModel.setAppLanguage(initialSystemLanguage)
                    }
                } else if (themePreferences.appLanguage != AppLanguage.ENGLISH) {
                    AppLocaleManager.applyAppLanguage(this@MainActivity, themePreferences.appLanguage)
                }
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        lightScrim = Color.TRANSPARENT,
                        darkScrim = Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        lightScrim = DefaultLightScrim,
                        darkScrim = DefaultDarkScrim,
                    ) { darkTheme },
                )
                onDispose {}
            }

            GanitSetuTheme(
                darkTheme = darkTheme,
                useDynamicColor = themePreferences.useDynamicColor,
                appLanguage = themePreferences.appLanguage,
                useBengaliNumeralsInFoundational = themePreferences.useBengaliNumeralsInFoundational,
                hapticsEnabled = themePreferences.hapticsEnabled,
            ) {
                GanitSetuApp(
                    learningUiState = learningUiState,
                    progressRepository = app.progressRepository,
                    sankhyaPopSyncRepository = app.sankhyaPopSyncRepository,
                    carGameRepository = app.carGameRepository,
                    onSelectTier = learningViewModel::selectTier,
                    onSelectCourseForPath = learningViewModel::selectCourseForPath,
                    onImportCoursePackJson = learningViewModel::importCoursePackJson,
                    onResetLocalProgress = learningViewModel::resetLocalProgress,
                    themePreferences = themePreferences,
                    onThemeModeChange = themeViewModel::setThemeMode,
                    onDynamicColorChange = themeViewModel::setUseDynamicColor,
                    onHapticsEnabledChange = themeViewModel::setHapticsEnabled,
                    onAppLanguageChange = { language: AppLanguage ->
                        themeViewModel.setAppLanguage(language)
                        AppLocaleManager.applyAppLanguage(this@MainActivity, language)
                    },
                    onUseBengaliNumeralsChange = themeViewModel::setUseBengaliNumeralsInFoundational,
                )
            }
        }
    }

    private companion object {
        val DefaultLightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DefaultDarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
