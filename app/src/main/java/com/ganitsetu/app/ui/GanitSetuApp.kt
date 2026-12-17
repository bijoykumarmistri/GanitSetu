package com.ganitsetu.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.CoursePack
import com.ganitsetu.app.data.preferences.AppLanguage
import com.ganitsetu.app.data.preferences.ThemeMode
import com.ganitsetu.app.data.preferences.ThemePreferences
import com.ganitsetu.app.data.repository.ProgressRepository
import com.ganitsetu.app.data.repository.SankhyaPopSyncRepository
import com.ganitsetu.app.game.car.data.CarGameRepository
import com.ganitsetu.app.ui.navigation.GanitSetuNavHost
import com.ganitsetu.app.ui.navigation.TopLevelDestination
import com.ganitsetu.app.ui.state.LearningUiState

@Composable
fun GanitSetuApp(
    learningUiState: LearningUiState,
    progressRepository: ProgressRepository,
    sankhyaPopSyncRepository: SankhyaPopSyncRepository,
    carGameRepository: CarGameRepository,
    onSelectTier: (AcademicTier?) -> Unit,
    onSelectCourseForPath: (String) -> Unit,
    onImportCoursePackJson: (String, (Result<CoursePack>) -> Unit) -> Unit,
    onResetLocalProgress: (() -> Unit) -> Unit,
    themePreferences: ThemePreferences,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onHapticsEnabledChange: (Boolean) -> Unit,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onUseBengaliNumeralsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val isTopLevelDestination = currentDestination == null || TopLevelDestination.entries.any { dest ->
        currentDestination.hierarchy.any { it.hasRoute(dest.route::class) }
    }

    val layoutType = if (isTopLevelDestination) {
        NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfo())
    } else {
        NavigationSuiteType.None
    }

    NavigationSuiteScaffold(
        modifier = modifier.fillMaxSize(),
        layoutType = layoutType,
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { destination ->
                val isSelected = currentDestination?.hierarchy?.any {
                    it.hasRoute(destination.route::class)
                } == true

                item(
                    selected = isSelected,
                    onClick = {
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = if (isSelected) {
                                destination.selectedIcon
                            } else {
                                destination.unselectedIcon
                            },
                            contentDescription = stringResource(id = destination.labelRes),
                        )
                    },
                    label = { Text(text = stringResource(id = destination.labelRes)) },
                )
            }
        },
    ) {
        GanitSetuNavHost(
            navController = navController,
            learningUiState = learningUiState,
            progressRepository = progressRepository,
            sankhyaPopSyncRepository = sankhyaPopSyncRepository,
            carGameRepository = carGameRepository,
            onSelectTier = onSelectTier,
            onSelectCourseForPath = onSelectCourseForPath,
            onImportCoursePackJson = onImportCoursePackJson,
            onResetLocalProgress = onResetLocalProgress,
            themePreferences = themePreferences,
            onThemeModeChange = onThemeModeChange,
            onDynamicColorChange = onDynamicColorChange,
            onHapticsEnabledChange = onHapticsEnabledChange,
            onAppLanguageChange = onAppLanguageChange,
            onUseBengaliNumeralsChange = onUseBengaliNumeralsChange,
        )
    }
}
