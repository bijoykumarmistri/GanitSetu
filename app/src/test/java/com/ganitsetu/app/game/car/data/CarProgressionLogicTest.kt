package com.ganitsetu.app.game.car.data

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.game.car.engine.CarGameMode
import com.ganitsetu.app.game.car.engine.CarGamePhase
import com.ganitsetu.app.game.car.engine.CarGameState
import com.ganitsetu.app.game.car.engine.CarStyle
import com.ganitsetu.app.game.car.engine.MissedCarProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarProgressionLogicTest {

    @Test
    fun campaignCatalogGenerates48StructuredLevelsAcrossAll4Tiers() {
        var totalLevels = 0
        for (tier in AcademicTier.values()) {
            val levels = CarCampaignCatalog.gateRunnerLevelsForTier(tier)
            assertEquals(12, levels.size)
            totalLevels += levels.size
            // Speed and target gate counts should increase smoothly from Stage 1 to Stage 12
            assertTrue(levels.last().config.baseSpeedMetersPerSec > levels.first().config.baseSpeedMetersPerSec)
            assertTrue(levels.last().config.targetGateCount > levels.first().config.targetGateCount)

            val routes = CarCampaignCatalog.routeAccumulatorChallengesForTier(tier)
            assertEquals(3, routes.size)
        }
        assertEquals(48, totalLevels)
    }

    @Test
    fun sessionEvaluatorAwardsStarsXpAndAutoUnlocksCarStylesByStarsOrDistance() {
        val state = CarGameState(
            mode = CarGameMode.GATE_RUNNER,
            tier = AcademicTier.FOUNDATIONAL,
            shieldsRemaining = 3,
            score = 2400,
            combo = 5,
            maxCombo = 6,
            distanceMeters = 1200f,
            phase = CarGamePhase.WON,
            gatesCleared = 12,
            gatesMissed = 0
        )

        // 10 stars before + 3 newly earned = 13 stars >= 12 -> VECTOR_GT unlocks automatically
        val eval = CarSessionResultEvaluator.evaluateSession(
            finalState = state,
            previousLevelStars = 0,
            currentTotalStarsBeforeRound = 10,
            currentTotalDistanceKm = 1.0f,
            currentlyUnlockedStyles = setOf(CarStyle.COMMUTER)
        )

        assertEquals(3, eval.starsEarned)
        assertEquals(1.0f, eval.accuracy, 1e-4f)
        assertTrue(eval.xpAwarded > 200)
        assertTrue(eval.shouldUnlockNextLevel)
        assertEquals(listOf(CarStyle.VECTOR_GT), eval.newlyUnlockedCarStyles)
        assertTrue(CarStyle.VECTOR_GT in eval.allUnlockedCarStyles)

        // Verify distance-only unlock (14.5 km + 1.2 km = 15.7 km >= 15.0 km -> HYPERBOLIC_F1 unlocks)
        val distEval = CarSessionResultEvaluator.evaluateSession(
            finalState = state,
            previousLevelStars = 3,
            currentTotalStarsBeforeRound = 15,
            currentTotalDistanceKm = 14.5f,
            currentlyUnlockedStyles = setOf(CarStyle.COMMUTER, CarStyle.VECTOR_GT)
        )
        assertEquals(listOf(CarStyle.HYPERBOLIC_F1), distEval.newlyUnlockedCarStyles)
    }

    @Test
    fun repeatedMisconceptionsAreAggregatedForPracticeReviewQueue() {
        val p1 = MissedCarProblem(
            rowId = 1,
            promptText = LocalizedText("27 + 15 = ?", "27 + 15 = ?"),
            chosenLabel = "32",
            correctLabel = "42",
            correctExplanation = "Remember to carry 1 ten.",
            misconceptionTag = "CARRY_OFF_BY_10",
            tier = AcademicTier.FOUNDATIONAL,
            mode = CarGameMode.GATE_RUNNER
        )
        val p2 = p1.copy(rowId = 4, promptText = LocalizedText("38 + 16 = ?", "38 + 16 = ?"))
        val p3 = p1.copy(rowId = 7, misconceptionTag = "PARITY_CONFUSION")

        val state = CarGameState(
            mode = CarGameMode.GATE_RUNNER,
            tier = AcademicTier.FOUNDATIONAL,
            shieldsRemaining = 0,
            phase = CarGamePhase.LOST,
            gatesCleared = 4,
            gatesMissed = 3,
            missedEvents = listOf(p1, p2, p3)
        )

        val eval = CarSessionResultEvaluator.evaluateSession(
            finalState = state,
            previousLevelStars = 0,
            currentTotalStarsBeforeRound = 0,
            currentTotalDistanceKm = 0f,
            currentlyUnlockedStyles = setOf(CarStyle.COMMUTER)
        )

        assertEquals(0, eval.starsEarned)
        assertFalse(eval.shouldUnlockNextLevel)
        assertEquals(1, eval.repeatedMisconceptions.size)
        assertEquals("CARRY_OFF_BY_10", eval.repeatedMisconceptions.first().tag)
        assertEquals(2, eval.repeatedMisconceptions.first().occurrences)
    }

    @Test
    fun garageStyleCsvSerializationRoundTripsCleanly() {
        val styles = setOf(CarStyle.COMMUTER, CarStyle.VECTOR_GT, CarStyle.QUANTUM_CRUISER)
        val csv = CarSessionResultEvaluator.serializeUnlockedStyles(styles)
        val parsed = CarSessionResultEvaluator.parseUnlockedStyles(csv)
        assertEquals(styles, parsed)
    }
}
