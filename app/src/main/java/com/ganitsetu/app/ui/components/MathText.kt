package com.ganitsetu.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.WebView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private sealed interface MixedMathSegment {
    data class Prose(val text: String) : MixedMathSegment
    data class Math(val latex: String, val isDisplay: Boolean) : MixedMathSegment
}

private val DELIMITED_MATH_REGEX = Regex("""\$\$(.+?)\$\$|\$(.+?)\$""", RegexOption.DOT_MATCHES_ALL)

private fun splitMixedProseAndMath(input: String): List<MixedMathSegment> {
    if (!input.contains('$')) return emptyList()
    val segments = mutableListOf<MixedMathSegment>()
    var cursor = 0
    for (match in DELIMITED_MATH_REGEX.findAll(input)) {
        if (match.range.first > cursor) {
            val prose = input.substring(cursor, match.range.first).trim()
            if (prose.isNotEmpty()) segments += MixedMathSegment.Prose(prose)
        }
        val displayBody = match.groups[1]?.value
        val inlineBody = match.groups[2]?.value
        val mathBody = (displayBody ?: inlineBody).orEmpty().trim()
        if (mathBody.isNotEmpty()) {
            segments += MixedMathSegment.Math(latex = mathBody, isDisplay = displayBody != null)
        }
        cursor = match.range.last + 1
    }
    if (cursor < input.length) {
        val tail = input.substring(cursor).trim()
        if (tail.isNotEmpty()) segments += MixedMathSegment.Prose(tail)
    }
    return segments
}

/**
 * Lightweight, 100% offline mathematical notation renderer with full Bengali UTF-8 support:
 * - If [latex] contains `$ ... $` or `$$ ... $$` delimiters alongside Bengali/English prose,
 *   prose stays in native Compose [Text] while only math formulas enter the math renderer.
 * - Pure simple formulas render natively via Compose AnnotatedString.
 * - Complex LaTeX (matrices, fractions, integrals, sums) renders in a transparent, UTF-8
 *   offline WebView using MathML Core matching `MaterialTheme.colorScheme.onSurface`.
 */
@Composable
fun MathText(
    latex: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    textStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    val mixedSegments = remember(latex) { splitMixedProseAndMath(latex) }

    if (mixedSegments.isNotEmpty()) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            mixedSegments.forEach { segment ->
                when (segment) {
                    is MixedMathSegment.Prose -> {
                        Text(
                            text = segment.text,
                            color = if (color == Color.Unspecified) LocalContentColor.current else color,
                            style = textStyle,
                        )
                    }

                    is MixedMathSegment.Math -> {
                        RenderPureLatex(
                            latex = segment.latex,
                            color = color,
                            textStyle = textStyle,
                        )
                    }
                }
            }
        }
    } else {
        RenderPureLatex(
            latex = latex,
            color = color,
            textStyle = textStyle,
            modifier = modifier,
        )
    }
}

@Composable
private fun RenderPureLatex(
    latex: String,
    color: Color,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val isComplex = remember(latex) { MathTextParser.requiresComplexRenderer(latex) }

    if (!isComplex) {
        NativeMathText(
            latex = latex,
            color = color,
            textStyle = textStyle,
            modifier = modifier,
        )
    } else {
        OfflineMathMlWebView(
            latex = latex,
            textColor = color,
            fontSize = textStyle.fontSize,
            modifier = modifier,
        )
    }
}

@Composable
private fun NativeMathText(
    latex: String,
    color: Color,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val baseSize = if (textStyle.fontSize != TextUnit.Unspecified) textStyle.fontSize else 16.sp
    val scriptSize = (baseSize.value * 0.72f).sp

    val annotated = remember(latex, baseSize) {
        val runs = MathTextParser.parseSimpleToRuns(latex)
        buildAnnotatedString {
            runs.forEach { run ->
                when (run) {
                    is MathTextParser.MathRun.Normal -> append(run.text)
                    is MathTextParser.MathRun.Superscript -> {
                        withStyle(
                            SpanStyle(
                                baselineShift = BaselineShift.Superscript,
                                fontSize = scriptSize,
                            ),
                        ) {
                            append(run.text)
                        }
                    }

                    is MathTextParser.MathRun.Subscript -> {
                        withStyle(
                            SpanStyle(
                                baselineShift = BaselineShift.Subscript,
                                fontSize = scriptSize,
                            ),
                        ) {
                            append(run.text)
                        }
                    }
                }
            }
        }
    }

    Text(
        text = annotated,
        color = if (color == Color.Unspecified) LocalContentColor.current else color,
        style = textStyle.copy(fontFamily = FontFamily.Serif),
        modifier = modifier,
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun OfflineMathMlWebView(
    latex: String,
    textColor: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val hexColor = remember(textColor) {
        String.format("#%06X", 0xFFFFFF and textColor.toArgb())
    }
    val fontSizePx = if (fontSize != TextUnit.Unspecified) fontSize.value else 18f

    val htmlDocument = remember(latex, hexColor, fontSizePx) {
        val mathMl = MathTextParser.toMathMl(latex)
        """
        <!DOCTYPE html>
        <html lang="en">
        <head>
            <meta charset="UTF-8" />
            <meta name="viewport" content="width=device-width, initial-scale=1.0" />
            <style>
                html, body {
                    margin: 0;
                    padding: 4px 0;
                    background: transparent;
                    color: $hexColor;
                    font-family: "Noto Sans Bengali", "Times New Roman", Georgia, serif;
                    font-size: ${fontSizePx}px;
                    line-height: 1.5;
                    overflow-x: auto;
                }
                math {
                    color: $hexColor;
                    font-size: 1.05em;
                }
                mtable {
                    margin: 0 4px;
                }
                mtd {
                    padding: 2px 6px;
                }
            </style>
        </head>
        <body>$mathMl</body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                settings.apply {
                    defaultTextEncodingName = "UTF-8"
                    javaScriptEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    displayZoomControls = false
                    builtInZoomControls = false
                }
            }
        },
        update = { webView ->
            webView.setBackgroundColor(AndroidColor.TRANSPARENT)
            if (webView.tag != htmlDocument) {
                webView.tag = htmlDocument
                webView.loadDataWithBaseURL(
                    "file:///android_asset/",
                    htmlDocument,
                    "text/html; charset=UTF-8",
                    "UTF-8",
                    null,
                )
            }
        },
    )
}
