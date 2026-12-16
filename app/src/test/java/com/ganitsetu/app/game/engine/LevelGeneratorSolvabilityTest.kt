package com.ganitsetu.app.game.engine

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2
import kotlin.random.Random

class LevelGeneratorSolvabilityTest {

    @Test
    fun levelGenerator_guaranteesSolvableCannonAcrossAllTiersAndRules() {
        val rulesToTest = listOf(
            AcademicTier.FOUNDATIONAL to GameRule.TargetSum(10),
            AcademicTier.FOUNDATIONAL to GameRule.TargetSum(15),
            AcademicTier.FOUNDATIONAL to GameRule.TargetDifference(4),
            AcademicTier.FOUNDATIONAL to GameRule.TargetProduct(24),
            AcademicTier.FOUNDATIONAL to GameRule.EquivalentMatch,
            AcademicTier.HIGH_SCHOOL to GameRule.EquivalentMatch,
            AcademicTier.UNDERGRADUATE to GameRule.EquivalentMatch,
            AcademicTier.RESEARCH_PHD to GameRule.EquivalentMatch
        )

        for ((tier, rule) in rulesToTest) {
            val generator = LevelGenerator(Random(tier.ordinal * 1000 + rule.ruleTag.hashCode()))
            repeat(25) { trial ->
                val level = generator.generateLevel(
                    tier = tier,
                    columns = 8,
                    initialRows = 5,
                    ruleOverride = rule
                )
                val reachable = generator.findReachableBubbles(level.initialGrid, 8)
                assertTrue("Reachable frontier must not be empty", reachable.isNotEmpty())

                val hasActiveMatch = reachable.any {
                    MathRuleEngine.isValidMatch(level.initialCannonBubble, it, rule)
                }
                val hasNextMatch = reachable.any {
                    MathRuleEngine.isValidMatch(level.nextCannonBubble, it, rule)
                }

                assertTrue(
                    "Trial $trial ($tier / ${rule.ruleTag}): active cannon '${level.initialCannonBubble.displayLabel}' has no reachable match!",
                    hasActiveMatch
                )
                assertTrue(
                    "Trial $trial ($tier / ${rule.ruleTag}): next cannon '${level.nextCannonBubble.displayLabel}' has no reachable match!",
                    hasNextMatch
                )
            }
        }
    }

    @Test
    fun gameplayLoop_neverSpawnsUnmatchableCannonBubbleAcrossSequentialTurns() {
        val tiersAndRules = listOf(
            AcademicTier.FOUNDATIONAL to GameRule.TargetSum(12),
            AcademicTier.FOUNDATIONAL to GameRule.TargetProduct(24),
            AcademicTier.HIGH_SCHOOL to GameRule.EquivalentMatch,
            AcademicTier.UNDERGRADUATE to GameRule.EquivalentMatch,
            AcademicTier.RESEARCH_PHD to GameRule.EquivalentMatch
        )

        for ((tier, rule) in tiersAndRules) {
            val rng = Random(999 + tier.ordinal)
            val generator = LevelGenerator(rng)
            val engine = BubbleShooterEngine(
                config = BoardConfig(columns = 8, bubbleRadius = 24f, shotsPerDrop = 6),
                academicTier = tier,
                initialRule = rule,
                levelGenerator = generator,
                random = rng
            )

            // Play up to 12 shots per tier, verifying solvability after every single shot
            for (turn in 0 until 12) {
                if (engine.gameState != GameState.PLAYING) break

                val active = engine.activeCannonBubble
                assertNotNull("Active cannon must not be null while PLAYING", active)

                val currentGrid = engine.getGrid()
                val reachableCells = generator.findReachableCells(currentGrid, engine.config.columns)
                val matchingCell = reachableCells.firstOrNull { coord ->
                    val b = currentGrid[coord]
                    b != null && MathRuleEngine.isValidMatch(active!!, b, rule)
                }

                assertNotNull(
                    "Turn $turn ($tier / ${rule.ruleTag}): cannon '${active!!.displayLabel}' must have at least one reachable match on the board!",
                    matchingCell
                )

                // Aim at the matching reachable cell and step physics until resolved
                val targetWorld = engine.cellToWorld(matchingCell!!)
                val delta = targetWorld - engine.config.cannonPosition
                val angle = atan2(delta.y.toDouble(), delta.x.toDouble()).toFloat()

                assertTrue(engine.fireCannon(angle))
                var steps = 0
                while (engine.activeProjectile != null && steps < 600) {
                    engine.stepPhysics(1f / 60f)
                    steps++
                }
            }
        }
    }
}
