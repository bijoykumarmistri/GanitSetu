package com.ganitsetu.app.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.R
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.ui.components.MasteryRing
import com.ganitsetu.app.ui.components.WindingLearningPath
import com.ganitsetu.app.ui.i18n.formatIntForTier
import com.ganitsetu.app.ui.i18n.shortLabelRes
import com.ganitsetu.app.ui.state.LearningUiState
import com.ganitsetu.app.ui.theme.LocalAppLanguage
import com.ganitsetu.app.ui.theme.LocalUseBengaliNumerals

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LearnScreen(
    uiState: LearningUiState,
    onSelectTier: (AcademicTier?) -> Unit,
    onSelectCourseForPath: (String) -> Unit,
    onCourseClick: (String) -> Unit,
    onLessonClick: (courseId: String, lessonId: String) -> Unit,
    onToggleLanguage: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val useBengaliNumerals = LocalUseBengaliNumerals.current
    val resumeCourse = uiState.lastActiveCourse
    val activePathCourse = uiState.activePathCourse
    val switchCd = stringResource(R.string.language_switch_cd)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.learn_greeting),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AssistChip(
                        onClick = onToggleLanguage,
                        label = { Text(text = language.shortBadge) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.semantics { contentDescription = switchCd },
                    )

                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.streak_days_short, uiState.streakDays.toString()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }

                    MasteryRing(
                        progress = uiState.overallMasteryFraction,
                        totalXp = uiState.totalXp,
                        ringSize = 48.dp,
                        strokeWidth = 5.dp,
                    )
                }
            }
        }

        if (resumeCourse != null) {
            item {
                val nextLesson = uiState.nextLessonForCourse(resumeCourse)
                val minutesText = formatIntForTier(
                    resumeCourse.estimatedMinutes,
                    language,
                    resumeCourse.tier,
                    useBengaliNumerals,
                )
                with(sharedTransitionScope) {
                    ElevatedCard(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .sharedBounds(
                                sharedContentState = rememberSharedContentState(
                                    key = "course_card_${resumeCourse.id}",
                                ),
                                animatedVisibilityScope = animatedVisibilityScope,
                            ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.learn_resume_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "${stringResource(R.string.minutes_short, minutesText)} · ${resumeCourse.domain.resolve(language)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }

                            Text(
                                text = resumeCourse.title.resolve(language),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = resumeCourse.subtitle.resolve(language),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Button(
                                    onClick = {
                                        if (nextLesson != null) {
                                            onLessonClick(resumeCourse.id, nextLesson.id)
                                        } else {
                                            onCourseClick(resumeCourse.id)
                                        }
                                    },
                                ) {
                                    Text(text = stringResource(R.string.learn_continue_lesson))
                                }
                                OutlinedButton(onClick = { onCourseClick(resumeCourse.id) }) {
                                    Text(text = stringResource(R.string.learn_view_syllabus))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tier Filter Chips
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

        // Course Switcher Chips within Tier (if > 1 course)
        if (uiState.filteredCourses.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.filteredCourses, key = { it.id }) { course ->
                        FilterChip(
                            selected = activePathCourse?.id == course.id,
                            onClick = { onSelectCourseForPath(course.id) },
                            label = { Text(text = course.title.resolve(language)) },
                        )
                    }
                }
            }
        }

        // Winding Learning Path
        item {
            if (activePathCourse == null) {
                Text(
                    text = stringResource(R.string.learn_no_courses_in_tier),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${stringResource(R.string.learn_path_header)} · ${activePathCourse.title.resolve(language)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    WindingLearningPath(
                        items = uiState.buildWindingPathItems(activePathCourse),
                        onLessonClick = onLessonClick,
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
