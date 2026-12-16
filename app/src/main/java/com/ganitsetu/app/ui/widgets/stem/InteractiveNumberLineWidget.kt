package com.ganitsetu.app.ui.widgets.stem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.ui.theme.LocalHapticsEnabled
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.launch

/**
 * 60/120fps interactive tick-marked number line with a draggable glowing handle,
 * live magnetic tick attraction, spring snapping, pinch-to-zoom scaling, and live value badge.
 */
@Composable
fun InteractiveNumberLineWidget(
    parameterName: String,
    value: Double,
    minRange: Double,
    maxRange: Double,
    snapStep: Double,
    goalDescription: String,
    onValueChange: (Double) -> Unit,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    val hapticsEnabled by rememberUpdatedState(LocalHapticsEnabled.current)

    val animatedValue = remember { Animatable(value.toFloat()) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var centerValue by remember { mutableFloatStateOf(((minRange + maxRange) / 2.0).toFloat()) }
    var isMagnetLocked by remember { mutableStateOf(false) }

    LaunchedEffect(value) {
        if (!animatedValue.isRunning) {
            animatedValue.snapTo(value.toFloat())
        }
    }

    val baseSpan = (maxRange - minRange).coerceAtLeast(4.0).toFloat()
    val visibleSpan = (baseSpan / zoomScale).coerceIn(2f, baseSpan * 1.5f)
    val visibleMin = (centerValue - visibleSpan / 2f)
    val visibleMax = (centerValue + visibleSpan / 2f)

    val axisColor = MaterialTheme.colorScheme.outline
    val tickColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Text(
                    text = "$parameterName = ${formatNumber(animatedValue.value.toDouble())}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            if (zoomScale != 1f) {
                TextButton(
                    onClick = {
                        zoomScale = 1f
                        centerValue = ((minRange + maxRange) / 2.0).toFloat()
                    },
                ) {
                    Text(text = "Reset zoom (${String.format(Locale.US, "%.1f", zoomScale)}x)")
                }
            } else {
                Text(
                    text = "Drag handle • Pinch to zoom",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    .height(156.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .pointerInput(visibleMin, visibleMax, snapStep) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            var isPinching = false
                            var lastMagnetTick = Double.NaN
                            val magnetRadius = (snapStep * 0.28).coerceIn(0.08, 0.35)

                            fun xToVal(px: Float): Float {
                                val pad = 20.dp.toPx()
                                val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                                val frac = ((px - pad) / usable).coerceIn(0f, 1f)
                                return visibleMin + frac * (visibleMax - visibleMin)
                            }

                            fun applyLiveMagnet(raw: Float): Double {
                                val snapped = StemMathEngine.applyMagneticSnap(
                                    rawValue = raw.toDouble(),
                                    step = snapStep,
                                    magnetRadius = magnetRadius,
                                )
                                isMagnetLocked = snapped.isSnapped
                                val clamped = snapped.value.coerceIn(minRange, maxRange)
                                if (snapped.isSnapped) {
                                    if (clamped != lastMagnetTick) {
                                        lastMagnetTick = clamped
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                } else {
                                    lastMagnetTick = Double.NaN
                                }
                                return clamped
                            }

                            val initialMapped = applyLiveMagnet(xToVal(firstDown.position.x))
                            coroutineScope.launch {
                                animatedValue.snapTo(initialMapped.toFloat())
                                onValueChange(initialMapped)
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) break

                                if (pressedCount >= 2) {
                                    isPinching = true
                                    isMagnetLocked = false
                                    val zoomChange = event.calculateZoom()
                                    if (zoomChange != 1f) {
                                        zoomScale = (zoomScale * zoomChange).coerceIn(0.6f, 4.0f)
                                        centerValue = animatedValue.value
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (!isPinching) {
                                    val change = event.changes.first()
                                    val mapped = applyLiveMagnet(xToVal(change.position.x))
                                    coroutineScope.launch {
                                        animatedValue.snapTo(mapped.toFloat())
                                        onValueChange(mapped)
                                    }
                                    change.consume()
                                }
                            }

                            isMagnetLocked = false
                            if (!isPinching) {
                                val snapped = StemMathEngine.snapToStep(
                                    value = animatedValue.value.toDouble(),
                                    step = snapStep,
                                ).coerceIn(minRange, maxRange)
                                onValueChange(snapped)
                                coroutineScope.launch {
                                    animatedValue.animateTo(
                                        targetValue = snapped.toFloat(),
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                }
                            }
                        }
                    },
            ) {
                val padX = 20.dp.toPx()
                val usableWidth = (size.width - padX * 2f).coerceAtLeast(1f)
                val axisY = size.height * 0.62f

                fun valToX(v: Float): Float {
                    val frac = (v - visibleMin) / (visibleMax - visibleMin).coerceAtLeast(0.001f)
                    return padX + frac * usableWidth
                }

                // Main number line axis
                drawLine(
                    color = axisColor,
                    start = Offset(padX, axisY),
                    end = Offset(size.width - padX, axisY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Adaptive tick interval based on visible span
                val tickStep = when {
                    visibleSpan <= 4f -> 0.5f
                    visibleSpan <= 12f -> 1f
                    visibleSpan <= 24f -> 2f
                    else -> 5f
                }

                val firstTick = ceil(visibleMin / tickStep) * tickStep
                val lastTick = floor(visibleMax / tickStep) * tickStep
                var t = firstTick
                while (t <= lastTick + 0.001f) {
                    val tx = valToX(t)
                    val isZero = kotlin.math.abs(t) < 0.001f
                    val tickHalfHeight = if (isZero) 14.dp.toPx() else 8.dp.toPx()
                    drawLine(
                        color = if (isZero) tertiaryColor else tickColor,
                        start = Offset(tx, axisY - tickHalfHeight),
                        end = Offset(tx, axisY + tickHalfHeight),
                        strokeWidth = if (isZero) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    )
                    val labelLayout = textMeasurer.measure(
                        text = formatNumber(t.toDouble()),
                        style = labelStyle,
                    )
                    drawText(
                        textLayoutResult = labelLayout,
                        topLeft = Offset(
                            x = tx - labelLayout.size.width / 2f,
                            y = axisY + 18.dp.toPx(),
                        ),
                    )
                    t += tickStep
                }

                // Jump arc from 0 (if visible) to current handle position
                val handleX = valToX(animatedValue.value).coerceIn(padX, size.width - padX)
                if (0f in visibleMin..visibleMax) {
                    val zeroX = valToX(0f)
                    val midX = (zeroX + handleX) / 2f
                    val arcHeight = (kotlin.math.abs(handleX - zeroX) * 0.25f).coerceIn(18.dp.toPx(), 46.dp.toPx())
                    val jumpPath = Path().apply {
                        moveTo(zeroX, axisY)
                        quadraticTo(midX, axisY - arcHeight, handleX, axisY)
                    }
                    drawPath(
                        path = jumpPath,
                        color = primaryColor.copy(alpha = 0.55f),
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                        ),
                    )
                }

                // Magnetic lock ring + glowing draggable handle
                if (isMagnetLocked) {
                    drawCircle(
                        color = tertiaryColor,
                        radius = 27.dp.toPx(),
                        center = Offset(handleX, axisY),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
                drawCircle(
                    color = primaryColor.copy(alpha = 0.16f),
                    radius = 24.dp.toPx(),
                    center = Offset(handleX, axisY),
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.30f),
                    radius = 17.dp.toPx(),
                    center = Offset(handleX, axisY),
                )
                drawCircle(
                    color = primaryColor,
                    radius = 12.dp.toPx(),
                    center = Offset(handleX, axisY),
                )
                drawCircle(
                    color = onPrimaryColor,
                    radius = 4.dp.toPx(),
                    center = Offset(handleX, axisY),
                )
            }
        }

        Text(
            text = "Goal: $goalDescription",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(2.dp))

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

private fun formatNumber(value: Double): String {
    return if (kotlin.math.abs(value - kotlin.math.round(value)) < 0.005) {
        kotlin.math.round(value).toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}
