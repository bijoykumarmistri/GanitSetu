package com.ganitsetu.app.game.car.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.R
import com.ganitsetu.app.data.local.CarGameProgressEntity
import com.ganitsetu.app.data.local.CarGarageEntity
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.game.car.data.CarCampaignCatalog
import com.ganitsetu.app.game.car.data.CarSessionResultEvaluator
import com.ganitsetu.app.game.car.engine.CarGameMode
import com.ganitsetu.app.game.car.engine.CarStyle
import java.util.Locale

/**
 * Material 3 Expressive Lobby & Vehicle Garage for **GatiGanit (গতিগণিত)**.
 *
 * Displays:
 * 1. Interactive Garage Strip with live mini Compose `Canvas` previews for all 4 [CarStyle]s
 * 2. Academic Tier selector (`Foundational`, `High School`, `Undergrad`, `PhD`)
 * 3. Mode tabs: Gate-Runner Campaign (12 levels/tier), Route-Accumulator, and Endless Highway
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarLobbyScreen(
    activeTier: AcademicTier,
    garage: CarGarageEntity,
    progressByModeAndLevel: Map<Pair<CarGameMode, Int>, CarGameProgressEntity>,
    totalStars: Int,
    bestEndlessScore: Int,
    isBengaliLocale: Boolean,
    onTierSelected: (AcademicTier) -> Unit,
    onEquipCar: (CarStyle) -> Unit,
    onLaunchGame: (AcademicTier, CarGameMode, Int) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMode by rememberSaveable { mutableStateOf(CarGameMode.GATE_RUNNER) }
    val unlockedStyles = remember(garage.unlockedCarStyles) {
        CarSessionResultEvaluator.parseUnlockedStyles(garage.unlockedCarStyles)
    }
    val equippedStyle = remember(garage.selectedCarStyle) {
        CarStyle.values().firstOrNull { it.name == garage.selectedCarStyle } ?: CarStyle.COMMUTER
    }
    val colorScheme = MaterialTheme.colorScheme

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.gatiganit_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = stringResource(
                                R.string.gatiganit_lobby_stats_subtitle,
                                totalStars,
                                String.format(Locale.US, "%.1f", garage.totalDistanceKm)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.gatiganit_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 1. Interactive Garage Strip (Live Mini-Canvas Previews)
            Text(
                text = stringResource(R.string.gatiganit_garage_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(CarStyle.values().toList(), key = { it.name }) { style ->
                    val isUnlocked = style in unlockedStyles
                    val isEquipped = style == equippedStyle
                    val req = CarCampaignCatalog.requirementFor(style)
                    GarageCarCard(
                        style = style,
                        isUnlocked = isUnlocked,
                        isEquipped = isEquipped,
                        requiredStars = req.requiredStars,
                        requiredDistanceKm = req.requiredDistanceKm,
                        isBengaliLocale = isBengaliLocale,
                        onClick = { if (isUnlocked) onEquipCar(style) }
                    )
                }
            }

            // 2. Academic Tier Selector synced to activeTier
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AcademicTier.values().toList(), key = { it.name }) { tier ->
                    FilterChip(
                        selected = tier == activeTier,
                        onClick = { onTierSelected(tier) },
                        label = {
                            Text(
                                text = tierLabel(tier),
                                fontWeight = if (tier == activeTier) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }

            // 3. Mode Tabs (Gate-Runner / Route-Accumulator / Endless Highway)
            val modes = CarGameMode.values()
            PrimaryTabRow(selectedTabIndex = modes.indexOf(selectedMode)) {
                modes.forEach { mode ->
                    Tab(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        text = {
                            Text(
                                text = modeTitle(mode),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedMode == mode) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            // 4. Mode Content Pane
            when (selectedMode) {
                CarGameMode.GATE_RUNNER -> {
                    val levels = remember(activeTier, equippedStyle) {
                        CarCampaignCatalog.gateRunnerLevelsForTier(activeTier, equippedStyle)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(levels, key = { it.levelId }) { descriptor ->
                            val progress = progressByModeAndLevel[CarGameMode.GATE_RUNNER to descriptor.levelId]
                            val unlocked = descriptor.levelId == 1 || (progress?.unlocked == true)
                            CampaignStageCard(
                                levelId = descriptor.levelId,
                                stars = progress?.starsEarned ?: 0,
                                highScore = progress?.highScore ?: 0,
                                unlocked = unlocked,
                                onClick = {
                                    if (unlocked) {
                                        onLaunchGame(activeTier, CarGameMode.GATE_RUNNER, descriptor.levelId)
                                    }
                                }
                            )
                        }
                    }
                }
                CarGameMode.ROUTE_ACCUMULATOR -> {
                    val challenges = remember(activeTier, equippedStyle) {
                        CarCampaignCatalog.routeAccumulatorChallengesForTier(activeTier, equippedStyle)
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(challenges, key = { it.levelId }) { challenge ->
                            val progress = progressByModeAndLevel[CarGameMode.ROUTE_ACCUMULATOR to challenge.levelId]
                            RouteChallengeCard(
                                title = if (isBengaliLocale) challenge.title.bn else challenge.title.en,
                                stars = progress?.starsEarned ?: 0,
                                highScore = progress?.highScore ?: 0,
                                onLaunch = {
                                    onLaunchGame(activeTier, CarGameMode.ROUTE_ACCUMULATOR, challenge.levelId)
                                }
                            )
                        }
                    }
                }
                CarGameMode.ENDLESS_HIGHWAY -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        EndlessHighwayCard(
                            bestScore = bestEndlessScore,
                            totalDistanceKm = garage.totalDistanceKm,
                            totalGatesCleared = garage.totalGatesCleared,
                            onStartEndless = {
                                onLaunchGame(activeTier, CarGameMode.ENDLESS_HIGHWAY, 1)
                            }
                        )
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Interactive Garage Strip Card + Live Mini-Canvas Preview
// -----------------------------------------------------------------------------

@Composable
private fun GarageCarCard(
    style: CarStyle,
    isUnlocked: Boolean,
    isEquipped: Boolean,
    requiredStars: Int,
    requiredDistanceKm: Float,
    isBengaliLocale: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val border = if (isEquipped) {
        BorderStroke(2.dp, colorScheme.primary)
    } else {
        BorderStroke(1.dp, colorScheme.outlineVariant)
    }
    val containerColor = when {
        isEquipped -> colorScheme.primaryContainer.copy(alpha = 0.7f)
        isUnlocked -> colorScheme.surfaceContainerHigh
        else -> colorScheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = border,
        modifier = Modifier
            .width(134.dp)
            .clickable(enabled = isUnlocked, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                contentAlignment = Alignment.Center
            ) {
                MiniCarPreviewCanvas(
                    style = style,
                    isUnlocked = isUnlocked,
                    modifier = Modifier.size(width = 56.dp, height = 62.dp)
                )
                if (isEquipped) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = stringResource(R.string.gatiganit_garage_equipped),
                        tint = colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp)
                    )
                } else if (!isUnlocked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.gatiganit_garage_locked),
                        tint = colorScheme.outline,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp)
                    )
                }
            }
            Text(
                text = if (isBengaliLocale) style.displayName.bn else style.displayName.en,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isUnlocked) colorScheme.onSurface else colorScheme.onSurfaceVariant
            )
            Text(
                text = when {
                    isEquipped -> stringResource(R.string.gatiganit_garage_equipped)
                    isUnlocked -> stringResource(R.string.gatiganit_garage_tap_equip)
                    else -> stringResource(
                        R.string.gatiganit_garage_unlock_req,
                        requiredStars,
                        requiredDistanceKm.toInt()
                    )
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isEquipped) colorScheme.primary else colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniCarPreviewCanvas(
    style: CarStyle,
    isUnlocked: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val alpha = if (isUnlocked) 1f else 0.35f
    val bodyPrimary = colorScheme.primary.copy(alpha = alpha)
    val bodyAccent = colorScheme.tertiary.copy(alpha = alpha)
    val windshield = colorScheme.primaryContainer.copy(alpha = alpha)

    Canvas(modifier = modifier) {
        val w = size.width * 0.68f
        val h = size.height * 0.86f
        val left = (size.width - w) / 2f
        val top = (size.height - h) / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f

        when (style) {
            CarStyle.COMMUTER -> {
                drawRoundRect(bodyPrimary, Offset(left, top), Size(w, h), CornerRadius(w * 0.30f, w * 0.30f))
                drawRoundRect(windshield, Offset(left + w * 0.16f, top + h * 0.24f), Size(w * 0.68f, h * 0.42f), CornerRadius(w * 0.16f, w * 0.16f))
            }
            CarStyle.VECTOR_GT -> {
                drawRoundRect(bodyPrimary, Offset(left, top), Size(w, h), CornerRadius(w * 0.24f, w * 0.36f))
                val sw = w * 0.10f
                drawRect(bodyAccent, Offset(cx - sw * 1.3f, top + 2f), Size(sw, h - 4f))
                drawRect(bodyAccent, Offset(cx + sw * 0.3f, top + 2f), Size(sw, h - 4f))
                drawRoundRect(windshield, Offset(left + w * 0.18f, top + h * 0.28f), Size(w * 0.64f, h * 0.34f), CornerRadius(w * 0.18f, w * 0.18f))
                drawRoundRect(bodyAccent, Offset(left - w * 0.06f, top + h * 0.86f), Size(w * 1.12f, h * 0.10f), CornerRadius(4f, 4f))
            }
            CarStyle.HYPERBOLIC_F1 -> {
                val wheel = Color(0xFF1F2329).copy(alpha = alpha)
                val tw = w * 0.24f
                val th = h * 0.24f
                drawRoundRect(wheel, Offset(left - tw * 0.35f, top + h * 0.14f), Size(tw, th), CornerRadius(4f, 4f))
                drawRoundRect(wheel, Offset(left + w - tw * 0.65f, top + h * 0.14f), Size(tw, th), CornerRadius(4f, 4f))
                drawRoundRect(wheel, Offset(left - tw * 0.40f, top + h * 0.66f), Size(tw, th), CornerRadius(4f, 4f))
                drawRoundRect(wheel, Offset(left + w - tw * 0.60f, top + h * 0.66f), Size(tw, th), CornerRadius(4f, 4f))
                val body = Path().apply {
                    moveTo(cx, top)
                    lineTo(left + w * 0.84f, top + h * 0.55f)
                    lineTo(left + w * 0.72f, top + h * 0.94f)
                    lineTo(left + w * 0.28f, top + h * 0.94f)
                    lineTo(left + w * 0.16f, top + h * 0.55f)
                    close()
                }
                drawPath(body, bodyPrimary)
                drawRoundRect(bodyAccent, Offset(left - w * 0.08f, top + h * 0.88f), Size(w * 1.16f, h * 0.10f), CornerRadius(3f, 3f))
                drawOval(windshield, Offset(cx - w * 0.16f, top + h * 0.38f), Size(w * 0.32f, h * 0.26f))
            }
            CarStyle.QUANTUM_CRUISER -> {
                val delta = Path().apply {
                    moveTo(cx, top)
                    lineTo(left + w * 1.06f, top + h * 0.78f)
                    lineTo(left + w * 0.76f, top + h * 0.98f)
                    lineTo(cx, top + h * 0.84f)
                    lineTo(left + w * 0.24f, top + h * 0.98f)
                    lineTo(left - w * 0.06f, top + h * 0.78f)
                    close()
                }
                drawPath(delta, bodyPrimary)
                drawCircle(bodyAccent, radius = w * 0.22f, center = Offset(cx, cy + h * 0.04f), style = Stroke(width = 3f))
                drawOval(windshield, Offset(cx - w * 0.18f, top + h * 0.22f), Size(w * 0.36f, h * 0.32f))
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Mode Cards (Gate-Runner Grid, Route-Accumulator List, Endless Highway)
// -----------------------------------------------------------------------------

@Composable
private fun CampaignStageCard(
    levelId: Int,
    stars: Int,
    highScore: Int,
    unlocked: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (unlocked) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = unlocked, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!unlocked) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colorScheme.outline,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Text(
                    text = "$levelId",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = colorScheme.primary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (i in 1..3) {
                    Icon(
                        imageVector = if (i <= stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = null,
                        tint = if (i <= stars) colorScheme.tertiary else colorScheme.outlineVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (highScore > 0) {
                Text(
                    text = "$highScore",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RouteChallengeCard(
    title: String,
    stars: Int,
    highScore: Int,
    onLaunch: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.tertiaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = null,
                            tint = colorScheme.onTertiaryContainer
                        )
                    }
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row {
                            for (i in 1..3) {
                                Icon(
                                    imageVector = if (i <= stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = null,
                                    tint = if (i <= stars) colorScheme.tertiary else colorScheme.outlineVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        if (highScore > 0) {
                            Text(
                                text = stringResource(R.string.gatiganit_best_score_short, highScore),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Button(
                onClick = onLaunch,
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.gatiganit_play))
            }
        }
    }
}

@Composable
private fun EndlessHighwayCard(
    bestScore: Int,
    totalDistanceKm: Float,
    totalGatesCleared: Int,
    onStartEndless: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    ElevatedCard(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = stringResource(R.string.gatiganit_mode_endless),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = stringResource(R.string.gatiganit_endless_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatChip(stringResource(R.string.gatiganit_stat_best_score), "$bestScore")
                StatChip(
                    stringResource(R.string.gatiganit_stat_distance),
                    "${String.format(Locale.US, "%.1f", totalDistanceKm)} km"
                )
                StatChip(stringResource(R.string.gatiganit_stat_gates), "$totalGatesCleared")
            }
            Button(
                onClick = onStartEndless,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.DirectionsCar, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.gatiganit_start_endless))
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(colorScheme.surface.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun tierLabel(tier: AcademicTier): String = when (tier) {
    AcademicTier.FOUNDATIONAL -> stringResource(R.string.gatiganit_tier_foundational)
    AcademicTier.HIGH_SCHOOL -> stringResource(R.string.gatiganit_tier_high_school)
    AcademicTier.UNDERGRADUATE -> stringResource(R.string.gatiganit_tier_undergrad)
    AcademicTier.RESEARCH_PHD -> stringResource(R.string.gatiganit_tier_phd)
}

@Composable
private fun modeTitle(mode: CarGameMode): String = when (mode) {
    CarGameMode.GATE_RUNNER -> stringResource(R.string.gatiganit_mode_gate_runner)
    CarGameMode.ROUTE_ACCUMULATOR -> stringResource(R.string.gatiganit_mode_route_accumulator)
    CarGameMode.ENDLESS_HIGHWAY -> stringResource(R.string.gatiganit_mode_endless)
}
