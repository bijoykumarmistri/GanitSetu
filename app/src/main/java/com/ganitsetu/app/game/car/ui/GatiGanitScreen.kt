package com.ganitsetu.app.game.car.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ganitsetu.app.game.car.engine.CarGameMode
import com.ganitsetu.app.game.car.engine.CarGamePhase
import com.ganitsetu.app.game.car.engine.CarGameState
import com.ganitsetu.app.game.car.engine.CarStyle
import com.ganitsetu.app.game.car.engine.CorrectionBanner
import com.ganitsetu.app.game.car.engine.Lane
import com.ganitsetu.app.game.car.engine.RoadObstacleRow
import kotlinx.coroutines.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-screen interactive 2.5D mental-math highway game screen for **GatiGanit (গতিগণিত)**.
 *
 * Features:
 * - Material 3 Expressive dynamic Dark/Light theming
 * - 60Hz/120Hz `withFrameNanos` Canvas loop
 * - Dual swipe + tap-lane steering and hold-to-activate Focus Brake
 * - Android 16/17 `PredictiveBackHandler` pause `ModalBottomSheet`
 * - Large-screen tablet/foldable (`sw > 600dp`) aspect-ratio clamping
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GatiGanitScreen(
    viewModel: GatiGanitViewModel,
    onExitToPractice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val gameState = uiState.gameState
    val view = LocalView.current

    // 1. Frame loop driving the fixed-timestep engine at native 60Hz or 120Hz refresh rate
    LaunchedEffect(gameState.phase) {
        if (gameState.phase == CarGamePhase.PLAYING) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dtSeconds = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat()
                        viewModel.onFrame(dtSeconds)
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    // 2. Collect haptic events respecting Settings toggle
    LaunchedEffect(viewModel) {
        viewModel.hapticEvents.collect { event ->
            when (event) {
                CarHapticEvent.LANE_TICK -> {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                CarHapticEvent.GATE_CLEAR_CONFIRM -> {
                    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.VIRTUAL_KEY
                    }
                    view.performHapticFeedback(constant)
                }
                CarHapticEvent.SHIELD_HIT_HEAVY -> {
                    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.REJECT
                    } else {
                        HapticFeedbackConstants.LONG_PRESS
                    }
                    view.performHapticFeedback(constant)
                }
            }
        }
    }

    // 3. Android 16/17 Predictive Back: immediately pause physics and open pause ModalBottomSheet
    PredictiveBackHandler(
        enabled = gameState.phase == CarGamePhase.PLAYING || uiState.isPauseSheetVisible
    ) { progressFlow ->
        viewModel.pauseAndShowSheet()
        try {
            progressFlow.collect { /* Back gesture in progress; physics already paused */ }
        } catch (_: CancellationException) {
            // Keep paused with sheet open so player never crashes unexpectedly on cancelled back
        }
    }

    val useBnDigits = uiState.isBengaliLocale && uiState.useBengaliNumeralsInFoundational
    val colorScheme = MaterialTheme.colorScheme

    // 4. Large-screen tablet / foldable container (sw > 600dp centered aspect ratio)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surfaceContainerLowest),
        contentAlignment = Alignment.Center
    ) {
        val isLargeScreen = maxWidth > 600.dp
        val playfieldModifier = if (isLargeScreen) {
            val constrainedWidth = (maxHeight * 0.62f).coerceAtMost(540.dp).coerceAtMost(maxWidth)
            Modifier
                .width(constrainedWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(24.dp))
        } else {
            Modifier.fillMaxSize()
        }

        Box(modifier = playfieldModifier) {
            // 2.5D Perspective Highway Canvas with Swipe + Tap Steering
            GatiGanitHighwayCanvas(
                gameState = gameState,
                effects = uiState.effects,
                useBengaliNumerals = useBnDigits,
                onSteerLeft = viewModel::steerLeft,
                onSteerRight = viewModel::steerRight,
                onSteerToLane = viewModel::steerToLane,
                modifier = Modifier.fillMaxSize()
            )

            // Top Compact HUD + Overhead Gantry Prompt + Translucent Correction Pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TopHudBar(
                    gameState = gameState,
                    isMuted = uiState.isMuted,
                    useBengaliNumerals = useBnDigits,
                    onToggleMute = viewModel::toggleMute,
                    onPause = viewModel::pauseAndShowSheet
                )

                OverheadGantryPromptCard(
                    gameState = gameState,
                    isBengaliLocale = uiState.isBengaliLocale,
                    useBengaliNumerals = useBnDigits
                )

                AnimatedVisibility(
                    visible = gameState.lastCorrectionBanner != null,
                    enter = slideInVertically { -it / 2 } + fadeIn(),
                    exit = slideOutVertically { -it / 2 } + fadeOut()
                ) {
                    gameState.lastCorrectionBanner?.let { banner ->
                        CorrectionPill(
                            banner = banner,
                            isBengaliLocale = uiState.isBengaliLocale
                        )
                    }
                }
            }

            // Bottom-Right Ergonomic Hold-to-Activate Focus Brake Button
            if (gameState.phase == CarGamePhase.PLAYING) {
                FocusBrakeButton(
                    focusEnergy = gameState.focusEnergy,
                    isActive = gameState.isFocusBrakeActive,
                    isBengaliLocale = uiState.isBengaliLocale,
                    onFocusChange = viewModel::setFocusBrake,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(end = 18.dp, bottom = 22.dp)
                )
            }

            // End-of-Round Summary Overlay (WON / LOST)
            if (gameState.phase == CarGamePhase.WON || gameState.phase == CarGamePhase.LOST) {
                RoundResultOverlay(
                    gameState = gameState,
                    isBengaliLocale = uiState.isBengaliLocale,
                    useBengaliNumerals = useBnDigits,
                    onRestart = viewModel::restartGame,
                    onExit = onExitToPractice
                )
            }
        }
    }

    // Pause ModalBottomSheet
    if (uiState.isPauseSheetVisible) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.resumeGame() },
            sheetState = sheetState,
            containerColor = colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (uiState.isBengaliLocale) "খেলা বিরতি" else "Game Paused",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
                Button(
                    onClick = { viewModel.resumeGame() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (uiState.isBengaliLocale) "চালিয়ে যাও" else "Resume")
                }
                FilledTonalButton(
                    onClick = { viewModel.restartGame() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (uiState.isBengaliLocale) "আবার শুরু করো" else "Restart")
                }
                OutlinedButton(
                    onClick = {
                        viewModel.resumeGame()
                        onExitToPractice()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(if (uiState.isBengaliLocale) "অনুশীলনে ফিরে যাও" else "Exit to Practice")
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Top Compact HUD, Overhead Gantry & Correction Pill
// -----------------------------------------------------------------------------

@Composable
private fun TopHudBar(
    gameState: CarGameState,
    isMuted: Boolean,
    useBengaliNumerals: Boolean,
    onToggleMute: () -> Unit,
    onPause: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val comboScale by animateFloatAsState(
        targetValue = if (gameState.combo >= 2) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "comboBadgeScale"
    )
    val speedKmh = (gameState.speed * 3.6f).roundToInt()
    val formattedScore = CarNumberFormatter.formatForTier(
        gameState.score.toString(),
        gameState.tier,
        useBengaliNumerals
    )
    val formattedSpeed = CarNumberFormatter.formatForTier(
        "$speedKmh",
        gameState.tier,
        useBengaliNumerals
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // 3 Shield Hearts
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (i in 0 until 3) {
                    val active = i < gameState.shieldsRemaining
                    Icon(
                        imageVector = if (active) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (active) colorScheme.error else colorScheme.outline,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Score + Spring-Animated Combo Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = formattedScore,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onSurface
                )
                if (gameState.combo >= 2) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colorScheme.tertiaryContainer,
                        modifier = Modifier.scale(comboScale)
                    ) {
                        Text(
                            text = "x${gameState.combo}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Speed / Nitro Pill
            val isNitro = gameState.combo >= 3
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isNitro) colorScheme.primaryContainer else colorScheme.surfaceContainerHighest
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = if (isNitro) Icons.Rounded.Bolt else Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = if (isNitro) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "$formattedSpeed km/h",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isNitro) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
                    )
                }
            }

            // Mute + Pause Controls
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalIconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = "Mute",
                        modifier = Modifier.size(18.dp)
                    )
                }
                FilledTonalIconButton(
                    onClick = onPause,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = "Pause",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OverheadGantryPromptCard(
    gameState: CarGameState,
    isBengaliLocale: Boolean,
    useBengaliNumerals: Boolean
) {
    val colorScheme = MaterialTheme.colorScheme
    val promptLine = if (gameState.mode == CarGameMode.ROUTE_ACCUMULATOR) {
        val curr = CarNumberFormatter.formatForTier(
            gameState.currentRunningValue.toString(),
            gameState.tier,
            useBengaliNumerals
        )
        val target = CarNumberFormatter.formatForTier(
            gameState.targetTollValue.toString(),
            gameState.tier,
            useBengaliNumerals
        )
        if (isBengaliLocale) {
            "বর্তমান: $curr → টোল লক্ষ্য: $target"
        } else {
            "Current: $curr → Target Toll: $target"
        }
    } else {
        val raw = gameState.activePrompt?.let { if (isBengaliLocale) it.bn else it.en } ?: ""
        CarNumberFormatter.formatForTier(raw, gameState.tier, useBengaliNumerals)
    }

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = colorScheme.primaryContainer.copy(alpha = 0.94f),
            contentColor = colorScheme.onPrimaryContainer
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = promptLine,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun CorrectionPill(
    banner: CorrectionBanner,
    isBengaliLocale: Boolean
) {
    val colorScheme = MaterialTheme.colorScheme
    val prefix = if (isBengaliLocale) "সঠিক উত্তর:" else "Correct:"
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.errorContainer.copy(alpha = 0.88f),
        contentColor = colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "$prefix ${banner.correctLabel}  •  ${banner.explanation}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

// -----------------------------------------------------------------------------
// Focus Brake Circular Button with Radial Energy Ring
// -----------------------------------------------------------------------------

@Composable
private fun FocusBrakeButton(
    focusEnergy: Float,
    isActive: Boolean,
    isBengaliLocale: Boolean,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ringColor = if (isActive) colorScheme.tertiary else colorScheme.primary
    val bgColor = if (isActive) {
        colorScheme.tertiaryContainer
    } else {
        colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
    }
    val contentColor = if (isActive) colorScheme.onTertiaryContainer else colorScheme.onSurface

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(78.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onFocusChange(true)
                    waitForUpOrCancellation()
                    onFocusChange(false)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 6.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawCircle(color = bgColor, radius = (size.minDimension - strokePx) / 2f)
            drawArc(
                color = colorScheme.outlineVariant.copy(alpha = 0.45f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * focusEnergy.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.SlowMotionVideo,
                contentDescription = "Focus Brake",
                tint = contentColor,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = if (isBengaliLocale) "ফোকাস" else "FOCUS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 2.5D Perspective Highway Canvas (Dark & Light Dynamic Theme Safe)
// -----------------------------------------------------------------------------

@Composable
private fun GatiGanitHighwayCanvas(
    gameState: CarGameState,
    effects: CarEffectsSnapshot,
    useBengaliNumerals: Boolean,
    onSteerLeft: () -> Unit,
    onSteerRight: () -> Unit,
    onSteerToLane: (Lane) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 28.dp.toPx() }

    val isDarkTheme = colorScheme.surface.luminance() < 0.5f
    val asphaltGround = if (isDarkTheme) {
        colorScheme.surfaceContainerLow
    } else {
        colorScheme.surfaceContainerHighest
    }
    val asphaltRoad = if (isDarkTheme) {
        colorScheme.surfaceContainerLowest
    } else {
        colorScheme.onSurface.copy(alpha = 0.84f)
    }
    val dividerColor = if (isDarkTheme) {
        colorScheme.onSurface.copy(alpha = 0.58f)
    } else {
        colorScheme.surface.copy(alpha = 0.72f)
    }
    val roadEdgeStripe = colorScheme.primary
    val skyTop = colorScheme.surfaceContainerLow
    val skyHorizon = colorScheme.primaryContainer
    val gatePadSurface = colorScheme.surfaceContainerHigh
    val gatePadGlow = colorScheme.primary
    val tollGateGlow = colorScheme.tertiary
    val gateLabelColor = colorScheme.onSurface
    val confettiColors = remember(colorScheme) {
        listOf(
            colorScheme.primary,
            colorScheme.secondary,
            colorScheme.tertiary,
            colorScheme.primaryContainer
        )
    }

    Canvas(
        modifier = modifier.pointerInput(swipeThresholdPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startX = down.position.x
                var swiped = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        if (!swiped) {
                            val lane = HighwayPerspective.tapXToLane(change.position.x, size.width.toFloat())
                            onSteerToLane(lane)
                        }
                        break
                    }
                    val dx = change.position.x - startX
                    if (!swiped && abs(dx) >= swipeThresholdPx) {
                        swiped = true
                        if (dx < 0f) onSteerLeft() else onSteerRight()
                        change.consume()
                    }
                }
            }
        }
    ) {
        val w = size.width
        val h = size.height
        val horizonY = h * HighwayPerspective.HORIZON_Y_FRACTION

        translate(left = effects.shakeOffsetX, top = effects.shakeOffsetY) {
            // 1. Dynamic Sky / Horizon Gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(skyTop, skyHorizon),
                    startY = 0f,
                    endY = horizonY
                ),
                topLeft = Offset.Zero,
                size = Size(w, horizonY)
            )

            // 2. Ground Backdrop Below Horizon
            drawRect(
                color = asphaltGround,
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY)
            )

            // 3. Tapered Trapezoid Asphalt Highway
            val topHalfW = HighwayPerspective.roadHalfWidthAt(1.0f, w)
            val botHalfW = HighwayPerspective.roadHalfWidthAt(-0.15f, w)
            val roadPath = Path().apply {
                moveTo(w * 0.5f - topHalfW, horizonY)
                lineTo(w * 0.5f + topHalfW, horizonY)
                lineTo(w * 0.5f + botHalfW, h)
                lineTo(w * 0.5f - botHalfW, h)
                close()
            }
            drawPath(path = roadPath, color = asphaltRoad)

            // Glowing road shoulder edges
            drawLine(
                color = roadEdgeStripe,
                start = Offset(w * 0.5f - topHalfW, horizonY),
                end = Offset(w * 0.5f - botHalfW, h),
                strokeWidth = 4.dp.toPx()
            )
            drawLine(
                color = roadEdgeStripe,
                start = Offset(w * 0.5f + topHalfW, horizonY),
                end = Offset(w * 0.5f + botHalfW, h),
                strokeWidth = 4.dp.toPx()
            )

            // 4. Scrolling Perspective Lane Dividers & Roadside Speed Markers (z^2 depth scaling)
            val scrollPhase = ((gameState.distanceMeters % 12f) / 12f)
            val markerCount = 10
            for (i in 0 until markerCount) {
                val z = 1.0f - ((i + scrollPhase) / markerCount.toFloat())
                if (z !in -0.10f..1.0f) continue
                val zNext = (z - 0.045f).coerceAtLeast(-0.12f)
                val y1 = HighwayPerspective.projectY(z, h)
                val y2 = HighwayPerspective.projectY(zNext, h)
                val p = HighwayPerspective.perspectiveScale(z)
                val strokeW = (1.5f + 4.5f * p).coerceAtLeast(1.5f)

                // Two interior lane dividers
                for (divIdx in 0..1) {
                    val x1 = HighwayPerspective.projectDividerX(divIdx, z, w)
                    val x2 = HighwayPerspective.projectDividerX(divIdx, zNext, w)
                    drawLine(
                        color = dividerColor.copy(alpha = (0.25f + 0.65f * p).coerceIn(0f, 1f)),
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }

                // Roadside speed pylons scaling with z^2
                val roadHW = HighwayPerspective.roadHalfWidthAt(z, w)
                val pylonW = (3f + 9f * p)
                val pylonH = (6f + 22f * p)
                val margin = 8f + 24f * p
                val leftPylonX = w * 0.5f - roadHW - margin - pylonW
                val rightPylonX = w * 0.5f + roadHW + margin
                drawRoundRect(
                    color = roadEdgeStripe.copy(alpha = (0.30f + 0.65f * p).coerceIn(0f, 1f)),
                    topLeft = Offset(leftPylonX, y1 - pylonH),
                    size = Size(pylonW, pylonH),
                    cornerRadius = CornerRadius(pylonW / 2f, pylonW / 2f)
                )
                drawRoundRect(
                    color = roadEdgeStripe.copy(alpha = (0.30f + 0.65f * p).coerceIn(0f, 1f)),
                    topLeft = Offset(rightPylonX, y1 - pylonH),
                    size = Size(pylonW, pylonH),
                    cornerRadius = CornerRadius(pylonW / 2f, pylonW / 2f)
                )
            }

            // 5. Approaching RoadObstacleRow Gates (back-to-front painter's order)
            val sortedRows = gameState.upcomingRows
                .filter { it.zPosition in -0.05f..1.02f }
                .sortedByDescending { it.zPosition }

            for (row in sortedRows) {
                drawObstacleRow(
                    row = row,
                    gameState = gameState,
                    useBengaliNumerals = useBengaliNumerals,
                    textMeasurer = textMeasurer,
                    padSurface = gatePadSurface,
                    glowColor = if (row.isTollGate) tollGateGlow else gatePadGlow,
                    labelColor = gateLabelColor
                )
            }

            // 6. Particles behind/around car (Nitro flame, confetti, gravel)
            for (particle in effects.particles) {
                val px = particle.x * w
                val py = particle.y * h
                val radius = particle.radiusFraction * w
                val pColor = when (particle.kind) {
                    CarParticleKind.NITRO_FLAME -> {
                        if (particle.colorSlot == 1) colorScheme.tertiary else colorScheme.primary
                    }
                    CarParticleKind.CONFETTI -> confettiColors[particle.colorSlot % confettiColors.size]
                    CarParticleKind.GRAVEL_SPARK -> colorScheme.error
                }
                drawCircle(
                    color = pColor.copy(alpha = particle.alpha),
                    radius = radius,
                    center = Offset(px, py)
                )
            }

            // 7. Player Car Vector Geometry with Chassis Bank/Tilt
            val carX = HighwayPerspective.projectLaneX(gameState.visualLaneX, 0f, w)
            val carY = HighwayPerspective.projectY(0f, h)
            val carWidth = HighwayPerspective.roadHalfWidthAt(0f, w) * 0.44f
            val carHeight = carWidth * 1.48f

            drawPlayerCar(
                style = gameState.carStyle,
                center = Offset(carX, carY),
                carWidth = carWidth,
                carHeight = carHeight,
                tiltDegrees = gameState.chassisTiltDegrees,
                isBraking = gameState.isFocusBrakeActive,
                bodyPrimary = colorScheme.primary,
                bodyAccent = colorScheme.tertiary,
                windshieldColor = colorScheme.primaryContainer,
                taillightColor = colorScheme.error,
                headlightColor = colorScheme.inversePrimary
            )

            // 8. Floating Popups (+100, NITRO!, TOLL +500!, SHIELD -1)
            for (popup in effects.popups) {
                val style = TextStyle(
                    color = (if (popup.isPositive) colorScheme.tertiary else colorScheme.error)
                        .copy(alpha = popup.alpha),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                val measured = textMeasurer.measure(popup.text, style = style)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        x = popup.x * w - measured.size.width / 2f,
                        y = popup.y * h - measured.size.height / 2f
                    )
                )
            }
        }

        // 9. Focus Brake Cool-Toned Vignette Overlay
        if (gameState.isFocusBrakeActive) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        colorScheme.tertiary.copy(alpha = 0.24f)
                    ),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = maxOf(w, h) * 0.65f
                ),
                size = size
            )
        }

        // 10. Brief Gate-Hit Edge Flash
        if (effects.gateFlashAlpha > 0.01f) {
            val flashColor = if (effects.gateFlashIsPositive) colorScheme.primary else colorScheme.error
            drawRect(
                color = flashColor.copy(alpha = effects.gateFlashAlpha),
                size = size
            )
        }
    }
}

private fun DrawScope.drawObstacleRow(
    row: RoadObstacleRow,
    gameState: CarGameState,
    useBengaliNumerals: Boolean,
    textMeasurer: TextMeasurer,
    padSurface: Color,
    glowColor: Color,
    labelColor: Color
) {
    val w = size.width
    val h = size.height
    val p = HighwayPerspective.perspectiveScale(row.zPosition)
    if (p < 0.015f) return

    val y = HighwayPerspective.projectY(row.zPosition, h)
    val roadHW = HighwayPerspective.roadHalfWidthAt(row.zPosition, w)
    val laneWidth = (roadHW * 2f) / 3f
    val padW = laneWidth * 0.86f
    val padH = (24f + 44f * p)
    val alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f) * if (row.resolved) 0.45f else 1f

    if (row.isTollGate) {
        val barLeft = w * 0.5f - roadHW
        val barTop = y - padH * 1.15f
        drawRoundRect(
            color = glowColor.copy(alpha = alpha * 0.26f),
            topLeft = Offset(barLeft - 4f, barTop - 4f),
            size = Size(roadHW * 2f + 8f, padH + 8f),
            cornerRadius = CornerRadius(14f * p + 4f, 14f * p + 4f)
        )
        drawRoundRect(
            color = padSurface.copy(alpha = alpha),
            topLeft = Offset(barLeft, barTop),
            size = Size(roadHW * 2f, padH),
            cornerRadius = CornerRadius(12f * p + 3f, 12f * p + 3f)
        )
        drawRoundRect(
            color = glowColor.copy(alpha = alpha),
            topLeft = Offset(barLeft, barTop),
            size = Size(roadHW * 2f, padH),
            cornerRadius = CornerRadius(12f * p + 3f, 12f * p + 3f),
            style = Stroke(width = (2f + 3f * p))
        )

        val tollText = CarNumberFormatter.formatForTier(
            row.options.firstOrNull()?.displayLabel ?: "TOLL",
            gameState.tier,
            useBengaliNumerals
        )
        val fontSizeSp = (10f + 10f * p).coerceIn(10f, 22f)
        val measured = textMeasurer.measure(
            text = tollText,
            style = TextStyle(
                color = labelColor.copy(alpha = alpha),
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Black
            )
        )
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                x = w * 0.5f - measured.size.width / 2f,
                y = barTop + (padH - measured.size.height) / 2f
            )
        )
        return
    }

    for (option in row.options) {
        val cx = HighwayPerspective.projectLaneX(option.lane.targetVisualX, row.zPosition, w)
        val left = cx - padW / 2f
        val top = y - padH
        val radius = CornerRadius(10f * p + 4f, 10f * p + 4f)

        drawRoundRect(
            color = glowColor.copy(alpha = alpha * 0.24f),
            topLeft = Offset(left - 3f * p, top - 3f * p),
            size = Size(padW + 6f * p, padH + 6f * p),
            cornerRadius = radius
        )
        drawRoundRect(
            color = padSurface.copy(alpha = alpha * 0.94f),
            topLeft = Offset(left, top),
            size = Size(padW, padH),
            cornerRadius = radius
        )
        drawRoundRect(
            color = glowColor.copy(alpha = alpha),
            topLeft = Offset(left, top),
            size = Size(padW, padH),
            cornerRadius = radius,
            style = Stroke(width = 1.6f + 2.4f * p)
        )

        if (p > 0.08f) {
            val formattedLabel = CarNumberFormatter.formatForTier(
                option.displayLabel,
                gameState.tier,
                useBengaliNumerals
            )
            val baseFontSp = if (formattedLabel.length > 6) 8.5f + 7.5f * p else 10f + 10f * p
            val measured = textMeasurer.measure(
                text = formattedLabel,
                style = TextStyle(
                    color = labelColor.copy(alpha = alpha),
                    fontSize = baseFontSp.coerceIn(9f, 22f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = cx - measured.size.width / 2f,
                    y = top + (padH - measured.size.height) / 2f
                )
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Vector Player Car Geometry (4 Unlockable CarStyles)
// -----------------------------------------------------------------------------

private fun DrawScope.drawPlayerCar(
    style: CarStyle,
    center: Offset,
    carWidth: Float,
    carHeight: Float,
    tiltDegrees: Float,
    isBraking: Boolean,
    bodyPrimary: Color,
    bodyAccent: Color,
    windshieldColor: Color,
    taillightColor: Color,
    headlightColor: Color
) {
    rotate(degrees = tiltDegrees, pivot = center) {
        val left = center.x - carWidth / 2f
        val top = center.y - carHeight / 2f

        // Twin forward headlight beams
        val beamLen = carHeight * 0.95f
        val leftBeam = Path().apply {
            moveTo(left + carWidth * 0.22f, top + 4f)
            lineTo(left - carWidth * 0.15f, top - beamLen)
            lineTo(left + carWidth * 0.45f, top - beamLen)
            close()
        }
        val rightBeam = Path().apply {
            moveTo(left + carWidth * 0.78f, top + 4f)
            lineTo(left + carWidth * 0.55f, top - beamLen)
            lineTo(left + carWidth * 1.15f, top - beamLen)
            close()
        }
        val beamBrush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, headlightColor.copy(alpha = 0.28f)),
            startY = top - beamLen,
            endY = top
        )
        drawPath(leftBeam, brush = beamBrush)
        drawPath(rightBeam, brush = beamBrush)

        // Subtle underbody shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.34f),
            topLeft = Offset(left - carWidth * 0.08f, top + carHeight * 0.08f),
            size = Size(carWidth * 1.16f, carHeight * 0.96f)
        )

        when (style) {
            CarStyle.COMMUTER -> {
                drawRoundRect(
                    color = bodyPrimary,
                    topLeft = Offset(left, top),
                    size = Size(carWidth, carHeight),
                    cornerRadius = CornerRadius(carWidth * 0.30f, carWidth * 0.30f)
                )
                drawRoundRect(
                    color = windshieldColor,
                    topLeft = Offset(left + carWidth * 0.16f, top + carHeight * 0.24f),
                    size = Size(carWidth * 0.68f, carHeight * 0.42f),
                    cornerRadius = CornerRadius(carWidth * 0.16f, carWidth * 0.16f)
                )
            }
            CarStyle.VECTOR_GT -> {
                drawRoundRect(
                    color = bodyPrimary,
                    topLeft = Offset(left, top),
                    size = Size(carWidth, carHeight),
                    cornerRadius = CornerRadius(carWidth * 0.24f, carWidth * 0.36f)
                )
                val stripeW = carWidth * 0.10f
                drawRect(
                    color = bodyAccent,
                    topLeft = Offset(center.x - stripeW * 1.3f, top + 4f),
                    size = Size(stripeW, carHeight - 8f)
                )
                drawRect(
                    color = bodyAccent,
                    topLeft = Offset(center.x + stripeW * 0.3f, top + 4f),
                    size = Size(stripeW, carHeight - 8f)
                )
                drawRoundRect(
                    color = windshieldColor,
                    topLeft = Offset(left + carWidth * 0.18f, top + carHeight * 0.28f),
                    size = Size(carWidth * 0.64f, carHeight * 0.34f),
                    cornerRadius = CornerRadius(carWidth * 0.18f, carWidth * 0.18f)
                )
                drawRoundRect(
                    color = bodyAccent,
                    topLeft = Offset(left - carWidth * 0.06f, top + carHeight * 0.86f),
                    size = Size(carWidth * 1.12f, carHeight * 0.10f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
            CarStyle.HYPERBOLIC_F1 -> {
                val tireW = carWidth * 0.22f
                val tireH = carHeight * 0.24f
                val wheelColor = Color(0xFF1F2329)
                drawRoundRect(wheelColor, Offset(left - tireW * 0.35f, top + carHeight * 0.14f), Size(tireW, tireH), CornerRadius(6f, 6f))
                drawRoundRect(wheelColor, Offset(left + carWidth - tireW * 0.65f, top + carHeight * 0.14f), Size(tireW, tireH), CornerRadius(6f, 6f))
                drawRoundRect(wheelColor, Offset(left - tireW * 0.40f, top + carHeight * 0.66f), Size(tireW * 1.1f, tireH), CornerRadius(6f, 6f))
                drawRoundRect(wheelColor, Offset(left + carWidth - tireW * 0.70f, top + carHeight * 0.66f), Size(tireW * 1.1f, tireH), CornerRadius(6f, 6f))

                val f1Body = Path().apply {
                    moveTo(center.x, top)
                    lineTo(left + carWidth * 0.84f, top + carHeight * 0.55f)
                    lineTo(left + carWidth * 0.72f, top + carHeight * 0.94f)
                    lineTo(left + carWidth * 0.28f, top + carHeight * 0.94f)
                    lineTo(left + carWidth * 0.16f, top + carHeight * 0.55f)
                    close()
                }
                drawPath(f1Body, color = bodyPrimary)

                drawRoundRect(bodyAccent, Offset(left - carWidth * 0.10f, top + carHeight * 0.04f), Size(carWidth * 1.20f, carHeight * 0.08f), CornerRadius(4f, 4f))
                drawRoundRect(bodyAccent, Offset(left - carWidth * 0.08f, top + carHeight * 0.88f), Size(carWidth * 1.16f, carHeight * 0.10f), CornerRadius(4f, 4f))

                drawOval(
                    color = windshieldColor,
                    topLeft = Offset(center.x - carWidth * 0.16f, top + carHeight * 0.38f),
                    size = Size(carWidth * 0.32f, carHeight * 0.26f)
                )
            }
            CarStyle.QUANTUM_CRUISER -> {
                val delta = Path().apply {
                    moveTo(center.x, top - carHeight * 0.04f)
                    lineTo(left + carWidth * 1.08f, top + carHeight * 0.78f)
                    lineTo(left + carWidth * 0.78f, top + carHeight * 0.98f)
                    lineTo(center.x, top + carHeight * 0.84f)
                    lineTo(left + carWidth * 0.22f, top + carHeight * 0.98f)
                    lineTo(left - carWidth * 0.08f, top + carHeight * 0.78f)
                    close()
                }
                drawPath(delta, color = bodyPrimary)
                drawCircle(
                    color = bodyAccent,
                    radius = carWidth * 0.22f,
                    center = Offset(center.x, center.y + carHeight * 0.04f),
                    style = Stroke(width = 4f)
                )
                drawOval(
                    color = windshieldColor,
                    topLeft = Offset(center.x - carWidth * 0.18f, top + carHeight * 0.22f),
                    size = Size(carWidth * 0.36f, carHeight * 0.32f)
                )
            }
        }

        // Twin Taillights (brighten when Focus Brake is active)
        val tailAlpha = if (isBraking) 1.0f else 0.75f
        val tailW = carWidth * 0.20f
        val tailH = carHeight * 0.07f
        val tailY = top + carHeight - tailH - 4f
        drawRoundRect(
            color = taillightColor.copy(alpha = tailAlpha),
            topLeft = Offset(left + carWidth * 0.12f, tailY),
            size = Size(tailW, tailH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = taillightColor.copy(alpha = tailAlpha),
            topLeft = Offset(left + carWidth * 0.68f, tailY),
            size = Size(tailW, tailH),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}

// -----------------------------------------------------------------------------
// End-of-Round Summary Overlay
// -----------------------------------------------------------------------------

@Composable
private fun RoundResultOverlay(
    gameState: CarGameState,
    isBengaliLocale: Boolean,
    useBengaliNumerals: Boolean,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val won = gameState.phase == CarGamePhase.WON
    val title = when {
        won && isBengaliLocale -> "অসাধারণ! রান সম্পূর্ণ"
        won -> "Run Complete!"
        isBengaliLocale -> "শিল্ড শেষ!"
        else -> "Shields Depleted"
    }
    val scoreText = CarNumberFormatter.formatForTier(gameState.score.toString(), gameState.tier, useBengaliNumerals)
    val maxComboText = CarNumberFormatter.formatForTier("x${gameState.maxCombo}", gameState.tier, useBengaliNumerals)
    val distText = CarNumberFormatter.formatForTier("${gameState.distanceMeters.roundToInt()} m", gameState.tier, useBengaliNumerals)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.scrim.copy(alpha = 0.58f)),
        contentAlignment = Alignment.Center
    ) {
        ElevatedCard(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surfaceContainerHigh),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = if (won) colorScheme.primary else colorScheme.error
                )
                Text(
                    text = if (isBengaliLocale) {
                        "স্কোর: $scoreText  •  সর্বোচ্চ কম্বো: $maxComboText  •  দূরত্ব: $distText"
                    } else {
                        "Score: $scoreText  •  Max Combo: $maxComboText  •  Distance: $distText"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onRestart,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBengaliLocale) "আবার খেলো" else "Play Again")
                }
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(if (isBengaliLocale) "অনুশীলনে ফিরে যাও" else "Exit to Practice")
                }
            }
        }
    }
}
