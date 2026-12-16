package com.ganitsetu.app.game.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset as ComposeOffset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ganitsetu.app.R
import com.ganitsetu.app.game.engine.AcademicTier
import com.ganitsetu.app.game.engine.BubbleContent
import com.ganitsetu.app.game.engine.GameRule
import com.ganitsetu.app.game.engine.GameState
import com.ganitsetu.app.game.engine.MissedMathPair
import com.ganitsetu.app.game.engine.Offset as EngineOffset
import com.ganitsetu.app.game.engine.PowerUpType
import com.ganitsetu.app.game.engine.SessionSyncResult
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen interactive UI for **Sankhya Pop (সংখ্যা পপ)** built with Jetpack Compose Canvas,
 * Material 3 Expressive dynamic theming, and Android 16/17 predictive back pause handling.
 *
 * @param viewModel Game ViewModel managing engine physics, effects, and procedural audio.
 * @param onExitToPractice Callback invoked when the player exits to PracticeScreen.
 * @param useBengaliNumeralsInFoundational Settings toggle for Bengali numerals (০–৯) in Foundational tier.
 * @param isBengaliLocale Whether Bengali HUD labels (e.g. "১০ বানাও") should be displayed.
 * @param hapticsEnabled Settings toggle controlling haptic feedback.
 * @param formatNumberForTier Optional hook to delegate directly to GanitSetu's existing `formatNumberForTier`.
 * @param onMissedMathPair Optional hook to persist [MissedMathPair] into Room `MisconceptionLogEntity`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SankhyaPopScreen(
    viewModel: SankhyaPopViewModel,
    onExitToPractice: () -> Unit,
    useBengaliNumeralsInFoundational: Boolean = false,
    isBengaliLocale: Boolean = false,
    hapticsEnabled: Boolean = true,
    formatNumberForTier: (String, AcademicTier, Boolean) -> String = ::formatBubbleLabelForTier,
    onMissedMathPair: ((MissedMathPair) -> Unit)? = null,
    lastSessionSyncResult: SessionSyncResult? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val colorScheme = MaterialTheme.colorScheme
    val view = LocalView.current
    val textMeasurer = rememberTextMeasurer()

    // Sync Settings toggles and misconception callback
    LaunchedEffect(hapticsEnabled) {
        viewModel.setHapticsEnabled(hapticsEnabled)
    }
    LaunchedEffect(onMissedMathPair) {
        viewModel.onMissedMathPair = onMissedMathPair
    }

    // Collect haptic cues from ViewModel
    LaunchedEffect(viewModel, view) {
        viewModel.hapticCues.collectLatest { cue ->
            performGameHaptic(view, cue)
        }
    }

    // Main 60Hz/120Hz frame loop driven by withFrameNanos
    val primaryBurstArgb = colorScheme.primary.toArgb().toLong() and 0xFFFFFFFFL
    val bonusBurstArgb = colorScheme.tertiary.toArgb().toLong() and 0xFFFFFFFFL
    val tier = uiState.snapshot.academicTier

    LaunchedEffect(uiState.snapshot.gameState, tier, useBengaliNumeralsInFoundational) {
        var lastFrameNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaSec = ((frameNanos - lastFrameNanos) / 1_000_000_000.0).toFloat()
                    viewModel.stepFrame(
                        deltaSeconds = deltaSec,
                        primaryBurstArgb = primaryBurstArgb,
                        bonusBurstArgb = bonusBurstArgb,
                        formatNumber = { num ->
                            formatNumberForTier(num.toString(), tier, useBengaliNumeralsInFoundational)
                        }
                    )
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    // Android 16/17 Predictive Back Handler: pauses physics immediately and opens Pause ModalBottomSheet
    PredictiveBackHandler(
        enabled = uiState.snapshot.gameState == GameState.PLAYING && !uiState.isBlitzExpired && !uiState.isPauseSheetVisible
    ) { progressFlow ->
        viewModel.pauseGame()
        try {
            progressFlow.collect { /* Pause sheet opens immediately for smooth predictive transition */ }
        } catch (_: CancellationException) {
            // Keep paused so user does not lose track of an in-flight shot
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Top Compact HUD Bar
            SankhyaPopHudBar(
                uiState = uiState,
                isBengaliLocale = isBengaliLocale,
                formatNum = { raw ->
                    formatNumberForTier(raw, tier, useBengaliNumeralsInFoundational)
                },
                onToggleMute = viewModel::toggleMute,
                onPauseClick = viewModel::pauseGame
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 2. Main Playfield (fixed aspect ratio centered for phones, tablets & Android 17 foldables)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val config = uiState.config
                val logicalWidth = config.boardWidth
                val logicalHeight = config.cannonPosition.y + config.bubbleRadius * 2.4f
                val targetAspect = logicalWidth / logicalHeight

                val maxW = maxWidth
                val maxH = maxHeight
                val (boardDpW, boardDpH) = if (maxW / maxH > targetAspect) {
                    (maxH * targetAspect) to maxH
                } else {
                    maxW to (maxW / targetAspect)
                }

                Surface(
                    modifier = Modifier
                        .width(boardDpW)
                        .height(boardDpH),
                    shape = RoundedCornerShape(24.dp),
                    color = colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    tonalElevation = 2.dp
                ) {
                    SankhyaPopPlayfieldCanvas(
                        uiState = uiState,
                        viewModel = viewModel,
                        textMeasurer = textMeasurer,
                        formatLabel = { raw ->
                            formatNumberForTier(raw, tier, useBengaliNumeralsInFoundational)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Win / Loss / Blitz-Expiry Overlay Card
                if (uiState.isRoundEnded) {
                    GameEndOverlayCard(
                        isWin = uiState.snapshot.gameState == GameState.WON,
                        isBlitzExpired = uiState.isBlitzExpired,
                        scoreText = formatNumberForTier(
                            uiState.snapshot.score.toString(),
                            tier,
                            useBengaliNumeralsInFoundational
                        ),
                        bestComboText = formatNumberForTier(
                            uiState.bestCombo.coerceAtLeast(1).toString(),
                            tier,
                            useBengaliNumeralsInFoundational
                        ),
                        missedCount = uiState.snapshot.missedMathPairs.size,
                        syncResult = lastSessionSyncResult,
                        isBengaliLocale = isBengaliLocale,
                        onPlayAgain = viewModel::restartGame,
                        onExit = onExitToPractice
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. Bottom Cannon Dock (Next Bubble Swap + Active Indicator + Glowing Power-Up Button)
            SankhyaPopBottomDock(
                uiState = uiState,
                isBengaliLocale = isBengaliLocale,
                formatLabel = { raw ->
                    formatNumberForTier(raw, tier, useBengaliNumeralsInFoundational)
                },
                onSwapClick = viewModel::swapCannonBubble,
                onPowerUpClick = viewModel::activateNextReadyPowerUp
            )
        }
    }

    // Predictive Back / Pause ModalBottomSheet
    if (uiState.isPauseSheetVisible) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::resumeGame,
            sheetState = sheetState,
            containerColor = colorScheme.surfaceContainerHigh
        ) {
            PauseBottomSheetContent(
                isBengaliLocale = isBengaliLocale,
                onResume = viewModel::resumeGame,
                onRestart = viewModel::restartGame,
                onExit = {
                    viewModel.resumeGame()
                    onExitToPractice()
                }
            )
        }
    }
}

// =============================================================================
// 1. Top Compact HUD Bar
// =============================================================================

@Composable
private fun SankhyaPopHudBar(
    uiState: SankhyaPopUiState,
    isBengaliLocale: Boolean,
    formatNum: (String) -> String,
    onToggleMute: () -> Unit,
    onPauseClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val snap = uiState.snapshot

    // Animated color pulse & scale bump when rule changes
    var isRulePulsing by remember { mutableStateOf(false) }
    val ruleScale = remember { Animatable(1f) }
    LaunchedEffect(uiState.ruleChangePulseNonce) {
        if (uiState.ruleChangePulseNonce > 0) {
            isRulePulsing = true
            ruleScale.snapTo(1.12f)
            ruleScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            isRulePulsing = false
        }
    }

    val rulePillColor by animateColorAsState(
        targetValue = if (isRulePulsing) colorScheme.tertiaryContainer else colorScheme.primaryContainer,
        animationSpec = tween(durationMillis = 360),
        label = "RulePillPulseColor"
    )
    val ruleTextColor by animateColorAsState(
        targetValue = if (isRulePulsing) colorScheme.onTertiaryContainer else colorScheme.onPrimaryContainer,
        animationSpec = tween(durationMillis = 360),
        label = "RulePillTextColor"
    )

    // Spring scale bounce on live combo badge
    val comboScale by animateFloatAsState(
        targetValue = if (snap.comboCount >= 2) 1.0f else 0.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ComboBadgeScale"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Target Rule Pill
            Surface(
                modifier = Modifier.scale(ruleScale.value),
                shape = RoundedCornerShape(50),
                color = rulePillColor,
                tonalElevation = 3.dp
            ) {
                Text(
                    text = formatRulePillLabel(snap.currentRule, isBengaliLocale, formatNum),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = ruleTextColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }

            // Right utility actions: Blitz Timer (when active) + Mute + Pause
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.isBlitz) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (uiState.blitzSecondsRemaining <= 10) {
                            colorScheme.errorContainer
                        } else {
                            colorScheme.tertiaryContainer
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = if (uiState.blitzSecondsRemaining <= 10) {
                                    colorScheme.onErrorContainer
                                } else {
                                    colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${formatNum(uiState.blitzSecondsRemaining.toString())}s",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (uiState.blitzSecondsRemaining <= 10) {
                                    colorScheme.onErrorContainer
                                } else {
                                    colorScheme.onTertiaryContainer
                                },
                            )
                        }
                    }
                }
                FilledTonalIconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (uiState.isMuted) "Unmute sound" else "Mute sound",
                        modifier = Modifier.size(20.dp)
                    )
                }
                FilledTonalIconButton(
                    onClick = onPauseClick,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = "Pause game",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Second compact row: Score + Combo Badge + Shots-until-drop dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isBengaliLocale) {
                        "স্কোর ${formatNum(snap.score.toString())}"
                    } else {
                        "Score ${formatNum(snap.score.toString())}"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colorScheme.onSurface
                )

                if (comboScale > 0.05f) {
                    Surface(
                        modifier = Modifier.scale(comboScale),
                        shape = RoundedCornerShape(50),
                        color = colorScheme.tertiary,
                        contentColor = colorScheme.onTertiary
                    ) {
                        Text(
                            text = "x${formatNum(snap.comboCount.coerceAtLeast(2).toString())}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Shots until ceiling drop indicator dots
            val totalDots = uiState.config.shotsPerDrop
            val remainingShots = (totalDots - snap.shotsSinceCeilingDrop).coerceIn(0, totalDots)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isBengaliLocale) "ড্রপ" else "Drop",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
                for (i in 0 until totalDots) {
                    val active = i < remainingShots
                    val dotColor = when {
                        !active -> colorScheme.outlineVariant.copy(alpha = 0.45f)
                        remainingShots <= 1 -> colorScheme.error
                        remainingShots == 2 -> colorScheme.tertiary
                        else -> colorScheme.primary
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

private fun formatRulePillLabel(
    rule: GameRule,
    isBengaliLocale: Boolean,
    formatNum: (String) -> String
): String {
    return when (rule) {
        is GameRule.TargetSum -> {
            val n = formatNum(rule.target.toString())
            if (isBengaliLocale) "$n বানাও" else "Make $n"
        }
        is GameRule.TargetDifference -> {
            val n = formatNum(rule.target.toString())
            if (isBengaliLocale) "পার্থক্য = $n" else "Diff = $n"
        }
        is GameRule.TargetProduct -> {
            val n = formatNum(rule.target.toString())
            if (isBengaliLocale) "গুণফল = $n" else "Product = $n"
        }
        is GameRule.EquivalentMatch -> {
            if (isBengaliLocale) "সমতুল্য মেলাও" else "Match Equivalent"
        }
    }
}

// =============================================================================
// 2. Main Playfield Canvas (Bubbles, Dotted Aim Ray, Particles, Popups)
// =============================================================================

@Composable
private fun SankhyaPopPlayfieldCanvas(
    uiState: SankhyaPopUiState,
    viewModel: SankhyaPopViewModel,
    textMeasurer: TextMeasurer,
    formatLabel: (String) -> String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val config = uiState.config
    val snap = uiState.snapshot
    val effects = uiState.effects

    val logicalWidth = config.boardWidth
    val logicalHeight = config.cannonPosition.y + config.bubbleRadius * 2.4f

    Canvas(
        modifier = modifier.pointerInput(config) {
            detectDragGestures(
                onDragStart = { startOffset ->
                    val scale = size.width / logicalWidth
                    if (scale > 0f) {
                        viewModel.updateAim(EngineOffset(startOffset.x / scale, startOffset.y / scale))
                    }
                },
                onDrag = { change, _ ->
                    change.consume()
                    val scale = size.width / logicalWidth
                    if (scale > 0f) {
                        val pos = change.position
                        viewModel.updateAim(EngineOffset(pos.x / scale, pos.y / scale))
                    }
                },
                onDragEnd = {
                    viewModel.releaseAim()
                },
                onDragCancel = {
                    viewModel.cancelAim()
                }
            )
        }
    ) {
        val scale = min(size.width / logicalWidth, size.height / logicalHeight)
        val offsetX = (size.width - logicalWidth * scale) / 2f
        val offsetY = (size.height - logicalHeight * scale) / 2f

        withTransform({
            translate(
                left = offsetX + effects.shakeOffsetX * scale,
                top = offsetY + effects.shakeOffsetY * scale
            )
        }) {
            val r = config.bubbleRadius * scale
            val ceilingY = viewModel.currentCeilingY() * scale
            val dangerY = config.dangerLineY * scale

            // A. Ceiling drop roof bar
            if (snap.ceilingDropCount > 0) {
                drawRect(
                    color = colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                    topLeft = ComposeOffset(0f, 0f),
                    size = androidx.compose.ui.geometry.Size(logicalWidth * scale, (ceilingY - r).coerceAtLeast(0f))
                )
            }

            // B. Dashed Danger Line
            drawLine(
                color = colorScheme.error.copy(alpha = 0.55f),
                start = ComposeOffset(8f * scale, dangerY),
                end = ComposeOffset((logicalWidth - 8f) * scale, dangerY),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                cap = StrokeCap.Round
            )

            // C. Aiming Dotted Trajectory Line with wall-bounce reflections
            if (uiState.aimTrajectory.size >= 2 && !uiState.isAimCancelled) {
                drawDottedAimTrajectory(
                    points = uiState.aimTrajectory,
                    scale = scale,
                    dotColor = when (snap.armedPowerUp) {
                        PowerUpType.PRIME_BOMB -> colorScheme.error
                        PowerUpType.FACTOR_RAY -> colorScheme.tertiary
                        else -> colorScheme.primary
                    },
                    bubbleRadiusPx = r
                )
            }

            // D. Grid Bubbles
            for ((coord, content) in snap.grid) {
                val center = viewModel.cellToWorld(coord)
                val (fill, textCol, rim) = bubblePalette(
                    content = content,
                    tier = snap.academicTier,
                    colorScheme = colorScheme
                )
                drawMathBubble(
                    center = ComposeOffset(center.x * scale, center.y * scale),
                    radius = r * 0.96f,
                    label = formatLabel(content.displayLabel),
                    fillColor = fill,
                    textColor = textCol,
                    rimColor = rim,
                    textMeasurer = textMeasurer,
                    glowColor = null
                )
            }

            // E. Falling Bonus Bubbles
            for (fb in snap.fallingBubbles) {
                val (fill, textCol, rim) = bubblePalette(
                    content = fb.content,
                    tier = snap.academicTier,
                    colorScheme = colorScheme
                )
                drawMathBubble(
                    center = ComposeOffset(fb.position.x * scale, fb.position.y * scale),
                    radius = r * 0.92f,
                    label = formatLabel(fb.content.displayLabel),
                    fillColor = fill.copy(alpha = 0.85f),
                    textColor = textCol,
                    rimColor = rim,
                    textMeasurer = textMeasurer,
                    glowColor = colorScheme.tertiary.copy(alpha = 0.4f)
                )
            }

            // F. Active In-Flight Projectile
            snap.activeProjectile?.let { proj ->
                val (fill, textCol, rim) = bubblePalette(
                    content = proj.content,
                    tier = snap.academicTier,
                    colorScheme = colorScheme
                )
                val glow = when (proj.armedPowerUp) {
                    PowerUpType.PRIME_BOMB -> colorScheme.error.copy(alpha = 0.55f)
                    PowerUpType.FACTOR_RAY -> colorScheme.tertiary.copy(alpha = 0.55f)
                    else -> null
                }
                drawMathBubble(
                    center = ComposeOffset(proj.position.x * scale, proj.position.y * scale),
                    radius = r * 0.96f,
                    label = formatLabel(proj.content.displayLabel),
                    fillColor = fill,
                    textColor = textCol,
                    rimColor = rim,
                    textMeasurer = textMeasurer,
                    glowColor = glow
                )
            }

            // G. Cannon Base + Recoil Spring + Seated Active Bubble
            val cannonCenter = ComposeOffset(
                config.cannonPosition.x * scale,
                (config.cannonPosition.y + effects.cannonRecoilOffset) * scale
            )
            val aimRad = uiState.aimAngleRadians ?: (-PI / 2.0).toFloat()
            val barrelLen = r * 1.45f
            val barrelEnd = ComposeOffset(
                cannonCenter.x + cos(aimRad) * barrelLen,
                cannonCenter.y + sin(aimRad) * barrelLen
            )
            drawLine(
                color = colorScheme.outline,
                start = cannonCenter,
                end = barrelEnd,
                strokeWidth = r * 0.45f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = colorScheme.surfaceContainerHighest,
                radius = r * 1.18f,
                center = cannonCenter
            )
            drawCircle(
                color = if (uiState.isAimCancelled) colorScheme.error else colorScheme.outlineVariant,
                radius = r * 1.18f,
                center = cannonCenter,
                style = Stroke(width = 2.dp.toPx())
            )

            if (snap.activeProjectile == null) {
                snap.activeCannonBubble?.let { activeBubble ->
                    val (fill, textCol, rim) = bubblePalette(
                        content = activeBubble,
                        tier = snap.academicTier,
                        colorScheme = colorScheme
                    )
                    val glow = when (snap.armedPowerUp) {
                        PowerUpType.PRIME_BOMB -> colorScheme.error.copy(alpha = 0.6f)
                        PowerUpType.FACTOR_RAY -> colorScheme.tertiary.copy(alpha = 0.6f)
                        else -> null
                    }
                    drawMathBubble(
                        center = cannonCenter,
                        radius = r * 0.96f,
                        label = formatLabel(activeBubble.displayLabel),
                        fillColor = fill,
                        textColor = textCol,
                        rimColor = rim,
                        textMeasurer = textMeasurer,
                        glowColor = glow
                    )
                }
            }

            // H. Pop Particle Bursts
            for (p in effects.particles) {
                drawCircle(
                    color = Color(p.colorArgb).copy(alpha = p.alpha.coerceIn(0f, 1f)),
                    radius = p.radius * scale,
                    center = ComposeOffset(p.x * scale, p.y * scale)
                )
            }

            // I. Floating Score & Drop Bonus Popups
            for (popup in effects.popups) {
                val style = TextStyle(
                    color = (if (popup.isBonus) colorScheme.tertiary else colorScheme.primary)
                        .copy(alpha = popup.alpha.coerceIn(0f, 1f)),
                    fontSize = (if (popup.isBonus) 15f else 13f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                val layout = textMeasurer.measure(popup.text, style)
                val px = (popup.x * scale - layout.size.width / 2f)
                    .coerceIn(4f, (logicalWidth * scale - layout.size.width - 4f).coerceAtLeast(4f))
                val py = (popup.y * scale - layout.size.height / 2f).coerceAtLeast(4f)
                drawText(
                    textLayoutResult = layout,
                    topLeft = ComposeOffset(px, py)
                )
            }
        }
    }
}

private fun DrawScope.drawDottedAimTrajectory(
    points: List<EngineOffset>,
    scale: Float,
    dotColor: Color,
    bubbleRadiusPx: Float
) {
    val dotSpacing = bubbleRadiusPx * 0.68f
    var carry = dotSpacing * 0.8f

    for (i in 0 until points.lastIndex) {
        val p0 = ComposeOffset(points[i].x * scale, points[i].y * scale)
        val p1 = ComposeOffset(points[i + 1].x * scale, points[i + 1].y * scale)
        val dx = p1.x - p0.x
        val dy = p1.y - p0.y
        val segLen = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (segLen < 1e-3f) continue

        var d = carry
        while (d < segLen) {
            val t = d / segLen
            val x = p0.x + dx * t
            val y = p0.y + dy * t
            val alpha = (0.85f - i * 0.22f).coerceIn(0.3f, 0.85f)
            drawCircle(
                color = dotColor.copy(alpha = alpha),
                radius = 3.5.dp.toPx(),
                center = ComposeOffset(x, y)
            )
            d += dotSpacing
        }
        carry = d - segLen
    }

    // Target reticle ring at final impact point
    val end = points.last()
    drawCircle(
        color = dotColor.copy(alpha = 0.55f),
        radius = bubbleRadiusPx * 0.42f,
        center = ComposeOffset(end.x * scale, end.y * scale),
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawMathBubble(
    center: ComposeOffset,
    radius: Float,
    label: String,
    fillColor: Color,
    textColor: Color,
    rimColor: Color,
    textMeasurer: TextMeasurer,
    glowColor: Color?
) {
    if (glowColor != null) {
        drawCircle(
            color = glowColor,
            radius = radius * 1.24f,
            center = center
        )
    }

    // Main tonal fill
    drawCircle(
        color = fillColor,
        radius = radius,
        center = center
    )

    // Soft inner radial specular highlight
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
            center = ComposeOffset(center.x - radius * 0.32f, center.y - radius * 0.32f),
            radius = radius * 0.78f
        ),
        radius = radius,
        center = center
    )

    // Subtle tonal rim
    drawCircle(
        color = rimColor,
        radius = radius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    // Centered high-contrast typography auto-fitted to bubble width
    val baseSp = when {
        label.length <= 2 -> 15f
        label.length <= 4 -> 12.5f
        label.length <= 7 -> 10.2f
        else -> 8.8f
    }
    val textStyle = TextStyle(
        color = textColor,
        fontSize = baseSp.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
    )
    val measured = textMeasurer.measure(label, textStyle)
    drawText(
        textLayoutResult = measured,
        topLeft = ComposeOffset(
            center.x - measured.size.width / 2f,
            center.y - measured.size.height / 2f
        )
    )
}

/**
 * Dynamic Material 3 Expressive tonal palette with subtle dual-coding by parity/category
 * on early levels (Foundational/High School), fading toward uniform tones on Undergrad/PhD.
 */
private fun bubblePalette(
    content: BubbleContent,
    tier: AcademicTier,
    colorScheme: androidx.compose.material3.ColorScheme
): Triple<Color, Color, Color> {
    // Harder tiers fade dual-coding so players rely on mathematical structure rather than color hints
    if (tier == AcademicTier.RESEARCH_PHD) {
        return Triple(
            colorScheme.surfaceContainerHighest,
            colorScheme.onSurface,
            colorScheme.outline.copy(alpha = 0.55f)
        )
    }
    if (tier == AcademicTier.UNDERGRADUATE) {
        val subtleAlt = (abs(content.categoryTag.hashCode()) % 2) == 0
        return if (subtleAlt) {
            Triple(colorScheme.secondaryContainer, colorScheme.onSecondaryContainer, colorScheme.secondary.copy(alpha = 0.4f))
        } else {
            Triple(colorScheme.surfaceContainerHighest, colorScheme.onSurface, colorScheme.outline.copy(alpha = 0.45f))
        }
    }

    // Foundational & High School: subtle tonal dual-coding by parity or category
    val bucket = if (content.numericValue != null) {
        abs(content.numericValue.roundToInt()) % 3
    } else {
        abs(content.categoryTag.hashCode()) % 3
    }
    return when (bucket) {
        0 -> Triple(colorScheme.primaryContainer, colorScheme.onPrimaryContainer, colorScheme.primary.copy(alpha = 0.5f))
        1 -> Triple(colorScheme.secondaryContainer, colorScheme.onSecondaryContainer, colorScheme.secondary.copy(alpha = 0.5f))
        else -> Triple(colorScheme.tertiaryContainer, colorScheme.onTertiaryContainer, colorScheme.tertiary.copy(alpha = 0.5f))
    }
}

// =============================================================================
// 3. Bottom Cannon Dock (Next Bubble Swap + Streak-Charged Power-Up Button)
// =============================================================================

@Composable
private fun SankhyaPopBottomDock(
    uiState: SankhyaPopUiState,
    isBengaliLocale: Boolean,
    formatLabel: (String) -> String,
    onSwapClick: () -> Unit,
    onPowerUpClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val snap = uiState.snapshot

    val readyPowerUp = listOf(
        PowerUpType.PRIME_BOMB,
        PowerUpType.FACTOR_RAY,
        PowerUpType.SIGN_FLIP
    ).firstOrNull { (snap.powerUpInventory[it] ?: 0) > 0 }
    val totalCharges = snap.powerUpInventory.values.sum()
    val streakProgress = (snap.streakEnergy.toFloat() / uiState.config.streakEnergyPerPowerUp.toFloat())
        .coerceIn(0f, 1f)

    // Subtle pulsing glow when a power-up is ready
    val infiniteTransition = rememberInfiniteTransition(label = "PowerUpGlow")
    val glowScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (readyPowerUp != null) 1.07f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PowerUpPulseScale"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainer,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Tap-to-swap Next Bubble Preview
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = snap.gameState == GameState.PLAYING, onClick = onSwapClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = snap.nextCannonBubble?.let { formatLabel(it.displayLabel) } ?: "–",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.onSecondaryContainer,
                        maxLines = 1
                    )
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Swap bubble",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = if (isBengaliLocale) "বদল" else "Swap",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (isBengaliLocale) "পরবর্তী" else "Next",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            // Center hint (cancel status or armed power-up status)
            Text(
                text = when {
                    uiState.isAimCancelled -> if (isBengaliLocale) "বাতিল করতে ছাড়ো" else "Release to cancel"
                    snap.armedPowerUp != null -> powerUpLabel(snap.armedPowerUp, isBengaliLocale)
                    else -> if (isBengaliLocale) "টেনে লক্ষ্য স্থির করো" else "Drag to aim"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (uiState.isAimCancelled) colorScheme.error else colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            // Streak-Charged Power-Up Button
            Box(
                modifier = Modifier
                    .scale(glowScale)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (readyPowerUp != null) colorScheme.tertiaryContainer
                        else colorScheme.surfaceContainerHigh
                    )
                    .clickable(enabled = readyPowerUp != null && snap.gameState == GameState.PLAYING) {
                        onPowerUpClick()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { if (readyPowerUp != null) 1f else streakProgress },
                            modifier = Modifier.size(34.dp),
                            strokeWidth = 3.dp,
                            color = if (readyPowerUp != null) colorScheme.tertiary else colorScheme.primary,
                            trackColor = colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        Icon(
                            imageVector = when (readyPowerUp) {
                                PowerUpType.PRIME_BOMB -> Icons.Rounded.AutoAwesome
                                PowerUpType.SIGN_FLIP -> Icons.Rounded.Exposure
                                PowerUpType.FACTOR_RAY -> Icons.Rounded.Bolt
                                null -> Icons.Rounded.Bolt
                            },
                            contentDescription = "Power-up",
                            tint = if (readyPowerUp != null) colorScheme.onTertiaryContainer else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (readyPowerUp != null) {
                                powerUpLabel(readyPowerUp, isBengaliLocale)
                            } else {
                                if (isBengaliLocale) "পাওয়ার" else "Power"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (readyPowerUp != null) colorScheme.onTertiaryContainer else colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (totalCharges > 0) "x$totalCharges" else "${(streakProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun powerUpLabel(type: PowerUpType, isBengali: Boolean): String = when (type) {
    PowerUpType.PRIME_BOMB -> if (isBengali) "প্রাইম বোমা" else "Prime Bomb"
    PowerUpType.SIGN_FLIP -> if (isBengali) "চিহ্ন বদল" else "Sign Flip"
    PowerUpType.FACTOR_RAY -> if (isBengali) "উৎপাদক রশ্মি" else "Factor Ray"
}

// =============================================================================
// 4. Pause Bottom Sheet & Win/Loss Overlay
// =============================================================================

@Composable
private fun PauseBottomSheetContent(
    isBengaliLocale: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isBengaliLocale) "খেলা বিরতি" else "Game Paused",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = if (isBengaliLocale) {
                "সংখ্যা পপ সাময়িকভাবে থামানো হয়েছে।"
            } else {
                "Sankhya Pop physics are paused."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onResume,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isBengaliLocale) "চালিয়ে যাও" else "Resume")
        }
        FilledTonalButton(
            onClick = onRestart,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isBengaliLocale) "পুনরায় শুরু" else "Restart")
        }
        OutlinedButton(
            onClick = onExit,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isBengaliLocale) "অনুশীলনে ফিরে যাও" else "Exit to Practice")
        }
    }
}

@Composable
private fun GameEndOverlayCard(
    isWin: Boolean,
    isBlitzExpired: Boolean,
    scoreText: String,
    bestComboText: String,
    missedCount: Int,
    syncResult: SessionSyncResult?,
    isBengaliLocale: Boolean,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit
) {
    Surface(
        modifier = Modifier
            .padding(24.dp)
            .fillMaxWidth(0.88f),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = when {
                    isBlitzExpired -> stringResource(R.string.sankhya_pop_blitz_done_title)
                    isWin -> stringResource(R.string.sankhya_pop_won_title)
                    else -> stringResource(R.string.sankhya_pop_lost_title)
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = when {
                    isWin || isBlitzExpired -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.error
                }
            )
            Text(
                text = if (isBengaliLocale) {
                    "স্কোর: $scoreText  •  সর্বোচ্চ কম্বো: x$bestComboText"
                } else {
                    "Score: $scoreText  •  Best Combo: x$bestComboText"
                },
                style = MaterialTheme.typography.titleMedium
            )
            if (syncResult != null) {
                Text(
                    text = stringResource(
                        R.string.sankhya_pop_summary_xp,
                        syncResult.xpAwarded,
                        (syncResult.accuracy * 100f).roundToInt(),
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (syncResult.repeatedMisconceptions.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.sankhya_pop_summary_missed,
                            syncResult.repeatedMisconceptions.size,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            } else if (missedCount > 0) {
                Text(
                    text = if (isBengaliLocale) {
                        "ভুল জোড়া নথিভুক্ত হয়েছে: $missedCount"
                    } else {
                        "Missed math pairs logged: $missedCount"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onPlayAgain,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sankhya_pop_play_again))
            }
            OutlinedButton(
                onClick = onExit,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.sankhya_pop_exit_to_practice))
            }
        }
    }
}

// =============================================================================
// 5. Haptic Feedback Helper (API 26+ Safe)
// =============================================================================

private fun performGameHaptic(view: View, cue: HapticCue) {
    val constant = when (cue) {
        HapticCue.WALL_BOUNCE, HapticCue.SWAP -> HapticFeedbackConstants.CLOCK_TICK
        HapticCue.VALID_POP, HapticCue.POWER_UP -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
        }
        HapticCue.BIG_DROP -> HapticFeedbackConstants.LONG_PRESS
        HapticCue.WRONG_HIT -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
        }
    }
    view.performHapticFeedback(constant)
}
