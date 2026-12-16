package com.ganitsetu.app.ui.screens.lesson

import androidx.annotation.StringRes
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.LessonStep
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.model.VisualExplanation

sealed interface StepFeedbackSheet {
    data class Correct(
        @StringRes val titleRes: Int,
        val explanation: LocalizedText? = null,
        @StringRes val explanationRes: Int? = null,
        val formatArg: String? = null,
    ) : StepFeedbackSheet

    data class Misconception(
        val tag: String?,
        val explanation: VisualExplanation? = null,
        @StringRes val fallbackTitleRes: Int? = null,
        @StringRes val fallbackBodyRes: Int? = null,
        val fallbackCueParam: String? = null,
        val fallbackCueValue: String? = null,
        val queuedMasteryCheck: Boolean = false,
    ) : StepFeedbackSheet
}

data class LessonCompletionSummary(
    val accuracy: Float,
    val misconceptionsCleared: Int,
    val xpEarned: Int,
    val updatedStreakDays: Int,
)

data class LessonUiState(
    val courseId: String = "",
    val courseTitle: LocalizedText = LocalizedText.EMPTY,
    val courseTier: AcademicTier = AcademicTier.FOUNDATIONAL,
    val lessonId: String = "",
    val lessonTitle: LocalizedText = LocalizedText.EMPTY,
    val stepQueue: List<LessonStep> = emptyList(),
    val currentStepIndex: Int = 0,
    val selectedOptionId: String? = null,
    val numericInputText: String = "",
    val widgetParams: Map<String, Double> = emptyMap(),
    val isHintExpanded: Boolean = false,
    val revealedHintCount: Int = 1,
    val activeFeedback: StepFeedbackSheet? = null,
    val isCurrentStepAnsweredCorrectly: Boolean = false,
    val totalSubmissions: Int = 0,
    val correctSubmissions: Int = 0,
    val misconceptionsCleared: Int = 0,
    val queuedMasteryCheckIds: Set<String> = emptySet(),
    val completionSummary: LessonCompletionSummary? = null,
) {
    val currentStep: LessonStep?
        get() = stepQueue.getOrNull(currentStepIndex)

    val progressFraction: Float
        get() = if (stepQueue.isEmpty()) {
            0f
        } else if (completionSummary != null) {
            1f
        } else {
            ((currentStepIndex + 1).toFloat() / stepQueue.size.toFloat()).coerceIn(0f, 1f)
        }

    val isCompleted: Boolean
        get() = completionSummary != null
}
