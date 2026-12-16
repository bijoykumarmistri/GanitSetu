package com.ganitsetu.app.ui.widgets.stem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.ui.theme.LocalHapticsEnabled
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private enum class ActiveBasisVector {
    I_HAT,
    J_HAT,
}

/**
 * 60/120fps interactive 2D linear transformation widget where users drag basis vectors
 * i-hat = (a, c) and j-hat = (b, d) directly on Canvas with magnetic grid & axis snapping
 * to deform the coordinate grid, displaying the live 2x2 matrix, determinant, and area highlight.
 */
@Composable
fun VectorMatrixTransformWidget(
    a: Double,
    b: Double,
    c: Double,
    d: Double,
    goalDescription: String,
    onMatrixChange: (a: Double, b: Double, c: Double, d: Double) -> Unit,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var draggingVector by remember { mutableStateOf<ActiveBasisVector?>(null) }
    var activeSnap by remember { mutableStateOf<MagneticSnap2DResult?>(null) }
    var lastHapticCoord by remember { mutableStateOf<Pair<Double, Double>?>(null) }

    val haptic = LocalHapticFeedback.current
    val hapticsEnabled by rememberUpdatedState(LocalHapticsEnabled.current)

    val latestA by rememberUpdatedState(a)
    val latestB by rememberUpdatedState(b)
    val latestC by rememberUpdatedState(c)
    val latestD by rememberUpdatedState(d)
    val latestOnMatrixChange by rememberUpdatedState(onMatrixChange)

    val det = StemMathEngine.determinant2x2(a, b, c, d)

    val refGridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val transformedGridColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    val axisColor = MaterialTheme.colorScheme.outline
    val iHatColor = MaterialTheme.colorScheme.primary
    val jHatColor = MaterialTheme.colorScheme.secondary
    val magnetGuideColor = MaterialTheme.colorScheme.tertiary
    val areaFillColor = if (det >= 0.0) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.error.copy(alpha = 0.22f)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Live 2x2 Matrix + Determinant readout
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "A = [ ${fmt(a)}   ${fmt(b)} ]",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "    [ ${fmt(c)}   ${fmt(d)} ]",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "det(A) = ${fmt(det)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (det >= 0.0) iHatColor else MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = when {
                            abs(det) < 0.05 -> "Collapsed (singular)"
                            det < 0.0 -> "Area × ${fmt(abs(det))} (flipped)"
                            else -> "Area × ${fmt(abs(det))}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Interactive Canvas with draggable i-hat and j-hat basis vectors
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .padding(10.dp)
                    .pointerInput(Unit) {
                        val range = 4.5f
                        fun worldToScreen(wx: Float, wy: Float): Offset {
                            val sx = size.width / 2f + (wx / range) * (size.width / 2f)
                            val sy = size.height / 2f - (wy / range) * (size.height / 2f)
                            return Offset(sx, sy)
                        }

                        fun screenToWorld(offset: Offset): Pair<Double, Double> {
                            val wx = ((offset.x - size.width / 2f) / (size.width / 2f)) * range
                            val wy = -((offset.y - size.height / 2f) / (size.height / 2f)) * range
                            return wx.toDouble().coerceIn(-4.0, 4.0) to wy.toDouble().coerceIn(-4.0, 4.0)
                        }

                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val iTip = worldToScreen(latestA.toFloat(), latestC.toFloat())
                                val jTip = worldToScreen(latestB.toFloat(), latestD.toFloat())
                                val distI = hypot(startOffset.x - iTip.x, startOffset.y - iTip.y)
                                val distJ = hypot(startOffset.x - jTip.x, startOffset.y - jTip.y)
                                draggingVector = if (distI <= distJ) {
                                    ActiveBasisVector.I_HAT
                                } else {
                                    ActiveBasisVector.J_HAT
                                }
                                activeSnap = null
                                lastHapticCoord = null
                            },
                            onDragEnd = {
                                val sa = StemMathEngine.snapToStep(latestA, 0.25)
                                val sb = StemMathEngine.snapToStep(latestB, 0.25)
                                val sc = StemMathEngine.snapToStep(latestC, 0.25)
                                val sd = StemMathEngine.snapToStep(latestD, 0.25)
                                latestOnMatrixChange(sa, sb, sc, sd)
                                draggingVector = null
                                activeSnap = null
                                lastHapticCoord = null
                            },
                            onDragCancel = {
                                draggingVector = null
                                activeSnap = null
                                lastHapticCoord = null
                            },
                            onDrag = { change, _ ->
                                val (wx, wy) = screenToWorld(change.position)
                                val snapped = StemMathEngine.applyMagneticSnap2D(
                                    rawX = wx,
                                    rawY = wy,
                                    step = 0.5,
                                    gridMagnetRadius = 0.16,
                                    axisMagnetRadius = 0.22,
                                )
                                activeSnap = snapped
                                if (snapped.isSnappedAny) {
                                    val coord = (if (snapped.isSnappedX) snapped.x else Double.NaN) to
                                        (if (snapped.isSnappedY) snapped.y else Double.NaN)
                                    if (coord != lastHapticCoord) {
                                        lastHapticCoord = coord
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                } else {
                                    lastHapticCoord = null
                                }

                                when (draggingVector) {
                                    ActiveBasisVector.I_HAT -> latestOnMatrixChange(snapped.x, latestB, snapped.y, latestD)
                                    ActiveBasisVector.J_HAT -> latestOnMatrixChange(latestA, snapped.x, latestC, snapped.y)
                                    null -> Unit
                                }
                                change.consume()
                            },
                        )
                    },
            ) {
                val range = 4.5f
                fun toScreen(wx: Float, wy: Float): Offset {
                    val sx = size.width / 2f + (wx / range) * (size.width / 2f)
                    val sy = size.height / 2f - (wy / range) * (size.height / 2f)
                    return Offset(sx, sy)
                }

                // Static background reference grid
                for (g in -4..4) {
                    val gf = g.toFloat()
                    drawLine(
                        color = if (g == 0) axisColor else refGridColor,
                        start = toScreen(gf, -4.5f),
                        end = toScreen(gf, 4.5f),
                        strokeWidth = if (g == 0) 1.8.dp.toPx() else 1.dp.toPx(),
                    )
                    drawLine(
                        color = if (g == 0) axisColor else refGridColor,
                        start = toScreen(-4.5f, gf),
                        end = toScreen(4.5f, gf),
                        strokeWidth = if (g == 0) 1.8.dp.toPx() else 1.dp.toPx(),
                    )
                }

                // Real-time deformed coordinate grid under A
                val af = a.toFloat()
                val bf = b.toFloat()
                val cf = c.toFloat()
                val df = d.toFloat()
                for (g in -4..4) {
                    val gf = g.toFloat()
                    val (vx1, vy1) = StemMathEngine.transformPoint2D(gf, -4f, af, bf, cf, df)
                    val (vx2, vy2) = StemMathEngine.transformPoint2D(gf, 4f, af, bf, cf, df)
                    drawLine(
                        color = transformedGridColor,
                        start = toScreen(vx1, vy1),
                        end = toScreen(vx2, vy2),
                        strokeWidth = 1.4.dp.toPx(),
                    )

                    val (hx1, hy1) = StemMathEngine.transformPoint2D(-4f, gf, af, bf, cf, df)
                    val (hx2, hy2) = StemMathEngine.transformPoint2D(4f, gf, af, bf, cf, df)
                    drawLine(
                        color = transformedGridColor,
                        start = toScreen(hx1, hy1),
                        end = toScreen(hx2, hy2),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                }

                // Magnetic alignment guides while dragging onto an axis or grid intersection
                val snapState = activeSnap
                if (draggingVector != null && snapState != null && snapState.isSnappedAny) {
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    if (snapState.isSnappedX) {
                        val sx = snapState.x.toFloat()
                        drawLine(
                            color = magnetGuideColor.copy(alpha = 0.55f),
                            start = toScreen(sx, -4.5f),
                            end = toScreen(sx, 4.5f),
                            strokeWidth = 1.6.dp.toPx(),
                            pathEffect = dashEffect,
                        )
                    }
                    if (snapState.isSnappedY) {
                        val sy = snapState.y.toFloat()
                        drawLine(
                            color = magnetGuideColor.copy(alpha = 0.55f),
                            start = toScreen(-4.5f, sy),
                            end = toScreen(4.5f, sy),
                            strokeWidth = 1.6.dp.toPx(),
                            pathEffect = dashEffect,
                        )
                    }
                }

                // Transformed unit square parallelogram (area highlight)
                val origin = toScreen(0f, 0f)
                val iTip = toScreen(af, cf)
                val jTip = toScreen(bf, df)
                val sumTip = toScreen(af + bf, cf + df)

                val areaPath = Path().apply {
                    moveTo(origin.x, origin.y)
                    lineTo(iTip.x, iTip.y)
                    lineTo(sumTip.x, sumTip.y)
                    lineTo(jTip.x, jTip.y)
                    close()
                }
                drawPath(path = areaPath, color = areaFillColor)

                // Draggable basis vectors i-hat and j-hat
                drawBasisArrow(
                    start = origin,
                    end = iTip,
                    color = iHatColor,
                    isActive = draggingVector == ActiveBasisVector.I_HAT,
                    isMagnetLocked = draggingVector == ActiveBasisVector.I_HAT && snapState?.isSnappedAny == true,
                    magnetRingColor = magnetGuideColor,
                )
                drawBasisArrow(
                    start = origin,
                    end = jTip,
                    color = jHatColor,
                    isActive = draggingVector == ActiveBasisVector.J_HAT,
                    isMagnetLocked = draggingVector == ActiveBasisVector.J_HAT && snapState?.isSnappedAny == true,
                    magnetRingColor = magnetGuideColor,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Drag î or ĵ tips • Snaps magnetically to grid",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { onMatrixChange(1.0, 0.0, 0.0, 1.0) }) {
                Text(text = "Identity")
            }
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

private fun DrawScope.drawBasisArrow(
    start: Offset,
    end: Offset,
    color: Color,
    isActive: Boolean,
    isMagnetLocked: Boolean,
    magnetRingColor: Color,
) {
    drawLine(
        color = color,
        start = start,
        end = end,
        strokeWidth = if (isActive) 4.dp.toPx() else 3.dp.toPx(),
        cap = StrokeCap.Round,
    )

    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val headLen = 12.dp.toPx()
    val spread = Math.toRadians(28.0)

    val wing1 = Offset(
        x = end.x - (headLen * cos(angle - spread)).toFloat(),
        y = end.y - (headLen * sin(angle - spread)).toFloat(),
    )
    val wing2 = Offset(
        x = end.x - (headLen * cos(angle + spread)).toFloat(),
        y = end.y - (headLen * sin(angle + spread)).toFloat(),
    )
    drawLine(color = color, start = end, end = wing1, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color = color, start = end, end = wing2, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)

    if (isMagnetLocked) {
        drawCircle(
            color = magnetRingColor,
            radius = 20.dp.toPx(),
            center = end,
            style = Stroke(width = 2.dp.toPx()),
        )
    }

    drawCircle(
        color = color.copy(alpha = if (isActive) 0.30f else 0.16f),
        radius = if (isActive) 18.dp.toPx() else 13.dp.toPx(),
        center = end,
    )
    drawCircle(
        color = color,
        radius = 6.dp.toPx(),
        center = end,
    )
}

private fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)
