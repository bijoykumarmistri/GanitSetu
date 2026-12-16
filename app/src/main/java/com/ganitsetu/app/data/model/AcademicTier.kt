package com.ganitsetu.app.data.model

import kotlinx.serialization.Serializable

/**
 * Progressive academic tiers supported by GanitSetu's mastery curriculum.
 */
@Serializable
enum class AcademicTier(
    val displayName: String,
    val levelRange: String,
) {
    FOUNDATIONAL(
        displayName = "Foundational",
        levelRange = "Classes 1–8",
    ),
    HIGH_SCHOOL(
        displayName = "High School",
        levelRange = "Classes 9–12",
    ),
    UNDERGRADUATE(
        displayName = "Undergraduate",
        levelRange = "B.Sc / B.Tech",
    ),
    RESEARCH_PHD(
        displayName = "Research & PhD",
        levelRange = "M.Sc / PhD",
    ),
}
