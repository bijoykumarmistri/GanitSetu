package com.ganitsetu.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.R
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.ui.i18n.shortLabelRes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TierMasteryRadarChart(
    masteryByTier: Map<AcademicTier, Float>,
    modifier: Modifier = Modifier,
) {
    val tiers = AcademicTier.entries
    val labels = tiers.map { stringResource(id = it.shortLabelRes()) }
    val primary = MaterialTheme.colorScheme.primary
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    val summaryCd = tiers.zip(labels).joinToString(", ") { (tier, label) ->
        val pct = ((masteryByTier[tier] ?: 0f) * 100f).roundToInt()
        "$label $pct%"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = summaryCd },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = min(size.width, size.height) * 0.40f
            val count = tiers.size

            listOf(0.33f, 0.66f, 1f).forEach { ring ->
                val ringPath = Path()
                for (i in 0 until count) {
                    val angle = -PI / 2.0 + (2.0 * PI * i / count)
                    val pt = Offset(
                        x = center.x + (cos(angle) * radius * ring).toFloat(),
                        y = center.y + (sin(angle) * radius * ring).toFloat(),
                    )
                    if (i == 0) ringPath.moveTo(pt.x, pt.y) else ringPath.lineTo(pt.x, pt.y)
                }
                ringPath.close()
                drawPath(path = ringPath, color = outlineVariant, style = Stroke(width = 2f))
            }

            for (i in 0 until count) {
                val angle = -PI / 2.0 + (2.0 * PI * i / count)
                drawLine(
                    color = outlineVariant,
                    start = center,
                    end = Offset(
                        x = center.x + (cos(angle) * radius).toFloat(),
                        y = center.y + (sin(angle) * radius).toFloat(),
                    ),
                    strokeWidth = 2f,
                )
            }

            val dataPath = Path()
            tiers.forEachIndexed { i, tier ->
                val frac = (masteryByTier[tier] ?: 0f).coerceIn(0.08f, 1f)
                val angle = -PI / 2.0 + (2.0 * PI * i / count)
                val pt = Offset(
                    x = center.x + (cos(angle) * radius * frac).toFloat(),
                    y = center.y + (sin(angle) * radius * frac).toFloat(),
                )
                if (i == 0) dataPath.moveTo(pt.x, pt.y) else dataPath.lineTo(pt.x, pt.y)
            }
            dataPath.close()
            drawPath(path = dataPath, color = primary.copy(alpha = 0.25f))
            drawPath(path = dataPath, color = primary, style = Stroke(width = 5f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            tiers.zip(labels).forEach { (tier, label) ->
                val pct = ((masteryByTier[tier] ?: 0f) * 100f).roundToInt()
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.percent_value, pct.toString()),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
fun DomainMasteryBarChart(
    masteryByDomain: Map<String, Float>,
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    if (masteryByDomain.isEmpty()) {
        Text(
            text = stringResource(R.string.profile_no_domain_data),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        masteryByDomain.entries.forEach { (domain, fraction) ->
            val pct = (fraction * 100f).roundToInt()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$domain $pct%"
                    },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = domain,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.percent_value, pct.toString()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .padding(vertical = 1.dp),
                ) {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = trackColor,
                        size = size,
                        cornerRadius = corner,
                    )
                    val filledWidth = (size.width * fraction.coerceIn(0f, 1f)).coerceAtLeast(
                        if (fraction > 0f) size.height else 0f,
                    )
                    if (filledWidth > 0f) {
                        drawRoundRect(
                            color = barColor,
                            size = Size(filledWidth, size.height),
                            cornerRadius = corner,
                        )
                    }
                }
            }
        }
    }
}
