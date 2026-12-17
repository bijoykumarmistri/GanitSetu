package com.ganitsetu.app.game.car.navigation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.game.car.engine.CarGameMode
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes for GatiGanit (গতিগণিত).
 * Add alongside existing `GameLobbyRoute` / `SankhyaPopRoute` in `Routes.kt` and `NavHost`.
 */
@Serializable
data object CarLobbyRoute

@Serializable
data class GatiGanitRoute(
    val tier: AcademicTier,
    val mode: CarGameMode,
    val levelId: Int = 1
)

private val ExpressiveSlideSpec = spring<IntOffset>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow
)

/**
 * Registers `CarLobbyRoute` and `GatiGanitRoute` inside GanitSetu's `NavHost`
 * with Material 3 Expressive spring transitions.
 */
fun NavGraphBuilder.gatiGanitGraph(
    carLobbyContent: @Composable () -> Unit,
    gatiGanitGameContent: @Composable (GatiGanitRoute) -> Unit
) {
    composable<CarLobbyRoute>(
        enterTransition = { slideInHorizontally(ExpressiveSlideSpec) { it / 3 } + fadeIn() },
        exitTransition = { slideOutHorizontally(ExpressiveSlideSpec) { -it / 4 } + fadeOut() },
        popEnterTransition = { slideInHorizontally(ExpressiveSlideSpec) { -it / 4 } + fadeIn() },
        popExitTransition = { slideOutHorizontally(ExpressiveSlideSpec) { it / 3 } + fadeOut() }
    ) {
        carLobbyContent()
    }

    composable<GatiGanitRoute>(
        enterTransition = { slideInHorizontally(ExpressiveSlideSpec) { it / 2 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally(ExpressiveSlideSpec) { it / 2 } + fadeOut() }
    ) { backStackEntry ->
        val route = backStackEntry.toRoute<GatiGanitRoute>()
        gatiGanitGameContent(route)
    }
}
