package com.ganitsetu.app.game.car.ui

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.game.car.engine.Lane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs

class CarGameEffectsTest {

    @Test
    fun perspectiveDepthScalesQuadraticallyFromHorizonToCarLine() {
        val h = 1000f
        val w = 500f

        val horizonY = HighwayPerspective.projectY(1.0f, h)
        val midY = HighwayPerspective.projectY(0.5f, h)
        val carY = HighwayPerspective.projectY(0.0f, h)

        assertEquals(h * HighwayPerspective.HORIZON_Y_FRACTION, horizonY, 0.01f)
        assertEquals(h * HighwayPerspective.CAR_LINE_Y_FRACTION, carY, 0.01f)
        // Because p = (1 - z)^2 = 0.25 at z = 0.5, midY is 25% of the way from horizon to car line
        val expectedMidY = horizonY + (carY - horizonY) * 0.25f
        assertEquals(expectedMidY, midY, 0.01f)

        // Road widens monotonically as z decreases
        val topHalf = HighwayPerspective.roadHalfWidthAt(1.0f, w)
        val midHalf = HighwayPerspective.roadHalfWidthAt(0.5f, w)
        val botHalf = HighwayPerspective.roadHalfWidthAt(0.0f, w)
        assertTrue(topHalf < midHalf && midHalf < botHalf)

        // Tap-to-lane maps left/center/right thirds cleanly
        assertEquals(Lane.LEFT, HighwayPerspective.tapXToLane(80f, w))
        assertEquals(Lane.CENTER, HighwayPerspective.tapXToLane(250f, w))
        assertEquals(Lane.RIGHT, HighwayPerspective.tapXToLane(420f, w))
    }

    @Test
    fun numberFormatterUsesBengaliDigitsOnlyInFoundationalMode() {
        assertEquals(
            "৪২ + ১৫ = ?",
            CarNumberFormatter.formatForTier("42 + 15 = ?", AcademicTier.FOUNDATIONAL, useBengaliNumerals = true)
        )
        assertEquals(
            "42 + 15 = ?",
            CarNumberFormatter.formatForTier("42 + 15 = ?", AcademicTier.FOUNDATIONAL, useBengaliNumerals = false)
        )
        assertEquals(
            "3/4",
            CarNumberFormatter.formatForTier("3/4", AcademicTier.HIGH_SCHOOL, useBengaliNumerals = true)
        )
        assertEquals(
            "3x²",
            CarNumberFormatter.formatForTier("3x²", AcademicTier.UNDERGRADUATE, useBengaliNumerals = true)
        )
        assertEquals(
            "~3×10⁷",
            CarNumberFormatter.formatForTier("~3×10⁷", AcademicTier.RESEARCH_PHD, useBengaliNumerals = true)
        )
    }

    @Test
    fun effectsEngineEmitsConfettiNitroPopupsAndDecaysMicroShake() {
        val effects = CarEffectsEngine(Random(123L))

        effects.emitCorrectGateBurst(
            carNormX = 0.5f,
            carNormY = 0.86f,
            pointsLabel = "+300",
            isNitroStreak = true
        )
        assertEquals(22, effects.snapshot.particles.size)
        assertEquals(2, effects.snapshot.popups.size)
        assertTrue(effects.snapshot.popups.any { it.text == "NITRO!" })

        effects.emitWrongGateWobble(carNormX = 0.5f, carNormY = 0.86f)
        assertTrue("Shake should be active immediately after wrong gate", abs(effects.snapshot.shakeOffsetX) > 0f)

        // Step 0.2s with combo = 4 -> nitro sparks emit while shake decays
        for (i in 0 until 12) {
            effects.step(1f / 60f, carNormX = 0.5f, carNormY = 0.86f, combo = 4, isPlaying = true)
        }
        assertTrue(
            "Nitro flame particles should spawn during streak",
            effects.snapshot.particles.any { it.kind == CarParticleKind.NITRO_FLAME }
        )

        // Step 1.2s with combo = 0 -> all particles, popups, and shake settle cleanly to zero
        for (i in 0 until 72) {
            effects.step(1f / 60f, carNormX = 0.5f, carNormY = 0.86f, combo = 0, isPlaying = true)
        }
        assertTrue(effects.snapshot.particles.isEmpty())
        assertTrue(effects.snapshot.popups.isEmpty())
        assertEquals(0f, effects.snapshot.shakeOffsetX, 1e-4f)
        assertEquals(0f, effects.snapshot.shakeOffsetY, 1e-4f)
    }
}
