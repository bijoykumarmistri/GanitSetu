package com.ganitsetu.app.ui

import com.ganitsetu.app.ui.components.MathTextParser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MathTextParserTest {

    @Test
    fun simpleExpressionsUseNativeComposeRuns() {
        val expr = """A\mathbf{v} = \lambda\mathbf{v}"""
        assertFalse(MathTextParser.requiresComplexRenderer(expr))
        val runs = MathTextParser.parseSimpleToRuns(expr)
        assertTrue(runs.any { it is MathTextParser.MathRun.Normal && it.text.contains("λ") })
    }

    @Test
    fun complexMatrixAndFractionGenerateValidMathMl() {
        val matrix = """\det\begin{pmatrix} 3 & 2 \\ 1 & 4 \end{pmatrix}"""
        assertTrue(MathTextParser.requiresComplexRenderer(matrix))
        val mathMl = MathTextParser.toMathMl(matrix)
        assertTrue(mathMl.contains("<mtable>"))
        assertTrue(mathMl.contains("<mtr>"))
        assertTrue(mathMl.contains("<mtd>"))

        val fraction = """\frac{1}{2} + \frac{1}{4}"""
        assertTrue(MathTextParser.requiresComplexRenderer(fraction))
        val fracMl = MathTextParser.toMathMl(fraction)
        assertTrue(fracMl.contains("<mfrac>"))
    }
}
