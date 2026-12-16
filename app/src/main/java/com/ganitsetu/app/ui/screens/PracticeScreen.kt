package com.ganitsetu.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.R
import com.ganitsetu.app.data.local.GameStatsEntity
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.repository.SankhyaPopSyncRepository
import com.ganitsetu.app.game.engine.AcademicTier as GameAcademicTier
import com.ganitsetu.app.game.engine.GameCampaignCatalog
import com.ganitsetu.app.game.ui.SankhyaPopPracticeCard
import com.ganitsetu.app.ui.i18n.formatNumberForTier
import com.ganitsetu.app.ui.i18n.shortLabelRes
import com.ganitsetu.app.ui.state.LearningUiState
import com.ganitsetu.app.ui.theme.LocalAppLanguage

@Composable
fun PracticeScreen(
    uiState: LearningUiState,
    sankhyaPopSyncRepository: SankhyaPopSyncRepository,
    useBengaliNumeralsInFoundational: Boolean,
    onSelectTier: (AcademicTier?) -> Unit,
    onLaunchLesson: (courseId: String, lessonId: String) -> Unit,
    onPlaySankhyaPop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val drillCourse = uiState.filteredCourses.firstOrNull() ?: uiState.courses.firstOrNull()
    val drillLesson = drillCourse?.let { uiState.nextLessonForCourse(it) }

    LaunchedEffect(Unit) {
        sankhyaPopSyncRepository.ensureInitialLevelsSeeded()
    }
    val allGameProgress by sankhyaPopSyncRepository.observeAllLevelProgress().collectAsState(initial = emptyList())
    val gameStats by sankhyaPopSyncRepository.observeGameStats().collectAsState(initial = GameStatsEntity())
    val activeDataTier = uiState.selectedTier ?: uiState.activePathCourse?.tier ?: AcademicTier.FOUNDATIONAL
    val activeGameTier = when (activeDataTier) {
        AcademicTier.FOUNDATIONAL -> GameAcademicTier.FOUNDATIONAL
        AcademicTier.HIGH_SCHOOL -> GameAcademicTier.HIGH_SCHOOL
        AcademicTier.UNDERGRADUATE -> GameAcademicTier.UNDERGRADUATE
        AcademicTier.RESEARCH_PHD -> GameAcademicTier.RESEARCH_PHD
    }
    val tierProgress = allGameProgress.filter { it.tier == activeGameTier.name }
    val highestUnlockedNumber = tierProgress
        .filter { it.unlocked }
        .mapNotNull { GameCampaignCatalog.findLevel(it.levelId)?.levelNumber }
        .maxOrNull() ?: 1
    val tierStarsEarned = tierProgress.sumOf { it.starsEarned }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.practice_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.practice_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Tier Filter Chips for Adaptive Drill
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.selectedTier == null,
                        onClick = { onSelectTier(null) },
                        label = { Text(text = stringResource(R.string.tier_all)) },
                    )
                }
                items(AcademicTier.entries) { tier ->
                    FilterChip(
                        selected = uiState.selectedTier == tier,
                        onClick = { onSelectTier(tier) },
                        label = { Text(text = stringResource(id = tier.shortLabelRes())) },
                    )
                }
            }
        }

        // Featured Sankhya Pop (সংখ্যা পপ) Arcade Entry Card
        item {
            SankhyaPopPracticeCard(
                currentLevelNumber = highestUnlockedNumber,
                starsEarned = tierStarsEarned,
                totalPossibleStars = GameCampaignCatalog.LEVELS_PER_TIER * 3,
                currentEloSkill = gameStats.currentEloSkill,
                tier = activeGameTier,
                useBengaliNumeralsInFoundational = useBengaliNumeralsInFoundational,
                formatNumberForTier = { raw, gameTier, useBengali ->
                    val dataTier = when (gameTier) {
                        GameAcademicTier.FOUNDATIONAL -> AcademicTier.FOUNDATIONAL
                        GameAcademicTier.HIGH_SCHOOL -> AcademicTier.HIGH_SCHOOL
                        GameAcademicTier.UNDERGRADUATE -> AcademicTier.UNDERGRADUATE
                        GameAcademicTier.RESEARCH_PHD -> AcademicTier.RESEARCH_PHD
                    }
                    formatNumberForTier(raw, language, dataTier, useBengali)
                },
                onPlayClick = onPlaySankhyaPop,
            )
        }

        // Quick 3-Minute Adaptive Drill Hero Card
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.practice_drill_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(R.string.practice_drill_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(R.string.practice_drill_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                    Button(
                        enabled = drillCourse != null && drillLesson != null,
                        onClick = {
                            if (drillCourse != null && drillLesson != null) {
                                onLaunchLesson(drillCourse.id, drillLesson.id)
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.practice_drill_start))
                    }
                }
            }
        }

        // Misconception Review Spaced-Repetition Queue
        item {
            Text(
                text = stringResource(R.string.practice_misconceptions_heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (uiState.unresolvedMisconceptions.isEmpty()) {
            item {
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.practice_misconceptions_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.practice_misconceptions_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(uiState.unresolvedMisconceptions, key = { it.tag }) { item ->
                val target = uiState.findLessonForMisconception(item.tag)
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = item.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.practice_missed_times, item.count.toString()),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (target != null) {
                            Text(
                                text = "${target.first.title.resolve(language)} · ${target.second.title.resolve(language)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Button(
                                onClick = { onLaunchLesson(target.first.id, target.second.id) },
                            ) {
                                Text(text = stringResource(R.string.practice_review_now))
                            }
                        }
                    }
                }
            }
        }
    }
}
