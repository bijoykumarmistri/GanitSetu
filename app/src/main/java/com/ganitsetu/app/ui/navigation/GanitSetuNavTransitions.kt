package com.ganitsetu.app.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

/**
 * Spring-based Material 3 Expressive navigation transitions designed to scrub smoothly
 * with Android 16/17 seekable predictive back gestures.
 */
object GanitSetuNavTransitions {

    private val spatialSlideSpec = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    private val spatialScaleSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    private val effectsFadeSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    fun enterTransition(): EnterTransition =
        slideInHorizontally(animationSpec = spatialSlideSpec) { fullWidth ->
            (fullWidth * 0.25f).toInt()
        } + fadeIn(animationSpec = effectsFadeSpec) + scaleIn(
            initialScale = 0.96f,
            animationSpec = spatialScaleSpec,
        )

    fun exitTransition(): ExitTransition =
        slideOutHorizontally(animationSpec = spatialSlideSpec) { fullWidth ->
            -(fullWidth * 0.12f).toInt()
        } + fadeOut(animationSpec = effectsFadeSpec) + scaleOut(
            targetScale = 0.96f,
            animationSpec = spatialScaleSpec,
        )

    fun popEnterTransition(): EnterTransition =
        slideInHorizontally(animationSpec = spatialSlideSpec) { fullWidth ->
            -(fullWidth * 0.16f).toInt()
        } + fadeIn(animationSpec = effectsFadeSpec) + scaleIn(
            initialScale = 0.94f,
            animationSpec = spatialScaleSpec,
        )

    fun popExitTransition(): ExitTransition =
        slideOutHorizontally(animationSpec = spatialSlideSpec) { fullWidth ->
            (fullWidth * 0.30f).toInt()
        } + fadeOut(animationSpec = effectsFadeSpec) + scaleOut(
            targetScale = 0.92f,
            animationSpec = spatialScaleSpec,
        )
}
