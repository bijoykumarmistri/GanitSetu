package com.ganitsetu.app.game.car.engine

import com.ganitsetu.app.data.model.AcademicTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs

class CarGameEngineTest {

    @Test
    fun fixedTimestep60HzAnd120HzRunIdentically() {
        val config = CarGameConfig(
            mode = CarGameMode.ENDLESS_HIGHWAY,
            tier = AcademicTier.FOUNDATIONAL,
            baseSpeedMetersPerSec = 28f
        )
        val engine60 = CarGameEngine(config, CarMathGenerator(Random(777L)))
        val engine120 = CarGameEngine(config, CarMathGenerator(Random(777L)))

        engine60.steerRight()
        engine120.steerRight()

        // Advance exactly 1.0 second: 60 frames @ 60Hz vs 120 frames @ 120Hz
        for (i in 0 until 60) {
            engine60.step(1f / 60f)
        }
        for (i in 0 until 120) {
            engine120.step(1f / 120f)
        }

        assertEquals(engine60.state.distanceMeters, engine120.state.distanceMeters, 1e-4f)
        assertEquals(engine60.state.visualLaneX, engine120.state.visualLaneX, 1e-4f)
        assertEquals(engine60.state.chassisTiltDegrees, engine120.state.chassisTiltDegrees, 1e-4f)
        assertEquals(engine60.state.speed, engine120.state.speed, 1e-4f)
        assertEquals(
            engine60.state.upcomingRows.first().zPosition,
            engine120.state.upcomingRows.first().zPosition,
            1e-4f
        )
    }

    @Test
    fun smoothSteeringUpdatesVisualLaneXAndChassisTilt() {
        val engine = CarGameEngine(
            config = CarGameConfig(mode = CarGameMode.ENDLESS_HIGHWAY),
            generator = CarMathGenerator(Random(11L))
        )

        assertEquals(Lane.CENTER, engine.state.currentLane)
        assertEquals(0f, engine.state.visualLaneX, 1e-5f)

        engine.steerRight()
        assertEquals(Lane.RIGHT, engine.state.currentLane)

        // Mid-transition: visualLaneX should move smoothly toward +1f and tilt should be positive
        engine.step(0.05f)
        assertTrue("visualLaneX should move right", engine.state.visualLaneX > 0f && engine.state.visualLaneX < 1f)
        assertTrue("chassisTiltDegrees should tilt right during lane change", engine.state.chassisTiltDegrees > 0f)

        // After settling (~1 second), visualLaneX converges to +1f and tilt returns to ~0
        for (i in 0 until 60) {
            engine.step(1f / 60f)
        }
        assertEquals(1f, engine.state.visualLaneX, 0.01f)
        assertEquals(0f, engine.state.chassisTiltDegrees, 0.2f)
    }

    @Test
    fun focusBrakeScalesSpeedTo40PercentDrainsEnergyAndRechargesOnCorrectGate() {
        val config = CarGameConfig(
            mode = CarGameMode.GATE_RUNNER,
            tier = AcademicTier.FOUNDATIONAL,
            baseSpeedMetersPerSec = 30f
        )
        val engine = CarGameEngine(config, CarMathGenerator(Random(2026L)))

        val normalSpeed = engine.state.speed
        assertEquals(30f, normalSpeed, 0.01f)

        engine.setFocusBrake(true)
        assertTrue(engine.state.isFocusBrakeActive)
        assertEquals(normalSpeed * CarGameEngine.FOCUS_BRAKE_SPEED_MULTIPLIER, engine.state.speed, 0.05f)

        // Step for 1 second while braking -> focusEnergy should drain by ~0.35
        for (i in 0 until 60) {
            engine.step(1f / 60f)
        }
        assertTrue("Focus energy should drain while braking", engine.state.focusEnergy < 0.70f)
        val energyAfterBrake = engine.state.focusEnergy

        // Release brake -> speed returns cleanly to base adaptive speed
        engine.setFocusBrake(false)
        assertFalse(engine.state.isFocusBrakeActive)
        assertEquals(engine.state.baseAdaptiveSpeed, engine.state.speed, 0.05f)

        // Steer into the correct lane for the next gate and verify focus recharges
        val nextRow = engine.state.upcomingRows.first { !it.resolved }
        val correctLane = nextRow.options.first { it.isCorrect }.lane
        engine.steerToLane(correctLane)
        advanceUntilRowResolved(engine, nextRow.id)

        assertTrue(
            "Focus energy should recharge after hitting a correct gate",
            engine.state.focusEnergy > energyAfterBrake
        )
    }

    @Test
    fun gateCollisionUpdatesScoreComboShieldsBannerAndGameOverDeterministically() {
        val config = CarGameConfig(
            mode = CarGameMode.ENDLESS_HIGHWAY,
            tier = AcademicTier.HIGH_SCHOOL,
            initialShields = 3,
            baseSpeedMetersPerSec = 30f
        )
        val engine = CarGameEngine(config, CarMathGenerator(Random(55L)))

        // 1. Hit two correct gates in a row -> score = 100 + 200 = 300, combo = 2, maxCombo = 2
        repeat(2) {
            val row = engine.state.upcomingRows.first { !it.resolved }
            val correctLane = row.options.first { it.isCorrect }.lane
            engine.steerToLane(correctLane)
            advanceUntilRowResolved(engine, row.id)
        }
        assertEquals(300, engine.state.score)
        assertEquals(2, engine.state.combo)
        assertEquals(2, engine.state.maxCombo)
        assertEquals(3, engine.state.shieldsRemaining)
        assertNull(engine.state.lastCorrectionBanner)

        // 2. Deliberately hit a wrong gate -> shield = 2, combo = 0, maxCombo = 2, banner set for ~1.5s, missedEvents = 1
        val wrongRow = engine.state.upcomingRows.first { !it.resolved }
        val wrongLane = wrongRow.options.first { !it.isCorrect }.lane
        engine.steerToLane(wrongLane)
        advanceUntilRowResolved(engine, wrongRow.id)

        assertEquals(2, engine.state.shieldsRemaining)
        assertEquals(0, engine.state.combo)
        assertEquals(2, engine.state.maxCombo)
        assertEquals(1, engine.state.missedEvents.size)
        assertNotNull(engine.state.lastCorrectionBanner)
        assertTrue(engine.state.lastCorrectionBanner!!.remainingSeconds in 1.4f..1.5f)

        // 3. After 1.6 seconds, correction banner expires
        for (i in 0 until 96) { // 96 * 1/60 = 1.6s
            // Keep steering to correct lane if another row approaches during wait
            val upcoming = engine.state.upcomingRows.firstOrNull { !it.resolved }
            if (upcoming != null) {
                engine.steerToLane(upcoming.options.first { it.isCorrect }.lane)
            }
            engine.step(1f / 60f)
        }
        assertNull("Correction banner should expire after 1.5s", engine.state.lastCorrectionBanner)

        // 4. Miss two more gates -> shields hit 0 and phase transitions to LOST
        repeat(2) {
            val r = engine.state.upcomingRows.first { !it.resolved }
            engine.steerToLane(r.options.first { !it.isCorrect }.lane)
            advanceUntilRowResolved(engine, r.id)
        }
        assertEquals(0, engine.state.shieldsRemaining)
        assertEquals(CarGamePhase.LOST, engine.state.phase)
    }

    @Test
    fun adaptiveCruiseControlSlowsDownAfterConsecutiveMisses() {
        val config = CarGameConfig(
            mode = CarGameMode.ENDLESS_HIGHWAY,
            tier = AcademicTier.UNDERGRADUATE,
            initialShields = 3,
            baseSpeedMetersPerSec = 30f,
            minSpeedMetersPerSec = 16f
        )
        val engine = CarGameEngine(config, CarMathGenerator(Random(99L)))
        val initialBaseSpeed = engine.state.baseAdaptiveSpeed

        // Miss 2 consecutive gates (rolling accuracy drops to 0.0 < 0.50, shields = 1 so still PLAYING)
        repeat(2) {
            val row = engine.state.upcomingRows.first { !it.resolved }
            val wrongLane = row.options.first { !it.isCorrect }.lane
            engine.steerToLane(wrongLane)
            advanceUntilRowResolved(engine, row.id)
        }

        // Let adaptive speed ramp ease smoothly for 1.2s (avoiding a 3rd miss)
        for (i in 0 until 72) {
            val next = engine.state.upcomingRows.firstOrNull { !it.resolved }
            if (next != null) {
                engine.steerToLane(next.options.first { it.isCorrect }.lane)
            }
            engine.step(1f / 60f)
        }

        assertEquals(CarGamePhase.PLAYING, engine.state.phase)
        assertTrue(
            "Adaptive base speed (${engine.state.baseAdaptiveSpeed}) should slow down below initial ($initialBaseSpeed) after consecutive misses",
            engine.state.baseAdaptiveSpeed < initialBaseSpeed - 2.0f
        )
    }

    @Test
    fun routeAccumulatorAppliesModifiersAndEvaluatesTollGateCorrectly() {
        val config = CarGameConfig(
            mode = CarGameMode.ROUTE_ACCUMULATOR,
            tier = AcademicTier.FOUNDATIONAL,
            targetSegments = 1,
            baseSpeedMetersPerSec = 30f
        )
        val engine = CarGameEngine(config, CarMathGenerator(Random(321L)))

        // Steer through every modifier row along its guaranteed-solution lane (isCorrect == true)
        while (engine.state.phase == CarGamePhase.PLAYING) {
            val nextRow = engine.state.upcomingRows.firstOrNull { !it.resolved } ?: break
            if (!nextRow.isTollGate) {
                val solutionLane = nextRow.options.first { it.isCorrect }.lane
                engine.steerToLane(solutionLane)
            }
            advanceUntilRowResolved(engine, nextRow.id)
        }

        assertEquals(CarGamePhase.WON, engine.state.phase)
        assertEquals(engine.state.targetTollValue, engine.state.currentRunningValue)
        assertEquals(1, engine.state.segmentsCompleted)
        assertEquals(3, engine.state.shieldsRemaining)
        assertTrue("Toll gate match should award big bonus (>= 500)", engine.state.score >= 500)
    }

    private fun advanceUntilRowResolved(engine: CarGameEngine, rowId: Long) {
        var safetyTicks = 0
        while (engine.state.phase == CarGamePhase.PLAYING && safetyTicks < 1000) {
            val target = engine.state.upcomingRows.firstOrNull { it.id == rowId }
            if (target == null || target.resolved) return
            engine.step(1f / 60f)
            safetyTicks++
        }
    }
}
