package com.ganitsetu.app.game.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.R
import com.ganitsetu.app.data.local.GameLevelProgressEntity
import com.ganitsetu.app.data.local.GameStatsEntity
import com.ganitsetu.app.game.engine.AcademicTier
import com.ganitsetu.app.game.engine.CampaignLevelSpec
import com.ganitsetu.app.game.engine.GameCampaignCatalog
import com.ganitsetu.app.game.engine.GameMode

/**
 * Material 3 Expressive Lobby for **Sankhya Pop (সংখ্যা পপ)**:
 * - Tier selector synced to the learner's active tier
 * - 60-Second Blitz speed-drill toggle
 * - Endless Adaptive Arcade card scaled by `currentEloSkill`
 * - 12-level star-rated Campaign grid per tier (48 levels total)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameLobbyScreen(
    activeUserTier: AcademicTier,
    levelProgressById: Map<Int, GameLevelProgressEntity>,
    gameStats: GameStatsEntity,
    useBengaliNumeralsInFoundational: Boolean = false,
    isBengaliLocale: Boolean = false,
    formatNumberForTier: (String, AcademicTier, Boolean) -> String = ::formatBubbleLabelForTier,
    onBackClick: () -> Unit,
    onLaunchLevel: (tier: AcademicTier, levelId: Int, mode: GameMode, isBlitz: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTier by rememberSaveable { mutableStateOf(activeUserTier) }
    var blitzEnabled by rememberSaveable { mutableStateOf(false) }

    val tierLevels = remember(selectedTier) { GameCampaignCatalog.levelsForTier(selectedTier) }
    val endlessSpec = remember(selectedTier, gameStats.currentEloSkill) {
        GameCampaignCatalog.adaptiveEndlessFor(selectedTier, gameStats.currentEloSkill)
    }
    val starsInTier = tierLevels.sumOf { levelProgressById[it.levelId]?.starsEarned ?: 0 }
    val maxTierStars = GameCampaignCatalog.LEVELS_PER_TIER * 3

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.sankhya_pop_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = stringResource(R.string.sankhya_pop_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.sankhya_pop_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Tier Selector
            item(span = { GridItemSpan(maxLineSpan) }) {
                val tiers = AcademicTier.values()
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tiers.forEachIndexed { index, tier ->
                        SegmentedButton(
                            selected = selectedTier == tier,
                            onClick = { selectedTier = tier },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tiers.size),
                            label = {
                                Text(
                                    text = tierShortLabel(tier),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            }

            // 2. 60-Second Blitz Mode Toggle
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (blitzEnabled) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        1.dp,
                        if (blitzEnabled) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = if (blitzEnabled) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.sankhya_pop_blitz_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = stringResource(R.string.sankhya_pop_blitz_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = blitzEnabled,
                            onCheckedChange = { blitzEnabled = it }
                        )
                    }
                }
            }

            // 3. Endless Adaptive Arcade Hero Card
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 3.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AllInclusive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.sankhya_pop_endless_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Text(
                                    text = "Elo ${formatNumberForTier(gameStats.currentEloSkill.toString(), selectedTier, useBengaliNumeralsInFoundational)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = stringResource(
                                R.string.sankhya_pop_endless_desc,
                                if (isBengaliLocale) endlessSpec.skillBandLabelBn else endlessSpec.skillBandLabelEn
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.sankhya_pop_stats_line,
                                    gameStats.totalPops,
                                    gameStats.maxCombo
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Button(
                                onClick = {
                                    onLaunchLevel(selectedTier, 0, GameMode.ENDLESS, blitzEnabled)
                                }
                            ) {
                                Icon(
                                    imageVector = if (blitzEnabled) Icons.Rounded.Bolt else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.sankhya_pop_play_endless))
                            }
                        }
                    }
                }
            }

            // 4. Campaign Section Header
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sankhya_pop_campaign_header),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    FilterChip(
                        selected = true,
                        onClick = {},
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                "${formatNumberForTier(starsInTier.toString(), selectedTier, useBengaliNumeralsInFoundational)} / ${formatNumberForTier(maxTierStars.toString(), selectedTier, useBengaliNumeralsInFoundational)}"
                            )
                        }
                    )
                }
            }

            // 5. 12-Level Star-Rated Campaign Grid
            items(tierLevels, key = { it.levelId }) { spec ->
                val progress = levelProgressById[spec.levelId]
                val isUnlocked = (progress?.unlocked == true) || spec.levelNumber == 1
                val stars = progress?.starsEarned ?: 0
                CampaignLevelTile(
                    spec = spec,
                    isUnlocked = isUnlocked,
                    stars = stars,
                    isBengaliLocale = isBengaliLocale,
                    levelNumFormatted = formatNumberForTier(
                        spec.levelNumber.toString(),
                        selectedTier,
                        useBengaliNumeralsInFoundational
                    ),
                    onClick = {
                        if (isUnlocked) {
                            onLaunchLevel(selectedTier, spec.levelId, GameMode.CLASSIC, blitzEnabled)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CampaignLevelTile(
    spec: CampaignLevelSpec,
    isUnlocked: Boolean,
    stars: Int,
    isBengaliLocale: Boolean,
    levelNumFormatted: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isUnlocked, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = when {
            !isUnlocked -> colorScheme.surfaceContainerLowest
            stars == 3 -> colorScheme.secondaryContainer
            else -> colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            1.dp,
            if (isUnlocked) colorScheme.outlineVariant else colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!isUnlocked) {
                Box(
                    modifier = Modifier.size(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Text(
                    text = levelNumFormatted,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = colorScheme.primary
                )
            }

            Text(
                text = if (isBengaliLocale) spec.titleBn else spec.titleEn,
                style = MaterialTheme.typography.labelSmall,
                color = if (isUnlocked) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (s in 1..3) {
                    Icon(
                        imageVector = if (s <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = null,
                        tint = if (s <= stars) colorScheme.tertiary else colorScheme.outlineVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun tierShortLabel(tier: AcademicTier): String = when (tier) {
    AcademicTier.FOUNDATIONAL -> stringResource(R.string.sankhya_pop_tier_foundational)
    AcademicTier.HIGH_SCHOOL -> stringResource(R.string.sankhya_pop_tier_high_school)
    AcademicTier.UNDERGRADUATE -> stringResource(R.string.sankhya_pop_tier_undergrad)
    AcademicTier.RESEARCH_PHD -> stringResource(R.string.sankhya_pop_tier_phd)
}
