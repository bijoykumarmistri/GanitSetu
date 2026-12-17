package com.ganitsetu.app.game.car.engine

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.LocalizedText
import java.util.Random
import kotlin.math.abs

/**
 * 4-tier bilingual problem and guaranteed-solvable route generator for GatiGanit (গতিগণিত).
 * Pure Kotlin with zero external dependencies and deterministic seeding via [Random].
 */
class CarMathGenerator(
    private val random: Random = Random()
) {

    private data class CandidateChoice(
        val label: String,
        val isCorrect: Boolean,
        val misconceptionTag: String? = null
    )

    private data class CuratedProblem(
        val prompt: LocalizedText,
        val correctLabel: String,
        val distractors: List<Pair<String, String>>,
        val explanation: String
    )

    private data class DeltaOp(
        val displayLabel: String,
        val numericDelta: String
    )

    // -------------------------------------------------------------------------
    // Public API: Gate Runner / Endless Highway
    // -------------------------------------------------------------------------

    /**
     * Generates a single 3-lane [RoadObstacleRow] appropriate for [tier] at [zPosition].
     */
    fun generateGateRow(
        id: Long,
        tier: AcademicTier,
        zPosition: Float = 1.0f
    ): RoadObstacleRow {
        return when (tier) {
            AcademicTier.FOUNDATIONAL -> generateFoundationalRow(id, zPosition)
            AcademicTier.HIGH_SCHOOL -> generateHighSchoolRow(id, zPosition)
            AcademicTier.UNDERGRADUATE -> generateUndergraduateRow(id, zPosition)
            AcademicTier.RESEARCH_PHD -> generateResearchPhdRow(id, zPosition)
        }
    }

    // -------------------------------------------------------------------------
    // Public API: Route Accumulator (Guaranteed-Solvable Segment)
    // -------------------------------------------------------------------------

    /**
     * Generates a guaranteed-solvable sequence of 3 to 5 modifier rows followed by a TollGate row.
     * [RouteSegment.targetTollValue] is computed directly by applying [RouteSegment.guaranteedSolutionLanes]
     * from [RouteSegment.startValue], ensuring at least one valid path always exists.
     */
    fun generateRouteSegment(
        tier: AcademicTier,
        startRowId: Long,
        initialZ: Float = 1.0f,
        rowSpacingZ: Float = 0.45f,
        explicitStartValue: Int? = null
    ): RouteSegment {
        val numModifierRows = 3 + random.nextInt(3) // 3, 4, or 5
        val startValue = explicitStartValue ?: when (tier) {
            AcademicTier.FOUNDATIONAL -> 4 + random.nextInt(9)       // 4..12
            AcademicTier.HIGH_SCHOOL -> 4 + random.nextInt(13)       // 4..16
            AcademicTier.UNDERGRADUATE -> 2 + random.nextInt(9)      // 2..10
            AcademicTier.RESEARCH_PHD -> 2 + random.nextInt(9)       // 2..10
        }

        var runningValue = startValue
        val solutionLanes = mutableListOf<Lane>()
        val modifierRows = mutableListOf<RoadObstacleRow>()
        val allLanes = Lane.values()

        for (stepIndex in 0 until numModifierRows) {
            val chosenLane = allLanes[random.nextInt(allLanes.size)]
            solutionLanes.add(chosenLane)

            val candidateOps = buildModifierOpsForTier(tier, runningValue)
            val solutionOp = candidateOps[0]
            val otherOp1 = candidateOps[1]
            val otherOp2 = candidateOps[2]

            val remainingLanes = allLanes.filter { it != chosenLane }
            val laneToOp = mapOf(
                chosenLane to solutionOp,
                remainingLanes[0] to otherOp1,
                remainingLanes[1] to otherOp2
            )

            runningValue = applyNumericDelta(runningValue, solutionOp.numericDelta)

            val options = allLanes.map { lane ->
                val op = laneToOp.getValue(lane)
                RoadGateOption(
                    lane = lane,
                    displayLabel = op.displayLabel,
                    isCorrect = (lane == chosenLane),
                    numericDelta = op.numericDelta,
                    misconceptionTag = null
                )
            }

            modifierRows.add(
                RoadObstacleRow(
                    id = startRowId + stepIndex,
                    zPosition = initialZ + stepIndex * rowSpacingZ,
                    promptText = LocalizedText(
                        en = "Steer to modify your value",
                        bn = "মান বদলাতে লেন বেছে নাও"
                    ),
                    options = options,
                    correctExplanation = "Path step ${stepIndex + 1}: ${solutionOp.displayLabel} → $runningValue",
                    isTollGate = false,
                    resolved = false
                )
            )
        }

        val targetTollValue = runningValue
        val tollRowId = startRowId + numModifierRows
        val tollZ = initialZ + numModifierRows * rowSpacingZ
        val tollOptions = allLanes.map { lane ->
            RoadGateOption(
                lane = lane,
                displayLabel = "TOLL = $targetTollValue",
                isCorrect = true,
                numericDelta = null,
                misconceptionTag = "ROUTE_ARITHMETIC_MISMATCH"
            )
        }

        val tollGateRow = RoadObstacleRow(
            id = tollRowId,
            zPosition = tollZ,
            promptText = LocalizedText(
                en = "Toll Gate: Match $targetTollValue",
                bn = "টোল গেট: $targetTollValue মেলাও"
            ),
            options = tollOptions,
            correctExplanation = "Target toll value is $targetTollValue (one valid route: ${solutionLanes.joinToString(" → ") { it.name }}).",
            isTollGate = true,
            resolved = false
        )

        return RouteSegment(
            startValue = startValue,
            targetTollValue = targetTollValue,
            modifierRows = modifierRows,
            tollGateRow = tollGateRow,
            guaranteedSolutionLanes = solutionLanes
        )
    }

    private fun buildModifierOpsForTier(tier: AcademicTier, currentValue: Int): List<DeltaOp> {
        val pool = when (tier) {
            AcademicTier.FOUNDATIONAL, AcademicTier.HIGH_SCHOOL -> {
                val list = mutableListOf<DeltaOp>()
                val addA = 2 + random.nextInt(8)
                val addB = 1 + random.nextInt(6)
                list.add(DeltaOp("+$addA", "+$addA"))
                if (addB != addA) list.add(DeltaOp("+$addB", "+$addB"))

                val subA = 1 + random.nextInt(5)
                if (tier == AcademicTier.HIGH_SCHOOL || currentValue - subA >= 0) {
                    list.add(DeltaOp("-$subA", "-$subA"))
                }
                if (abs(currentValue) <= 60) {
                    list.add(DeltaOp("×2", "*2"))
                }
                if (currentValue != 0 && currentValue % 2 == 0) {
                    list.add(DeltaOp("÷2", "/2"))
                }
                val addC = 3 + random.nextInt(7)
                list.add(DeltaOp("+$addC", "+$addC"))
                list
            }
            AcademicTier.UNDERGRADUATE, AcademicTier.RESEARCH_PHD -> {
                val list = mutableListOf<DeltaOp>()
                if (abs(currentValue) in 1..200) {
                    list.add(DeltaOp("×10", "*10"))
                }
                if (currentValue != 0 && currentValue % 10 == 0) {
                    list.add(DeltaOp("÷10", "/10"))
                }
                val linAdd = 5 + random.nextInt(16)
                val linSub = 4 + random.nextInt(15)
                list.add(DeltaOp("+$linAdd", "+$linAdd"))
                list.add(DeltaOp("-$linSub", "-$linSub"))
                if (abs(currentValue) <= 100) {
                    list.add(DeltaOp("×(-2)", "*-2"))
                    list.add(DeltaOp("×2", "*2"))
                }
                list.add(DeltaOp("×(-1)", "*-1"))
                list
            }
        }

        // Deduplicate by numericDelta and pick 3 distinct operations
        val uniqueOps = pool.distinctBy { it.numericDelta }.toMutableList()
        shuffleList(uniqueOps)
        while (uniqueOps.size < 3) {
            val fallback = 1 + uniqueOps.size * 3
            val candidate = DeltaOp("+$fallback", "+$fallback")
            if (uniqueOps.none { it.numericDelta == candidate.numericDelta }) {
                uniqueOps.add(candidate)
            }
        }
        return uniqueOps.take(3)
    }

    // -------------------------------------------------------------------------
    // Tier 1: FOUNDATIONAL
    // -------------------------------------------------------------------------

    private fun generateFoundationalRow(id: Long, zPosition: Float): RoadObstacleRow {
        return when (random.nextInt(4)) {
            0 -> generateFoundationalAddSub(id, zPosition)
            1 -> generateFoundationalMulDiv(id, zPosition)
            2 -> generateFoundationalMultipleOfN(id, zPosition)
            else -> generateFoundationalEvenOdd(id, zPosition)
        }
    }

    private fun generateFoundationalAddSub(id: Long, zPosition: Float): RoadObstacleRow {
        val isAddition = random.nextBoolean()
        return if (isAddition) {
            // Craft a carry-prone addition so off-by-10 carry error is realistic
            val aTens = 1 + random.nextInt(6)
            val aOnes = 5 + random.nextInt(5) // 5..9
            val bTens = 1 + random.nextInt(4)
            val bOnes = 5 + random.nextInt(5) // 5..9
            val a = aTens * 10 + aOnes
            val b = bTens * 10 + bOnes
            val ans = a + b
            val carryMiss = ans - 10
            val offByOne = ans + (if (random.nextBoolean()) 1 else -1)

            buildRow(
                id = id,
                zPosition = zPosition,
                prompt = LocalizedText(en = "$a + $b = ?", bn = "$a + $b = ?"),
                choices = listOf(
                    CandidateChoice(ans.toString(), true),
                    CandidateChoice(carryMiss.toString(), false, "CARRY_OFF_BY_10"),
                    CandidateChoice(offByOne.toString(), false, "ARITHMETIC_OFF_BY_ONE")
                ),
                explanation = "$a + $b = $ans (remember to carry 1 ten from $aOnes + $bOnes = ${aOnes + bOnes})."
            )
        } else {
            // Craft a borrow-prone subtraction
            val bTens = 1 + random.nextInt(3)
            val bOnes = 6 + random.nextInt(4) // 6..9
            val aTens = bTens + 2 + random.nextInt(4)
            val aOnes = 1 + random.nextInt(4) // 1..4
            val a = aTens * 10 + aOnes
            val b = bTens * 10 + bOnes
            val ans = a - b
            val borrowMiss = ans + 10
            val wrongOnes = (aTens - bTens) * 10 + (bOnes - aOnes) // subtracted smaller from larger in ones column
            val d2 = if (wrongOnes != ans && wrongOnes != borrowMiss) wrongOnes else ans - 2

            buildRow(
                id = id,
                zPosition = zPosition,
                prompt = LocalizedText(en = "$a - $b = ?", bn = "$a - $b = ?"),
                choices = listOf(
                    CandidateChoice(ans.toString(), true),
                    CandidateChoice(borrowMiss.toString(), false, "BORROW_OFF_BY_10"),
                    CandidateChoice(d2.toString(), false, "SUBTRACTION_DIGIT_REVERSAL")
                ),
                explanation = "$a - $b = $ans (borrow 1 ten before subtracting $bOnes from $aOnes)."
            )
        }
    }

    private fun generateFoundationalMulDiv(id: Long, zPosition: Float): RoadObstacleRow {
        val isMultiplication = random.nextBoolean()
        val a = 3 + random.nextInt(7) // 3..9
        val b = 4 + random.nextInt(6) // 4..9
        val product = a * b

        return if (isMultiplication) {
            val d1 = product + a
            val d2 = (product - b).let { if (it == d1 || it == product) product + 2 else it }
            buildRow(
                id = id,
                zPosition = zPosition,
                prompt = LocalizedText(en = "$a × $b = ?", bn = "$a × $b = ?"),
                choices = listOf(
                    CandidateChoice(product.toString(), true),
                    CandidateChoice(d1.toString(), false, "MULTIPLICATION_OFF_BY_FACTOR"),
                    CandidateChoice(d2.toString(), false, "MULTIPLICATION_TABLE_SLIP")
                ),
                explanation = "$a × $b = $product."
            )
        } else {
            val d1 = b + 1
            val d2 = if (b > 2) b - 1 else b + 2
            buildRow(
                id = id,
                zPosition = zPosition,
                prompt = LocalizedText(en = "$product ÷ $a = ?", bn = "$product ÷ $a = ?"),
                choices = listOf(
                    CandidateChoice(b.toString(), true),
                    CandidateChoice(d1.toString(), false, "DIVISION_QUOTIENT_OFF_BY_ONE"),
                    CandidateChoice(d2.toString(), false, "DIVISION_QUOTIENT_OFF_BY_ONE")
                ),
                explanation = "$product ÷ $a = $b because $a × $b = $product."
            )
        }
    }

    private fun generateFoundationalMultipleOfN(id: Long, zPosition: Float): RoadObstacleRow {
        val n = listOf(3, 4, 5, 6, 7, 8, 9)[random.nextInt(7)]
        val k = 3 + random.nextInt(8)
        val correct = n * k
        val d1 = correct + 1
        val d2 = correct - 1

        return buildRow(
            id = id,
            zPosition = zPosition,
            prompt = LocalizedText(en = "Multiple of $n", bn = "$n-এর গুণিতক"),
            choices = listOf(
                CandidateChoice(correct.toString(), true),
                CandidateChoice(d1.toString(), false, "MULTIPLE_CHECK_ERROR"),
                CandidateChoice(d2.toString(), false, "MULTIPLE_CHECK_ERROR")
            ),
            explanation = "$correct = $n × $k is a multiple of $n."
        )
    }

    private fun generateFoundationalEvenOdd(id: Long, zPosition: Float): RoadObstacleRow {
        val pickEven = random.nextBoolean()
        val base = 10 + random.nextInt(40)
        val even1 = base * 2
        val odd1 = even1 + 1
        val odd2 = even1 - 3
        val even2 = even1 + 4

        return if (pickEven) {
            buildRow(
                id = id,
                zPosition = zPosition,
                prompt = LocalizedText(en = "Pick the Even number", bn = "জোড় সংখ্যা বেছে নাও"),
                choices = listOf(
                    CandidateChoice(even1.toString(), true),
                    CandidateChoice(odd1.toString(), false, "PARITY_CONFUSION"),
                    CandidateChoice(odd2.toString(), false, "PARITY_CONFUSION")
                ),
                explanation = "$even1 is divisible by 2, so it is even."
            )
        } else {
            buildRow(
                id = id,
                zPosition = zPosition,
                prompt = LocalizedText(en = "Pick the Odd number", bn = "বিজোড় সংখ্যা বেছে নাও"),
                choices = listOf(
                    CandidateChoice(odd1.toString(), true),
                    CandidateChoice(even1.toString(), false, "PARITY_CONFUSION"),
                    CandidateChoice(even2.toString(), false, "PARITY_CONFUSION")
                ),
                explanation = "$odd1 leaves remainder 1 when divided by 2, so it is odd."
            )
        }
    }

    // -------------------------------------------------------------------------
    // Tier 2: HIGH_SCHOOL
    // -------------------------------------------------------------------------

    private fun generateHighSchoolRow(id: Long, zPosition: Float): RoadObstacleRow {
        val category = random.nextInt(4)
        val problem = when (category) {
            0 -> HIGH_SCHOOL_LARGEST[random.nextInt(HIGH_SCHOOL_LARGEST.size)]
            1 -> HIGH_SCHOOL_TRIG[random.nextInt(HIGH_SCHOOL_TRIG.size)]
            2 -> HIGH_SCHOOL_LOGS[random.nextInt(HIGH_SCHOOL_LOGS.size)]
            else -> HIGH_SCHOOL_POWERS[random.nextInt(HIGH_SCHOOL_POWERS.size)]
        }
        return buildFromCurated(id, zPosition, problem)
    }

    // -------------------------------------------------------------------------
    // Tier 3: UNDERGRADUATE
    // -------------------------------------------------------------------------

    private fun generateUndergraduateRow(id: Long, zPosition: Float): RoadObstacleRow {
        return when (random.nextInt(4)) {
            0 -> buildFromCurated(id, zPosition, UNDERGRAD_CALCULUS[random.nextInt(UNDERGRAD_CALCULUS.size)])
            1 -> generateUndergraduateMatrixRow(id, zPosition)
            2 -> buildFromCurated(id, zPosition, UNDERGRAD_LIMITS[random.nextInt(UNDERGRAD_LIMITS.size)])
            else -> buildFromCurated(id, zPosition, UNDERGRAD_COMPLEX[random.nextInt(UNDERGRAD_COMPLEX.size)])
        }
    }

    private fun generateUndergraduateMatrixRow(id: Long, zPosition: Float): RoadObstacleRow {
        val a = 1 + random.nextInt(5)
        val b = 1 + random.nextInt(5)
        val c = 1 + random.nextInt(5)
        val d = 1 + random.nextInt(5)
        val askDet = random.nextBoolean()

        return if (askDet) {
            val det = a * d - b * c
            val sumDiag = a * d + b * c
            val wrongDiag = a * c - b * d
            val d1 = if (sumDiag != det) sumDiag else det + 2
            val d2 = if (wrongDiag != det && wrongDiag != d1) wrongDiag else det - 2

            buildRow(
                id = id,
                zPosition = zPosition,
                prompt = LocalizedText(
                    en = "det [[$a, $b], [$c, $d]]",
                    bn = "নির্ণায়ক [[$a, $b], [$c, $d]]"
                ),
                choices = listOf(
                    CandidateChoice(det.toString(), true),
                    CandidateChoice(d1.toString(), false, "DETERMINANT_SIGN_ERROR"),
                    CandidateChoice(d2.toString(), false, "DETERMINANT_DIAGONAL_SWAP")
                ),
                explanation = "det = ($a×$d) - ($b×$c) = ${a * d} - ${b * c} = $det."
            )
        } else {
            val tr = a + d
            val offDiag = b + c
            val d1 = if (offDiag != tr) offDiag else tr + 1
            val d2 = if (a + b != tr && a + b != d1) a + b else tr - 1

            buildRow(
                id = id,
                zPosition = zPosition,
                prompt = LocalizedText(
                    en = "tr [[$a, $b], [$c, $d]]",
                    bn = "ট্রেস [[$a, $b], [$c, $d]]"
                ),
                choices = listOf(
                    CandidateChoice(tr.toString(), true),
                    CandidateChoice(d1.toString(), false, "TRACE_OFF_DIAGONAL_ERROR"),
                    CandidateChoice(d2.toString(), false, "TRACE_ROW_SUM_ERROR")
                ),
                explanation = "Trace is the sum of main diagonal entries: $a + $d = $tr."
            )
        }
    }

    // -------------------------------------------------------------------------
    // Tier 4: RESEARCH_PHD
    // -------------------------------------------------------------------------

    private fun generateResearchPhdRow(id: Long, zPosition: Float): RoadObstacleRow {
        val problem = when (random.nextInt(3)) {
            0 -> PHD_ASYMPTOTICS[random.nextInt(PHD_ASYMPTOTICS.size)]
            1 -> PHD_FERMI[random.nextInt(PHD_FERMI.size)]
            else -> PHD_OPERATORS[random.nextInt(PHD_OPERATORS.size)]
        }
        return buildFromCurated(id, zPosition, problem)
    }

    // -------------------------------------------------------------------------
    // Shared Row Builders
    // -------------------------------------------------------------------------

    private fun buildFromCurated(
        id: Long,
        zPosition: Float,
        problem: CuratedProblem
    ): RoadObstacleRow {
        val choices = listOf(
            CandidateChoice(problem.correctLabel, true, null),
            CandidateChoice(problem.distractors[0].first, false, problem.distractors[0].second),
            CandidateChoice(problem.distractors[1].first, false, problem.distractors[1].second)
        )
        return buildRow(id, zPosition, problem.prompt, choices, problem.explanation)
    }

    private fun buildRow(
        id: Long,
        zPosition: Float,
        prompt: LocalizedText,
        choices: List<CandidateChoice>,
        explanation: String
    ): RoadObstacleRow {
        val shuffled = choices.toMutableList()
        shuffleList(shuffled)
        val lanes = Lane.values()
        val options = lanes.mapIndexed { idx, lane ->
            val choice = shuffled[idx]
            RoadGateOption(
                lane = lane,
                displayLabel = choice.label,
                isCorrect = choice.isCorrect,
                numericDelta = null,
                misconceptionTag = choice.misconceptionTag
            )
        }
        return RoadObstacleRow(
            id = id,
            zPosition = zPosition,
            promptText = prompt,
            options = options,
            correctExplanation = explanation,
            isTollGate = false,
            resolved = false
        )
    }

    private fun <T> shuffleList(list: MutableList<T>) {
        for (i in list.size - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = list[i]
            list[i] = list[j]
            list[j] = tmp
        }
    }

    companion object {

        /**
         * Applies a structured [numericDelta] string (e.g., "+5", "-3", "*2", "/2", "*10", "/10", "*-2")
         * to [currentValue]. Shared by both [CarMathGenerator] and [CarGameEngine].
         */
        fun applyNumericDelta(currentValue: Int, numericDelta: String?): Int {
            if (numericDelta.isNullOrBlank()) return currentValue
            val trimmed = numericDelta.trim()
            val op = trimmed[0]
            val operand = trimmed.substring(1).toIntOrNull() ?: return currentValue
            return when (op) {
                '+' -> currentValue + operand
                '-' -> currentValue - operand
                '*' -> currentValue * operand
                '/' -> if (operand != 0) currentValue / operand else currentValue
                else -> currentValue
            }
        }

        private val HIGH_SCHOOL_LARGEST = listOf(
            CuratedProblem(
                prompt = LocalizedText("Pick the Largest Value", "সবচেয়ে বড় মান বেছে নাও"),
                correctLabel = "3/4",
                distractors = listOf("0.7" to "FRACTION_DECIMAL_COMPARE", "5/8" to "FRACTION_MAGNITUDE_ERROR"),
                explanation = "3/4 = 0.75 > 0.7 > 5/8 (0.625)."
            ),
            CuratedProblem(
                prompt = LocalizedText("Pick the Largest Value", "সবচেয়ে বড় মান বেছে নাও"),
                correctLabel = "7/8",
                distractors = listOf("0.85" to "FRACTION_DECIMAL_COMPARE", "4/5" to "FRACTION_MAGNITUDE_ERROR"),
                explanation = "7/8 = 0.875 > 0.85 > 4/5 (0.80)."
            ),
            CuratedProblem(
                prompt = LocalizedText("Pick the Largest Value", "সবচেয়ে বড় মান বেছে নাও"),
                correctLabel = "2/3",
                distractors = listOf("0.62" to "FRACTION_DECIMAL_COMPARE", "3/5" to "FRACTION_MAGNITUDE_ERROR"),
                explanation = "2/3 ≈ 0.667 > 0.62 > 3/5 (0.60)."
            ),
            CuratedProblem(
                prompt = LocalizedText("Pick the Largest Value", "সবচেয়ে বড় মান বেছে নাও"),
                correctLabel = "0.55",
                distractors = listOf("1/2" to "FRACTION_DECIMAL_COMPARE", "4/9" to "FRACTION_MAGNITUDE_ERROR"),
                explanation = "0.55 > 1/2 (0.50) > 4/9 (≈0.444)."
            ),
            CuratedProblem(
                prompt = LocalizedText("Pick the Largest Value", "সবচেয়ে বড় মান বেছে নাও"),
                correctLabel = "5/6",
                distractors = listOf("0.8" to "FRACTION_DECIMAL_COMPARE", "7/9" to "FRACTION_MAGNITUDE_ERROR"),
                explanation = "5/6 ≈ 0.833 > 0.8 > 7/9 (≈0.778)."
            )
        )

        private val HIGH_SCHOOL_TRIG = listOf(
            CuratedProblem(
                prompt = LocalizedText("sin(30°) = ?", "sin(30°) = ?"),
                correctLabel = "1/2",
                distractors = listOf("√3/2" to "TRIG_COFUNCTION_SWAP", "√2/2" to "TRIG_ANGLE_CONFUSION"),
                explanation = "sin(30°) = 1/2 (cos 30° is √3/2)."
            ),
            CuratedProblem(
                prompt = LocalizedText("cos(60°) = ?", "cos(60°) = ?"),
                correctLabel = "1/2",
                distractors = listOf("√3/2" to "TRIG_COFUNCTION_SWAP", "0" to "TRIG_BOUNDARY_ERROR"),
                explanation = "cos(60°) = sin(30°) = 1/2."
            ),
            CuratedProblem(
                prompt = LocalizedText("tan(45°) = ?", "tan(45°) = ?"),
                correctLabel = "1",
                distractors = listOf("√3" to "TRIG_ANGLE_CONFUSION", "1/2" to "TRIG_RATIO_ERROR"),
                explanation = "tan(45°) = sin(45°)/cos(45°) = 1."
            ),
            CuratedProblem(
                prompt = LocalizedText("sin(60°) = ?", "sin(60°) = ?"),
                correctLabel = "√3/2",
                distractors = listOf("1/2" to "TRIG_COFUNCTION_SWAP", "√3" to "TRIG_RATIO_ERROR"),
                explanation = "sin(60°) = √3/2."
            ),
            CuratedProblem(
                prompt = LocalizedText("tan(60°) = ?", "tan(60°) = ?"),
                correctLabel = "√3",
                distractors = listOf("1/√3" to "TRIG_RECIPROCAL_SWAP", "√3/2" to "TRIG_RATIO_ERROR"),
                explanation = "tan(60°) = sin(60°)/cos(60°) = √3."
            )
        )

        private val HIGH_SCHOOL_LOGS = listOf(
            CuratedProblem(
                prompt = LocalizedText("log₂(32) = ?", "log₂(32) = ?"),
                correctLabel = "5",
                distractors = listOf("4" to "LOG_EXPONENT_OFF_BY_ONE", "16" to "LOG_DIVISION_CONFUSION"),
                explanation = "2⁵ = 32, so log₂(32) = 5."
            ),
            CuratedProblem(
                prompt = LocalizedText("log₁₀(1000) = ?", "log₁₀(1000) = ?"),
                correctLabel = "3",
                distractors = listOf("2" to "LOG_ZERO_COUNT_ERROR", "100" to "LOG_DIVISION_CONFUSION"),
                explanation = "10³ = 1000, so log₁₀(1000) = 3."
            ),
            CuratedProblem(
                prompt = LocalizedText("log₃(27) = ?", "log₃(27) = ?"),
                correctLabel = "3",
                distractors = listOf("9" to "LOG_DIVISION_CONFUSION", "4" to "LOG_EXPONENT_OFF_BY_ONE"),
                explanation = "3³ = 27, so log₃(27) = 3."
            ),
            CuratedProblem(
                prompt = LocalizedText("log₂(1/4) = ?", "log₂(1/4) = ?"),
                correctLabel = "-2",
                distractors = listOf("2" to "LOG_SIGN_ERROR", "1/2" to "LOG_RECIPROCAL_CONFUSION"),
                explanation = "2⁻² = 1/4, so log₂(1/4) = -2."
            ),
            CuratedProblem(
                prompt = LocalizedText("ln(e⁴) = ?", "ln(e⁴) = ?"),
                correctLabel = "4",
                distractors = listOf("e⁴" to "LOG_INVERSE_CONFUSION", "1" to "LOG_IDENTITY_ERROR"),
                explanation = "ln(e^x) = x, so ln(e⁴) = 4."
            )
        )

        private val HIGH_SCHOOL_POWERS = listOf(
            CuratedProblem(
                prompt = LocalizedText("2⁵ = ?", "2⁵ = ?"),
                correctLabel = "32",
                distractors = listOf("10" to "EXPONENT_MULTIPLY_CONFUSION", "64" to "EXPONENT_OFF_BY_ONE"),
                explanation = "2⁵ = 2×2×2×2×2 = 32."
            ),
            CuratedProblem(
                prompt = LocalizedText("27^(1/3) = ?", "27^(1/3) = ?"),
                correctLabel = "3",
                distractors = listOf("9" to "FRACTIONAL_EXPONENT_DIVIDE", "6" to "ROOT_ESTIMATION_ERROR"),
                explanation = "Cube root of 27 is 3 since 3³ = 27."
            ),
            CuratedProblem(
                prompt = LocalizedText("4^(3/2) = ?", "4^(3/2) = ?"),
                correctLabel = "8",
                distractors = listOf("6" to "EXPONENT_MULTIPLY_CONFUSION", "16" to "FRACTIONAL_EXPONENT_ORDER"),
                explanation = "(√4)³ = 2³ = 8."
            ),
            CuratedProblem(
                prompt = LocalizedText("(-2)⁴ = ?", "(-2)⁴ = ?"),
                correctLabel = "16",
                distractors = listOf("-16" to "EVEN_POWER_SIGN_ERROR", "-8" to "EXPONENT_MULTIPLY_CONFUSION"),
                explanation = "An even power of a negative number is positive: (-2)⁴ = 16."
            )
        )

        private val UNDERGRAD_CALCULUS = listOf(
            CuratedProblem(
                prompt = LocalizedText("d/dx (x³) = ?", "d/dx (x³) = ?"),
                correctLabel = "3x²",
                distractors = listOf("x²" to "POWER_RULE_COEFF_OMIT", "3x³" to "POWER_RULE_DEGREE_ERROR"),
                explanation = "By power rule, d/dx(xⁿ) = n·xⁿ⁻¹, giving 3x²."
            ),
            CuratedProblem(
                prompt = LocalizedText("d/dx (cos x) = ?", "d/dx (cos x) = ?"),
                correctLabel = "-sin x",
                distractors = listOf("sin x" to "DERIVATIVE_SIGN_ERROR", "-cos x" to "TRIG_DERIVATIVE_CONFUSION"),
                explanation = "The derivative of cos(x) is -sin(x)."
            ),
            CuratedProblem(
                prompt = LocalizedText("d/dx (e^(2x)) = ?", "d/dx (e^(2x)) = ?"),
                correctLabel = "2e^(2x)",
                distractors = listOf("e^(2x)" to "CHAIN_RULE_OMISSION", "2xe^(2x)" to "CHAIN_RULE_VARIABLE_ERROR"),
                explanation = "By chain rule, d/dx(e^(2x)) = 2·e^(2x)."
            ),
            CuratedProblem(
                prompt = LocalizedText("∫ 2x dx = ?", "∫ 2x dx = ?"),
                correctLabel = "x² + C",
                distractors = listOf("2x² + C" to "INTEGRAL_POWER_RULE_ERROR", "2 + C" to "DIFF_INTEGRAL_CONFUSION"),
                explanation = "∫ 2x dx = 2·(x²/2) + C = x² + C."
            ),
            CuratedProblem(
                prompt = LocalizedText("∫ (1/x) dx = ?", "∫ (1/x) dx = ?"),
                correctLabel = "ln|x| + C",
                distractors = listOf("-1/x² + C" to "DIFF_INTEGRAL_CONFUSION", "x⁰ + C" to "POWER_RULE_MINUS_ONE"),
                explanation = "The antiderivative of 1/x is ln|x| + C."
            )
        )

        private val UNDERGRAD_LIMITS = listOf(
            CuratedProblem(
                prompt = LocalizedText("lim(x→0) sin(x)/x", "lim(x→0) sin(x)/x"),
                correctLabel = "1",
                distractors = listOf("0" to "LIMIT_ZERO_OVER_ZERO", "∞" to "LIMIT_DIVERGENCE_CONFUSION"),
                explanation = "Standard trigonometric limit: lim(x→0) sin(x)/x = 1."
            ),
            CuratedProblem(
                prompt = LocalizedText("lim(x→∞) (3x²+1)/(x²-2)", "lim(x→∞) (3x²+1)/(x²-2)"),
                correctLabel = "3",
                distractors = listOf("∞" to "RATIONAL_LIMIT_DEGREE", "-1/2" to "RATIONAL_LIMIT_CONSTANTS"),
                explanation = "Equal degrees in numerator and denominator give ratio of leading coefficients: 3/1 = 3."
            ),
            CuratedProblem(
                prompt = LocalizedText("lim(x→0) (e^x - 1)/x", "lim(x→0) (e^x - 1)/x"),
                correctLabel = "1",
                distractors = listOf("0" to "LIMIT_ZERO_OVER_ZERO", "e" to "EXPONENTIAL_LIMIT_CONFUSION"),
                explanation = "This is the derivative of e^x at x = 0, which equals e⁰ = 1."
            ),
            CuratedProblem(
                prompt = LocalizedText("lim(x→2) (x²-4)/(x-2)", "lim(x→2) (x²-4)/(x-2)"),
                correctLabel = "4",
                distractors = listOf("0" to "LIMIT_ZERO_OVER_ZERO", "2" to "FACTOR_CANCELLATION_ERROR"),
                explanation = "(x²-4)/(x-2) = x + 2 for x ≠ 2, so the limit as x→2 is 4."
            )
        )

        private val UNDERGRAD_COMPLEX = listOf(
            CuratedProblem(
                prompt = LocalizedText("e^(iπ) = ?", "e^(iπ) = ?"),
                correctLabel = "-1",
                distractors = listOf("1" to "EULER_IDENTITY_SIGN", "i" to "EULER_ANGLE_CONFUSION"),
                explanation = "Euler's identity: e^(iπ) = cos(π) + i·sin(π) = -1."
            ),
            CuratedProblem(
                prompt = LocalizedText("|3 + 4i| = ?", "|3 + 4i| = ?"),
                correctLabel = "5",
                distractors = listOf("7" to "MODULUS_SUM_CONFUSION", "25" to "MODULUS_FORGOT_SQRT"),
                explanation = "|3 + 4i| = √(3² + 4²) = √25 = 5."
            ),
            CuratedProblem(
                prompt = LocalizedText("i³ = ?", "i³ = ?"),
                correctLabel = "-i",
                distractors = listOf("i" to "IMAGINARY_POWER_CYCLE", "-1" to "IMAGINARY_POWER_CYCLE"),
                explanation = "i³ = i² · i = (-1) · i = -i."
            ),
            CuratedProblem(
                prompt = LocalizedText("(1 + i)² = ?", "(1 + i)² = ?"),
                correctLabel = "2i",
                distractors = listOf("2" to "COMPLEX_SQUARE_SIGN", "1 + i²" to "BINOMIAL_CROSS_TERM_OMIT"),
                explanation = "(1 + i)² = 1 + 2i + i² = 1 + 2i - 1 = 2i."
            )
        )

        private val PHD_ASYMPTOTICS = listOf(
            CuratedProblem(
                prompt = LocalizedText("Fastest growing lane (n→∞)", "দ্রুততম বর্ধনশীল পথ (n→∞)"),
                correctLabel = "n!",
                distractors = listOf("2^n" to "ASYMPTOTIC_EXP_VS_FACTORIAL", "n^10" to "ASYMPTOTIC_POLY_VS_FACTORIAL"),
                explanation = "By Stirling's approximation, n! ~ √(2πn)(n/e)^n dominates 2^n and any polynomial n^10."
            ),
            CuratedProblem(
                prompt = LocalizedText("Fastest growing lane (n→∞)", "দ্রুততম বর্ধনশীল পথ (n→∞)"),
                correctLabel = "n^n",
                distractors = listOf("n!" to "ASYMPTOTIC_STIRLING_DOMINANCE", "2^(2n)" to "ASYMPTOTIC_EXP_DOMINANCE"),
                explanation = "n^n = e^(n ln n) strictly dominates n! ~ (n/e)^n and 4^n."
            ),
            CuratedProblem(
                prompt = LocalizedText("Fastest growing lane (n→∞)", "দ্রুততম বর্ধনশীল পথ (n→∞)"),
                correctLabel = "2^n",
                distractors = listOf("n^100" to "ASYMPTOTIC_POLY_VS_EXP", "(log n)^50" to "ASYMPTOTIC_POLYLOG_CONFUSION"),
                explanation = "Any exponential c^n (c > 1) eventually outgrows every polynomial n^k."
            ),
            CuratedProblem(
                prompt = LocalizedText("Fastest growing lane (n→∞)", "দ্রুততম বর্ধনশীল পথ (n→∞)"),
                correctLabel = "n²",
                distractors = listOf("n log n" to "ASYMPTOTIC_LINEARITHMIC", "√n" to "ASYMPTOTIC_SUBLINEAR"),
                explanation = "n² grows strictly faster than n log n and √n as n → ∞."
            )
        )

        private val PHD_FERMI = listOf(
            CuratedProblem(
                prompt = LocalizedText("Fermi: Seconds in 1 year", "ফার্মি অনুমান: ১ বছরে সেকেন্ড"),
                correctLabel = "~3×10⁷",
                distractors = listOf("~3×10⁵" to "ORDER_OF_MAGNITUDE_SHIFT", "~3×10⁹" to "ORDER_OF_MAGNITUDE_SHIFT"),
                explanation = "365 × 24 × 3600 ≈ 3.15 × 10⁷ seconds (often remembered as π × 10⁷)."
            ),
            CuratedProblem(
                prompt = LocalizedText("Fermi: Speed of light (m/s)", "ফার্মি অনুমান: আলোর বেগ (m/s)"),
                correctLabel = "~3×10⁸",
                distractors = listOf("~3×10⁶" to "ORDER_OF_MAGNITUDE_SHIFT", "~3×10¹⁰" to "ORDER_OF_MAGNITUDE_SHIFT"),
                explanation = "c ≈ 2.998 × 10⁸ m/s (3 × 10¹⁰ is in cm/s)."
            ),
            CuratedProblem(
                prompt = LocalizedText("Fermi: Earth circumference (m)", "ফার্মি অনুমান: পৃথিবীর পরিধি (m)"),
                correctLabel = "~4×10⁷",
                distractors = listOf("~4×10⁵" to "ORDER_OF_MAGNITUDE_SHIFT", "~4×10⁹" to "ORDER_OF_MAGNITUDE_SHIFT"),
                explanation = "Earth's circumference is ~40,000 km = 4 × 10⁷ m."
            ),
            CuratedProblem(
                prompt = LocalizedText("Fermi: Heartbeats per day", "ফার্মি অনুমান: দিনে হৃদস্পন্দন"),
                correctLabel = "~10⁵",
                distractors = listOf("~10³" to "ORDER_OF_MAGNITUDE_SHIFT", "~10⁷" to "ORDER_OF_MAGNITUDE_SHIFT"),
                explanation = "~70 beats/min × 1440 min/day ≈ 1.0 × 10⁵ heartbeats."
            )
        )

        private val PHD_OPERATORS = listOf(
            CuratedProblem(
                prompt = LocalizedText("Eigenvalue of d/dx on e^(λx)", "e^(λx)-এ d/dx-এর আইগেনমান"),
                correctLabel = "λ",
                distractors = listOf("λx" to "OPERATOR_EIGENVALUE_VAR", "e^λ" to "OPERATOR_EIGENVALUE_EXP"),
                explanation = "(d/dx) e^(λx) = λ·e^(λx), so the eigenvalue is λ."
            ),
            CuratedProblem(
                prompt = LocalizedText("Spectrum of Hermitian matrix", "হার্মিশিয়ান ম্যাট্রিক্সের স্পেকট্রাম"),
                correctLabel = "Real (ℝ)",
                distractors = listOf("Unit circle" to "UNITARY_HERMITIAN_SWAP", "Pure imaginary" to "SKEW_HERMITIAN_SWAP"),
                explanation = "Every Hermitian operator (A = A†) has strictly real eigenvalues."
            ),
            CuratedProblem(
                prompt = LocalizedText("Eigenvalues of projection P²=P", "প্রজেকশন P²=P-এর আইগেনমান"),
                correctLabel = "{0, 1}",
                distractors = listOf("{-1, 1}" to "INVOLUTION_PROJECTION_SWAP", "{0, i}" to "SPECTRAL_THEORY_CONFUSION"),
                explanation = "If P²v = Pv and Pv = λv, then λ² = λ, so λ ∈ {0, 1}."
            ),
            CuratedProblem(
                prompt = LocalizedText("Eigenvalues of unitary U", "ইউনিটারি U-এর আইগেনমান"),
                correctLabel = "|λ| = 1",
                distractors = listOf("λ ∈ ℝ" to "UNITARY_HERMITIAN_SWAP", "λ > 0" to "POSITIVE_DEFINITE_SWAP"),
                explanation = "Unitary operators preserve norm (‖Uv‖ = ‖v‖), forcing |λ| = 1."
            ),
            CuratedProblem(
                prompt = LocalizedText("Commutator [x, d/dx]", "কমিউটেটর [x, d/dx]"),
                correctLabel = "-1",
                distractors = listOf("1" to "COMMUTATOR_SIGN_ERROR", "0" to "OPERATOR_COMMUTING_ERROR"),
                explanation = "[x, d/dx]f = x f' - (x f)' = x f' - (f + x f') = -f, so [x, d/dx] = -1."
            )
        )
    }
}
