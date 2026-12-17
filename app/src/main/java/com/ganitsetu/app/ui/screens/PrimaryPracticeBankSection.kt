package com.ganitsetu.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.R
import com.ganitsetu.app.data.generator.PrimaryDifficulty
import com.ganitsetu.app.data.generator.PrimarySkillDomain
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.ui.i18n.formatIntForTier
import com.ganitsetu.app.ui.theme.LocalAppLanguage
import com.ganitsetu.app.ui.theme.LocalUseBengaliNumerals

/**
 * Material 3 Expressive "Primary Skill Practice Bank" (প্রাথমিক অনুশীলন ভাণ্ডার) card
 * for `PracticeScreen`. Lets students or teachers pick a topic (or Mixed Primary Drill),
 * Class 1–2 / Class 3 / Class 4–5 difficulty, and a 10- or 20-question freshly seeded set.
 */
@Composable
fun PrimaryPracticeBankSection(
    onLaunchPrimaryPracticeBank: (
        domain: PrimarySkillDomain?,
        difficulty: Int,
        questionCount: Int,
        seed: Long,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val useBengaliNumerals = LocalUseBengaliNumerals.current

    var selectedDomainName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDifficulty by rememberSaveable { mutableIntStateOf(PrimaryDifficulty.CLASS_1_2.level) }
    var selectedQuestionCount by rememberSaveable { mutableIntStateOf(10) }

    val selectedDomain = selectedDomainName?.let { name ->
        PrimarySkillDomain.entries.firstOrNull { it.name == name }
    }

    ElevatedCard(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondary,
                ) {
                    Text(
                        text = stringResource(R.string.primary_bank_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = stringResource(R.string.primary_bank_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )

            Text(
                text = stringResource(R.string.primary_bank_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.86f),
            )

            // Topic selector (Mixed Primary Drill + 6 domains)
            Text(
                text = stringResource(R.string.primary_bank_pick_topic),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedDomain == null,
                        onClick = { selectedDomainName = null },
                        label = { Text(text = stringResource(R.string.primary_bank_mixed_drill)) },
                    )
                }
                items(PrimarySkillDomain.entries) { domain ->
                    FilterChip(
                        selected = selectedDomain == domain,
                        onClick = { selectedDomainName = domain.name },
                        label = { Text(text = domain.displayTitle.resolve(language)) },
                    )
                }
            }

            // Difficulty selector (Class 1–2, Class 3, Class 4–5)
            Text(
                text = stringResource(R.string.primary_bank_pick_class),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PrimaryDifficulty.entries.forEach { diff ->
                    FilterChip(
                        selected = selectedDifficulty == diff.level,
                        onClick = { selectedDifficulty = diff.level },
                        label = { Text(text = diff.label.resolve(language)) },
                    )
                }
            }

            // Set size selector (10 or 20 questions)
            Text(
                text = stringResource(R.string.primary_bank_pick_count),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 20).forEach { count ->
                    val formattedCount = formatIntForTier(
                        value = count,
                        language = language,
                        tier = AcademicTier.FOUNDATIONAL,
                        useBengaliNumerals = useBengaliNumerals,
                    )
                    FilterChip(
                        selected = selectedQuestionCount == count,
                        onClick = { selectedQuestionCount = count },
                        label = {
                            Text(text = stringResource(R.string.primary_bank_questions_count, formattedCount))
                        },
                    )
                }
            }

            Button(
                onClick = {
                    val freshSeed = System.currentTimeMillis()
                    onLaunchPrimaryPracticeBank(
                        selectedDomain,
                        selectedDifficulty,
                        selectedQuestionCount,
                        freshSeed,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                val formattedCount = formatIntForTier(
                    value = selectedQuestionCount,
                    language = language,
                    tier = AcademicTier.FOUNDATIONAL,
                    useBengaliNumerals = useBengaliNumerals,
                )
                Text(text = stringResource(R.string.primary_bank_start_cta, formattedCount))
            }
        }
    }
}
