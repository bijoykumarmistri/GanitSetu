package com.ganitsetu.app.ui.widgets.stem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.ui.theme.LocalHapticsEnabled
import java.util.Locale

/**
 * 60/120fps 2D coordinate graph explorer with magnetic-detent parameter sliders (a, b, c or sigmaX)
 * and a magnetically snapping tangent-line probe at x0 showing real-time slope f'(x0).
 */
@Composable
fun FunctionGraphExplorerWidget(
    initialFamily: FunctionFamily,
    paramAName: String,
    paramA: Double,
    paramB: Double,
    paramC: Double,
    goalDescription: String,
    onParamChange: (String, Double) -> Unit,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var family by remember(initialFamily) { mutableStateOf(initialFamily) }
    var showTangent by remember { mutableStateOf(true) }
    var x0 by remember { mutableFloatStateOf(0.8f) }
    var isX0MagnetLocked by remember { mutableStateOf(false) }
    var lastX0Snap by remember { mutableDoubleStateOf(Double.NaN) }

    val haptic = LocalHapticFeedback.current
    val hapticsEnabled by rememberUpdatedState(LocalHapticsEnabled.current)

    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val axisColor = MaterialTheme.colorScheme.outline
    val curveColor = MaterialTheme.colorScheme.primary
    val tangentColor = MaterialTheme.colorScheme.tertiary
    val onTertiaryColor = MaterialTheme.colorScheme.onTertiary

    val y0 = StemMathEngine.evaluateFunction(family, x0.toDouble(), paramA, paramB, paramC)
    val slope0 = StemMathEngine.evaluateDerivative(family, x0.toDouble(), paramA, paramB)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (initialFamily != FunctionFamily.WAVEPACKET) {
                FilterChip(
                    selected = family == FunctionFamily.SINUSOIDAL,
                    onClick = { family = FunctionFamily.SINUSOIDAL },
                    label = { Text(text = "a·sin(bx)+c") },
                )
                FilterChip(
                    selected = family == FunctionFamily.QUADRATIC,
                    onClick = { family = FunctionFamily.QUADRATIC },
                    label = { Text(text = "ax²+bx+c") },
                )
            }
            FilterChip(
                selected = showTangent,
                onClick = { showTangent = !showTangent },
                label = { Text(text = "Tangent f'(x₀)") },
            )
        }

        if (showTangent) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (family == FunctionFamily.WAVEPACKET) {
                        val sigmaP = 0.5 / paramA.coerceAtLeast(0.15)
                        "σ_x = ${fmt2(paramA)}  •  σ_p = ${fmt2(sigmaP)}  •  f'(${fmt2(x0.toDouble())}) = ${fmt2(slope0)}"
                    } else {
                        "x₀ = ${fmt2(x0.toDouble())}  •  f(x₀) = ${fmt2(y0)}  •  slope f'(x₀) = ${fmt2(slope0)}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(12.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = { isX0MagnetLocked = false },
                            onDragCancel = { isX0MagnetLocked = false },
                        ) { change, _ ->
                            val xMin = -5f
                            val xMax = 5f
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val rawX = (xMin + frac * (xMax - xMin)).toDouble()
                            val snapped = StemMathEngine.applyMagneticSnap(
                                rawValue = rawX,
                                step = 0.5,
                                magnetRadius = 0.16,
                                zeroMagnetRadius = 0.22,
                            )
                            x0 = snapped.value.toFloat().coerceIn(xMin, xMax)
                            isX0MagnetLocked = snapped.isSnapped
                            if (snapped.isSnapped) {
                                if (snapped.value != lastX0Snap) {
                                    lastX0Snap = snapped.value
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            } else {
                                lastX0Snap = Double.NaN
                            }
                            change.consume()
                        }
                    },
            ) {
                val xMin = -5f
                val xMax = 5f
                val yMin = if (family == FunctionFamily.WAVEPACKET) -0.4f else -4f
                val yMax = if (family == FunctionFamily.WAVEPACKET) 1.4f else 4f

                fun toScreenX(x: Float): Float = ((x - xMin) / (xMax - xMin)) * size.width
                fun toScreenY(y: Float): Float = size.height - ((y - yMin) / (yMax - yMin)) * size.height

                // Coordinate grid lines
                val gridStep = if (family == FunctionFamily.WAVEPACKET) 0.5f else 1f
                var gx = -5f
                while (gx <= 5f) {
                    val sx = toScreenX(gx)
                    drawLine(
                        color = if (gx == 0f) axisColor else gridColor.copy(alpha = 0.6f),
                        start = Offset(sx, 0f),
                        end = Offset(sx, size.height),
                        strokeWidth = if (gx == 0f) 2.dp.toPx() else 1.dp.toPx(),
                    )
                    gx += 1f
                }

                var gy = yMin
                while (gy <= yMax + 0.001f) {
                    val sy = toScreenY(gy)
                    val isAxis = kotlin.math.abs(gy) < 0.01f
                    drawLine(
                        color = if (isAxis) axisColor else gridColor.copy(alpha = 0.6f),
                        start = Offset(0f, sy),
                        end = Offset(size.width, sy),
                        strokeWidth = if (isAxis) 2.dp.toPx() else 1.dp.toPx(),
                    )
                    gy += gridStep
                }

                // Function curve
                val samples = 140
                val curvePath = Path()
                for (i in 0..samples) {
                    val x = xMin + (xMax - xMin) * (i.toFloat() / samples.toFloat())
                    val y = StemMathEngine.evaluateFunction(
                        family = family,
                        x = x.toDouble(),
                        a = paramA,
                        b = paramB,
                        c = paramC,
                    ).toFloat().coerceIn(yMin - 4f, yMax + 4f)
                    val pt = Offset(toScreenX(x), toScreenY(y))
                    if (i == 0) curvePath.moveTo(pt.x, pt.y) else curvePath.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = curvePath,
                    color = curveColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )

                // Tangent line and draggable probe point at x0
                if (showTangent) {
                    val xLeft = x0 - 1.6f
                    val xRight = x0 + 1.6f
                    val yLeft = (y0 + slope0 * (xLeft - x0)).toFloat()
                    val yRight = (y0 + slope0 * (xRight - x0)).toFloat()

                    val probeX = toScreenX(x0)
                    val probeY = toScreenY(y0.toFloat())

                    if (isX0MagnetLocked) {
                        drawLine(
                            color = tangentColor.copy(alpha = 0.45f),
                            start = Offset(probeX, 0f),
                            end = Offset(probeX, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                        )
                    }

                    drawLine(
                        color = tangentColor,
                        start = Offset(toScreenX(xLeft), toScreenY(yLeft)),
                        end = Offset(toScreenX(xRight), toScreenY(yRight)),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )

                    val probeCenter = Offset(probeX, probeY)
                    if (isX0MagnetLocked) {
                        drawCircle(
                            color = tangentColor,
                            radius = 18.dp.toPx(),
                            center = probeCenter,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                    drawCircle(
                        color = tangentColor.copy(alpha = 0.25f),
                        radius = 14.dp.toPx(),
                        center = probeCenter,
                    )
                    drawCircle(
                        color = tangentColor,
                        radius = 7.dp.toPx(),
                        center = probeCenter,
                    )
                    drawCircle(
                        color = onTertiaryColor,
                        radius = 2.5.dp.toPx(),
                        center = probeCenter,
                    )
                }
            }
        }

        // Parameter sliders with magnetic detents
        ParameterSliderRow(
            label = paramAName,
            value = paramA,
            range = if (family == FunctionFamily.WAVEPACKET) 0.15f..2.0f else -3f..3f,
            snapStep = if (family == FunctionFamily.WAVEPACKET) 0.25 else 0.5,
            magnetRadius = if (family == FunctionFamily.WAVEPACKET) 0.055 else 0.10,
            onValueChange = { onParamChange(paramAName, it) },
        )

        if (family != FunctionFamily.WAVEPACKET) {
            ParameterSliderRow(
                label = "b",
                value = paramB,
                range = -3f..3f,
                snapStep = 0.5,
                magnetRadius = 0.10,
                onValueChange = { onParamChange("b", it) },
            )
            ParameterSliderRow(
                label = "c",
                value = paramC,
                range = -3f..3f,
                snapStep = 0.5,
                magnetRadius = 0.10,
                onValueChange = { onParamChange("c", it) },
            )
        }

        Text(
            text = "Goal: $goalDescription",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = onCheck,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text(text = "Check")
        }
    }
}

@Composable
private fun ParameterSliderRow(
    label: String,
    value: Double,
    range: ClosedFloatingPointRange<Float>,
    snapStep: Double,
    magnetRadius: Double,
    onValueChange: (Double) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val hapticsEnabled by rememberUpdatedState(LocalHapticsEnabled.current)
    var lastSnap by remember { mutableDoubleStateOf(Double.NaN) }

    val isAtDetent = kotlin.math.abs(value - StemMathEngine.snapToStep(value, snapStep)) < 1e-4

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = fmt2(value),
                style = MaterialTheme.typography.labelLarge,
                color = if (isAtDetent) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
        Slider(
            value = value.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { raw ->
                val snapped = StemMathEngine.applyMagneticSnap(
                    rawValue = raw.toDouble(),
                    step = snapStep,
                    magnetRadius = magnetRadius,
                )
                val clamped = snapped.value.coerceIn(range.start.toDouble(), range.endInclusive.toDouble())
                if (snapped.isSnapped) {
                    if (clamped != lastSnap) {
                        lastSnap = clamped
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                } else {
                    lastSnap = Double.NaN
                }
                onValueChange(clamped)
            },
            valueRange = range,
        )
    }
}

private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)
