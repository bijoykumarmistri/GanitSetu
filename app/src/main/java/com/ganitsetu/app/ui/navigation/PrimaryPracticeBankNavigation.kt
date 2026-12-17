package com.ganitsetu.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose route for launching a seeded procedural
 * Primary Skill Practice Bank session.
 */
@Serializable
data class PrimaryPracticeBankRoute(
    val domainName: String? = null,
    val difficulty: Int = 1,
    val questionCount: Int = 10,
    val seed: Long = 1L,
)

fun NavGraphBuilder.primaryPracticeBankGraph(
    playerContent: @Composable (PrimaryPracticeBankRoute) -> Unit,
) {
    composable<PrimaryPracticeBankRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<PrimaryPracticeBankRoute>()
        playerContent(route)
    }
}
