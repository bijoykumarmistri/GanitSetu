package com.ganitsetu.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Interactive step hierarchy for Brilliant-style guided mastery lessons.
 * Display text uses [LocalizedText] while IDs, misconception tags, numeric targets,
 * and LaTeX math strings remain language-independent.
 */
@Serializable
sealed class LessonStep {

    abstract val id: String

    @Serializable
    @SerialName("concept_card")
    data class ConceptCard(
        override val id: String,
        val title: LocalizedText,
        val text: LocalizedText,
        val latexFormula: String? = null,
        val widgetConfig: InteractiveWidgetConfig? = null,
    ) : LessonStep()

    @Serializable
    @SerialName("multiple_choice")
    data class MultipleChoiceStep(
        override val id: String,
        val question: LocalizedText,
        val latexPrompt: String? = null,
        val options: List<ChoiceOption>,
        val correctOptionId: String,
        val misconceptionExplanations: Map<String, VisualExplanation> = emptyMap(),
        val correctExplanation: LocalizedText,
    ) : LessonStep()

    @Serializable
    @SerialName("numeric_input")
    data class NumericInputStep(
        override val id: String,
        val question: LocalizedText,
        val latexPrompt: String? = null,
        val expectedValue: Double,
        val tolerance: Double = 0.01,
        val unit: LocalizedText = LocalizedText.EMPTY,
        val stepByStepHints: List<LocalizedText> = emptyList(),
    ) : LessonStep()

    @Serializable
    @SerialName("interactive_widget")
    data class InteractiveWidgetStep(
        override val id: String,
        val prompt: LocalizedText,
        val widgetType: String,
        val initialParams: Map<String, Double> = emptyMap(),
        val targetCondition: WidgetTargetCondition,
    ) : LessonStep()

    @Serializable
    @SerialName("mastery_check")
    data class MasteryCheckStep(
        override val id: String,
        val triggerMisconceptionTag: String,
        val question: LocalizedText,
        val latexPrompt: String? = null,
        val options: List<ChoiceOption>,
        val correctOptionId: String,
        val explanation: LocalizedText,
    ) : LessonStep()
}

@Serializable
data class ChoiceOption(
    val id: String,
    val text: LocalizedText,
    val latex: String? = null,
    val misconceptionTag: String? = null,
)

@Serializable
data class VisualExplanation(
    val title: LocalizedText,
    val explanation: LocalizedText,
    val visualCue: LocalizedText? = null,
    val latexBreakdown: String? = null,
)

@Serializable
data class InteractiveWidgetConfig(
    val widgetType: String,
    val initialParams: Map<String, Double> = emptyMap(),
    val caption: LocalizedText? = null,
)

@Serializable
enum class ComparisonOperator {
    EQUALS,
    APPROX_EQUALS,
    GREATER_THAN,
    GREATER_THAN_OR_EQUAL,
    LESS_THAN,
    LESS_THAN_OR_EQUAL,
}

@Serializable
data class WidgetTargetCondition(
    val parameter: String,
    val operator: ComparisonOperator = ComparisonOperator.APPROX_EQUALS,
    val targetValue: Double,
    val tolerance: Double = 0.05,
    val description: LocalizedText,
)
