package com.ganitsetu.app.game.car.engine

import com.ganitsetu.app.data.model.AcademicTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class CarMathGeneratorTest {

    @Test
    fun routeAccumulatorAlwaysHasAtLeastOneValidPathAcrossAllTiers() {
        for (tier in AcademicTier.values()) {
            val generator = CarMathGenerator(Random(42L + tier.ordinal))
            for (trial in 1..60) {
                val segment = generator.generateRouteSegment(
                    tier = tier,
                    startRowId = trial * 10L
                )

                assertTrue(
                    "Modifier row count must be 3..5 for $tier",
                    segment.modifierRows.size in 3..5
                )
                assertTrue("Toll gate row must have isTollGate = true", segment.tollGateRow.isTollGate)
                assertEquals(
                    "Guaranteed solution lane list must match modifier rows size",
                    segment.modifierRows.size,
                    segment.guaranteedSolutionLanes.size
                )

                // 1. Verify the declared guaranteedSolutionLanes reaches targetTollValue
                var simulated = segment.startValue
                for (i in segment.modifierRows.indices) {
                    val row = segment.modifierRows[i]
                    val lane = segment.guaranteedSolutionLanes[i]
                    val option = row.options.first { it.lane == lane }
                    assertNotNull("Modifier option must define numericDelta", option.numericDelta)
                    simulated = CarMathGenerator.applyNumericDelta(simulated, option.numericDelta)
                }
                assertEquals(
                    "Declared guaranteed path must equal targetTollValue ($tier trial $trial)",
                    segment.targetTollValue,
                    simulated
                )

                // 2. Independently verify via exhaustive search over all 3^k paths
                val reachable = hasValidPathToTarget(
                    rows = segment.modifierRows,
                    index = 0,
                    currentValue = segment.startValue,
                    targetValue = segment.targetTollValue
                )
                assertTrue(
                    "Exhaustive path search must find a valid route for $tier trial $trial",
                    reachable
                )
            }
        }
    }

    @Test
    fun gateRunnerGeneratesValidThreeLaneBilingualRowsAcrossAllTiers() {
        for (tier in AcademicTier.values()) {
            val generator = CarMathGenerator(Random(100L + tier.ordinal))
            for (i in 1..40) {
                val row = generator.generateGateRow(id = i.toLong(), tier = tier, zPosition = 1.0f)

                assertFalse("Gate runner row must not be a toll gate", row.isTollGate)
                assertEquals("Row must have exactly 3 lane options", 3, row.options.size)
                assertEquals(
                    "Row must cover LEFT, CENTER, RIGHT",
                    setOf(Lane.LEFT, Lane.CENTER, Lane.RIGHT),
                    row.options.map { it.lane }.toSet()
                )
                assertEquals(
                    "Row must have exactly 1 correct option ($tier #$i)",
                    1,
                    row.options.count { it.isCorrect }
                )
                assertEquals(
                    "All 3 lane labels must be distinct ($tier #$i: ${row.options.map { it.displayLabel }})",
                    3,
                    row.options.map { it.displayLabel }.toSet().size
                )
                assertTrue("English prompt must be non-blank", row.promptText.en.isNotBlank())
                assertTrue("Bengali prompt must be non-blank", row.promptText.bn.isNotBlank())
                assertTrue("Explanation must be non-blank", row.correctExplanation.isNotBlank())

                val distractors = row.options.filter { !it.isCorrect }
                assertTrue(
                    "Every distractor should carry a misconceptionTag ($tier #$i)",
                    distractors.all { !it.misconceptionTag.isNullOrBlank() }
                )
            }
        }
    }

    @Test
    fun carStyleUnlockThresholdsWorkByStarsOrXp() {
        assertTrue(CarStyle.COMMUTER.isUnlocked(0, 0))
        assertFalse(CarStyle.VECTOR_GT.isUnlocked(5, 500))
        assertTrue(CarStyle.VECTOR_GT.isUnlocked(12, 0))
        assertTrue(CarStyle.VECTOR_GT.isUnlocked(0, 1500))
        assertTrue(CarStyle.QUANTUM_CRUISER.isUnlocked(50, 0))
    }

    private fun hasValidPathToTarget(
        rows: List<RoadObstacleRow>,
        index: Int,
        currentValue: Int,
        targetValue: Int
    ): Boolean {
        if (index == rows.size) {
            return currentValue == targetValue
        }
        for (option in rows[index].options) {
            val nextValue = CarMathGenerator.applyNumericDelta(currentValue, option.numericDelta)
            if (hasValidPathToTarget(rows, index + 1, nextValue, targetValue)) {
                return true
            }
        }
        return false
    }
}
