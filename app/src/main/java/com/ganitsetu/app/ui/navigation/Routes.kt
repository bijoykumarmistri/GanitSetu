package com.ganitsetu.app.ui.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes powered by Kotlin Serialization.
 */
@Serializable
sealed interface GanitSetuRoute

// Top-level adaptive navigation tabs
@Serializable
data object LearnRoute : GanitSetuRoute

@Serializable
data object ExploreRoute : GanitSetuRoute

@Serializable
data object PracticeRoute : GanitSetuRoute

@Serializable
data object ProfileRoute : GanitSetuRoute

// Detail and immersive destinations
@Serializable
data class CourseDetailRoute(
    val courseId: String,
) : GanitSetuRoute

@Serializable
data class LessonPlayerRoute(
    val courseId: String,
    val lessonId: String,
) : GanitSetuRoute

@Serializable
data object SettingsRoute : GanitSetuRoute
