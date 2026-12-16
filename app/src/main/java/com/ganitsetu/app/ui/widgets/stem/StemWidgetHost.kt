package com.ganitsetu.app.ui.widgets.stem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ganitsetu.app.data.model.LessonStep
import com.ganitsetu.app.ui.theme.LocalAppLanguage

/**
 * Dispatches an `InteractiveWidgetStep` to the matching 60/120fps offline Canvas manipulable
 * with localized prompt and goal descriptions.
 */
@Composable
fun StemWidgetHost(
    step: LessonStep.InteractiveWidgetStep,
    params: Map<String, Double>,
    onParamChange: (String, Double) -> Unit,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val promptText = step.prompt.resolve(language)
    val goalText = step.targetCondition.description.resolve(language)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = promptText,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        when (step.widgetType.lowercase()) {
            "vector_matrix_transform", "matrix_2d_transform" -> {
                val a = params["a"] ?: step.initialParams["a"] ?: 1.0
                val b = params["b"] ?: step.initialParams["b"] ?: 0.0
                val c = params["c"] ?: step.initialParams["c"] ?: 0.0
                val d = params["d"] ?: step.initialParams["d"] ?: 1.0

                VectorMatrixTransformWidget(
                    a = a,
                    b = b,
                    c = c,
                    d = d,
                    goalDescription = goalText,
                    onMatrixChange = { na, nb, nc, nd ->
                        onParamChange("a", na)
                        onParamChange("b", nb)
                        onParamChange("c", nc)
                        onParamChange("d", nd)
                        onParamChange("det", StemMathEngine.determinant2x2(na, nb, nc, nd))
                    },
                    onCheck = onCheck,
                )
            }

            "function_graph", "wavepacket_uncertainty" -> {
                val isWavepacket = step.widgetType.equals("wavepacket_uncertainty", ignoreCase = true)
                val paramAName = if (isWavepacket) "sigmaX" else "a"
                val aVal = params[paramAName] ?: step.initialParams[paramAName] ?: 1.0
                val bVal = params["b"] ?: step.initialParams["b"] ?: 1.0
                val cVal = params["c"] ?: step.initialParams["c"] ?: 0.0

                FunctionGraphExplorerWidget(
                    initialFamily = if (isWavepacket) {
                        FunctionFamily.WAVEPACKET
                    } else {
                        FunctionFamily.SINUSOIDAL
                    },
                    paramAName = paramAName,
                    paramA = aVal,
                    paramB = bVal,
                    paramC = cVal,
                    goalDescription = goalText,
                    onParamChange = onParamChange,
                    onCheck = onCheck,
                )
            }

            else -> {
                val targetParam = step.targetCondition.parameter
                val currentVal = params[targetParam] ?: step.initialParams[targetParam] ?: 0.0
                val targetVal = step.targetCondition.targetValue
                val minVal = step.initialParams["min"] ?: minOf(-2.0, targetVal - 6.0, currentVal - 4.0)
                val maxVal = step.initialParams["max"] ?: maxOf(12.0, targetVal + 6.0, currentVal + 4.0)
                val snapStep = step.initialParams["step"] ?: 0.5

                InteractiveNumberLineWidget(
                    parameterName = targetParam,
                    value = currentVal,
                    minRange = minVal,
                    maxRange = maxVal,
                    snapStep = snapStep,
                    goalDescription = goalText,
                    onValueChange = { updated -> onParamChange(targetParam, updated) },
                    onCheck = onCheck,
                )
            }
        }
    }
}
