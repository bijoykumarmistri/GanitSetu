package com.ganitsetu.app.game.car.data

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.game.car.engine.CarGameConfig
import com.ganitsetu.app.game.car.engine.CarGameMode
import com.ganitsetu.app.game.car.engine.CarGamePhase
import com.ganitsetu.app.game.car.engine.CarGameState
import com.ganitsetu.app.game.car.engine.CarStyle
import com.ganitsetu.app.game.car.engine.MissedCarProblem

/**
 * Pure-Kotlin descriptor for a single structured Gate-Runner or Route-Accumulator level.
 */
data class CarLevelDescriptor(
    val levelId: Int,
    val tier: AcademicTier,
    val mode: CarGameMode,
    val title: LocalizedText,
    val config: CarGameConfig
)

/**
 * Unlock milestone for each [CarStyle] based on cumulative stars or cumulative distance driven (km).
 */
data class CarUnlockRequirement(
    val style: CarStyle,
    val requiredStars: Int,
    val requiredDistanceKm: Float
) {
    fun isSatisfied(cumulativeStars: Int, totalDistanceKm: Float): Boolean {
        return cumulativeStars >= requiredStars || totalDistanceKm >= requiredDistanceKm
    }
}

/**
 * Aggregated misconception item ready to log into GanitSetu's existing `MisconceptionLogEntity`.
 */
data class CarMisconceptionSyncItem(
    val tag: String,
    val tier: AcademicTier,
    val samplePrompt: LocalizedText,
    val explanation: String,
    val occurrences: Int
)

/**
 * Outcome computed at the end of a GatiGanit session for persistence and UI celebration.
 */
data class CarSessionEvaluation(
    val starsEarned: Int,
    val accuracy: Float,
    val xpAwarded: Int,
    val distanceKmAdded: Float,
    val shouldUnlockNextLevel: Boolean,
    val newlyUnlockedCarStyles: List<CarStyle>,
    val allUnlockedCarStyles: Set<CarStyle>,
    val repeatedMisconceptions: List<CarMisconceptionSyncItem>
)

/**
 * Pure-Kotlin catalog for all 48 Gate-Runner Campaign levels (12 per tier across 4 tiers),
 * Route-Accumulator challenges, and Endless Highway configurations.
 */
object CarCampaignCatalog {

    const val LEVELS_PER_TIER = 12

    val GARAGE_UNLOCK_REQUIREMENTS: List<CarUnlockRequirement> = listOf(
        CarUnlockRequirement(CarStyle.COMMUTER, requiredStars = 0, requiredDistanceKm = 0f),
        CarUnlockRequirement(CarStyle.VECTOR_GT, requiredStars = 12, requiredDistanceKm = 5.0f),
        CarUnlockRequirement(CarStyle.HYPERBOLIC_F1, requiredStars = 30, requiredDistanceKm = 15.0f),
        CarUnlockRequirement(CarStyle.QUANTUM_CRUISER, requiredStars = 50, requiredDistanceKm = 35.0f)
    )

    fun requirementFor(style: CarStyle): CarUnlockRequirement {
        return GARAGE_UNLOCK_REQUIREMENTS.first { it.style == style }
    }

    /** Returns the 12 structured Gate-Runner campaign levels for [tier]. */
    fun gateRunnerLevelsForTier(
        tier: AcademicTier,
        carStyle: CarStyle = CarStyle.COMMUTER
    ): List<CarLevelDescriptor> {
        return (1..LEVELS_PER_TIER).map { levelId ->
            val progressFraction = (levelId - 1) / (LEVELS_PER_TIER - 1).toFloat()
            val tierBaseSpeed = when (tier) {
                AcademicTier.FOUNDATIONAL -> 22f
                AcademicTier.HIGH_SCHOOL -> 25f
                AcademicTier.UNDERGRADUATE -> 27f
                AcademicTier.RESEARCH_PHD -> 29f
            }
            val speed = tierBaseSpeed + progressFraction * 12f
            val targetGates = 8 + levelId // 9 gates on L1 -> 20 gates on L12
            val spacingZ = (0.52f - progressFraction * 0.12f).coerceIn(0.38f, 0.55f)

            CarLevelDescriptor(
                levelId = levelId,
                tier = tier,
                mode = CarGameMode.GATE_RUNNER,
                title = LocalizedText(
                    en = "Stage $levelId",
                    bn = "ধাপ $levelId"
                ),
                config = CarGameConfig(
                    mode = CarGameMode.GATE_RUNNER,
                    tier = tier,
                    carStyle = carStyle,
                    initialShields = 3,
                    baseSpeedMetersPerSec = speed,
                    minSpeedMetersPerSec = (speed - 8f).coerceAtLeast(14f),
                    maxSpeedMetersPerSec = speed + 14f,
                    rowSpacingZ = spacingZ,
                    targetGateCount = targetGates
                )
            )
        }
    }

    /** Returns the 3 Route-Accumulator multi-step toll challenges for [tier]. */
    fun routeAccumulatorChallengesForTier(
        tier: AcademicTier,
        carStyle: CarStyle = CarStyle.COMMUTER
    ): List<CarLevelDescriptor> {
        val specs = listOf(
            Triple(1, 3, LocalizedText("Toll Sprint (3 Tolls)", "টোল স্প্রিন্ট (৩টি টোল)")),
            Triple(2, 4, LocalizedText("Highway Run (4 Tolls)", "হাইওয়ে রান (৪টি টোল)")),
            Triple(3, 5, LocalizedText("Grand Tour (5 Tolls)", "গ্র্যান্ড ট্যুর (৫টি টোল)"))
        )
        return specs.map { (id, segments, label) ->
            CarLevelDescriptor(
                levelId = id,
                tier = tier,
                mode = CarGameMode.ROUTE_ACCUMULATOR,
                title = label,
                config = CarGameConfig(
                    mode = CarGameMode.ROUTE_ACCUMULATOR,
                    tier = tier,
                    carStyle = carStyle,
                    initialShields = 3,
                    baseSpeedMetersPerSec = 23f + (id - 1) * 3f,
                    minSpeedMetersPerSec = 15f,
                    maxSpeedMetersPerSec = 42f,
                    rowSpacingZ = 0.46f,
                    targetSegments = segments
                )
            )
        }
    }

    /** Builds a [CarGameConfig] for any route launch (Campaign, Route-Accumulator, or Endless). */
    fun configForLaunch(
        tier: AcademicTier,
        mode: CarGameMode,
        levelId: Int,
        carStyle: CarStyle = CarStyle.COMMUTER
    ): CarGameConfig {
        return when (mode) {
            CarGameMode.GATE_RUNNER -> {
                val clamped = levelId.coerceIn(1, LEVELS_PER_TIER)
                gateRunnerLevelsForTier(tier, carStyle)[clamped - 1].config
            }
            CarGameMode.ROUTE_ACCUMULATOR -> {
                val list = routeAccumulatorChallengesForTier(tier, carStyle)
                val clamped = levelId.coerceIn(1, list.size)
                list[clamped - 1].config
            }
            CarGameMode.ENDLESS_HIGHWAY -> {
                CarGameConfig(
                    mode = CarGameMode.ENDLESS_HIGHWAY,
                    tier = tier,
                    carStyle = carStyle,
                    initialShields = 3,
                    baseSpeedMetersPerSec = 26f,
                    minSpeedMetersPerSec = 16f,
                    maxSpeedMetersPerSec = 50f,
                    rowSpacingZ = 0.44f
                )
            }
        }
    }
}

/**
 * Pure-Kotlin evaluator computing stars, XP, garage car unlocks, and repeated misconceptions
 * when a GatiGanit session ends.
 */
object CarSessionResultEvaluator {

    fun parseUnlockedStyles(csv: String): Set<CarStyle> {
        val result = mutableSetOf(CarStyle.COMMUTER)
        for (token in csv.split(',')) {
            val trimmed = token.trim()
            if (trimmed.isNotEmpty()) {
                val match = CarStyle.values().firstOrNull { it.name == trimmed }
                if (match != null) result.add(match)
            }
        }
        return result
    }

    fun serializeUnlockedStyles(styles: Set<CarStyle>): String {
        return CarStyle.values()
            .filter { it in styles || it == CarStyle.COMMUTER }
            .joinToString(",") { it.name }
    }

    fun evaluateSession(
        finalState: CarGameState,
        previousLevelStars: Int,
        currentTotalStarsBeforeRound: Int,
        currentTotalDistanceKm: Float,
        currentlyUnlockedStyles: Set<CarStyle>
    ): CarSessionEvaluation {
        val totalAttempts = finalState.gatesCleared + finalState.gatesMissed
        val accuracy = if (totalAttempts > 0) {
            finalState.gatesCleared.toFloat() / totalAttempts.toFloat()
        } else {
            0f
        }

        val starsEarned = when (finalState.mode) {
            CarGameMode.GATE_RUNNER, CarGameMode.ROUTE_ACCUMULATOR -> {
                if (finalState.phase != CarGamePhase.WON) {
                    0
                } else {
                    when {
                        accuracy >= 0.90f && finalState.shieldsRemaining >= 2 -> 3
                        accuracy >= 0.70f -> 2
                        else -> 1
                    }
                }
            }
            CarGameMode.ENDLESS_HIGHWAY -> {
                when {
                    finalState.gatesCleared >= 25 && accuracy >= 0.85f -> 3
                    finalState.gatesCleared >= 14 && accuracy >= 0.70f -> 2
                    finalState.gatesCleared >= 6 -> 1
                    else -> 0
                }
            }
        }

        val starDelta = (starsEarned - previousLevelStars).coerceAtLeast(0)
        val updatedTotalStars = currentTotalStarsBeforeRound + starDelta
        val distanceKmAdded = (finalState.distanceMeters / 1000f).coerceAtLeast(0f)
        val updatedTotalDistanceKm = currentTotalDistanceKm + distanceKmAdded

        val xpAwarded = (
            finalState.gatesCleared * 12 +
                starsEarned * 40 +
                finalState.maxCombo * 8 +
                (finalState.score / 50)
            ).coerceAtLeast(if (totalAttempts > 0) 15 else 0)

        // Check cumulative star and distance milestones for automatic CarStyle unlocks
        val allUnlocked = currentlyUnlockedStyles.toMutableSet()
        allUnlocked.add(CarStyle.COMMUTER)
        val newlyUnlocked = mutableListOf<CarStyle>()
        for (req in CarCampaignCatalog.GARAGE_UNLOCK_REQUIREMENTS) {
            if (req.style !in allUnlocked && req.isSatisfied(updatedTotalStars, updatedTotalDistanceKm)) {
                allUnlocked.add(req.style)
                newlyUnlocked.add(req.style)
            }
        }

        // Aggregate repeated MissedCarProblem entries (2+ occurrences of the same misconceptionTag)
        val repeatedMisconceptions = aggregateRepeatedMisconceptions(finalState.missedEvents)

        val shouldUnlockNext = finalState.mode == CarGameMode.GATE_RUNNER &&
            finalState.phase == CarGamePhase.WON

        return CarSessionEvaluation(
            starsEarned = starsEarned,
            accuracy = accuracy,
            xpAwarded = xpAwarded,
            distanceKmAdded = distanceKmAdded,
            shouldUnlockNextLevel = shouldUnlockNext,
            newlyUnlockedCarStyles = newlyUnlocked,
            allUnlockedCarStyles = allUnlocked,
            repeatedMisconceptions = repeatedMisconceptions
        )
    }

    /**
     * Groups missed problems by misconception tag and returns tags missed at least [minRepeatCount]
     * times so they can be surfaced in PracticeScreen's Misconception Review queue.
     */
    fun aggregateRepeatedMisconceptions(
        missedEvents: List<MissedCarProblem>,
        minRepeatCount: Int = 2
    ): List<CarMisconceptionSyncItem> {
        if (missedEvents.isEmpty()) return emptyList()
        val grouped = missedEvents.groupBy { it.misconceptionTag ?: "GATIGANIT_GENERAL_ERROR" }
        val result = mutableListOf<CarMisconceptionSyncItem>()
        for ((tag, items) in grouped) {
            if (items.size >= minRepeatCount) {
                val sample = items.first()
                result.add(
                    CarMisconceptionSyncItem(
                        tag = tag,
                        tier = sample.tier,
                        samplePrompt = sample.promptText,
                        explanation = sample.correctExplanation,
                        occurrences = items.size
                    )
                )
            }
        }
        return result.sortedByDescending { it.occurrences }
    }
}
