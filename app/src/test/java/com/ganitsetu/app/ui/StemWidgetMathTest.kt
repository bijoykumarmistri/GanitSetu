package com.ganitsetu.app.ui

import com.ganitsetu.app.ui.widgets.stem.FunctionFamily
import com.ganitsetu.app.ui.widgets.stem.StemMathEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StemWidgetMathTest {

    @Test
    fun numberLineSnappingRoundsToNearestStep() {
        assertEquals(7.5, StemMathEngine.snapToStep(7.61, 0.5), 1e-6)
        assertEquals(8.0, StemMathEngine.snapToStep(7.82, 0.5), 1e-6)
        assertEquals(-2.25, StemMathEngine.snapToStep(-2.19, 0.25), 1e-6)
    }

    @Test
    fun magneticSnapAttractsWithinRadiusAndReleasesOutside() {
        val snappedToTwo = StemMathEngine.applyMagneticSnap(rawValue = 1.93, step = 0.5, magnetRadius = 0.12)
        assertTrue(snappedToTwo.isSnapped)
        assertEquals(2.0, snappedToTwo.value, 1e-6)

        val snappedToZero = StemMathEngine.applyMagneticSnap(rawValue = -0.14, step = 0.5, magnetRadius = 0.12)
        assertTrue(snappedToZero.isSnapped)
        assertEquals(0.0, snappedToZero.value, 1e-6)

        val freeValue = StemMathEngine.applyMagneticSnap(rawValue = 1.72, step = 0.5, magnetRadius = 0.12)
        assertFalse(freeValue.isSnapped)
        assertEquals(1.72, freeValue.value, 1e-6)
    }

    @Test
    fun magneticSnap2DPullsOntoAxesAndGridPoints() {
        val result = StemMathEngine.applyMagneticSnap2D(
            rawX = 2.08,
            rawY = -0.19,
            step = 0.5,
            gridMagnetRadius = 0.16,
            axisMagnetRadius = 0.22,
        )
        assertTrue(result.isSnappedAny)
        assertTrue(result.isSnappedX)
        assertTrue(result.isSnappedY)
        assertEquals(2.0, result.x, 1e-6)
        assertEquals(0.0, result.y, 1e-6)
    }

    @Test
    fun functionDerivativesMatchAnalyticValues() {
        // f(x) = 2x^2 + 3x + 1 -> f'(2) = 11
        assertEquals(
            11.0,
            StemMathEngine.evaluateDerivative(FunctionFamily.QUADRATIC, x = 2.0, a = 2.0, b = 3.0),
            1e-6,
        )
        // f(x) = 3 sin(2x) + 1 -> f'(0) = 6
        assertEquals(
            6.0,
            StemMathEngine.evaluateDerivative(FunctionFamily.SINUSOIDAL, x = 0.0, a = 3.0, b = 2.0),
            1e-6,
        )
    }

    @Test
    fun matrixDeterminantAndPointTransformAreExact() {
        assertEquals(10.0, StemMathEngine.determinant2x2(3.0, 2.0, 1.0, 4.0), 1e-6)
        assertEquals(-2.0, StemMathEngine.determinant2x2(0.0, 1.0, 2.0, 0.0), 1e-6)
        val (tx, ty) = StemMathEngine.transformPoint2D(2f, 1f, 3f, 2f, 1f, 4f)
        assertEquals(8f, tx, 1e-5f)
        assertEquals(6f, ty, 1e-5f)
    }
}
