package com.ganitsetu.app.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.CoursePack
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.preferences.AppLanguage
import com.ganitsetu.app.data.preferences.ThemeMode
import com.ganitsetu.app.data.preferences.ThemePreferences
import com.ganitsetu.app.data.repository.ProgressRepository
import com.ganitsetu.app.data.repository.SankhyaPopSyncRepository
import com.ganitsetu.app.game.engine.AcademicTier as GameAcademicTier
import com.ganitsetu.app.game.ui.GameLobbyRoute
import com.ganitsetu.app.game.ui.sankhyaPopGraph
import com.ganitsetu.app.ui.i18n.formatNumberForTier
import com.ganitsetu.app.ui.screens.CourseDetailScreen
import com.ganitsetu.app.ui.screens.ExploreScreen
import com.ganitsetu.app.ui.screens.LearnScreen
import com.ganitsetu.app.ui.screens.PracticeScreen
import com.ganitsetu.app.ui.screens.ProfileScreen
import com.ganitsetu.app.ui.screens.SettingsScreen
import com.ganitsetu.app.ui.screens.lesson.LessonPlayerScreen
import com.ganitsetu.app.ui.state.LearningUiState

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GanitSetuNavHost(
    navController: NavHostController,
    learningUiState: LearningUiState,
    progressRepository: ProgressRepository,
    sankhyaPopSyncRepository: SankhyaPopSyncRepository,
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
    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = LearnRoute,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { GanitSetuNavTransitions.enterTransition() },
            exitTransition = { GanitSetuNavTransitions.exitTransition() },
            popEnterTransition = { GanitSetuNavTransitions.popEnterTransition() },
            popExitTransition = { GanitSetuNavTransitions.popExitTransition() },
        ) {
            composable<LearnRoute> {
                LearnScreen(
                    uiState = learningUiState,
                    onSelectTier = onSelectTier,
                    onSelectCourseForPath = onSelectCourseForPath,
                    onCourseClick = { courseId ->
                        navController.navigate(CourseDetailRoute(courseId = courseId))
                    },
                    onLessonClick = { courseId, lessonId ->
                        navController.navigate(
                            LessonPlayerRoute(courseId = courseId, lessonId = lessonId),
                        )
                    },
                    onToggleLanguage = {
                        val next = if (themePreferences.appLanguage == AppLanguage.ENGLISH) {
                            AppLanguage.BENGALI
                        } else {
                            AppLanguage.ENGLISH
                        }
                        onAppLanguageChange(next)
                    },
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@composable,
                )
            }

            composable<ExploreRoute> {
                ExploreScreen(
                    uiState = learningUiState,
                    onCourseClick = { courseId ->
                        navController.navigate(CourseDetailRoute(courseId = courseId))
                    },
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@composable,
                )
            }

            composable<PracticeRoute> {
                PracticeScreen(
                    uiState = learningUiState,
                    sankhyaPopSyncRepository = sankhyaPopSyncRepository,
                    useBengaliNumeralsInFoundational = themePreferences.useBengaliNumeralsInFoundational,
                    onSelectTier = onSelectTier,
                    onLaunchLesson = { courseId, lessonId ->
                        navController.navigate(
                            LessonPlayerRoute(courseId = courseId, lessonId = lessonId),
                        )
                    },
                    onPlaySankhyaPop = {
                        navController.navigate(GameLobbyRoute)
                    },
                )
            }

            composable<ProfileRoute> {
                ProfileScreen(
                    uiState = learningUiState,
                    currentLanguage = themePreferences.appLanguage,
                    onAppLanguageChange = onAppLanguageChange,
                    onOpenSettings = {
                        navController.navigate(SettingsRoute)
                    },
                )
            }

            composable<CourseDetailRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<CourseDetailRoute>()
                val course = learningUiState.courses.firstOrNull { it.id == route.courseId }
                CourseDetailScreen(
                    courseId = route.courseId,
                    course = course,
                    uiState = learningUiState,
                    onNavigateBack = { navController.navigateUp() },
                    onLessonClick = { lessonId ->
                        navController.navigate(
                            LessonPlayerRoute(
                                courseId = route.courseId,
                                lessonId = lessonId,
                            ),
                        )
                    },
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@composable,
                )
            }

            composable<LessonPlayerRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<LessonPlayerRoute>()
                val course = learningUiState.courses.firstOrNull { it.id == route.courseId }
                val lesson = course?.modules
                    ?.asSequence()
                    ?.flatMap { it.lessons.asSequence() }
                    ?.firstOrNull { it.id == route.lessonId }

                LessonPlayerScreen(
                    courseId = route.courseId,
                    courseTitle = course?.title ?: LocalizedText.plain("Lesson"),
                    courseTier = course?.tier ?: AcademicTier.FOUNDATIONAL,
                    lesson = lesson,
                    progressRepository = progressRepository,
                    hapticsEnabled = themePreferences.hapticsEnabled,
                    onLeaveLesson = { navController.navigateUp() },
                )
            }

            composable<SettingsRoute> {
                SettingsScreen(
                    themePreferences = themePreferences,
                    onThemeModeChange = onThemeModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                    onHapticsEnabledChange = onHapticsEnabledChange,
                    onAppLanguageChange = onAppLanguageChange,
                    onUseBengaliNumeralsChange = onUseBengaliNumeralsChange,
                    onImportCoursePackJson = onImportCoursePackJson,
                    onResetLocalProgress = onResetLocalProgress,
                    onNavigateBack = { navController.navigateUp() },
                )
            }

            val activeDataTier = learningUiState.selectedTier
                ?: learningUiState.activePathCourse?.tier
                ?: AcademicTier.FOUNDATIONAL
            sankhyaPopGraph(
                navController = navController,
                syncRepository = sankhyaPopSyncRepository,
                activeUserTier = activeDataTier.toGameTier(),
                useBengaliNumeralsInFoundational = themePreferences.useBengaliNumeralsInFoundational,
                isBengaliLocale = themePreferences.appLanguage == AppLanguage.BENGALI,
                hapticsEnabled = themePreferences.hapticsEnabled,
                formatNumberForTier = { raw, gameTier, useBengali ->
                    formatNumberForTier(
                        value = raw,
                        language = themePreferences.appLanguage,
                        tier = gameTier.toDataTier(),
                        useBengaliNumerals = useBengali,
                    )
                },
            )
        }
    }
}

private fun AcademicTier.toGameTier(): GameAcademicTier = when (this) {
    AcademicTier.FOUNDATIONAL -> GameAcademicTier.FOUNDATIONAL
    AcademicTier.HIGH_SCHOOL -> GameAcademicTier.HIGH_SCHOOL
    AcademicTier.UNDERGRADUATE -> GameAcademicTier.UNDERGRADUATE
    AcademicTier.RESEARCH_PHD -> GameAcademicTier.RESEARCH_PHD
}

private fun GameAcademicTier.toDataTier(): AcademicTier = when (this) {
    GameAcademicTier.FOUNDATIONAL -> AcademicTier.FOUNDATIONAL
    GameAcademicTier.HIGH_SCHOOL -> AcademicTier.HIGH_SCHOOL
    GameAcademicTier.UNDERGRADUATE -> AcademicTier.UNDERGRADUATE
    GameAcademicTier.RESEARCH_PHD -> AcademicTier.RESEARCH_PHD
}
