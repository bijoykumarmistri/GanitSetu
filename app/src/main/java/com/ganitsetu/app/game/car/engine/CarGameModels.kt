package com.ganitsetu.app.game.car.engine

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.LocalizedText

/**
 * Playable modes for the GatiGanit (গতিগণিত) mental-math car game.
 */
enum class CarGameMode {
    GATE_RUNNER,
    ROUTE_ACCUMULATOR,
    ENDLESS_HIGHWAY
}

/**
 * Three-lane highway positions.
 */
enum class Lane(val index: Int) {
    LEFT(0),
    CENTER(1),
    RIGHT(2);

    /** Normalized horizontal coordinate on the road: -1f (left), 0f (center), +1f (right). */
    val targetVisualX: Float
        get() = when (this) {
            LEFT -> -1f
            CENTER -> 0f
            RIGHT -> 1f
        }

    fun moveLeft(): Lane = when (this) {
        LEFT -> LEFT
        CENTER -> LEFT
        RIGHT -> CENTER
    }

    fun moveRight(): Lane = when (this) {
        LEFT -> CENTER
        CENTER -> RIGHT
        RIGHT -> RIGHT
    }

    companion object {
        fun fromIndex(index: Int): Lane = when (index.coerceIn(0, 2)) {
            0 -> LEFT
            1 -> CENTER
            else -> RIGHT
        }
    }
}

/**
 * A single lane gate inside a [RoadObstacleRow].
 */
data class RoadGateOption(
    val lane: Lane,
    val displayLabel: String,
    val isCorrect: Boolean,
    val numericDelta: String? = null,
    val misconceptionTag: String? = null
)

/**
 * A horizontal row of 3 lane gates approaching the player car.
 * [zPosition] moves from 1.0f (far horizon) toward 0.0f (player car line).
 */
data class RoadObstacleRow(
    val id: Long,
    val zPosition: Float,
    val promptText: LocalizedText,
    val options: List<RoadGateOption>,
    val correctExplanation: String,
    val isTollGate: Boolean = false,
    val resolved: Boolean = false
)

/**
 * Unlockable vehicle chassis styles earned via cumulative stars or XP.
 */
enum class CarStyle(
    val requiredStars: Int,
    val requiredXp: Int,
    val displayName: LocalizedText
) {
    COMMUTER(
        requiredStars = 0,
        requiredXp = 0,
        displayName = LocalizedText(en = "Commuter", bn = "কমিউটার")
    ),
    VECTOR_GT(
        requiredStars = 12,
        requiredXp = 1500,
        displayName = LocalizedText(en = "Vector GT", bn = "ভেক্টর জিটি")
    ),
    HYPERBOLIC_F1(
        requiredStars = 30,
        requiredXp = 4500,
        displayName = LocalizedText(en = "Hyperbolic F1", bn = "হাইপারবলিক এফ১")
    ),
    QUANTUM_CRUISER(
        requiredStars = 50,
        requiredXp = 9000,
        displayName = LocalizedText(en = "Quantum Cruiser", bn = "কোয়ান্টাম ক্রুজার")
    );

    fun isUnlocked(cumulativeStars: Int, cumulativeXp: Int): Boolean {
        return cumulativeStars >= requiredStars || cumulativeXp >= requiredXp
    }
}

/**
 * Lifecycle phase of a GatiGanit session.
 */
enum class CarGamePhase {
    PLAYING,
    PAUSED,
    WON,
    LOST
}

/**
 * Transient correction banner shown after an incorrect gate or toll mismatch.
 */
data class CorrectionBanner(
    val explanation: String,
    val chosenLabel: String,
    val correctLabel: String,
    val misconceptionTag: String? = null,
    val remainingSeconds: Float = 1.5f
)

/**
 * Structured record of a missed gate or toll target for misconception review logging.
 */
data class MissedCarProblem(
    val rowId: Long,
    val promptText: LocalizedText,
    val chosenLabel: String,
    val correctLabel: String,
    val correctExplanation: String,
    val misconceptionTag: String?,
    val tier: AcademicTier,
    val mode: CarGameMode
)

/**
 * A guaranteed-solvable sequence of 3..5 modifier rows followed by a TollGate row
 * for [CarGameMode.ROUTE_ACCUMULATOR].
 */
data class RouteSegment(
    val startValue: Int,
    val targetTollValue: Int,
    val modifierRows: List<RoadObstacleRow>,
    val tollGateRow: RoadObstacleRow,
    val guaranteedSolutionLanes: List<Lane>
)

/**
 * Configuration parameters for a GatiGanit run.
 */
data class CarGameConfig(
    val mode: CarGameMode = CarGameMode.GATE_RUNNER,
    val tier: AcademicTier = AcademicTier.FOUNDATIONAL,
    val carStyle: CarStyle = CarStyle.COMMUTER,
    val initialShields: Int = 3,
    val baseSpeedMetersPerSec: Float = 28f,
    val minSpeedMetersPerSec: Float = 16f,
    val maxSpeedMetersPerSec: Float = 48f,
    val roadLengthMeters: Float = 100f,
    val rowSpacingZ: Float = 0.45f,
    val targetGateCount: Int = 15,
    val targetSegments: Int = 3
)

/**
 * Immutable snapshot of the complete GatiGanit simulation state.
 */
data class CarGameState(
    val mode: CarGameMode,
    val tier: AcademicTier,
    val carStyle: CarStyle = CarStyle.COMMUTER,
    val currentLane: Lane = Lane.CENTER,
    val visualLaneX: Float = 0f,
    val chassisTiltDegrees: Float = 0f,
    val speed: Float = 28f,
    val baseAdaptiveSpeed: Float = 28f,
    val isFocusBrakeActive: Boolean = false,
    val focusEnergy: Float = 1f,
    val shieldsRemaining: Int = 3,
    val score: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val distanceMeters: Float = 0f,
    val currentRunningValue: Int = 0,
    val targetTollValue: Int = 0,
    val activePrompt: LocalizedText? = null,
    val upcomingRows: List<RoadObstacleRow> = emptyList(),
    val lastCorrectionBanner: CorrectionBanner? = null,
    val missedEvents: List<MissedCarProblem> = emptyList(),
    val phase: CarGamePhase = CarGamePhase.PLAYING,
    val gatesCleared: Int = 0,
    val gatesMissed: Int = 0,
    val segmentsCompleted: Int = 0,
    val rollingAccuracy: Float = 1f
)
