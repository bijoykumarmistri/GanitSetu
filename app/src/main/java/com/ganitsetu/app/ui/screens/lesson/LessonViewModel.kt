package com.ganitsetu.app.ui.screens.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ganitsetu.app.R
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.ComparisonOperator
import com.ganitsetu.app.data.model.Lesson
import com.ganitsetu.app.data.model.LessonStep
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.repository.ProgressRepository
import com.ganitsetu.app.ui.i18n.normalizeDigitsToAscii
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Bilingual misconception-driven remedial engine:
 * - Resolves feedback via string resources + [LocalizedText] so instant language switches
 *   immediately update open feedback sheets.
 * - Normalizes Bengali numerals (`০–৯`) to ASCII (`0–9`) before validating [LessonStep.NumericInputStep].
 */
class LessonViewModel(
    private val courseId: String,
    private val courseTitle: LocalizedText,
    private val courseTier: AcademicTier,
    private val lesson: Lesson?,
    private val progressRepository: ProgressRepository,
) : ViewModel() {

    private val masteryCheckBank: List<LessonStep.MasteryCheckStep> = lesson?.steps
        ?.filterIsInstance<LessonStep.MasteryCheckStep>()
        .orEmpty()

    private val initialQueue: List<LessonStep> = run {
        val allSteps = lesson?.steps.orEmpty()
        val primarySteps = allSteps.filterNot { it is LessonStep.MasteryCheckStep }
        if (primarySteps.isNotEmpty()) primarySteps else allSteps
    }

    private val _uiState = MutableStateFlow(
        LessonUiState(
            courseId = courseId,
            courseTitle = courseTitle,
            courseTier = courseTier,
            lessonId = lesson?.id.orEmpty(),
            lessonTitle = lesson?.title ?: LocalizedText.plain("Lesson"),
            stepQueue = initialQueue,
            widgetParams = initialParamsFor(initialQueue.firstOrNull()),
        ),
    )
    val uiState: StateFlow<LessonUiState> = _uiState.asStateFlow()

    fun selectOption(optionId: String) {
        _uiState.update { it.copy(selectedOptionId = optionId) }
    }

    fun updateNumericInput(value: String) {
        _uiState.update { it.copy(numericInputText = value) }
    }

    fun updateWidgetParam(key: String, value: Double) {
        _uiState.update { state ->
            state.copy(widgetParams = state.widgetParams + (key to value))
        }
    }

    fun toggleHintExpanded() {
        _uiState.update { it.copy(isHintExpanded = !it.isHintExpanded) }
    }

    fun revealNextHint(maxHints: Int) {
        _uiState.update { state ->
            state.copy(
                isHintExpanded = true,
                revealedHintCount = (state.revealedHintCount + 1).coerceAtMost(maxHints),
            )
        }
    }

    fun dismissFeedbackSheet() {
        _uiState.update { it.copy(activeFeedback = null) }
    }

    fun submitCurrentStep() {
        val state = _uiState.value
        val step = state.currentStep ?: return

        when (step) {
            is LessonStep.ConceptCard -> advanceToNextStep()
            is LessonStep.MultipleChoiceStep -> evaluateMultipleChoice(step, state)
            is LessonStep.NumericInputStep -> evaluateNumericInput(step, state)
            is LessonStep.InteractiveWidgetStep -> evaluateInteractiveWidget(step, state)
            is LessonStep.MasteryCheckStep -> evaluateMasteryCheck(step, state)
        }
    }

    fun continueAfterFeedback() {
        val wasCorrect = _uiState.value.isCurrentStepAnsweredCorrectly
        _uiState.update { it.copy(activeFeedback = null) }
        if (wasCorrect) {
            advanceToNextStep()
        }
    }

    private fun evaluateMultipleChoice(
        step: LessonStep.MultipleChoiceStep,
        state: LessonUiState,
    ) {
        val chosenId = state.selectedOptionId ?: return
        val isCorrect = chosenId == step.correctOptionId

        if (isCorrect) {
            _uiState.update {
                it.copy(
                    totalSubmissions = it.totalSubmissions + 1,
                    correctSubmissions = it.correctSubmissions + 1,
                    isCurrentStepAnsweredCorrectly = true,
                    activeFeedback = StepFeedbackSheet.Correct(
                        titleRes = R.string.lesson_why_this_works,
                        explanation = step.correctExplanation,
                    ),
                )
            }
        } else {
            val chosenOption = step.options.firstOrNull { it.id == chosenId }
            val tag = chosenOption?.misconceptionTag
            val visualExplanation = tag?.let { step.misconceptionExplanations[it] }

            if (tag != null) {
                viewModelScope.launch {
                    progressRepository.recordMisconception(tag)
                }
            }

            val queuedCheck = findMatchingMasteryCheck(tag, state.queuedMasteryCheckIds)
            _uiState.update { current ->
                val updatedQueue = if (queuedCheck != null) {
                    current.stepQueue + queuedCheck
                } else {
                    current.stepQueue
                }
                val updatedQueuedIds = if (queuedCheck != null) {
                    current.queuedMasteryCheckIds + queuedCheck.id
                } else {
                    current.queuedMasteryCheckIds
                }
                current.copy(
                    stepQueue = updatedQueue,
                    queuedMasteryCheckIds = updatedQueuedIds,
                    totalSubmissions = current.totalSubmissions + 1,
                    isCurrentStepAnsweredCorrectly = false,
                    activeFeedback = StepFeedbackSheet.Misconception(
                        tag = tag,
                        explanation = visualExplanation,
                        fallbackTitleRes = R.string.lesson_try_again_title,
                        fallbackBodyRes = R.string.lesson_try_again_body,
                        queuedMasteryCheck = queuedCheck != null,
                    ),
                )
            }
        }
    }

    private fun evaluateNumericInput(
        step: LessonStep.NumericInputStep,
        state: LessonUiState,
    ) {
        val normalized = normalizeDigitsToAscii(state.numericInputText)
        val parsed = normalized.toDoubleOrNull() ?: return
        val isCorrect = abs(parsed - step.expectedValue) <= step.tolerance

        if (isCorrect) {
            val formattedExpected = formatCleanNumber(step.expectedValue)
            _uiState.update {
                it.copy(
                    totalSubmissions = it.totalSubmissions + 1,
                    correctSubmissions = it.correctSubmissions + 1,
                    isCurrentStepAnsweredCorrectly = true,
                    activeFeedback = StepFeedbackSheet.Correct(
                        titleRes = R.string.lesson_exact_match,
                        explanationRes = R.string.lesson_exact_match_body,
                        formatArg = formattedExpected,
                    ),
                )
            }
        } else {
            val firstHint = step.stepByStepHints.firstOrNull()
            _uiState.update {
                it.copy(
                    totalSubmissions = it.totalSubmissions + 1,
                    isCurrentStepAnsweredCorrectly = false,
                    isHintExpanded = true,
                    activeFeedback = StepFeedbackSheet.Misconception(
                        tag = null,
                        explanation = firstHint?.let { hint ->
                            com.ganitsetu.app.data.model.VisualExplanation(
                                title = LocalizedText(
                                    en = "Not quite there yet",
                                    bn = "আরেকটু চেষ্টা করুন",
                                ),
                                explanation = hint,
                            )
                        },
                        fallbackTitleRes = R.string.lesson_not_quite_title,
                        fallbackBodyRes = R.string.lesson_numeric_fallback_hint,
                        queuedMasteryCheck = false,
                    ),
                )
            }
        }
    }

    private fun evaluateInteractiveWidget(
        step: LessonStep.InteractiveWidgetStep,
        state: LessonUiState,
    ) {
        val condition = step.targetCondition
        val actual = state.widgetParams[condition.parameter]
            ?: step.initialParams[condition.parameter]
            ?: 0.0

        val satisfied = when (condition.operator) {
            ComparisonOperator.EQUALS,
            ComparisonOperator.APPROX_EQUALS -> abs(actual - condition.targetValue) <= condition.tolerance
            ComparisonOperator.GREATER_THAN -> actual > condition.targetValue
            ComparisonOperator.GREATER_THAN_OR_EQUAL -> actual >= condition.targetValue
            ComparisonOperator.LESS_THAN -> actual < condition.targetValue
            ComparisonOperator.LESS_THAN_OR_EQUAL -> actual <= condition.targetValue
        }

        if (satisfied) {
            _uiState.update {
                it.copy(
                    totalSubmissions = it.totalSubmissions + 1,
                    correctSubmissions = it.correctSubmissions + 1,
                    isCurrentStepAnsweredCorrectly = true,
                    activeFeedback = StepFeedbackSheet.Correct(
                        titleRes = R.string.lesson_why_this_works,
                        explanation = condition.description,
                    ),
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    totalSubmissions = it.totalSubmissions + 1,
                    isCurrentStepAnsweredCorrectly = false,
                    activeFeedback = StepFeedbackSheet.Misconception(
                        tag = null,
                        explanation = com.ganitsetu.app.data.model.VisualExplanation(
                            title = LocalizedText(
                                en = "Keep tuning the parameter",
                                bn = "প্যারামিটারটি আরেকটু সামঞ্জস্য করুন",
                            ),
                            explanation = condition.description,
                        ),
                        fallbackTitleRes = R.string.lesson_keep_tuning_title,
                        fallbackCueParam = condition.parameter,
                        fallbackCueValue = formatCleanNumber(actual),
                        queuedMasteryCheck = false,
                    ),
                )
            }
        }
    }

    private fun evaluateMasteryCheck(
        step: LessonStep.MasteryCheckStep,
        state: LessonUiState,
    ) {
        val chosenId = state.selectedOptionId ?: return
        val isCorrect = chosenId == step.correctOptionId

        if (isCorrect) {
            viewModelScope.launch {
                progressRepository.resolveMisconception(step.triggerMisconceptionTag)
            }
            _uiState.update {
                it.copy(
                    totalSubmissions = it.totalSubmissions + 1,
                    correctSubmissions = it.correctSubmissions + 1,
                    misconceptionsCleared = it.misconceptionsCleared + 1,
                    isCurrentStepAnsweredCorrectly = true,
                    activeFeedback = StepFeedbackSheet.Correct(
                        titleRes = R.string.lesson_misconception_cleared,
                        explanation = step.explanation,
                    ),
                )
            }
        } else {
            viewModelScope.launch {
                progressRepository.recordMisconception(step.triggerMisconceptionTag)
            }
            _uiState.update {
                it.copy(
                    totalSubmissions = it.totalSubmissions + 1,
                    isCurrentStepAnsweredCorrectly = false,
                    activeFeedback = StepFeedbackSheet.Misconception(
                        tag = step.triggerMisconceptionTag,
                        explanation = com.ganitsetu.app.data.model.VisualExplanation(
                            title = LocalizedText(
                                en = "Let's reinforce this concept",
                                bn = "ধারণাটি আরেকবার ঝালিয়ে নিই",
                            ),
                            explanation = step.explanation,
                        ),
                        fallbackTitleRes = R.string.lesson_reinforce_concept,
                        queuedMasteryCheck = false,
                    ),
                )
            }
        }
    }

    private fun advanceToNextStep() {
        val state = _uiState.value
        val nextIndex = state.currentStepIndex + 1
        if (nextIndex < state.stepQueue.size) {
            val nextStep = state.stepQueue[nextIndex]
            _uiState.update {
                it.copy(
                    currentStepIndex = nextIndex,
                    selectedOptionId = null,
                    numericInputText = "",
                    widgetParams = initialParamsFor(nextStep),
                    isHintExpanded = false,
                    revealedHintCount = 1,
                    isCurrentStepAnsweredCorrectly = false,
                    activeFeedback = null,
                )
            }
        } else {
            completeLesson()
        }
    }

    private fun completeLesson() {
        val state = _uiState.value
        val accuracy = if (state.totalSubmissions == 0) {
            1f
        } else {
            (state.correctSubmissions.toFloat() / state.totalSubmissions.toFloat()).coerceIn(0f, 1f)
        }
        val xpEarned = 25 + (state.misconceptionsCleared * 10)

        viewModelScope.launch {
            if (state.lessonId.isNotBlank()) {
                progressRepository.recordLessonAttempt(
                    lessonId = state.lessonId,
                    courseId = state.courseId,
                    completed = true,
                    accuracy = accuracy,
                    xpEarned = xpEarned,
                )
            }
            val updatedStreak = progressRepository.currentStreakLength.first()
            _uiState.update {
                it.copy(
                    activeFeedback = null,
                    completionSummary = LessonCompletionSummary(
                        accuracy = accuracy,
                        misconceptionsCleared = state.misconceptionsCleared,
                        xpEarned = xpEarned,
                        updatedStreakDays = updatedStreak,
                    ),
                )
            }
        }
    }

    private fun findMatchingMasteryCheck(
        tag: String?,
        alreadyQueuedIds: Set<String>,
    ): LessonStep.MasteryCheckStep? {
        if (tag == null) return null
        return masteryCheckBank.firstOrNull {
            it.triggerMisconceptionTag == tag && it.id !in alreadyQueuedIds
        }
    }

    private fun initialParamsFor(step: LessonStep?): Map<String, Double> {
        return when (step) {
            is LessonStep.InteractiveWidgetStep -> step.initialParams
            is LessonStep.ConceptCard -> step.widgetConfig?.initialParams.orEmpty()
            else -> emptyMap()
        }
    }

    private fun formatCleanNumber(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format("%.2f", value)
        }
    }

    companion object {
        fun provideFactory(
            courseId: String,
            courseTitle: LocalizedText,
            courseTier: AcademicTier,
            lesson: Lesson?,
            progressRepository: ProgressRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(LessonViewModel::class.java)) {
                    return LessonViewModel(
                        courseId = courseId,
                        courseTitle = courseTitle,
                        courseTier = courseTier,
                        lesson = lesson,
                        progressRepository = progressRepository,
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
