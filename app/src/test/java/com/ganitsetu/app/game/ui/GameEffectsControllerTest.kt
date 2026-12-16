package com.ganitsetu.app.game.ui

import com.ganitsetu.app.game.engine.AcademicTier
import com.ganitsetu.app.game.engine.BubbleContent
import com.ganitsetu.app.game.engine.FallingBubble
import com.ganitsetu.app.game.engine.HexCoord
import com.ganitsetu.app.game.engine.Offset
import com.ganitsetu.app.game.engine.ShotResolutionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEffectsControllerTest {

    @Test
    fun formatBubbleLabelForTier_usesBengaliNumeralsOnlyInFoundationalWhenEnabled() {
        assertEquals("১০", formatBubbleLabelForTier("10", AcademicTier.FOUNDATIONAL, true))
        assertEquals("১/৪", formatBubbleLabelForTier("1/4", AcademicTier.FOUNDATIONAL, true))
        assertEquals("10", formatBubbleLabelForTier("10", AcademicTier.FOUNDATIONAL, false))

        // Higher tiers always preserve standard ASCII numerals & math notation
        assertEquals("sin 30°", formatBubbleLabelForTier("sin 30°", AcademicTier.HIGH_SCHOOL, true))
        assertEquals("3x²", formatBubbleLabelForTier("3x²", AcademicTier.UNDERGRADUATE, true))
        assertEquals("ζ(2)", formatBubbleLabelForTier("ζ(2)", AcademicTier.RESEARCH_PHD, true))
    }

    @Test
    fun onShotResolved_spawnsBurstsScorePopupDropBonusAndScreenShake() {
        val controller = GameEffectsController(Random(42))
        val detached = listOf(
            FallingBubble(
                content = BubbleContent("f1", "3", 3.0, "num_3", "arithmetic"),
                position = Offset(120f, 80f),
                velocity = Offset(0f, -50f),
                bonusPoints = 150
            ),
            FallingBubble(
                content = BubbleContent("f2", "7", 7.0, "num_7", "arithmetic"),
                position = Offset(168f, 120f),
                velocity = Offset(0f, -50f),
                bonusPoints = 150
            )
        )
        val event = ShotResolutionEvent.ValidMatch(
            hitCoord = HexCoord(0, 3),
            poppedCoords = listOf(HexCoord(0, 3)),
            detachedBubbles = detached,
            pointsAwarded = 500,
            comboCount = 2
        )

        controller.onShotResolved(
            event = event,
            cellToWorld = { Offset(168f, 24f) },
            primaryBurstArgb = 0xFF6750A4L,
            bonusBurstArgb = 0xFF7D5260L
        )

        val snap = controller.snapshot()
        assertTrue("Expected pop + drop particles", snap.particles.size >= 28)
        assertEquals(2, snap.popups.size)
        assertTrue(snap.popups.any { it.text.contains("+200") && it.text.contains("x2") })
        assertTrue(snap.popups.any { it.text == "DROP BONUS +300!" && it.isBonus })

        // Step physics and verify particles/popups decay cleanly and eventually clear
        controller.step(0.016f)
        val stepped = controller.snapshot()
        assertTrue(
            "Micro screen-shake should be active after chain drop",
            stepped.shakeOffsetX != 0f || stepped.shakeOffsetY != 0f
        )

        repeat(100) { controller.step(0.02f) }
        val settled = controller.snapshot()
        assertTrue("All expired particles should be removed", settled.particles.isEmpty())
        assertTrue("All expired popups should be removed", settled.popups.isEmpty())
        assertEquals(0f, settled.shakeOffsetX, 1e-4f)
    }

    @Test
    fun cannonRecoilSpring_kicksAndSettlesBackToRest() {
        val controller = GameEffectsController(Random(1))
        controller.triggerCannonRecoil(200f)

        controller.step(0.016f)
        assertTrue("Recoil should kick downward (+Y)", controller.snapshot().cannonRecoilOffset > 0f)

        repeat(120) { controller.step(0.016f) }
        assertEquals(0f, controller.snapshot().cannonRecoilOffset, 0.1f)
    }
}
