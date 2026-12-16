package com.ganitsetu.app.game.engine

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Academic difficulty tiers matching GanitSetu's 4-tier curriculum.
 */
enum class AcademicTier {
    FOUNDATIONAL,
    HIGH_SCHOOL,
    UNDERGRADUATE,
    RESEARCH_PHD
}

/**
 * Represents the mathematical payload stored inside a bubble.
 * Supports integers, fractions, decimals, and short symbolic math expressions.
 */
data class BubbleContent(
    val id: String,
    val displayLabel: String,
    val numericValue: Double?,
    val equivalenceKey: String,
    val categoryTag: String
)

/**
 * Pluggable matching rules for Sankhya Pop (সংখ্যা পপ).
 */
sealed class GameRule {
    abstract val ruleTag: String

    /** Pops when cannonValue + hitValue == target. */
    data class TargetSum(val target: Int) : GameRule() {
        override val ruleTag: String = "TARGET_SUM_$target"
    }

    /** Pops when |cannonValue - hitValue| == target. */
    data class TargetDifference(val target: Int) : GameRule() {
        override val ruleTag: String = "TARGET_DIFFERENCE_$target"
    }

    /** Pops when cannonValue * hitValue == target. */
    data class TargetProduct(val target: Int) : GameRule() {
        override val ruleTag: String = "TARGET_PRODUCT_$target"
    }

    /** Pops when cannon.equivalenceKey == hit.equivalenceKey. */
    object EquivalentMatch : GameRule() {
        override val ruleTag: String = "EQUIVALENT_MATCH"
    }
}

/**
 * Stateless rule evaluator for bubble-to-bubble mathematical matches.
 */
object MathRuleEngine {
    private const val EPSILON = 1e-6

    fun isValidMatch(
        cannonBubble: BubbleContent,
        hitBubble: BubbleContent,
        currentRule: GameRule
    ): Boolean {
        return when (currentRule) {
            is GameRule.TargetSum -> {
                val a = cannonBubble.numericValue ?: return false
                val b = hitBubble.numericValue ?: return false
                abs((a + b) - currentRule.target.toDouble()) <= EPSILON
            }

            is GameRule.TargetDifference -> {
                val a = cannonBubble.numericValue ?: return false
                val b = hitBubble.numericValue ?: return false
                abs(abs(a - b) - currentRule.target.toDouble()) <= EPSILON
            }

            is GameRule.TargetProduct -> {
                val a = cannonBubble.numericValue ?: return false
                val b = hitBubble.numericValue ?: return false
                abs((a * b) - currentRule.target.toDouble()) <= EPSILON
            }

            is GameRule.EquivalentMatch -> {
                cannonBubble.equivalenceKey.isNotBlank() &&
                    cannonBubble.equivalenceKey == hitBubble.equivalenceKey
            }
        }
    }

    /**
     * Produces a sign-flipped copy of a bubble for the SIGN_FLIP power-up.
     * Flips numericValue and updates displayLabel/equivalenceKey for numeric bubbles.
     */
    fun flipSign(bubble: BubbleContent): BubbleContent {
        val numeric = bubble.numericValue
        if (numeric != null) {
            val flipped = if (abs(numeric) <= EPSILON) 0.0 else -numeric
            val newLabel = formatSignedLabel(bubble.displayLabel, flipped)
            val newKey = if (bubble.equivalenceKey.startsWith("num_")) {
                "num_${formatCanonicalNumber(flipped)}"
            } else {
                formatCanonicalNumber(flipped)
            }
            return bubble.copy(
                id = "${bubble.id}_flip",
                displayLabel = newLabel,
                numericValue = flipped,
                equivalenceKey = newKey
            )
        }
        val toggledLabel = if (bubble.displayLabel.startsWith("-")) {
            bubble.displayLabel.removePrefix("-")
        } else {
            "-${bubble.displayLabel}"
        }
        val toggledKey = if (bubble.equivalenceKey.startsWith("neg_")) {
            bubble.equivalenceKey.removePrefix("neg_")
        } else {
            "neg_${bubble.equivalenceKey}"
        }
        return bubble.copy(
            id = "${bubble.id}_flip",
            displayLabel = toggledLabel,
            equivalenceKey = toggledKey
        )
    }

    private fun formatSignedLabel(originalLabel: String, flippedValue: Double): String {
        val trimmed = originalLabel.trim()
        if (abs(flippedValue) <= EPSILON) return "0"
        return if (trimmed.startsWith("-")) {
            trimmed.removePrefix("-")
        } else {
            "-$trimmed"
        }
    }

    internal fun formatCanonicalNumber(value: Double): String {
        val rounded = value.roundToInt()
        return if (abs(value - rounded.toDouble()) <= EPSILON) {
            rounded.toString()
        } else {
            String.format(java.util.Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
    }
}

/**
 * A mathematical equivalence family sharing a canonical equivalenceKey.
 */
data class EquivalenceFamily(
    val equivalenceKey: String,
    val numericValue: Double?,
    val categoryTag: String,
    val representations: List<String>
)

/**
 * Generated level specification containing initial board layout, active rule, and initial cannon bubbles.
 */
data class GeneratedLevel(
    val tier: AcademicTier,
    val rule: GameRule,
    val initialGrid: Map<HexCoord, BubbleContent>,
    val initialCannonBubble: BubbleContent,
    val nextCannonBubble: BubbleContent
)

/**
 * Generates solvable boards for every AcademicTier and guarantees that any spawned
 * cannon bubble has at least one valid match among currently reachable board bubbles.
 */
class LevelGenerator(
    private val random: Random = Random.Default
) {
    private var idSequence: Long = 0L

    private fun nextId(prefix: String): String {
        idSequence += 1L
        return "${prefix}_$idSequence"
    }

    /**
     * Generates a complete solvable level for the given [tier] and optional explicit [ruleOverride].
     */
    fun generateLevel(
        tier: AcademicTier,
        columns: Int = BoardConfig.DEFAULT_COLUMNS,
        initialRows: Int = 5,
        ruleOverride: GameRule? = null
    ): GeneratedLevel {
        require(columns >= 4) { "Board must have at least 4 columns." }
        require(initialRows >= 1) { "Initial rows must be at least 1." }

        val rule = ruleOverride ?: defaultRuleForTier(tier)
        val grid = LinkedHashMap<HexCoord, BubbleContent>()

        for (row in 0 until initialRows) {
            val colsInRow = if (row % 2 == 0) columns else columns - 1
            for (col in 0 until colsInRow) {
                grid[HexCoord(row, col)] = createBoardBubble(tier, rule)
            }
        }

        val reachable = findReachableBubbles(grid, columns)
        val firstCannon = generateSolvableCannonBubble(reachable, rule, tier)
        val secondCannon = generateSolvableCannonBubble(reachable, rule, tier)

        return GeneratedLevel(
            tier = tier,
            rule = rule,
            initialGrid = grid,
            initialCannonBubble = firstCannon,
            nextCannonBubble = secondCannon
        )
    }

    /**
     * Selects a default rule suitable for the requested [tier].
     */
    fun defaultRuleForTier(tier: AcademicTier): GameRule {
        return when (tier) {
            AcademicTier.FOUNDATIONAL -> {
                when (random.nextInt(4)) {
                    0 -> GameRule.TargetSum(listOf(10, 12, 15, 20)[random.nextInt(4)])
                    1 -> GameRule.TargetDifference(listOf(2, 3, 4, 5)[random.nextInt(4)])
                    2 -> GameRule.TargetProduct(listOf(12, 18, 24, 36)[random.nextInt(4)])
                    else -> GameRule.EquivalentMatch
                }
            }
            AcademicTier.HIGH_SCHOOL,
            AcademicTier.UNDERGRADUATE,
            AcademicTier.RESEARCH_PHD -> GameRule.EquivalentMatch
        }
    }

    /**
     * Guarantees the returned cannon bubble has at least one valid match against
     * [reachableBubbles] under [rule].
     */
    fun generateSolvableCannonBubble(
        reachableBubbles: List<BubbleContent>,
        rule: GameRule,
        tier: AcademicTier
    ): BubbleContent {
        require(reachableBubbles.isNotEmpty()) {
            "Cannot generate a solvable cannon bubble for an empty board."
        }

        val candidates = reachableBubbles.shuffled(random)
        for (targetBubble in candidates) {
            val match = buildMatchingBubble(targetBubble, rule, tier)
            if (match != null && MathRuleEngine.isValidMatch(match, targetBubble, rule)) {
                return match
            }
        }

        // Guaranteed fallback: construct an exact mathematical match for the first reachable bubble.
        val fallbackTarget = candidates.first()
        return buildFallbackMatch(fallbackTarget, rule)
    }

    /**
     * Computes all occupied cells that are exposed to the open playfield below the board
     * (reachable from the cannon side via empty cells).
     */
    fun findReachableCells(
        grid: Map<HexCoord, BubbleContent>,
        columns: Int
    ): List<HexCoord> {
        if (grid.isEmpty()) return emptyList()

        val maxOccupiedRow = grid.keys.maxBy { it.row }?.row ?: 0
        val searchBottomRow = maxOccupiedRow + 1

        val visitedEmpty = HashSet<HexCoord>()
        val queue = java.util.ArrayDeque<HexCoord>()
        val reachableOccupied = LinkedHashSet<HexCoord>()

        // Seed BFS from the completely open row immediately below the lowest bubble.
        val bottomCols = if (searchBottomRow % 2 == 0) columns else columns - 1
        for (col in 0 until bottomCols) {
            val coord = HexCoord(searchBottomRow, col)
            if (!grid.containsKey(coord)) {
                visitedEmpty.add(coord)
                queue.addLast(coord)
            }
        }

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (neighbor in hexNeighbors(current, columns, searchBottomRow)) {
                if (grid.containsKey(neighbor)) {
                    reachableOccupied.add(neighbor)
                } else if (visitedEmpty.add(neighbor)) {
                    queue.addLast(neighbor)
                }
            }
        }

        // Fallback if a custom test board sealed off every cell down to searchBottomRow.
        if (reachableOccupied.isEmpty()) {
            return grid.keys.sortedByDescending { it.row }
        }
        return reachableOccupied.sortedByDescending { it.row }
    }

    fun findReachableBubbles(
        grid: Map<HexCoord, BubbleContent>,
        columns: Int
    ): List<BubbleContent> {
        return findReachableCells(grid, columns).mapNotNull { grid[it] }
    }

    private fun createBoardBubble(tier: AcademicTier, rule: GameRule): BubbleContent {
        return when (rule) {
            is GameRule.TargetSum -> {
                val maxVal = (rule.target - 1).coerceAtLeast(1)
                val value = random.nextInt(1, maxVal + 1)
                numericBubble(value, "addition")
            }

            is GameRule.TargetDifference -> {
                val value = random.nextInt(1, rule.target + 10)
                numericBubble(value, "subtraction")
            }

            is GameRule.TargetProduct -> {
                val divisors = positiveDivisors(rule.target)
                val value = divisors[random.nextInt(divisors.size)]
                numericBubble(value, "multiplication")
            }

            is GameRule.EquivalentMatch -> {
                val pool = equivalencePoolForTier(tier)
                val family = pool[random.nextInt(pool.size)]
                val label = family.representations[random.nextInt(family.representations.size)]
                BubbleContent(
                    id = nextId("eq"),
                    displayLabel = label,
                    numericValue = family.numericValue,
                    equivalenceKey = family.equivalenceKey,
                    categoryTag = family.categoryTag
                )
            }
        }
    }

    private fun buildMatchingBubble(
        targetBubble: BubbleContent,
        rule: GameRule,
        tier: AcademicTier
    ): BubbleContent? {
        return when (rule) {
            is GameRule.TargetSum -> {
                val hitVal = targetBubble.numericValue ?: return null
                val needed = rule.target.toDouble() - hitVal
                val intNeeded = needed.roundToInt()
                if (abs(needed - intNeeded.toDouble()) <= 1e-6) {
                    numericBubble(intNeeded, "addition")
                } else {
                    decimalBubble(needed, "addition")
                }
            }

            is GameRule.TargetDifference -> {
                val hitVal = targetBubble.numericValue ?: return null
                val plusOption = hitVal + rule.target.toDouble()
                val minusOption = hitVal - rule.target.toDouble()
                val chosen = if (minusOption >= 0.0 && random.nextBoolean()) minusOption else plusOption
                val intChosen = chosen.roundToInt()
                if (abs(chosen - intChosen.toDouble()) <= 1e-6) {
                    numericBubble(intChosen, "subtraction")
                } else {
                    decimalBubble(chosen, "subtraction")
                }
            }

            is GameRule.TargetProduct -> {
                val hitVal = targetBubble.numericValue ?: return null
                if (abs(hitVal) <= 1e-6) return null
                val needed = rule.target.toDouble() / hitVal
                val intNeeded = needed.roundToInt()
                if (abs(needed - intNeeded.toDouble()) <= 1e-6) {
                    numericBubble(intNeeded, "multiplication")
                } else {
                    // Prefer integer matches; skip non-divisor blockers if another reachable bubble is divisible.
                    null
                }
            }

            is GameRule.EquivalentMatch -> {
                val key = targetBubble.equivalenceKey
                val family = findFamilyByKey(key, tier) ?: findFamilyByKeyAnyTier(key)
                if (family != null) {
                    val alternateLabels = family.representations.filter { it != targetBubble.displayLabel }
                    val chosenLabel = if (alternateLabels.isNotEmpty()) {
                        alternateLabels[random.nextInt(alternateLabels.size)]
                    } else {
                        family.representations.first()
                    }
                    BubbleContent(
                        id = nextId("cannon_eq"),
                        displayLabel = chosenLabel,
                        numericValue = family.numericValue,
                        equivalenceKey = family.equivalenceKey,
                        categoryTag = family.categoryTag
                    )
                } else {
                    BubbleContent(
                        id = nextId("cannon_eq"),
                        displayLabel = targetBubble.displayLabel,
                        numericValue = targetBubble.numericValue,
                        equivalenceKey = targetBubble.equivalenceKey,
                        categoryTag = targetBubble.categoryTag
                    )
                }
            }
        }
    }

    private fun buildFallbackMatch(targetBubble: BubbleContent, rule: GameRule): BubbleContent {
        return when (rule) {
            is GameRule.TargetSum -> {
                val hit = targetBubble.numericValue ?: 0.0
                decimalBubble(rule.target.toDouble() - hit, "addition")
            }
            is GameRule.TargetDifference -> {
                val hit = targetBubble.numericValue ?: 0.0
                decimalBubble(hit + rule.target.toDouble(), "subtraction")
            }
            is GameRule.TargetProduct -> {
                val hit = targetBubble.numericValue ?: 1.0
                val safeHit = if (abs(hit) <= 1e-6) 1.0 else hit
                decimalBubble(rule.target.toDouble() / safeHit, "multiplication")
            }
            is GameRule.EquivalentMatch -> {
                BubbleContent(
                    id = nextId("cannon_eq"),
                    displayLabel = targetBubble.displayLabel,
                    numericValue = targetBubble.numericValue,
                    equivalenceKey = targetBubble.equivalenceKey,
                    categoryTag = targetBubble.categoryTag
                )
            }
        }
    }

    private fun numericBubble(value: Int, categoryTag: String): BubbleContent {
        return BubbleContent(
            id = nextId("num"),
            displayLabel = value.toString(),
            numericValue = value.toDouble(),
            equivalenceKey = "num_$value",
            categoryTag = categoryTag
        )
    }

    private fun decimalBubble(value: Double, categoryTag: String): BubbleContent {
        val label = MathRuleEngine.formatCanonicalNumber(value)
        return BubbleContent(
            id = nextId("dec"),
            displayLabel = label,
            numericValue = value,
            equivalenceKey = "num_$label",
            categoryTag = categoryTag
        )
    }

    private fun positiveDivisors(n: Int): List<Int> {
        val target = abs(n).coerceAtLeast(1)
        val result = mutableListOf<Int>()
        for (i in 1..target) {
            if (target % i == 0) result.add(i)
        }
        return result
    }

    private fun findFamilyByKey(key: String, tier: AcademicTier): EquivalenceFamily? {
        return equivalencePoolForTier(tier).firstOrNull { it.equivalenceKey == key }
    }

    private fun findFamilyByKeyAnyTier(key: String): EquivalenceFamily? {
        for (tier in AcademicTier.values()) {
            val found = findFamilyByKey(key, tier)
            if (found != null) return found
        }
        return null
    }

    companion object {
        fun equivalencePoolForTier(tier: AcademicTier): List<EquivalenceFamily> {
            return when (tier) {
                AcademicTier.FOUNDATIONAL -> FOUNDATIONAL_FAMILIES
                AcademicTier.HIGH_SCHOOL -> HIGH_SCHOOL_FAMILIES
                AcademicTier.UNDERGRADUATE -> UNDERGRADUATE_FAMILIES
                AcademicTier.RESEARCH_PHD -> RESEARCH_PHD_FAMILIES
            }
        }

        val FOUNDATIONAL_FAMILIES: List<EquivalenceFamily> = listOf(
            EquivalenceFamily("val_0.25", 0.25, "fractions", listOf("0.25", "1/4", "25%")),
            EquivalenceFamily("val_0.5", 0.5, "fractions", listOf("0.5", "1/2", "50%")),
            EquivalenceFamily("val_0.75", 0.75, "fractions", listOf("0.75", "3/4", "75%")),
            EquivalenceFamily("val_0.2", 0.2, "fractions", listOf("0.2", "1/5", "20%")),
            EquivalenceFamily("val_0.1", 0.1, "fractions", listOf("0.1", "1/10", "10%")),
            EquivalenceFamily("val_1.5", 1.5, "fractions", listOf("1.5", "3/2", "150%")),
            EquivalenceFamily("val_2", 2.0, "arithmetic", listOf("2", "4/2", "√4")),
            EquivalenceFamily("val_3", 3.0, "arithmetic", listOf("3", "9/3", "√9"))
        )

        val HIGH_SCHOOL_FAMILIES: List<EquivalenceFamily> = listOf(
            EquivalenceFamily("val_0.5", 0.5, "trigonometry", listOf("sin 30°", "1/2", "cos 60°")),
            EquivalenceFamily("val_1", 1.0, "trigonometry", listOf("tan 45°", "1", "sin²θ+cos²θ")),
            EquivalenceFamily("val_0.25", 0.25, "fractions", listOf("0.25", "1/4", "2⁻²")),
            EquivalenceFamily("val_2", 2.0, "logarithms", listOf("log₁₀(100)", "2", "log₂(4)")),
            EquivalenceFamily("val_3", 3.0, "logarithms", listOf("log₂(8)", "3", "∛27")),
            EquivalenceFamily("val_12", 12.0, "radicals", listOf("√144", "12", "2²·3")),
            EquivalenceFamily("alg_diff_sq", null, "algebra", listOf("x² - 1", "(x-1)(x+1)")),
            EquivalenceFamily("val_32", 32.0, "exponents", listOf("2⁵", "32", "4²·2"))
        )

        val UNDERGRADUATE_FAMILIES: List<EquivalenceFamily> = listOf(
            EquivalenceFamily("deriv_x3", null, "calculus", listOf("d/dx(x³)", "3x²")),
            EquivalenceFamily("deriv_sinx", null, "calculus", listOf("d/dx(sin x)", "cos x")),
            EquivalenceFamily("deriv_lnx", null, "calculus", listOf("d/dx(ln x)", "1/x")),
            EquivalenceFamily("int_2x", null, "calculus", listOf("∫2x dx", "x² + C")),
            EquivalenceFamily("val_neg1", -1.0, "complex_analysis", listOf("i²", "-1", "e^(iπ)")),
            EquivalenceFamily("val_1", 1.0, "linear_algebra", listOf("det(I₂)", "1", "lim(sin x/x)")),
            EquivalenceFamily("val_2", 2.0, "series", listOf("Σ(1/2ⁿ)", "2", "Γ(3)")),
            EquivalenceFamily("val_0", 0.0, "calculus", listOf("d/dx(C)", "0", "ln(1)"))
        )

        val RESEARCH_PHD_FAMILIES: List<EquivalenceFamily> = listOf(
            EquivalenceFamily("zeta_2", 1.644934, "analytic_number_theory", listOf("ζ(2)", "π²/6")),
            EquivalenceFamily("gamma_half", 1.772453, "special_functions", listOf("Γ(1/2)", "√π", "∫e^(-x²)dx")),
            EquivalenceFamily("euler_s2", 2.0, "algebraic_topology", listOf("χ(S²)", "2")),
            EquivalenceFamily("val_0", 0.0, "differential_geometry", listOf("d(dω)", "0", "χ(T²)", "∇×(∇f)")),
            EquivalenceFamily("res_inv_z", 1.0, "complex_analysis", listOf("Res(1/z,0)", "1")),
            EquivalenceFamily("plancherel", null, "functional_analysis", listOf("‖f̂‖₂", "‖f‖₂")),
            EquivalenceFamily("trace_cyclic", null, "matrix_analysis", listOf("Tr(AB)", "Tr(BA)")),
            EquivalenceFamily("val_neg1", -1.0, "complex_analysis", listOf("e^(iπ)", "-1", "i²"))
        )
    }
}
