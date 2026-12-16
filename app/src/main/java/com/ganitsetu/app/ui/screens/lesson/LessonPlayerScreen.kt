package com.ganitsetu.app.ui.screens.lesson

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ganitsetu.app.R
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.ChoiceOption
import com.ganitsetu.app.data.model.Lesson
import com.ganitsetu.app.data.model.LessonStep
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.repository.ProgressRepository
import com.ganitsetu.app.ui.components.MathText
import com.ganitsetu.app.ui.i18n.formatIntForTier
import com.ganitsetu.app.ui.theme.LocalAppLanguage
import com.ganitsetu.app.ui.theme.LocalUseBengaliNumerals
import com.ganitsetu.app.ui.widgets.stem.StemWidgetHost
import kotlin.coroutines.cancellation.CancellationException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonPlayerScreen(
    courseId: String,
    courseTitle: LocalizedText,
    courseTier: AcademicTier,
    lesson: Lesson?,
    progressRepository: ProgressRepository,
    hapticsEnabled: Boolean,
    onLeaveLesson: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val useBengaliNumerals = LocalUseBengaliNumerals.current
    val haptic = LocalHapticFeedback.current

    val viewModel: LessonViewModel = viewModel(
        key = "lesson_${courseId}_${lesson?.id.orEmpty()}",
        factory = LessonViewModel.provideFactory(
            courseId = courseId,
            courseTitle = courseTitle,
            courseTier = courseTier,
            lesson = lesson,
            progressRepository = progressRepository,
        ),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showLeaveSheet by remember { mutableStateOf(false) }
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

    PredictiveBackHandler(enabled = !uiState.isCompleted && !showLeaveSheet) { backEvents ->
        try {
            backEvents.collect { event ->
                predictiveBackProgress = event.progress
            }
            predictiveBackProgress = 0f
            showLeaveSheet = true
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = uiState.progressFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "lesson_progress",
    )

    val cardScale = 1f - (predictiveBackProgress * 0.08f)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            },
    ) {
        if (lesson == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = stringResource(R.string.lesson_not_found))
            }
            return@Surface
        }

        val summary = uiState.completionSummary
        if (summary != null) {
            LessonCompletionView(
                lessonTitle = uiState.lessonTitle.resolve(language),
                courseTier = uiState.courseTier,
                summary = summary,
                onDone = onLeaveLesson,
            )
            return@Surface
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top Progress Bar & Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(onClick = { showLeaveSheet = true }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.weight(1f),
                )
                val stepNum = formatIntForTier(uiState.currentStepIndex + 1, language, courseTier, useBengaliNumerals)
                val stepTotal = formatIntForTier(uiState.stepQueue.size, language, courseTier, useBengaliNumerals)
                Text(
                    text = stringResource(R.string.lesson_step_counter, stepNum, stepTotal),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Animated Step Body
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = uiState.currentStepIndex,
                    transitionSpec = {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    },
                    label = "lesson_step_content",
                ) { stepIdx ->
                    val step = uiState.stepQueue.getOrNull(stepIdx) ?: return@AnimatedContent
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (step) {
                            is LessonStep.ConceptCard -> {
                                StepBadge(text = stringResource(R.string.lesson_badge_concept))
                                Text(
                                    text = step.title.resolve(language),
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                MathText(
                                    latex = step.text.resolve(language),
                                    textStyle = MaterialTheme.typography.bodyLarge,
                                )
                                step.latexFormula?.let { formula ->
                                    ElevatedCard(
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.elevatedCardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        MathText(
                                            latex = formula,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }
                                step.widgetConfig?.caption?.let { cap ->
                                    Text(
                                        text = cap.resolve(language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            is LessonStep.MultipleChoiceStep -> {
                                StepBadge(text = stringResource(R.string.lesson_badge_question))
                                MathText(
                                    latex = step.question.resolve(language),
                                    textStyle = MaterialTheme.typography.titleLarge,
                                )
                                step.latexPrompt?.let { prompt ->
                                    MathText(latex = prompt)
                                }
                                ChoiceOptionsList(
                                    options = step.options,
                                    selectedId = uiState.selectedOptionId,
                                    onSelect = { id ->
                                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.selectOption(id)
                                    },
                                )
                            }

                            is LessonStep.NumericInputStep -> {
                                StepBadge(text = stringResource(R.string.lesson_badge_numeric))
                                MathText(
                                    latex = step.question.resolve(language),
                                    textStyle = MaterialTheme.typography.titleLarge,
                                )
                                step.latexPrompt?.let { prompt ->
                                    MathText(latex = prompt)
                                }
                                OutlinedTextField(
                                    value = uiState.numericInputText,
                                    onValueChange = viewModel::updateNumericInput,
                                    placeholder = { Text(stringResource(R.string.lesson_numeric_placeholder)) },
                                    suffix = step.unit.resolve(language).takeIf { it.isNotBlank() }?.let { unit ->
                                        { Text(text = unit) }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (step.stepByStepHints.isNotEmpty()) {
                                    ElevatedCard(
                                        shape = MaterialTheme.shapes.large,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateContentSize(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            TextButton(onClick = viewModel::toggleHintExpanded) {
                                                Icon(Icons.Filled.Lightbulb, contentDescription = null)
                                                Spacer(modifier = Modifier.padding(4.dp))
                                                Text(
                                                    text = stringResource(
                                                        if (uiState.isHintExpanded) R.string.lesson_hide_hint else R.string.lesson_show_hint,
                                                    ),
                                                )
                                            }
                                            if (uiState.isHintExpanded) {
                                                step.stepByStepHints
                                                    .take(uiState.revealedHintCount)
                                                    .forEach { hint ->
                                                        Text(
                                                            text = "• ${hint.resolve(language)}",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                        )
                                                    }
                                                if (uiState.revealedHintCount < step.stepByStepHints.size) {
                                                    TextButton(
                                                        onClick = { viewModel.revealNextHint(step.stepByStepHints.size) },
                                                    ) {
                                                        Text(text = stringResource(R.string.lesson_next_hint))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            is LessonStep.InteractiveWidgetStep -> {
                                StepBadge(text = stringResource(R.string.lesson_badge_interactive))
                                StemWidgetHost(
                                    step = step,
                                    params = uiState.widgetParams,
                                    onParamChange = viewModel::updateWidgetParam,
                                    onCheck = {
                                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.submitCurrentStep()
                                    },
                                )
                            }

                            is LessonStep.MasteryCheckStep -> {
                                StepBadge(text = stringResource(R.string.lesson_badge_mastery))
                                MathText(
                                    latex = step.question.resolve(language),
                                    textStyle = MaterialTheme.typography.titleLarge,
                                )
                                step.latexPrompt?.let { prompt ->
                                    MathText(latex = prompt)
                                }
                                ChoiceOptionsList(
                                    options = step.options,
                                    selectedId = uiState.selectedOptionId,
                                    onSelect = { id ->
                                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.selectOption(id)
                                    },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            // Primary Submit / Continue CTA (InteractiveWidgetStep has its own Check button)
            val currentStep = uiState.currentStep
            if (currentStep != null && currentStep !is LessonStep.InteractiveWidgetStep) {
                val buttonEnabled = when (currentStep) {
                    is LessonStep.ConceptCard -> true
                    is LessonStep.MultipleChoiceStep, is LessonStep.MasteryCheckStep -> uiState.selectedOptionId != null
                    is LessonStep.NumericInputStep -> uiState.numericInputText.isNotBlank()
                    is LessonStep.InteractiveWidgetStep -> true
                }
                Button(
                    enabled = buttonEnabled,
                    onClick = {
                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.submitCurrentStep()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            if (currentStep is LessonStep.ConceptCard) R.string.action_continue else R.string.lesson_submit_answer,
                        ),
                    )
                }
            }
        }
    }

    // Feedback ModalBottomSheet (Correct / Misconception Remedial Loop)
    val feedback = uiState.activeFeedback
    if (feedback != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissFeedbackSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (feedback) {
                    is StepFeedbackSheet.Correct -> {
                        Text(
                            text = stringResource(id = feedback.titleRes),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        val body = feedback.explanation?.resolve(language)
                            ?: feedback.explanationRes?.let { res ->
                                if (feedback.formatArg != null) stringResource(res, feedback.formatArg) else stringResource(res)
                            }.orEmpty()
                        Text(text = body, style = MaterialTheme.typography.bodyLarge)
                        Button(
                            onClick = viewModel::continueAfterFeedback,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(text = stringResource(R.string.action_continue))
                        }
                    }

                    is StepFeedbackSheet.Misconception -> {
                        val title = feedback.explanation?.title?.resolve(language)
                            ?: feedback.fallbackTitleRes?.let { stringResource(it) }
                            ?: stringResource(R.string.lesson_try_again_title)
                        val body = feedback.explanation?.explanation?.resolve(language)
                            ?: feedback.fallbackBodyRes?.let { stringResource(it) }
                            ?: stringResource(R.string.lesson_try_again_body)

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(text = body, style = MaterialTheme.typography.bodyLarge)

                        feedback.explanation?.visualCue?.let { cue ->
                            Text(
                                text = cue.resolve(language),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (feedback.fallbackCueParam != null && feedback.fallbackCueValue != null) {
                            Text(
                                text = stringResource(
                                    R.string.lesson_current_param_cue,
                                    feedback.fallbackCueParam,
                                    feedback.fallbackCueValue,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        feedback.explanation?.latexBreakdown?.let { breakdown ->
                            MathText(latex = breakdown)
                        }
                        if (feedback.queuedMasteryCheck) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.lesson_mastery_queued_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                        Button(
                            onClick = viewModel::dismissFeedbackSheet,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(text = stringResource(R.string.lesson_got_it_retry))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Predictive Back Leave-Lesson ModalBottomSheet
    if (showLeaveSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLeaveSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.lesson_leave_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(R.string.lesson_leave_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { showLeaveSheet = false },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = stringResource(R.string.lesson_stay))
                    }
                    Button(
                        onClick = {
                            showLeaveSheet = false
                            onLeaveLesson()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = stringResource(R.string.lesson_leave_confirm))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StepBadge(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ChoiceOptionsList(
    options: List<ChoiceOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    val language = LocalAppLanguage.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { option ->
            val selected = option.id == selectedId
            Surface(
                onClick = { onSelect(option.id) },
                shape = MaterialTheme.shapes.large,
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = option.text.resolve(language),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    option.latex?.let { math ->
                        MathText(latex = math, textStyle = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
