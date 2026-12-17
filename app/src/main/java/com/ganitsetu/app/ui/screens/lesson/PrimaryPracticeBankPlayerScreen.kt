package com.ganitsetu.app.ui.screens.lesson

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.ganitsetu.app.data.generator.PrimaryQuestionBankEngine
import com.ganitsetu.app.data.generator.PrimarySkillDomain
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.repository.ProgressRepository
import com.ganitsetu.app.ui.theme.LocalUseBengaliNumerals

/**
 * Thin wrapper that generates a deterministic procedural Primary practice [com.ganitsetu.app.data.model.Lesson]
 * via [PrimaryQuestionBankEngine] and delegates playback directly to the existing [LessonPlayerScreen],
 * reusing the exact misconception bottom sheet, Bengali numeral formatting, haptics, and Room
 * `MisconceptionLogEntity` tracking.
 */
@Composable
fun PrimaryPracticeBankPlayerScreen(
    domainName: String?,
    difficulty: Int,
    questionCount: Int,
    seed: Long,
    progressRepository: ProgressRepository,
    hapticsEnabled: Boolean,
    onLeaveSession: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val useBengaliNumerals = LocalUseBengaliNumerals.current
    val domain = remember(domainName) {
        domainName?.let { name -> PrimarySkillDomain.entries.firstOrNull { it.name == name } }
    }
    val generatedLesson = remember(domain, difficulty, questionCount, seed, useBengaliNumerals) {
        PrimaryQuestionBankEngine().generateSessionLesson(
            domain = domain,
            difficulty = difficulty,
            questionCount = questionCount,
            seed = seed,
            useBengaliNumerals = useBengaliNumerals,
        )
    }

    LessonPlayerScreen(
        courseId = "course_primary_skill_practice_bank",
        courseTitle = LocalizedText(
            en = "Primary Skill Practice Bank",
            bn = "প্রাথমিক অনুশীলন ভাণ্ডার",
        ),
        courseTier = AcademicTier.FOUNDATIONAL,
        lesson = generatedLesson,
        progressRepository = progressRepository,
        hapticsEnabled = hapticsEnabled,
        onLeaveLesson = onLeaveSession,
        modifier = modifier,
    )
}
