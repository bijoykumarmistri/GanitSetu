package com.ganitsetu.app.game.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.random.Random

class BubbleShooterEngineTest {

    private fun numBubble(value: Int, idSuffix: String = value.toString()) = BubbleContent(
        id = "b_$idSuffix",
        displayLabel = value.toString(),
        numericValue = value.toDouble(),
        equivalenceKey = "num_$value",
        categoryTag = "arithmetic"
    )

    private fun aimAngleFromCannonTo(engine: BubbleShooterEngine, target: Offset): Float {
        val d = target - engine.config.cannonPosition
        return atan2(d.y.toDouble(), d.x.toDouble()).toFloat()
    }

    private fun runUntilShotResolves(engine: BubbleShooterEngine, stepSeconds: Float = 1f / 60f) {
        var safety = 0
        while (engine.activeProjectile != null && safety < 600) {
            engine.stepPhysics(stepSeconds)
            safety++
        }
        assertNull("Projectile should have resolved within 600 steps", engine.activeProjectile)
    }

    @Test
    fun offsetHexGrid_shiftsOddRowsRightByBubbleRadius() {
        val config = BoardConfig(columns = 8, bubbleRadius = 24f)
        val engine = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(10),
            customInitialGrid = mapOf(
                HexCoord(0, 0) to numBubble(5, "r0c0"),
                HexCoord(1, 0) to numBubble(5, "r1c0")
            )
        )

        val evenCenter = engine.cellToWorld(HexCoord(0, 0))
        val oddCenter = engine.cellToWorld(HexCoord(1, 0))

        assertEquals(config.bubbleRadius, oddCenter.x - evenCenter.x, 1e-4f)
        assertEquals(config.rowHeight, oddCenter.y - evenCenter.y, 1e-4f)
    }

    @Test
    fun computeAimTrajectory_includesWallBounceAndTargetCollision() {
        val config = BoardConfig(columns = 8, bubbleRadius = 24f)
        val grid = linkedMapOf(
            HexCoord(0, 4) to numBubble(6, "top")
        )
        val engine = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(10),
            customInitialGrid = grid,
            customCannonBubble = numBubble(4, "c")
        )

        // Aim steeply toward the left wall (-150 degrees = up and left)
        val angleRad = (-150.0 * PI / 180.0).toFloat()
        val trajectory = engine.computeAimTrajectory(angleRad, maxBounces = 2)

        assertTrue("Trajectory should contain start, bounce, and end points", trajectory.size >= 3)
        assertEquals(config.cannonPosition, trajectory.first())
        // First bounce should lie on the left wall (x == bubbleRadius)
        assertEquals(config.bubbleRadius, trajectory[1].x, 1e-3f)
        // After bouncing off left wall, the next point moves right
        assertTrue(trajectory[2].x > trajectory[1].x)
    }

    @Test
    fun stepPhysics_60HzAnd120HzProduceIdenticalProjectileMotion() {
        val config = BoardConfig(columns = 8, bubbleRadius = 24f, projectileSpeed = 900f)
        val grid = mapOf(HexCoord(0, 0) to numBubble(6, "anchor"))
        val angle = (-125.0 * PI / 180.0).toFloat()

        val engine60 = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(10),
            random = Random(42),
            customInitialGrid = grid,
            customCannonBubble = numBubble(4, "c60")
        )
        val engine120 = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(10),
            random = Random(42),
            customInitialGrid = grid,
            customCannonBubble = numBubble(4, "c120")
        )

        engine60.fireCannon(angle)
        engine120.fireCannon(angle)

        // Simulate 0.2 seconds: 12 frames at 60Hz vs 24 frames at 120Hz
        repeat(12) { engine60.stepPhysics(1f / 60f) }
        repeat(24) { engine120.stepPhysics(1f / 120f) }

        val pos60 = engine60.activeProjectile!!.position
        val pos120 = engine120.activeProjectile!!.position

        assertEquals(pos60.x, pos120.x, 1e-3f)
        assertEquals(pos60.y, pos120.y, 1e-3f)
    }

    @Test
    fun bfsDetachment_detachesFloatingSubtreeWhenAnchorPopsWhileKeepingAnchoredBranch() {
        val config = BoardConfig(columns = 8, bubbleRadius = 24f)
        // Branch A (left): anchored ONLY at (0, 3) -> (1, 2) -> (2, 2)
        // Firing straight up along x=192 clears (2,2) at x=120 and (1,2) at x=144, hitting (0,3) at x=168.
        // Branch B (right): anchored independently at (0, 6) -> (1, 6)
        val clearGrid = linkedMapOf(
            HexCoord(0, 3) to numBubble(6, "anchor_pop"),
            HexCoord(1, 2) to numBubble(3, "float_1"),
            HexCoord(2, 2) to numBubble(8, "float_2"),
            HexCoord(0, 6) to numBubble(9, "safe_anchor"),
            HexCoord(1, 6) to numBubble(7, "safe_child")
        )
        val engine = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(10),
            random = Random(7),
            customInitialGrid = clearGrid,
            customCannonBubble = numBubble(4, "cannon_4"),
            customNextBubble = numBubble(1, "next_1")
        )

        assertTrue(engine.fireCannon((-PI / 2.0).toFloat()))
        runUntilShotResolves(engine)

        val event = engine.lastShotEvent as? ShotResolutionEvent.ValidMatch
        assertNotNull("Expected ValidMatch event", event)
        assertTrue(event!!.poppedCoords.contains(HexCoord(0, 3)))
        assertEquals(
            "Both floating children (1,2) and (2,2) must detach via BFS",
            2,
            event.detachedBubbles.size
        )
        assertEquals(2, engine.getFallingBubbles().size)

        // Remaining grid must still contain the separately anchored branch
        val remaining = engine.getGrid()
        assertEquals(2, remaining.size)
        assertTrue(remaining.containsKey(HexCoord(0, 6)))
        assertTrue(remaining.containsKey(HexCoord(1, 6)))
        assertFalse(remaining.containsKey(HexCoord(1, 2)))
        assertFalse(remaining.containsKey(HexCoord(2, 2)))
        assertEquals(1, engine.comboCount)
        assertTrue(engine.score >= BubbleShooterEngine.BASE_POP_POINTS + 2 * BubbleShooterEngine.DETACHED_BUBBLE_BONUS)
    }

    @Test
    fun invalidMatch_snapsBlockerResetsComboRecordsMissedPairAndIncrementsDropCounter() {
        val config = BoardConfig(columns = 8, bubbleRadius = 24f, shotsPerDrop = 4)
        val grid = linkedMapOf(
            HexCoord(0, 4) to numBubble(6, "target_6"),
            HexCoord(0, 0) to numBubble(5, "other_5")
        )
        val engine = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(10),
            random = Random(1),
            customInitialGrid = grid,
            customCannonBubble = numBubble(2, "wrong_2"), // 2 + 6 = 8 != 10
            customNextBubble = numBubble(4, "next_4")
        )

        val targetPos = engine.cellToWorld(HexCoord(0, 4))
        assertTrue(engine.fireCannon(aimAngleFromCannonTo(engine, targetPos)))
        runUntilShotResolves(engine)

        val event = engine.lastShotEvent as? ShotResolutionEvent.InvalidMatch
        assertNotNull("Expected InvalidMatch event", event)
        assertEquals(0, engine.comboCount)
        assertEquals(1, engine.shotsSinceCeilingDrop)
        assertEquals(3, engine.getGrid().size) // original 2 + 1 snapped blocker
        assertEquals(1, engine.getMissedMathPairs().size)
        assertEquals(
            MissedMathPair("2", "6", "TARGET_SUM_10"),
            engine.getMissedMathPairs().first()
        )
    }

    @Test
    fun ceilingDropAndDangerLine_triggerGameStateLost() {
        val config = BoardConfig(
            columns = 8,
            bubbleRadius = 24f,
            maxVisibleRows = 3,
            shotsPerDrop = 2
        )
        val grid = linkedMapOf(
            HexCoord(0, 4) to numBubble(6, "r0"),
            HexCoord(1, 4) to numBubble(6, "r1")
        )
        val engine = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(10),
            random = Random(11),
            customInitialGrid = grid,
            customCannonBubble = numBubble(2, "miss1"),
            customNextBubble = numBubble(2, "miss2")
        )

        // Shot 1 (miss): snaps blocker at row 2, shotsSinceCeilingDrop = 1
        assertTrue(engine.fireCannon(aimAngleFromCannonTo(engine, engine.cellToWorld(HexCoord(1, 4)))))
        runUntilShotResolves(engine)

        // Shot 2 (if still playing): triggers ceiling drop -> crosses dangerLineY -> LOST
        if (engine.gameState == GameState.PLAYING) {
            assertTrue(engine.fireCannon(aimAngleFromCannonTo(engine, engine.cellToWorld(HexCoord(1, 4)))))
            runUntilShotResolves(engine)
        }

        assertEquals(GameState.LOST, engine.gameState)
    }

    @Test
    fun clearingBoard_triggersGameStateWonInClassicMode() {
        val config = BoardConfig(columns = 8, bubbleRadius = 24f, mode = GameMode.CLASSIC)
        val grid = linkedMapOf(
            HexCoord(0, 4) to numBubble(6, "only_bubble")
        )
        val engine = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(10),
            customInitialGrid = grid,
            customCannonBubble = numBubble(4, "winning_shot")
        )

        assertTrue(engine.fireCannon(aimAngleFromCannonTo(engine, engine.cellToWorld(HexCoord(0, 4)))))
        runUntilShotResolves(engine)

        assertEquals(GameState.WON, engine.gameState)
        assertTrue(engine.getGrid().isEmpty())
    }

    @Test
    fun swapCannonBubbleAndPowerUps_workAsExpected() {
        val config = BoardConfig(columns = 8, bubbleRadius = 24f)
        val grid = linkedMapOf(
            HexCoord(0, 4) to numBubble(6, "center"),
            HexCoord(0, 3) to numBubble(7, "left"),
            HexCoord(0, 5) to numBubble(9, "right"),
            HexCoord(0, 0) to numBubble(4, "far_left")
        )
        val engine = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(10),
            customInitialGrid = grid,
            customCannonBubble = numBubble(3, "active_3"),
            customNextBubble = numBubble(5, "next_5")
        )

        // 1. Test swapCannonBubble
        assertTrue(engine.swapCannonBubble())
        assertEquals("5", engine.activeCannonBubble?.displayLabel)
        assertEquals("3", engine.nextCannonBubble?.displayLabel)

        // 2. Test SIGN_FLIP power-up
        engine.grantPowerUp(PowerUpType.SIGN_FLIP, 1)
        assertTrue(engine.activatePowerUp(PowerUpType.SIGN_FLIP))
        assertEquals("-5", engine.activeCannonBubble?.displayLabel)
        assertEquals(0, engine.getPowerUpCount(PowerUpType.SIGN_FLIP))

        // 3. Test PRIME_BOMB power-up clears hit bubble + neighbors regardless of math match
        engine.grantPowerUp(PowerUpType.PRIME_BOMB, 1)
        assertTrue(engine.activatePowerUp(PowerUpType.PRIME_BOMB))
        assertEquals(PowerUpType.PRIME_BOMB, engine.armedPowerUp)

        assertTrue(engine.fireCannon(aimAngleFromCannonTo(engine, engine.cellToWorld(HexCoord(0, 4)))))
        runUntilShotResolves(engine)

        val remaining = engine.getGrid()
        assertFalse(remaining.containsKey(HexCoord(0, 4)))
        assertFalse(remaining.containsKey(HexCoord(0, 3)))
        assertFalse(remaining.containsKey(HexCoord(0, 5)))
        assertTrue(remaining.containsKey(HexCoord(0, 0)))

        // 4. Test FACTOR_RAY power-up
        val rayGrid = linkedMapOf(
            HexCoord(0, 4) to numBubble(12, "top_12"),
            HexCoord(1, 4) to numBubble(8, "mid_8"),
            HexCoord(0, 0) to numBubble(5, "safe_5")
        )
        val rayEngine = BubbleShooterEngine(
            config = config,
            initialRule = GameRule.TargetSum(20),
            customInitialGrid = rayGrid,
            customCannonBubble = numBubble(4, "ray_4") // shares factor 4 with 8 and 12
        )
        rayEngine.grantPowerUp(PowerUpType.FACTOR_RAY, 1)
        assertTrue(rayEngine.activatePowerUp(PowerUpType.FACTOR_RAY))
        assertTrue(rayEngine.fireCannon(aimAngleFromCannonTo(rayEngine, rayEngine.cellToWorld(HexCoord(1, 4)))))
        runUntilShotResolves(rayEngine)

        assertFalse(rayEngine.getGrid().containsKey(HexCoord(1, 4)))
        assertFalse(rayEngine.getGrid().containsKey(HexCoord(0, 4)))
        assertTrue(rayEngine.getGrid().containsKey(HexCoord(0, 0)))
    }
}
