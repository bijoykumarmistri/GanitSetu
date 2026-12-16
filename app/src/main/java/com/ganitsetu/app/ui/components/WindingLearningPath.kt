package com.ganitsetu.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.R
import com.ganitsetu.app.ui.i18n.formatIntForTier
import com.ganitsetu.app.ui.state.PathLessonItem
import com.ganitsetu.app.ui.state.PathNodeState
import com.ganitsetu.app.ui.theme.LocalAppLanguage
import com.ganitsetu.app.ui.theme.LocalUseBengaliNumerals

@Composable
fun WindingLearningPath(
    items: List<PathLessonItem>,
    onLessonClick: (courseId: String, lessonId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val useBengaliNumerals = LocalUseBengaliNumerals.current
    val connectorColor = MaterialTheme.colorScheme.outlineVariant

    val pulseTransition = rememberInfiniteTransition(label = "active_node_pulse")
    val activeScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "active_node_scale",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { index, item ->
            val alignLeft = index % 2 == 0
            val lessonTitle = item.lesson.title.resolve(language)
            val moduleTitle = item.moduleTitle.resolve(language)
            val moduleIndexText = formatIntForTier(
                item.moduleOrderIndex + 1,
                language,
                item.courseTier,
                useBengaliNumerals,
            )
            val stateLabel = when (item.state) {
                PathNodeState.MASTERED -> stringResource(R.string.node_state_mastered)
                PathNodeState.ACTIVE -> stringResource(R.string.node_state_active)
                PathNodeState.LOCKED -> stringResource(R.string.node_state_locked)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = if (alignLeft) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = when (item.state) {
                        PathNodeState.MASTERED -> MaterialTheme.colorScheme.secondaryContainer
                        PathNodeState.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
                        PathNodeState.LOCKED -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .graphicsLayer {
                            if (item.state == PathNodeState.ACTIVE) {
                                scaleX = activeScale
                                scaleY = activeScale
                            }
                        }
                        .semantics {
                            contentDescription = "$lessonTitle, $stateLabel"
                        }
                        .clickable(
                            enabled = item.state != PathNodeState.LOCKED,
                            role = Role.Button,
                            onClick = { onLessonClick(item.courseId, item.lesson.id) },
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = when (item.state) {
                                PathNodeState.MASTERED -> MaterialTheme.colorScheme.secondary
                                PathNodeState.ACTIVE -> MaterialTheme.colorScheme.primary
                                PathNodeState.LOCKED -> MaterialTheme.colorScheme.outlineVariant
                            },
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when (item.state) {
                                        PathNodeState.MASTERED -> Icons.Filled.Check
                                        PathNodeState.ACTIVE -> Icons.Filled.PlayArrow
                                        PathNodeState.LOCKED -> Icons.Filled.Lock
                                    },
                                    contentDescription = stateLabel,
                                    tint = when (item.state) {
                                        PathNodeState.MASTERED -> MaterialTheme.colorScheme.onSecondary
                                        PathNodeState.ACTIVE -> MaterialTheme.colorScheme.onPrimary
                                        PathNodeState.LOCKED -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${stringResource(R.string.module_number_label, moduleIndexText)} · $moduleTitle",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = lessonTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stateLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (index < items.lastIndex) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                ) {
                    val startX = if (alignLeft) size.width * 0.28f else size.width * 0.72f
                    val endX = if (alignLeft) size.width * 0.72f else size.width * 0.28f
                    val midY = size.height / 2f
                    val path = Path().apply {
                        moveTo(startX, 0f)
                        cubicTo(startX, midY, endX, midY, endX, size.height)
                    }
                    drawPath(
                        path = path,
                        color = connectorColor,
                        style = Stroke(
                            width = 6f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f),
                        ),
                    )
                    drawCircle(
                        color = connectorColor,
                        radius = 5f,
                        center = Offset((startX + endX) / 2f, midY),
                    )
                }
            }
        }
    }
}
