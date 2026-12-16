package com.ganitsetu.app.ui.components

/**
 * Pure Kotlin offline parser for LaTeX expressions:
 * - Detects whether an expression requires complex layout (matrices, integrals, sums, fractions, roots).
 * - Converts standard expressions into clean Unicode + script tokens for native Compose Text.
 * - Converts complex expressions into self-contained MathML for offline WebView rendering.
 */
object MathTextParser {

    private val complexPatterns = listOf(
        """\begin{""",
        """\frac{""",
        """\int""",
        """\sum""",
        """\prod""",
        """\sqrt""",
        """\lim""",
    )

    private val symbolMap = linkedMapOf(
        """\implies""" to "⇒",
        """\iff""" to "⇔",
        """\forall""" to "∀",
        """\exists""" to "∃",
        """\dagger""" to "†",
        """\partial""" to "∂",
        """\nabla""" to "∇",
        """\infty""" to "∞",
        """\hbar""" to "ℏ",
        """\approx""" to "≈",
        """\neq""" to "≠",
        """\leq""" to "≤",
        """\geq""" to "≥",
        """\le""" to "≤",
        """\ge""" to "≥",
        """\pm""" to "±",
        """\times""" to "×",
        """\cdot""" to "·",
        """\in""" to "∈",
        """\langle""" to "⟨",
        """\rangle""" to "⟩",
        """\alpha""" to "α",
        """\beta""" to "β",
        """\gamma""" to "γ",
        """\delta""" to "δ",
        """\epsilon""" to "ε",
        """\theta""" to "θ",
        """\lambda""" to "λ",
        """\mu""" to "μ",
        """\pi""" to "π",
        """\sigma""" to "σ",
        """\phi""" to "φ",
        """\psi""" to "ψ",
        """\omega""" to "ω",
        """\Delta""" to "Δ",
        """\Sigma""" to "Σ",
        """\Omega""" to "Ω",
        """\mathbb{R}""" to "ℝ",
        """\mathbb{C}""" to "ℂ",
        """\mathbb{Z}""" to "ℤ",
        """\mathbb{N}""" to "ℕ",
        """\det""" to "det",
        """\cos""" to "cos",
        """\sin""" to "sin",
        """\tan""" to "tan",
        """\left|""" to "|",
        """\right|""" to "|",
        """\left(""" to "(",
        """\right)""" to ")",
        """\left[""" to "[",
        """\right]""" to "]",
        """\{""" to "{",
        """\}""" to "}",
        """\;""" to " ",
        """\,""" to " ",
    )

    fun requiresComplexRenderer(latex: String): Boolean {
        return complexPatterns.any { latex.contains(it) }
    }

    /**
     * Tokenizes standard LaTeX into inline text, superscript, and subscript runs for Compose AnnotatedString.
     */
    sealed interface MathRun {
        data class Normal(val text: String) : MathRun
        data class Superscript(val text: String) : MathRun
        data class Subscript(val text: String) : MathRun
    }

    fun parseSimpleToRuns(latex: String): List<MathRun> {
        val cleaned = replaceSymbolsAndWrappers(latex)
        val runs = mutableListOf<MathRun>()
        val buffer = StringBuilder()

        fun flushNormal() {
            if (buffer.isNotEmpty()) {
                runs += MathRun.Normal(buffer.toString())
                buffer.clear()
            }
        }

        var i = 0
        while (i < cleaned.length) {
            val ch = cleaned[i]
            if ((ch == '^' || ch == '_') && i + 1 < cleaned.length) {
                flushNormal()
                val (scriptContent, nextIndex) = extractGroupOrChar(cleaned, i + 1)
                if (ch == '^') {
                    runs += MathRun.Superscript(scriptContent)
                } else {
                    runs += MathRun.Subscript(scriptContent)
                }
                i = nextIndex
            } else {
                buffer.append(ch)
                i++
            }
        }
        flushNormal()
        return runs
    }

    /**
     * Converts complex LaTeX (matrices, fractions, integrals, sums, scripts) into clean MathML Core markup.
     */
    fun toMathMl(latex: String): String {
        val body = convertSegmentToMathMl(latex.trim())
        return "<math xmlns=\"http://www.w3.org/1998/Math/MathML\" display=\"block\">$body</math>"
    }

    private fun convertSegmentToMathMl(raw: String): String {
        val input = raw
            .replace("""\left|""", "|")
            .replace("""\right|""", "|")
            .replace("""\left(""", "(")
            .replace("""\right)""", ")")
            .replace("""\left[""", "[")
            .replace("""\right]""", "]")
            .replace("""\;""", " ")
            .replace("""\,""", " ")

        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            when {
                input.startsWith("""\begin{pmatrix}""", i) -> {
                    val endIdx = input.indexOf("""\end{pmatrix}""", i)
                    if (endIdx != -1) {
                        val content = input.substring(i + """\begin{pmatrix}""".length, endIdx)
                        sb.append(buildMatrixMathMl(content, "(", ")"))
                        i = endIdx + """\end{pmatrix}""".length
                    } else {
                        i++
                    }
                }

                input.startsWith("""\begin{bmatrix}""", i) -> {
                    val endIdx = input.indexOf("""\end{bmatrix}""", i)
                    if (endIdx != -1) {
                        val content = input.substring(i + """\begin{bmatrix}""".length, endIdx)
                        sb.append(buildMatrixMathMl(content, "[", "]"))
                        i = endIdx + """\end{bmatrix}""".length
                    } else {
                        i++
                    }
                }

                input.startsWith("""\frac""", i) -> {
                    val (num, afterNum) = extractGroupOrChar(input, i + """\frac""".length)
                    val (den, afterDen) = extractGroupOrChar(input, afterNum)
                    sb.append("<mfrac><mrow>")
                        .append(convertSegmentToMathMl(num))
                        .append("</mrow><mrow>")
                        .append(convertSegmentToMathMl(den))
                        .append("</mrow></mfrac>")
                    i = afterDen
                }

                input.startsWith("""\sqrt""", i) -> {
                    val (radicand, nextIdx) = extractGroupOrChar(input, i + """\sqrt""".length)
                    sb.append("<msqrt><mrow>")
                        .append(convertSegmentToMathMl(radicand))
                        .append("</mrow></msqrt>")
                    i = nextIdx
                }

                input.startsWith("""\hat""", i) -> {
                    val (base, nextIdx) = extractGroupOrChar(input, i + """\hat""".length)
                    sb.append("<mover><mi>")
                        .append(escapeXml(replaceSymbolsAndWrappers(base)))
                        .append("</mi><mo>^</mo></mover>")
                    i = nextIdx
                }

                input.startsWith("""\text""", i) || input.startsWith("""\mathbf""", i) -> {
                    val cmdLen = if (input.startsWith("""\text""", i)) """\text""".length else """\mathbf""".length
                    val (inner, nextIdx) = extractGroupOrChar(input, i + cmdLen)
                    val tag = if (cmdLen == """\text""".length) "mtext" else "mi"
                    val attr = if (cmdLen == """\mathbf""".length) " mathvariant=\"bold\"" else ""
                    sb.append("<$tag$attr>").append(escapeXml(inner)).append("</$tag>")
                    i = nextIdx
                }

                input.startsWith("""\int""", i) -> {
                    val (result, nextIdx) = parseOperatorWithScripts("∫", input, i + """\int""".length)
                    sb.append(result)
                    i = nextIdx
                }

                input.startsWith("""\sum""", i) -> {
                    val (result, nextIdx) = parseOperatorWithScripts("∑", input, i + """\sum""".length)
                    sb.append(result)
                    i = nextIdx
                }

                input.startsWith("""\prod""", i) -> {
                    val (result, nextIdx) = parseOperatorWithScripts("∏", input, i + """\prod""".length)
                    sb.append(result)
                    i = nextIdx
                }

                input[i] == '\\' -> {
                    val matched = symbolMap.entries.firstOrNull { input.startsWith(it.key, i) }
                    if (matched != null) {
                        sb.append("<mo>").append(escapeXml(matched.value)).append("</mo>")
                        i += matched.key.length
                    } else {
                        var j = i + 1
                        while (j < input.length && input[j].isLetter()) j++
                        val cmd = input.substring(i + 1, j)
                        if (cmd.isNotEmpty()) {
                            sb.append("<mi>").append(escapeXml(cmd)).append("</mi>")
                        }
                        i = j.coerceAtLeast(i + 1)
                    }
                }

                input[i] == '^' || input[i] == '_' -> {
                    val isSup = input[i] == '^'
                    val (script, nextIdx) = extractGroupOrChar(input, i + 1)
                    val tag = if (isSup) "msup" else "msub"
                    sb.append("<$tag><mrow></mrow><mrow>")
                        .append(convertSegmentToMathMl(script))
                        .append("</mrow></$tag>")
                    i = nextIdx
                }

                input[i].isWhitespace() -> {
                    i++
                }

                input[i].isDigit() -> {
                    var j = i
                    while (j < input.length && (input[j].isDigit() || input[j] == '.')) j++
                    sb.append("<mn>").append(input.substring(i, j)).append("</mn>")
                    i = j
                }

                input[i].isLetter() -> {
                    val baseChar = input[i].toString()
                    var nextIdx = i + 1
                    var sub: String? = null
                    var sup: String? = null
                    while (nextIdx < input.length && (input[nextIdx] == '_' || input[nextIdx] == '^')) {
                        val isSup = input[nextIdx] == '^'
                        val (grp, after) = extractGroupOrChar(input, nextIdx + 1)
                        if (isSup) sup = grp else sub = grp
                        nextIdx = after
                    }
                    sb.append(wrapScripts("<mi>${escapeXml(baseChar)}</mi>", sub, sup))
                    i = nextIdx
                }

                else -> {
                    sb.append("<mo>").append(escapeXml(input[i].toString())).append("</mo>")
                    i++
                }
            }
        }
        return sb.toString()
    }

    private fun parseOperatorWithScripts(
        opSymbol: String,
        input: String,
        startIdx: Int,
    ): Pair<String, Int> {
        var idx = startIdx
        var sub: String? = null
        var sup: String? = null
        while (idx < input.length && (input[idx] == '_' || input[idx] == '^')) {
            val isSup = input[idx] == '^'
            val (grp, after) = extractGroupOrChar(input, idx + 1)
            if (isSup) sup = grp else sub = grp
            idx = after
        }
        return wrapScripts("<mo largeop=\"true\">$opSymbol</mo>", sub, sup) to idx
    }

    private fun wrapScripts(baseXml: String, sub: String?, sup: String?): String {
        return when {
            sub != null && sup != null ->
                "<msubsup>$baseXml<mrow>${convertSegmentToMathMl(sub)}</mrow><mrow>${convertSegmentToMathMl(sup)}</mrow></msubsup>"
            sub != null ->
                "<msub>$baseXml<mrow>${convertSegmentToMathMl(sub)}</mrow></msub>"
            sup != null ->
                "<msup>$baseXml<mrow>${convertSegmentToMathMl(sup)}</mrow></msup>"
            else -> baseXml
        }
    }

    private fun buildMatrixMathMl(content: String, open: String, close: String): String {
        val rows = content.trim().split("""\\""").map { it.trim() }.filter { it.isNotEmpty() }
        val tableRows = rows.joinToString(separator = "") { row ->
            val cells = row.split("&").joinToString(separator = "") { cell ->
                "<mtd>${convertSegmentToMathMl(cell.trim())}</mtd>"
            }
            "<mtr>$cells</mtr>"
        }
        return "<mrow><mo stretchy=\"true\">$open</mo><mtable>$tableRows</mtable><mo stretchy=\"true\">$close</mo></mrow>"
    }

    private fun replaceSymbolsAndWrappers(latex: String): String {
        var result = latex
        // Unwrap \text{...}, \mathbf{...}, \hat{x}
        result = Regex("""\\text\{([^}]*)\}""").replace(result) { it.groupValues[1] }
        result = Regex("""\\mathbf\{([^}]*)\}""").replace(result) { it.groupValues[1] }
        result = Regex("""\\hat\{([^}]*)\}""").replace(result) { "${it.groupValues[1]}̂" }
        symbolMap.forEach { (cmd, unicode) ->
            result = result.replace(cmd, unicode)
        }
        return result.replace(Regex("""\s+"""), " ").trim()
    }

    private fun extractGroupOrChar(text: String, startIndex: Int): Pair<String, Int> {
        var idx = startIndex
        while (idx < text.length && text[idx].isWhitespace()) idx++
        if (idx >= text.length) return "" to idx
        if (text[idx] == '{') {
            var depth = 0
            val start = idx + 1
            var j = idx
            while (j < text.length) {
                if (text[j] == '{') depth++
                else if (text[j] == '}') {
                    depth--
                    if (depth == 0) {
                        return text.substring(start, j) to (j + 1)
                    }
                }
                j++
            }
            return text.substring(start) to text.length
        }
        return text[idx].toString() to (idx + 1)
    }

    private fun escapeXml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
