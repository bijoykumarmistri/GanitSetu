package com.ganitsetu.app.ui.widgets.stem

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.round
import kotlin.math.sin

enum class FunctionFamily(val label: String) {
    SINUSOIDAL("a·sin(bx) + c"),
    QUADRATIC("ax² + bx + c"),
    WAVEPACKET("Gaussian ψ(x)"),
}

data class MagneticSnapResult(
    val value: Double,
    val isSnapped: Boolean,
)

data class MagneticSnap2DResult(
    val x: Double,
    val y: Double,
    val isSnappedX: Boolean,
    val isSnappedY: Boolean,
) {
    val isSnappedAny: Boolean get() = isSnappedX || isSnappedY
}

object StemMathEngine {

    fun snapToStep(value: Double, step: Double): Double {
        if (step <= 0.0) return value
        val snapped = round(value / step) * step
        return if (abs(snapped) < 1e-9) 0.0 else snapped
    }

    /**
     * Applies magnetic detent attraction to [rawValue]: when within [magnetRadius] of a [step]
     * grid tick (or within [zeroMagnetRadius] of 0.0), locks cleanly onto that tick; otherwise
     * preserves smooth continuous dragging.
     */
    fun applyMagneticSnap(
        rawValue: Double,
        step: Double,
        magnetRadius: Double,
        zeroMagnetRadius: Double = magnetRadius * 1.25,
    ): MagneticSnapResult {
        if (abs(rawValue) <= zeroMagnetRadius) {
            return MagneticSnapResult(value = 0.0, isSnapped = true)
        }
        if (step <= 0.0 || magnetRadius <= 0.0) {
            return MagneticSnapResult(value = rawValue, isSnapped = false)
        }
        val candidate = snapToStep(rawValue, step)
        return if (abs(rawValue - candidate) <= magnetRadius) {
            MagneticSnapResult(value = candidate, isSnapped = true)
        } else {
            MagneticSnapResult(value = rawValue, isSnapped = false)
        }
    }

    /**
     * Applies independent axis + grid magnetic attraction for 2D vector tip dragging.
     */
    fun applyMagneticSnap2D(
        rawX: Double,
        rawY: Double,
        step: Double = 0.5,
        gridMagnetRadius: Double = 0.16,
        axisMagnetRadius: Double = 0.22,
    ): MagneticSnap2DResult {
        val sx = applyMagneticSnap(
            rawValue = rawX,
            step = step,
            magnetRadius = gridMagnetRadius,
            zeroMagnetRadius = axisMagnetRadius,
        )
        val sy = applyMagneticSnap(
            rawValue = rawY,
            step = step,
            magnetRadius = gridMagnetRadius,
            zeroMagnetRadius = axisMagnetRadius,
        )
        return MagneticSnap2DResult(
            x = sx.value,
            y = sy.value,
            isSnappedX = sx.isSnapped,
            isSnappedY = sy.isSnapped,
        )
    }

    fun evaluateFunction(
        family: FunctionFamily,
        x: Double,
        a: Double,
        b: Double,
        c: Double,
    ): Double = when (family) {
        FunctionFamily.SINUSOIDAL -> a * sin(b * x) + c
        FunctionFamily.QUADRATIC -> (a * x * x) + (b * x) + c
        FunctionFamily.WAVEPACKET -> {
            val sigma = a.coerceAtLeast(0.15)
            exp(-(x * x) / (2.0 * sigma * sigma))
        }
    }

    fun evaluateDerivative(
        family: FunctionFamily,
        x: Double,
        a: Double,
        b: Double,
    ): Double = when (family) {
        FunctionFamily.SINUSOIDAL -> a * b * cos(b * x)
        FunctionFamily.QUADRATIC -> (2.0 * a * x) + b
        FunctionFamily.WAVEPACKET -> {
            val sigma = a.coerceAtLeast(0.15)
            val fx = exp(-(x * x) / (2.0 * sigma * sigma))
            -(x / (sigma * sigma)) * fx
        }
    }

    fun determinant2x2(a: Double, b: Double, c: Double, d: Double): Double {
        return (a * d) - (b * c)
    }

    fun transformPoint2D(
        x: Float,
        y: Float,
        a: Float,
        b: Float,
        c: Float,
        d: Float,
    ): Pair<Float, Float> {
        val tx = (a * x) + (b * y)
        val ty = (c * x) + (d * y)
        return tx to ty
    }
}
