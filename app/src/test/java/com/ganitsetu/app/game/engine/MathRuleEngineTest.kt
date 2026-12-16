package com.ganitsetu.app.game.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MathRuleEngineTest {

    private fun num(label: String, value: Double) = BubbleContent(
        id = "b_$label",
        displayLabel = label,
        numericValue = value,
        equivalenceKey = "num_$label",
        categoryTag = "arithmetic"
    )

    private fun expr(label: String, key: String, value: Double? = null, tag: String = "expr") =
        BubbleContent(
            id = "e_$label",
            displayLabel = label,
            numericValue = value,
            equivalenceKey = key,
            categoryTag = tag
        )

    @Test
    fun targetSum_matchesExactComplementsAndRejectsOthers() {
        val rule = GameRule.TargetSum(10)
        assertTrue(MathRuleEngine.isValidMatch(num("4", 4.0), num("6", 6.0), rule))
        assertTrue(MathRuleEngine.isValidMatch(num("10", 10.0), num("0", 0.0), rule))
        assertFalse(MathRuleEngine.isValidMatch(num("4", 4.0), num("5", 5.0), rule))
        assertFalse(MathRuleEngine.isValidMatch(expr("d/dx(x³)", "deriv_x3", null), num("6", 6.0), rule))
    }

    @Test
    fun targetDifference_isSymmetricUsingAbsoluteDifference() {
        val rule = GameRule.TargetDifference(4)
        assertTrue(MathRuleEngine.isValidMatch(num("9", 9.0), num("5", 5.0), rule))
        assertTrue(MathRuleEngine.isValidMatch(num("5", 5.0), num("9", 9.0), rule))
        assertFalse(MathRuleEngine.isValidMatch(num("9", 9.0), num("6", 6.0), rule))
    }

    @Test
    fun targetProduct_matchesFactorPairsAndRejectsNonFactors() {
        val rule = GameRule.TargetProduct(24)
        assertTrue(MathRuleEngine.isValidMatch(num("6", 6.0), num("4", 4.0), rule))
        assertTrue(MathRuleEngine.isValidMatch(num("3", 3.0), num("8", 8.0), rule))
        assertTrue(MathRuleEngine.isValidMatch(num("1", 1.0), num("24", 24.0), rule))
        assertFalse(MathRuleEngine.isValidMatch(num("5", 5.0), num("5", 5.0), rule))
        assertFalse(MathRuleEngine.isValidMatch(num("0", 0.0), num("24", 24.0), rule))
    }

    @Test
    fun equivalentMatch_worksAcrossFoundationalHighSchoolUndergradAndPhd() {
        val rule = GameRule.EquivalentMatch

        // Foundational: 0.25 == 1/4
        val decQuarter = expr("0.25", "val_0.25", 0.25, "fractions")
        val fracQuarter = expr("1/4", "val_0.25", 0.25, "fractions")
        assertTrue(MathRuleEngine.isValidMatch(decQuarter, fracQuarter, rule))

        // High School: sin 30° == 1/2
        val sin30 = expr("sin 30°", "val_0.5", 0.5, "trigonometry")
        val half = expr("1/2", "val_0.5", 0.5, "trigonometry")
        assertTrue(MathRuleEngine.isValidMatch(sin30, half, rule))

        // Undergraduate: d/dx(x³) == 3x² and i² == -1
        val derivX3 = expr("d/dx(x³)", "deriv_x3", null, "calculus")
        val threeX2 = expr("3x²", "deriv_x3", null, "calculus")
        assertTrue(MathRuleEngine.isValidMatch(derivX3, threeX2, rule))

        val iSquared = expr("i²", "val_neg1", -1.0, "complex_analysis")
        val negOne = expr("-1", "val_neg1", -1.0, "complex_analysis")
        assertTrue(MathRuleEngine.isValidMatch(iSquared, negOne, rule))

        // Research PhD: ζ(2) == π²/6
        val zeta2 = expr("ζ(2)", "zeta_2", 1.644934, "analytic_number_theory")
        val piSqOver6 = expr("π²/6", "zeta_2", 1.644934, "analytic_number_theory")
        assertTrue(MathRuleEngine.isValidMatch(zeta2, piSqOver6, rule))

        // Cross-mismatch must fail
        assertFalse(MathRuleEngine.isValidMatch(sin30, fracQuarter, rule))
        assertFalse(MathRuleEngine.isValidMatch(derivX3, negOne, rule))
    }

    @Test
    fun flipSign_negatesNumericAndSymbolicBubblesCleanly() {
        val pos = num("7", 7.0)
        val flipped = MathRuleEngine.flipSign(pos)
        assertEquals("-7", flipped.displayLabel)
        assertEquals(-7.0, flipped.numericValue!!, 1e-6)

        val flippedBack = MathRuleEngine.flipSign(flipped)
        assertEquals("7", flippedBack.displayLabel)
        assertEquals(7.0, flippedBack.numericValue!!, 1e-6)
    }
}
