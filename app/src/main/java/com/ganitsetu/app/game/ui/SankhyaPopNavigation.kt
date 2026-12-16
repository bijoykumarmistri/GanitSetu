package com.ganitsetu.app.game.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.ganitsetu.app.data.local.GameStatsEntity
import com.ganitsetu.app.data.repository.SankhyaPopSyncRepository
import com.ganitsetu.app.game.engine.AcademicTier
import com.ganitsetu.app.game.engine.GameCampaignCatalog
import com.ganitsetu.app.game.engine.GameMode
import com.ganitsetu.app.game.engine.GameState
import com.ganitsetu.app.game.engine.SessionSyncResult
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes for Sankhya Pop (সংখ্যা পপ).
 * Re-export or reference directly from `Routes.kt`.
 */
@Serializable
data object GameLobbyRoute

@Serializable
data class SankhyaPopRoute(
    val tier: AcademicTier = AcademicTier.FOUNDATIONAL,
    val levelId: Int = 101,
    val mode: GameMode = GameMode.CLASSIC,
    val isBlitz: Boolean = false
)

/**
 * Registers `GameLobbyRoute` and `SankhyaPopRoute` inside GanitSetu's `NavHost`
 * with Material 3 Expressive spring transitions.
 */
fun NavGraphBuilder.sankhyaPopGraph(
    navController: NavController,
    syncRepository: SankhyaPopSyncRepository,
    activeUserTier: AcademicTier,
    useBengaliNumeralsInFoundational: Boolean,
    isBengaliLocale: Boolean,
    hapticsEnabled: Boolean,
    formatNumberForTier: (String, AcademicTier, Boolean) -> String = ::formatBubbleLabelForTier
) {
    composable<GameLobbyRoute>(
        enterTransition = {
            slideInHorizontally(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetX = { it / 4 }
            ) + fadeIn()
        },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = {
            slideOutHorizontally(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                targetOffsetX = { it / 4 }
            ) + fadeOut()
        }
    ) {
        LaunchedEffect(Unit) {
            syncRepository.ensureInitialLevelsSeeded()
        }
        val allProgress by syncRepository.observeAllLevelProgress().collectAsState(initial = emptyList())
        val stats by syncRepository.observeGameStats().collectAsState(initial = GameStatsEntity())
        val progressMap = remember(allProgress) { allProgress.associateBy { it.levelId } }

        GameLobbyScreen(
            activeUserTier = activeUserTier,
            levelProgressById = progressMap,
            gameStats = stats,
            useBengaliNumeralsInFoundational = useBengaliNumeralsInFoundational,
            isBengaliLocale = isBengaliLocale,
            formatNumberForTier = formatNumberForTier,
            onBackClick = { navController.popBackStack() },
            onLaunchLevel = { tier, levelId, mode, isBlitz ->
                navController.navigate(
                    SankhyaPopRoute(
                        tier = tier,
                        levelId = levelId,
                        mode = mode,
                        isBlitz = isBlitz
                    )
                )
            }
        )
    }

    composable<SankhyaPopRoute>(
        enterTransition = {
            slideInHorizontally(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetX = { it / 3 }
            ) + fadeIn()
        },
        popExitTransition = {
            slideOutHorizontally(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                targetOffsetX = { it / 3 }
            ) + fadeOut()
        }
    ) { backStackEntry ->
        val route = backStackEntry.toRoute<SankhyaPopRoute>()
        val stats by syncRepository.observeGameStats().collectAsState(initial = GameStatsEntity())

        val levelSpec = remember(route.levelId) { GameCampaignCatalog.findLevel(route.levelId) }
        val endlessSpec = remember(route.tier, stats.currentEloSkill) {
            GameCampaignCatalog.adaptiveEndlessFor(route.tier, stats.currentEloSkill)
        }

        val viewModel = remember(route.tier, route.levelId, route.mode, route.isBlitz) {
            SankhyaPopViewModel(
                initialTier = route.tier,
                initialDifficulty = if (route.mode == GameMode.ENDLESS) {
                    endlessSpec.difficulty
                } else {
                    levelSpec?.difficulty ?: com.ganitsetu.app.game.engine.Difficulty.EASY
                },
                initialMode = route.mode,
                initialRule = if (route.mode == GameMode.ENDLESS) {
                    endlessSpec.rule
                } else {
                    levelSpec?.rule
                },
                initialHapticsEnabled = hapticsEnabled,
                initialIsBlitz = route.isBlitz,
            )
        }

        val uiState by viewModel.uiState.collectAsState()
        var sessionSyncResult by remember(uiState.roundNonce) { mutableStateOf<SessionSyncResult?>(null) }

        LaunchedEffect(uiState.roundNonce, uiState.isRoundEnded) {
            if (uiState.isRoundEnded && sessionSyncResult == null) {
                val snap = uiState.snapshot
                val won = snap.gameState == GameState.WON ||
                    (uiState.isBlitzExpired && snap.score > 0)
                sessionSyncResult = syncRepository.recordSessionResult(
                    levelId = route.levelId,
                    tier = route.tier,
                    mode = route.mode,
                    isBlitz = route.isBlitz,
                    won = won,
                    score = snap.score,
                    validShots = uiState.validShots,
                    totalShots = uiState.totalShots,
                    totalPopsInSession = uiState.totalPopsInSession,
                    bestComboInSession = uiState.bestCombo,
                    missedPairs = snap.missedMathPairs,
                )
            }
        }

        SankhyaPopScreen(
            viewModel = viewModel,
            onExitToPractice = { navController.popBackStack() },
            useBengaliNumeralsInFoundational = useBengaliNumeralsInFoundational,
            isBengaliLocale = isBengaliLocale,
            hapticsEnabled = hapticsEnabled,
            formatNumberForTier = formatNumberForTier,
            lastSessionSyncResult = sessionSyncResult,
        )
    }
}
