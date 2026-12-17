package com.ganitsetu.app.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.ganitsetu.app.data.local.CarGarageEntity
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.CoursePack
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.preferences.AppLanguage
import com.ganitsetu.app.data.preferences.ThemeMode
import com.ganitsetu.app.data.preferences.ThemePreferences
import com.ganitsetu.app.data.repository.ProgressRepository
import com.ganitsetu.app.data.repository.SankhyaPopSyncRepository
import com.ganitsetu.app.game.car.data.CarCampaignCatalog
import com.ganitsetu.app.game.car.data.CarGameRepository
import com.ganitsetu.app.game.car.engine.CarGameMode
import com.ganitsetu.app.game.car.engine.CarGamePhase
import com.ganitsetu.app.game.car.engine.CarStyle
import com.ganitsetu.app.game.car.navigation.CarLobbyRoute
import com.ganitsetu.app.game.car.navigation.GatiGanitRoute
import com.ganitsetu.app.game.car.navigation.gatiGanitGraph
import com.ganitsetu.app.game.car.ui.CarLobbyScreen
import com.ganitsetu.app.game.car.ui.GatiGanitScreen
import com.ganitsetu.app.game.car.ui.GatiGanitViewModel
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
import com.ganitsetu.app.ui.screens.lesson.PrimaryPracticeBankPlayerScreen
import com.ganitsetu.app.ui.state.LearningUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GanitSetuNavHost(
    navController: NavHostController,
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
    val activeDataTier = learningUiState.selectedTier
        ?: learningUiState.activePathCourse?.tier
        ?: AcademicTier.FOUNDATIONAL
    val isBengaliLocale = themePreferences.appLanguage == AppLanguage.BENGALI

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
                    carGameRepository = carGameRepository,
                    onSelectTier = onSelectTier,
                    onLaunchLesson = { courseId, lessonId ->
                        navController.navigate(
                            LessonPlayerRoute(courseId = courseId, lessonId = lessonId),
                        )
                    },
                    onPlaySankhyaPop = {
                        navController.navigate(GameLobbyRoute)
                    },
                    onPlayGatiGanit = {
                        navController.navigate(CarLobbyRoute)
                    },
                    onLaunchPrimaryPracticeBank = { domain, difficulty, questionCount, seed ->
                        navController.navigate(
                            PrimaryPracticeBankRoute(
                                domainName = domain?.name,
                                difficulty = difficulty,
                                questionCount = questionCount,
                                seed = seed,
                            ),
                        )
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

            primaryPracticeBankGraph { route ->
                PrimaryPracticeBankPlayerScreen(
                    domainName = route.domainName,
                    difficulty = route.difficulty,
                    questionCount = route.questionCount,
                    seed = route.seed,
                    progressRepository = progressRepository,
                    hapticsEnabled = themePreferences.hapticsEnabled,
                    onLeaveSession = { navController.popBackStack() },
                )
            }

            sankhyaPopGraph(
                navController = navController,
                syncRepository = sankhyaPopSyncRepository,
                activeUserTier = activeDataTier.toGameTier(),
                useBengaliNumeralsInFoundational = themePreferences.useBengaliNumeralsInFoundational,
                isBengaliLocale = isBengaliLocale,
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

            gatiGanitGraph(
                carLobbyContent = {
                    var selectedLobbyTierName by rememberSaveable { mutableStateOf(activeDataTier.name) }
                    val selectedLobbyTier = AcademicTier.entries.firstOrNull { it.name == selectedLobbyTierName }
                        ?: AcademicTier.FOUNDATIONAL
                    val scope = rememberCoroutineScope()

                    val garage by carGameRepository.observeGarage()
                        .collectAsState(initial = CarGarageEntity())
                    val totalStars by carGameRepository.observeTotalStars()
                        .collectAsState(initial = 0)
                    val bestScore by carGameRepository.observeBestScore()
                        .collectAsState(initial = 0)
                    val gateRunnerProgress by carGameRepository
                        .observeProgressForTierAndMode(selectedLobbyTier, CarGameMode.GATE_RUNNER)
                        .collectAsState(initial = emptyList())
                    val routeAccProgress by carGameRepository
                        .observeProgressForTierAndMode(selectedLobbyTier, CarGameMode.ROUTE_ACCUMULATOR)
                        .collectAsState(initial = emptyList())

                    val progressMap = remember(gateRunnerProgress, routeAccProgress) {
                        buildMap {
                            gateRunnerProgress.forEach { put(CarGameMode.GATE_RUNNER to it.levelId, it) }
                            routeAccProgress.forEach { put(CarGameMode.ROUTE_ACCUMULATOR to it.levelId, it) }
                        }
                    }

                    CarLobbyScreen(
                        activeTier = selectedLobbyTier,
                        garage = garage,
                        progressByModeAndLevel = progressMap,
                        totalStars = totalStars,
                        bestEndlessScore = bestScore,
                        isBengaliLocale = isBengaliLocale,
                        onTierSelected = { selectedLobbyTierName = it.name },
                        onEquipCar = { style ->
                            scope.launch { carGameRepository.equipCarStyle(style) }
                        },
                        onLaunchGame = { tier, mode, levelId ->
                            navController.navigate(
                                GatiGanitRoute(
                                    tier = tier,
                                    mode = mode,
                                    levelId = levelId,
                                ),
                            )
                        },
                        onNavigateBack = { navController.popBackStack() },
                    )
                },
                gatiGanitGameContent = { route ->
                    val garage by carGameRepository.observeGarage()
                        .collectAsState(initial = CarGarageEntity())
                    val equippedStyle = remember(garage.selectedCarStyle) {
                        CarStyle.entries.firstOrNull { it.name == garage.selectedCarStyle }
                            ?: CarStyle.COMMUTER
                    }
                    val launchConfig = remember(route.tier, route.mode, route.levelId, equippedStyle) {
                        CarCampaignCatalog.configForLaunch(
                            tier = route.tier,
                            mode = route.mode,
                            levelId = route.levelId,
                            carStyle = equippedStyle,
                        )
                    }
                    val viewModel = remember(route.tier, route.mode, route.levelId) {
                        GatiGanitViewModel(
                            config = launchConfig,
                            initialHapticsEnabled = themePreferences.hapticsEnabled,
                            initialBengaliLocale = isBengaliLocale,
                            initialUseBengaliNumerals = themePreferences.useBengaliNumeralsInFoundational,
                        )
                    }

                    LaunchedEffect(
                        themePreferences.hapticsEnabled,
                        isBengaliLocale,
                        themePreferences.useBengaliNumeralsInFoundational,
                    ) {
                        viewModel.updateSettings(
                            hapticsEnabled = themePreferences.hapticsEnabled,
                            isBengaliLocale = isBengaliLocale,
                            useBengaliNumeralsInFoundational = themePreferences.useBengaliNumeralsInFoundational,
                        )
                    }

                    val carUiState by viewModel.uiState.collectAsState()
                    val phase = carUiState.gameState.phase
                    var recordedForCurrentRun by remember { mutableStateOf(false) }

                    LaunchedEffect(phase) {
                        if (phase == CarGamePhase.PLAYING) {
                            recordedForCurrentRun = false
                        } else if ((phase == CarGamePhase.WON || phase == CarGamePhase.LOST) && !recordedForCurrentRun) {
                            recordedForCurrentRun = true
                            carGameRepository.recordCompletedSession(
                                levelId = route.levelId,
                                finalState = carUiState.gameState,
                            )
                        }
                    }

                    GatiGanitScreen(
                        viewModel = viewModel,
                        onExitToPractice = { navController.popBackStack() },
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
