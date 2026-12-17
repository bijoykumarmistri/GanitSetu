package com.ganitsetu.app.data.generator

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.ChoiceOption
import com.ganitsetu.app.data.model.Lesson
import com.ganitsetu.app.data.model.LessonStep
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.model.VisualExplanation
import com.ganitsetu.app.data.preferences.AppLanguage
import com.ganitsetu.app.ui.i18n.formatNumberForTier
import kotlin.math.abs
import kotlin.random.Random

/**
 * Six structured primary-school (Classes 1–5) mathematical skill domains supported by
 * [PrimaryQuestionBankEngine].
 */
enum class PrimarySkillDomain(
    val displayTitle: LocalizedText,
) {
    PLACE_VALUE(LocalizedText("Place Value", "স্থানীয় মান")),
    ADDITION(LocalizedText("Addition", "যোগ")),
    SUBTRACTION(LocalizedText("Subtraction", "বিয়োগ")),
    MULTIPLICATION(LocalizedText("Multiplication", "গুণ")),
    DIVISION(LocalizedText("Division", "ভাগ")),
    WORD_PROBLEMS(LocalizedText("Word Problems", "বাস্তব সমস্যা")),
}

/**
 * Primary class difficulty bands mapped to levels 1, 2, and 3.
 */
enum class PrimaryDifficulty(
    val level: Int,
    val label: LocalizedText,
) {
    CLASS_1_2(1, LocalizedText("Class 1–2", "শ্রেণি ১–২")),
    CLASS_3(2, LocalizedText("Class 3", "শ্রেণি ৩")),
    CLASS_4_5(3, LocalizedText("Class 4–5", "শ্রেণি ৪–৫")),
    ;

    companion object {
        fun fromLevel(level: Int): PrimaryDifficulty =
            entries.firstOrNull { it.level == level } ?: CLASS_1_2
    }
}

/**
 * Verification metadata emitted alongside each generated [LessonStep.MultipleChoiceStep]
 * so unit tests can independently recompute and audit every generated question.
 */
data class GeneratedQuestionAudit(
    val domain: PrimarySkillDomain,
    val difficulty: Int,
    val templateType: String,
    val operandA: Int,
    val operandB: Int = 0,
    val operandC: Int = 0,
    val expectedIntAnswer: Int,
    val expectedRemainder: Int? = null,
    val signature: String,
)

data class GeneratedPrimaryQuestion(
    val step: LessonStep.MultipleChoiceStep,
    val audit: GeneratedQuestionAudit,
)

private data class DistractorSpec(
    val textEn: String,
    val textBn: String,
    val tag: String,
    val explanation: VisualExplanation,
)

/**
 * Deterministic, offline-first procedural question bank for GanitSetu's `FOUNDATIONAL`
 * (Classes 1–5) curriculum. Every generated MCQ computes the exact mathematical answer
 * programmatically and pairs each of its 3 wrong options with a pedagogically realistic
 * misconception tag and bilingual (`en` + `bn`) step-by-step remediation.
 */
class PrimaryQuestionBankEngine {

    private val names = listOf(
        "Riya" to "রিয়া",
        "Aarav" to "আরভ",
        "Mitu" to "মিতু",
        "Titu" to "টিটু",
        "Rohan" to "রোহান",
        "Diya" to "দিয়া",
        "Priya" to "প্রিয়া",
        "Sayan" to "সায়ন",
        "Ananya" to "অনন্যা",
        "Kabita" to "কবিতা",
    )

    /**
     * Generates a single deterministic question for the given [domain] and [difficulty] (1..3).
     */
    fun generateQuestion(
        domain: PrimarySkillDomain,
        difficulty: Int,
        seed: Long,
        index: Int = 0,
        useBengaliNumerals: Boolean = true,
    ): GeneratedPrimaryQuestion {
        val clampedLevel = difficulty.coerceIn(1, 3)
        val rng = Random(seed xor (index.toLong() * 0x9E3779B97F4A7C15UL.toLong()))
        val stepId = "gen_${domain.name.lowercase()}_l${clampedLevel}_${index}_${abs(seed % 100000)}"
        return when (domain) {
            PrimarySkillDomain.PLACE_VALUE -> generatePlaceValue(stepId, clampedLevel, rng, useBengaliNumerals)
            PrimarySkillDomain.ADDITION -> generateAddition(stepId, clampedLevel, rng, useBengaliNumerals)
            PrimarySkillDomain.SUBTRACTION -> generateSubtraction(stepId, clampedLevel, rng, useBengaliNumerals)
            PrimarySkillDomain.MULTIPLICATION -> generateMultiplication(stepId, clampedLevel, rng, useBengaliNumerals)
            PrimarySkillDomain.DIVISION -> generateDivision(stepId, clampedLevel, rng, useBengaliNumerals)
            PrimarySkillDomain.WORD_PROBLEMS -> generateWordProblem(stepId, clampedLevel, rng, useBengaliNumerals)
        }
    }

    /**
     * Generates a non-repeating set of [count] questions for a specific [domain] or for
     * Mixed Primary Drill when [domain] is `null`.
     */
    fun generateQuestionSet(
        domain: PrimarySkillDomain?,
        difficulty: Int,
        count: Int,
        seed: Long,
        useBengaliNumerals: Boolean = true,
    ): List<GeneratedPrimaryQuestion> {
        val clampedLevel = difficulty.coerceIn(1, 3)
        val targetCount = count.coerceAtLeast(1)
        val allDomains = PrimarySkillDomain.entries
        val results = ArrayList<GeneratedPrimaryQuestion>(targetCount)
        val usedSignatures = HashSet<String>()
        var attempt = 0

        while (results.size < targetCount && attempt < targetCount * 12) {
            val idx = results.size
            val activeDomain = domain ?: allDomains[(idx + abs((seed % allDomains.size).toInt())) % allDomains.size]
            val candidate = generateQuestion(
                domain = activeDomain,
                difficulty = clampedLevel,
                seed = seed + attempt * 31L,
                index = idx,
                useBengaliNumerals = useBengaliNumerals,
            )
            val isBackToBackDuplicate = results.lastOrNull()?.audit?.signature == candidate.audit.signature
            if (!isBackToBackDuplicate && (candidate.audit.signature !in usedSignatures || attempt > targetCount * 8)) {
                usedSignatures.add(candidate.audit.signature)
                results.add(candidate)
            }
            attempt++
        }
        return results
    }

    /**
     * Wraps a freshly generated practice set into a standard [Lesson] so it runs directly
     * inside `LessonPlayerScreen` with full misconception sheets and Room logging.
     */
    fun generateSessionLesson(
        domain: PrimarySkillDomain?,
        difficulty: Int,
        questionCount: Int,
        seed: Long,
        useBengaliNumerals: Boolean = true,
    ): Lesson {
        val clampedLevel = difficulty.coerceIn(1, 3)
        val diffBand = PrimaryDifficulty.fromLevel(clampedLevel)
        val questions = generateQuestionSet(
            domain = domain,
            difficulty = clampedLevel,
            count = questionCount,
            seed = seed,
            useBengaliNumerals = useBengaliNumerals,
        )
        val domainNameEn = domain?.displayTitle?.en ?: "Mixed Primary Drill"
        val domainNameBn = domain?.displayTitle?.bn ?: "মিশ্র প্রাথমিক অনুশীলন"
        val countBn = fmt(questionCount, useBengaliNumerals)

        return Lesson(
            id = "primary_bank_${domain?.name?.lowercase() ?: "mixed"}_l${clampedLevel}_${questionCount}_$seed",
            moduleId = "mod_primary_skill_bank",
            title = LocalizedText(
                en = "$domainNameEn (${diffBand.label.en})",
                bn = "$domainNameBn (${diffBand.label.bn})",
            ),
            conceptSummary = LocalizedText(
                en = "$questionCount freshly generated ${diffBand.label.en} questions with step-by-step misconception coaching.",
                bn = "${diffBand.label.bn}-এর জন্য সদ্য তৈরি ${countBn}টি প্রশ্ন ও ধাপে ধাপে ভুল সংশোধনের ব্যাখ্যা।",
            ),
            steps = questions.map { it.step },
        )
    }

    // -------------------------------------------------------------------------
    // 1. PLACE_VALUE
    // -------------------------------------------------------------------------

    private fun generatePlaceValue(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        return when (rng.nextInt(4)) {
            0 -> generatePlaceValueDigitValue(stepId, difficulty, rng, bnNums)
            1 -> generatePlaceValueExpandedToStandard(stepId, difficulty, rng, bnNums)
            2 -> generatePlaceValueBeforeAfter(stepId, difficulty, rng, bnNums)
            else -> generatePlaceValueCompare(stepId, difficulty, rng, bnNums)
        }
    }

    private fun generatePlaceValueDigitValue(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        val number = when (difficulty) {
            1 -> rng.nextInt(21, 99)
            2 -> rng.nextInt(123, 987)
            else -> rng.nextInt(1234, 9876)
        }
        val digits = number.toString()
        // Pick a non-zero digit in Tens, Hundreds, or Thousands so placeValue != faceValue
        val eligiblePositions = (0 until digits.length - 1).filter { digits[it] != '0' }
        val pos = eligiblePositions[rng.nextInt(eligiblePositions.size)]
        val digit = digits[pos].digitToInt()
        val power = pow10(digits.length - 1 - pos)
        val correct = digit * power
        val placeEn = placeNameEn(power)
        val placeBn = placeNameBn(power)

        val numBn = fmt(number, bnNums)
        val digBn = fmt(digit, bnNums)
        val powBn = fmt(power, bnNums)
        val corBn = fmt(correct, bnNums)

        val wrong1 = digit // Face value
        val wrong2 = if (power >= 100) digit * (power / 10) else digit * 100
        val wrong3 = if (power <= 100) digit * (power * 10) else digit * 10

        val distractors = listOf(
            DistractorSpec(
                textEn = wrong1.toString(),
                textBn = fmt(wrong1, bnNums),
                tag = "place_value_face_value_confusion",
                explanation = VisualExplanation(
                    title = LocalizedText("That is the face value, not the place value", "এটি প্রকৃত মান, স্থানীয় মান নয়"),
                    explanation = LocalizedText(
                        "$digit is the face value. Because $digit sits in the $placeEn place of $number, multiply by $power: $digit × $power = $correct.",
                        "$digBn হলো প্রকৃত মান। $numBn সংখ্যায় $digBn আছে $placeBn-এর ঘরে, তাই $powBn দিয়ে গুণ করতে হবে: $digBn × $powBn = $corBn।",
                    ),
                    visualCue = LocalizedText("$digit in $placeEn = $correct", "$placeBn-এর ঘরে $digBn = $corBn"),
                    latexBreakdown = "$digit \\times $power = $correct",
                ),
            ),
            DistractorSpec(
                textEn = wrong2.toString(),
                textBn = fmt(wrong2, bnNums),
                tag = "zero_placeholder_omission",
                explanation = VisualExplanation(
                    title = LocalizedText("Count the zeros for the $placeEn place", "$placeBn-এর ঘরের শূন্যগুলো ঠিকমতো গোনো"),
                    explanation = LocalizedText(
                        "In $number, $digit is in the $placeEn place ($power), so its place value is $digit × $power = $correct, not $wrong2.",
                        "$numBn সংখ্যায় $digBn আছে $placeBn-এর ঘরে ($powBn), তাই স্থানীয় মান হবে $corBn, ${fmt(wrong2, bnNums)} নয়।",
                    ),
                    latexBreakdown = "$digit \\times $power = $correct",
                ),
            ),
            DistractorSpec(
                textEn = wrong3.toString(),
                textBn = fmt(wrong3, bnNums),
                tag = "digit_reversal",
                explanation = VisualExplanation(
                    title = LocalizedText("Check the digit's exact position", "অঙ্কটির সঠিক ঘর আবার দেখো"),
                    explanation = LocalizedText(
                        "Count places from right to left (Ones, Tens, Hundreds, Thousands). In $number, $digit is in the $placeEn place, giving $correct.",
                        "ডান থেকে বামে ঘর গোনো (একক, দশক, শতক, হাজার)। $numBn-এ $digBn আছে $placeBn-এর ঘরে, তাই উত্তর $corBn।",
                    ),
                    latexBreakdown = "$digit \\times $power = $correct",
                ),
            ),
        )

        val step = buildMcqStep(
            stepId = stepId,
            question = LocalizedText(
                en = "In the number $number, what is the place value of the digit $digit?",
                bn = "$numBn সংখ্যাটিতে $digBn অঙ্কটির স্থানীয় মান কত?",
            ),
            latexPrompt = "$number \\rightarrow \\text{Place value of } $digit",
            correctEn = correct.toString(),
            correctBn = corBn,
            distractors = distractors,
            correctExplanation = LocalizedText(
                en = "In $number, $digit is in the $placeEn place, so its place value is $digit × $power = $correct.",
                bn = "$numBn সংখ্যায় $digBn আছে $placeBn-এর ঘরে, তাই এর স্থানীয় মান $digBn × $powBn = $corBn।",
            ),
            rng = rng,
            bnNums = bnNums,
        )
        return GeneratedPrimaryQuestion(
            step = step,
            audit = GeneratedQuestionAudit(
                domain = PrimarySkillDomain.PLACE_VALUE,
                difficulty = difficulty,
                templateType = "PLACE_VALUE_DIGIT",
                operandA = number,
                operandB = digit,
                operandC = power,
                expectedIntAnswer = correct,
                signature = "pv_digit_${number}_${pos}",
            ),
        )
    }

    private fun generatePlaceValueExpandedToStandard(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        val high = rng.nextInt(1, 10)
        val low = rng.nextInt(1, 10)
        val ans: Int
        val expEn: String
        val expBn: String
        val d1: Int
        val d2: Int
        val d3: Int
        when (difficulty) {
            1 -> {
                ans = high * 10 + low
                expEn = "${high * 10} + $low"
                expBn = "${fmt(high * 10, bnNums)} + ${fmt(low, bnNums)}"
                d1 = high + low
                d2 = low * 10 + high
                d3 = high * 100 + low
            }
            2 -> {
                ans = high * 100 + low
                expEn = "${high * 100} + $low"
                expBn = "${fmt(high * 100, bnNums)} + ${fmt(low, bnNums)}"
                d1 = high * 10 + low
                d2 = high * 100 + low * 10
                d3 = high * 1000 + low
            }
            else -> {
                val tens = rng.nextInt(1, 10)
                ans = high * 1000 + tens * 10 + low
                expEn = "${high * 1000} + ${tens * 10} + $low"
                expBn = "${fmt(high * 1000, bnNums)} + ${fmt(tens * 10, bnNums)} + ${fmt(low, bnNums)}"
                d1 = high * 100 + tens * 10 + low
                d2 = high * 1000 + tens * 100 + low
                d3 = high * 1000 + low * 10 + tens
            }
        }
        val ansBn = fmt(ans, bnNums)

        val distractors = listOf(
            DistractorSpec(
                textEn = d1.toString(),
                textBn = fmt(d1, bnNums),
                tag = "zero_placeholder_omission",
                explanation = VisualExplanation(
                    title = LocalizedText("Keep a 0 in every empty place!", "খালি ঘরে অবশ্যই ০ বসাতে হবে!"),
                    explanation = LocalizedText(
                        "When a place has no value, write 0 to hold that place. Combining $expEn gives $ans, not $d1.",
                        "কোনো ঘর খালি থাকলে সেখানে ০ বসাতে হয়। $expBn যোগ করলে $ansBn হয়, ${fmt(d1, bnNums)} নয়।",
                    ),
                    latexBreakdown = "$expEn = $ans",
                ),
            ),
            DistractorSpec(
                textEn = d2.toString(),
                textBn = fmt(d2, bnNums),
                tag = "digit_reversal",
                explanation = VisualExplanation(
                    title = LocalizedText("Digits were placed in the wrong order", "অঙ্কগুলোর ঘর উল্টে গেছে"),
                    explanation = LocalizedText(
                        "Match each addend to its exact place (Thousands, Hundreds, Tens, Ones): $expEn = $ans.",
                        "প্রতিটি সংখ্যাকে তার সঠিক ঘরে বসাও (হাজার, শতক, দশক, একক): $expBn = $ansBn।",
                    ),
                    latexBreakdown = "$expEn = $ans",
                ),
            ),
            DistractorSpec(
                textEn = d3.toString(),
                textBn = fmt(d3, bnNums),
                tag = "place_value_face_value_confusion",
                explanation = VisualExplanation(
                    title = LocalizedText("Add place values instead of gluing digits together", "সংখ্যাগুলো পাশাপাশি না বসিয়ে স্থানীয় মান যোগ করো"),
                    explanation = LocalizedText(
                        "Carefully add the place values: $expEn = $ans.",
                        "স্থানীয় মানগুলো ঠিকমতো যোগ করো: $expBn = $ansBn।",
                    ),
                    latexBreakdown = "$expEn = $ans",
                ),
            ),
        )

        val step = buildMcqStep(
            stepId = stepId,
            question = LocalizedText(
                en = "Write the standard number for the expanded form: $expEn.",
                bn = "বিস্তারিত রূপটিকে সাধারণ সংখ্যায় লেখো: $expBn।",
            ),
            latexPrompt = "$expEn = ?",
            correctEn = ans.toString(),
            correctBn = ansBn,
            distractors = distractors,
            correctExplanation = LocalizedText(
                en = "Combining each place value gives $expEn = $ans.",
                bn = "প্রতিটি ঘরের মান যোগ করলে হয় $expBn = $ansBn।",
            ),
            rng = rng,
            bnNums = bnNums,
        )
        return GeneratedPrimaryQuestion(
            step = step,
            audit = GeneratedQuestionAudit(
                domain = PrimarySkillDomain.PLACE_VALUE,
                difficulty = difficulty,
                templateType = "PLACE_VALUE_EXPANDED",
                operandA = ans,
                expectedIntAnswer = ans,
                signature = "pv_exp_$ans",
            ),
        )
    }

    private fun generatePlaceValueBeforeAfter(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        val askAfter = rng.nextBoolean()
        val base = when (difficulty) {
            1 -> if (askAfter) rng.nextInt(1, 9) * 10 + 9 else rng.nextInt(2, 10) * 10
            2 -> if (askAfter) rng.nextInt(1, 9) * 100 + 99 else rng.nextInt(2, 10) * 100
            else -> if (askAfter) rng.nextInt(1, 9) * 1000 + 999 else rng.nextInt(2, 10) * 1000
        }
        val correct = if (askAfter) base + 1 else base - 1
        val opposite = if (askAfter) base - 1 else base + 1
        val offByTen = if (askAfter) base + 10 else (base - 10).coerceAtLeast(0)
        val wrongRollover = if (askAfter) base + 11 else (base - 91).coerceAtLeast(1)

        val baseBn = fmt(base, bnNums)
        val corBn = fmt(correct, bnNums)
        val qEn = if (askAfter) "Which number comes just AFTER $base?" else "Which number comes just BEFORE $base?"
        val qBn = if (askAfter) "$baseBn-এর ঠিক পরের সংখ্যা কোনটি?" else "$baseBn-এর ঠিক আগের সংখ্যা কোনটি?"
        val opStr = if (askAfter) "$base + 1 = $correct" else "$base - 1 = $correct"

        val distractors = listOf(
            DistractorSpec(
                textEn = opposite.toString(),
                textBn = fmt(opposite, bnNums),
                tag = "counting_off_by_one",
                explanation = VisualExplanation(
                    title = LocalizedText("Check whether you need BEFORE or AFTER", "আগের সংখ্যা নাকি পরের সংখ্যা—ভালো করে দেখো"),
                    explanation = LocalizedText(
                        if (askAfter) "Just AFTER means add 1: $base + 1 = $correct." else "Just BEFORE means subtract 1: $base − 1 = $correct.",
                        if (askAfter) "ঠিক পরের সংখ্যা মানে ১ যোগ করা: $baseBn + ১ = $corBn।" else "ঠিক আগের সংখ্যা মানে ১ বিয়োগ করা: $baseBn − ১ = $corBn।",
                    ),
                    latexBreakdown = opStr,
                ),
            ),
            DistractorSpec(
                textEn = offByTen.toString(),
                textBn = fmt(offByTen, bnNums),
                tag = "skip_count_step_error",
                explanation = VisualExplanation(
                    title = LocalizedText("Step by 1, not by 10", "১০ নয়, ঠিক ১ ধাপ এগোও বা পেছোও"),
                    explanation = LocalizedText(
                        "Moving by 10 jumps too far. Step by exactly 1 from $base to reach $correct.",
                        "১০ ঘর লাফালে বেশি হয়ে যায়। $baseBn থেকে ঠিক ১ ধাপ গেলে $corBn পাবে।",
                    ),
                    latexBreakdown = opStr,
                ),
            ),
            DistractorSpec(
                textEn = wrongRollover.toString(),
                textBn = fmt(wrongRollover, bnNums),
                tag = "zero_placeholder_omission",
                explanation = VisualExplanation(
                    title = LocalizedText("Watch how 9s and 0s roll over", "৯ ও ০-এর ঘর বদলানো খেয়াল করো"),
                    explanation = LocalizedText(
                        "When crossing a 9 or 0 boundary, carry or borrow cleanly across each place: $opStr.",
                        "৯ বা ০ পেরোনোর সময় প্রতিটি ঘর ঠিকভাবে বদলাও: $opStr।",
                    ),
                    latexBreakdown = opStr,
                ),
            ),
        )

        val step = buildMcqStep(
            stepId = stepId,
            question = LocalizedText(qEn, qBn),
            latexPrompt = if (askAfter) "$base + 1 = ?" else "$base - 1 = ?",
            correctEn = correct.toString(),
            correctBn = corBn,
            distractors = distractors,
            correctExplanation = LocalizedText(
                en = "Step by 1: $opStr.",
                bn = "ঠিক ১ ধাপ গুনে পাওয়া যায়: $corBn।",
            ),
            rng = rng,
            bnNums = bnNums,
        )
        return GeneratedPrimaryQuestion(
            step = step,
            audit = GeneratedQuestionAudit(
                domain = PrimarySkillDomain.PLACE_VALUE,
                difficulty = difficulty,
                templateType = if (askAfter) "PLACE_VALUE_AFTER" else "PLACE_VALUE_BEFORE",
                operandA = base,
                operandB = if (askAfter) 1 else -1,
                expectedIntAnswer = correct,
                signature = "pv_ba_${base}_$askAfter",
            ),
        )
    }

    private fun generatePlaceValueCompare(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        // Construct a largest number with a small ones digit, and traps with larger ones digits
        val (correct, trap1, trap2, trap3) = when (difficulty) {
            1 -> {
                val h = rng.nextInt(4, 9)
                val c = h * 10 + rng.nextInt(0, 4)
                val t1 = (h - 1) * 10 + 9
                val t2 = (h - 2) * 10 + 8
                val t3 = rng.nextInt(11, (h - 2) * 10)
                listOf(c, t1, t2, t3)
            }
            2 -> {
                val h = rng.nextInt(4, 9)
                val c = h * 100 + rng.nextInt(1, 3) * 10 + rng.nextInt(0, 3)
                val t1 = (h - 1) * 100 + 98
                val t2 = (h - 2) * 100 + 89
                val t3 = 99
                listOf(c, t1, t2, t3)
            }
            else -> {
                val th = rng.nextInt(4, 9)
                val c = th * 1000 + rng.nextInt(1, 3) * 100 + rng.nextInt(1, 4) * 10 + 1
                val t1 = (th - 1) * 1000 + 989
                val t2 = (th - 2) * 1000 + 998
                val t3 = 999
                listOf(c, t1, t2, t3)
            }
        }
        val corBn = fmt(correct, bnNums)
        val distractors = listOf(
            DistractorSpec(
                textEn = trap1.toString(),
                textBn = fmt(trap1, bnNums),
                tag = "compare_last_digit_only",
                explanation = VisualExplanation(
                    title = LocalizedText("Always compare from the LEFTMOST place first!", "সবসময় সবচেয়ে বামের ঘর আগে তুলনা করো!"),
                    explanation = LocalizedText(
                        "Even though $trap1 ends with larger digits, $correct has a larger leftmost place value, so $correct > $trap1.",
                        "${fmt(trap1, bnNums)}-এর শেষের অঙ্ক বড় হলেও $corBn-এর বামের ঘরের মান বড়, তাই $corBn > ${fmt(trap1, bnNums)}।",
                    ),
                    latexBreakdown = "$correct > $trap1",
                ),
            ),
            DistractorSpec(
                textEn = trap2.toString(),
                textBn = fmt(trap2, bnNums),
                tag = "digit_reversal",
                explanation = VisualExplanation(
                    title = LocalizedText("Check the highest place value digit", "সর্বোচ্চ স্থানীয় মানের অঙ্কটি দেখো"),
                    explanation = LocalizedText(
                        "Compare left to right: $correct is greater than $trap2.",
                        "বাম থেকে ডানে তুলনা করলে $corBn সংখ্যাটি ${fmt(trap2, bnNums)}-এর চেয়ে বড়।",
                    ),
                    latexBreakdown = "$correct > $trap2",
                ),
            ),
            DistractorSpec(
                textEn = trap3.toString(),
                textBn = fmt(trap3, bnNums),
                tag = "zero_placeholder_omission",
                explanation = VisualExplanation(
                    title = LocalizedText("More digits means a larger number!", "বেশি অঙ্ক মানে বড় সংখ্যা!"),
                    explanation = LocalizedText(
                        "$correct has more place value than $trap3, so $correct is the greatest number here.",
                        "$corBn-এর মান ${fmt(trap3, bnNums)}-এর চেয়ে অনেক বড়, তাই $corBn-ই সবচেয়ে বড় সংখ্যা।",
                    ),
                    latexBreakdown = "$correct > $trap3",
                ),
            ),
        )

        val step = buildMcqStep(
            stepId = stepId,
            question = LocalizedText(
                en = "Which of the following numbers is the GREATEST?",
                bn = "নিচের সংখ্যাগুলোর মধ্যে কোনটি সবচেয়ে বড়?",
            ),
            latexPrompt = null,
            correctEn = correct.toString(),
            correctBn = corBn,
            distractors = distractors,
            correctExplanation = LocalizedText(
                en = "Comparing from the leftmost place, $correct is the greatest number.",
                bn = "সবচেয়ে বামের ঘর থেকে তুলনা করলে $corBn সবচেয়ে বড় সংখ্যা।",
            ),
            rng = rng,
            bnNums = bnNums,
        )
        return GeneratedPrimaryQuestion(
            step = step,
            audit = GeneratedQuestionAudit(
                domain = PrimarySkillDomain.PLACE_VALUE,
                difficulty = difficulty,
                templateType = "PLACE_VALUE_COMPARE_MAX",
                operandA = correct,
                operandB = trap1,
                operandC = trap2,
                expectedIntAnswer = correct,
                signature = "pv_cmp_${correct}_${trap1}",
            ),
        )
    }

    // -------------------------------------------------------------------------
    // 2. ADDITION
    // -------------------------------------------------------------------------

    private fun generateAddition(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        val isThreeTerm = rng.nextInt(4) == 0
        if (isThreeTerm) {
            val a = when (difficulty) {
                1 -> rng.nextInt(5, 25)
                2 -> rng.nextInt(15, 65)
                else -> rng.nextInt(45, 185)
            }
            val b = when (difficulty) {
                1 -> rng.nextInt(4, 20)
                2 -> rng.nextInt(12, 55)
                else -> rng.nextInt(35, 145)
            }
            val c = when (difficulty) {
                1 -> rng.nextInt(3, 15)
                2 -> rng.nextInt(10, 45)
                else -> rng.nextInt(25, 125)
            }
            val correct = a + b + c
            val aBn = fmt(a, bnNums)
            val bBn = fmt(b, bnNums)
            val cBn = fmt(c, bnNums)
            val corBn = fmt(correct, bnNums)

            val distractors = listOf(
                DistractorSpec(
                    textEn = (correct - 10).coerceAtLeast(1).toString(),
                    textBn = fmt((correct - 10).coerceAtLeast(1), bnNums),
                    tag = "carry_forgotten",
                    explanation = VisualExplanation(
                        title = LocalizedText("Did you forget to add the carry?", "হাতের ১ যোগ করতে কি ভুলে গেছ?"),
                        explanation = LocalizedText(
                            "Add step by step: $a + $b = ${a + b}, then ${a + b} + $c = $correct.",
                            "ধাপে ধাপে যোগ করো: $aBn + $bBn = ${fmt(a + b, bnNums)}, তারপর ${fmt(a + b, bnNums)} + $cBn = $corBn।",
                        ),
                        latexBreakdown = "$a + $b + $c = $correct",
                    ),
                ),
                DistractorSpec(
                    textEn = (a + b).toString(),
                    textBn = fmt(a + b, bnNums),
                    tag = "missing_third_term",
                    explanation = VisualExplanation(
                        title = LocalizedText("Remember to add the third number ($c)!", "তৃতীয় সংখ্যা ($cBn) যোগ করতে ভুলো না!"),
                        explanation = LocalizedText(
                            "${a + b} is only $a + $b. Adding the third number $c gives ${a + b} + $c = $correct.",
                            "${fmt(a + b, bnNums)} হলো শুধু $aBn + $bBn। এর সাথে $cBn যোগ করলে $corBn হয়।",
                        ),
                        latexBreakdown = "${a + b} + $c = $correct",
                    ),
                ),
                DistractorSpec(
                    textEn = (correct + 10).toString(),
                    textBn = fmt(correct + 10, bnNums),
                    tag = "carry_added_twice",
                    explanation = VisualExplanation(
                        title = LocalizedText("Check the tens column carry", "দশকের ঘরের হাতের সংখ্যা আবার দেখো"),
                        explanation = LocalizedText(
                            "Adding carefully: $a + $b = ${a + b}, plus $c = $correct.",
                            "মন দিয়ে যোগ করো: $aBn + $bBn + $cBn = $corBn।",
                        ),
                        latexBreakdown = "$a + $b + $c = $correct",
                    ),
                ),
            )

            val step = buildMcqStep(
                stepId = stepId,
                question = LocalizedText(
                    en = "Find the sum: $a + $b + $c = ?",
                    bn = "যোগফল নির্ণয় করো: $aBn + $bBn + $cBn = ?",
                ),
                latexPrompt = "$a + $b + $c = ?",
                correctEn = correct.toString(),
                correctBn = corBn,
                distractors = distractors,
                correctExplanation = LocalizedText(
                    en = "$a + $b = ${a + b}, and ${a + b} + $c = $correct.",
                    bn = "$aBn + $bBn = ${fmt(a + b, bnNums)}, আর তার সাথে $cBn যোগ করলে হয় $corBn।",
                ),
                rng = rng,
                bnNums = bnNums,
            )
            return GeneratedPrimaryQuestion(
                step = step,
                audit = GeneratedQuestionAudit(
                    domain = PrimarySkillDomain.ADDITION,
                    difficulty = difficulty,
                    templateType = "ADDITION_3TERM",
                    operandA = a,
                    operandB = b,
                    operandC = c,
                    expectedIntAnswer = correct,
                    signature = "add3_${a}_${b}_$c",
                ),
            )
        }

        // 2-term addition with guaranteed carry at levels 2 & 3 (and mixed at level 1)
        val (a, b) = when (difficulty) {
            1 -> {
                val withCarry = rng.nextBoolean()
                if (withCarry) {
                    val o1 = rng.nextInt(5, 10)
                    val o2 = rng.nextInt(10 - o1, 10)
                    (rng.nextInt(1, 6) * 10 + o1) to (rng.nextInt(1, 4) * 10 + o2)
                } else {
                    val o1 = rng.nextInt(1, 6)
                    val o2 = rng.nextInt(1, 10 - o1)
                    (rng.nextInt(1, 6) * 10 + o1) to (rng.nextInt(1, 4) * 10 + o2)
                }
            }
            2 -> {
                val o1 = rng.nextInt(5, 10)
                val o2 = rng.nextInt(10 - o1, 10)
                (rng.nextInt(12, 58) * 10 + o1) to (rng.nextInt(11, 38) * 10 + o2)
            }
            else -> {
                val o1 = rng.nextInt(6, 10)
                val o2 = rng.nextInt(10 - o1, 10)
                val t1 = rng.nextInt(5, 10)
                val t2 = rng.nextInt(10 - t1, 10)
                (rng.nextInt(2, 6) * 100 + t1 * 10 + o1) to (rng.nextInt(1, 4) * 100 + t2 * 10 + o2)
            }
        }
        val correct = a + b
        val aBn = fmt(a, bnNums)
        val bBn = fmt(b, bnNums)
        val corBn = fmt(correct, bnNums)
        val hasOnesCarry = (a % 10) + (b % 10) >= 10
        val forgotCarry = if (hasOnesCarry) correct - 10 else (correct - 10).coerceAtLeast(1)
        val extraCarry = correct + 10
        val swappedSub = abs(a - b).takeIf { it > 0 && it != correct && it != forgotCarry } ?: (correct + 1)

        val distractors = listOf(
            DistractorSpec(
                textEn = forgotCarry.toString(),
                textBn = fmt(forgotCarry, bnNums),
                tag = "carry_forgotten",
                explanation = VisualExplanation(
                    title = LocalizedText("Don't forget the carried 1 ten!", "হাতের ১ দশক যোগ করতে ভুলে গেছ!"),
                    explanation = LocalizedText(
                        "Ones: ${a % 10} + ${b % 10} = ${(a % 10) + (b % 10)}. Carry 1 ten to the tens column! Adding carefully gives $a + $b = $correct.",
                        "এককের ঘরে ${fmt(a % 10, bnNums)} + ${fmt(b % 10, bnNums)} = ${fmt((a % 10) + (b % 10), bnNums)}। হাতের ১ দশকের ঘরে যোগ করতে হবে! তাই $aBn + $bBn = $corBn।",
                    ),
                    latexBreakdown = "$a + $b = $correct",
                ),
            ),
            DistractorSpec(
                textEn = extraCarry.toString(),
                textBn = fmt(extraCarry, bnNums),
                tag = "carry_added_twice",
                explanation = VisualExplanation(
                    title = LocalizedText("Check the tens column—carry only once", "দশকের ঘরে হাতের ১ একবারই যোগ হবে"),
                    explanation = LocalizedText(
                        "Adding $a + $b step by step gives $correct (not $extraCarry).",
                        "ধাপে ধাপে $aBn + $bBn যোগ করলে $corBn হয় (${fmt(extraCarry, bnNums)} নয়)।",
                    ),
                    latexBreakdown = "$a + $b = $correct",
                ),
            ),
            DistractorSpec(
                textEn = swappedSub.toString(),
                textBn = fmt(swappedSub, bnNums),
                tag = "word_problem_operation_swap",
                explanation = VisualExplanation(
                    title = LocalizedText("Check the + sign carefully", "যোগ চিহ্ন (+) ভালো করে দেখো"),
                    explanation = LocalizedText(
                        "We are adding $a and $b together: $a + $b = $correct.",
                        "এখানে $aBn এবং $bBn যোগ করতে হবে: $aBn + $bBn = $corBn।",
                    ),
                    latexBreakdown = "$a + $b = $correct",
                ),
            ),
        )

        val step = buildMcqStep(
            stepId = stepId,
            question = LocalizedText(
                en = "Add: $a + $b = ?",
                bn = "যোগ করো: $aBn + $bBn = ?",
            ),
            latexPrompt = "$a + $b = ?",
            correctEn = correct.toString(),
            correctBn = corBn,
            distractors = distractors,
            correctExplanation = LocalizedText(
                en = "Adding column by column with regrouping gives $a + $b = $correct.",
                bn = "একক থেকে শুরু করে হাতে রেখে যোগ করলে উত্তর হয় $aBn + $bBn = $corBn।",
            ),
            rng = rng,
            bnNums = bnNums,
        )
        return GeneratedPrimaryQuestion(
            step = step,
            audit = GeneratedQuestionAudit(
                domain = PrimarySkillDomain.ADDITION,
                difficulty = difficulty,
                templateType = "ADDITION_2TERM",
                operandA = a,
                operandB = b,
                expectedIntAnswer = correct,
                signature = "add2_${a}_$b",
            ),
        )
    }

    // -------------------------------------------------------------------------
    // 3. SUBTRACTION
    // -------------------------------------------------------------------------

    private fun generateSubtraction(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        val (a, b, isAcrossZero) = when (difficulty) {
            1 -> {
                val withBorrow = rng.nextBoolean()
                if (withBorrow) {
                    val tA = rng.nextInt(4, 10)
                    val tB = rng.nextInt(1, tA - 1)
                    val oA = rng.nextInt(1, 6)
                    val oB = rng.nextInt(oA + 1, 10)
                    Triple(tA * 10 + oA, tB * 10 + oB, false)
                } else {
                    val tA = rng.nextInt(4, 10)
                    val tB = rng.nextInt(1, tA)
                    val oA = rng.nextInt(4, 10)
                    val oB = rng.nextInt(1, oA + 1)
                    Triple(tA * 10 + oA, tB * 10 + oB, false)
                }
            }
            2 -> {
                val acrossZero = rng.nextBoolean()
                if (acrossZero) {
                    val hA = rng.nextInt(3, 9)
                    val oA = if (rng.nextBoolean()) 0 else rng.nextInt(1, 5)
                    val hB = rng.nextInt(1, hA - 1)
                    val tB = rng.nextInt(2, 9)
                    val oB = rng.nextInt(oA + 1, 10)
                    Triple(hA * 100 + oA, hB * 100 + tB * 10 + oB, true)
                } else {
                    val hA = rng.nextInt(4, 9)
                    val hB = rng.nextInt(1, hA - 1)
                    val tA = rng.nextInt(2, 7)
                    val tB = rng.nextInt(tA + 1, 10)
                    val oA = rng.nextInt(1, 6)
                    val oB = rng.nextInt(oA + 1, 10)
                    Triple(hA * 100 + tA * 10 + oA, hB * 100 + tB * 10 + oB, false)
                }
            }
            else -> {
                val acrossZero = rng.nextInt(3) != 0
                if (acrossZero) {
                    val thA = rng.nextInt(2, 8)
                    val oA = if (rng.nextBoolean()) 0 else rng.nextInt(1, 5)
                    val bVal = rng.nextInt(345, thA * 1000 - 250)
                    val safeB = if (bVal % 10 <= oA) bVal + (oA - bVal % 10) + 1 else bVal
                    Triple(thA * 1000 + oA, safeB.coerceAtMost(thA * 1000 + oA - 10), true)
                } else {
                    val aVal = rng.nextInt(412, 954)
                    val bVal = rng.nextInt(158, aVal - 45)
                    Triple(aVal, bVal, false)
                }
            }
        }
        require(a >= b) { "Subtraction must remain non-negative for Classes 1-5" }
        val correct = a - b
        val aBn = fmt(a, bnNums)
        val bBn = fmt(b, bnNums)
        val corBn = fmt(correct, bnNums)

        // Deliberate column-wise |digitA - digitB| misconception (e.g., 52 - 27 = 35!)
        val flippedCol = columnWiseAbsDiff(a, b)
        val dFlip = if (flippedCol != correct) flippedCol else correct + 20
        val dBorrowForget = correct + (if (isAcrossZero) 100 else 10)
        val dZeroOrSwap = if (isAcrossZero) correct + 10 else a + b

        val distractors = listOf(
            DistractorSpec(
                textEn = dFlip.toString(),
                textBn = fmt(dFlip, bnNums),
                tag = "smaller_from_larger_borrow_error",
                explanation = VisualExplanation(
                    title = LocalizedText("Never subtract the top digit from the bottom digit!", "নিচের বড় অঙ্ক থেকে ওপরের ছোট অঙ্ক বিয়োগ কোরো না!"),
                    explanation = LocalizedText(
                        "Always subtract bottom from top. When the top digit is smaller, borrow 1 from the next column on the left. $a − $b = $correct (check: $correct + $b = $a).",
                        "সবসময় ওপরের অঙ্ক থেকে নিচের অঙ্ক বিয়োগ করতে হয়। ওপরের অঙ্ক ছোট হলে বামের ঘর থেকে ১ ধার নাও। $aBn − $bBn = $corBn (যাচাই: $corBn + $bBn = $aBn)।",
                    ),
                    latexBreakdown = "$a - $b = $correct",
                ),
            ),
            DistractorSpec(
                textEn = dBorrowForget.toString(),
                textBn = fmt(dBorrowForget, bnNums),
                tag = if (isAcrossZero) "zero_borrow_error" else "borrow_not_decremented",
                explanation = VisualExplanation(
                    title = LocalizedText("Remember to reduce the lending column by 1", "যে ঘর ধার দিয়েছে তার মান ১ কমাতে ভুলো না"),
                    explanation = LocalizedText(
                        if (isAcrossZero) {
                            "When borrowing across zero in $a − $b, the lending place drops by 1 and every middle zero becomes 9, giving $correct."
                        } else {
                            "After borrowing 1 ten in $a − $b, reduce the tens digit by 1 before subtracting. Answer: $correct."
                        },
                        if (isAcrossZero) {
                            "$aBn − $bBn-এ শূন্য পার করে ধার নিলে ধার দেওয়া ঘর ১ কমে যায় এবং মাঝের ০ হয়ে যায় ৯। সঠিক উত্তর $corBn।"
                        } else {
                            "$aBn − $bBn-এ ধার নেওয়ার পর বামের ঘর থেকে ১ কমাতে হবে। সঠিক উত্তর $corBn।"
                        },
                    ),
                    latexBreakdown = "$a - $b = $correct",
                ),
            ),
            DistractorSpec(
                textEn = dZeroOrSwap.toString(),
                textBn = fmt(dZeroOrSwap, bnNums),
                tag = if (isAcrossZero) "zero_borrow_error" else "word_problem_operation_swap",
                explanation = VisualExplanation(
                    title = LocalizedText(
                        if (isAcrossZero) "Middle zero becomes 9, not 10" else "Check the minus (−) sign",
                        if (isAcrossZero) "মাঝের শূন্য ১০ নয়, ৯ হয়ে যায়" else "বিয়োগ চিহ্ন (−) খেয়াল করো",
                    ),
                    explanation = LocalizedText(
                        "Verify by adding back: $correct + $b = $a, so $a − $b = $correct.",
                        "যোগ করে যাচাই করো: $corBn + $bBn = $aBn, তাই $aBn − $bBn = $corBn।",
                    ),
                    latexBreakdown = "$correct + $b = $a",
                ),
            ),
        )

        val step = buildMcqStep(
            stepId = stepId,
            question = LocalizedText(
                en = "Subtract: $a − $b = ?",
                bn = "বিয়োগ করো: $aBn − $bBn = ?",
            ),
            latexPrompt = "$a - $b = ?",
            correctEn = correct.toString(),
            correctBn = corBn,
            distractors = distractors,
            correctExplanation = LocalizedText(
                en = "Subtracting with proper borrowing gives $a − $b = $correct (check: $correct + $b = $a).",
                bn = "সঠিকভাবে ধার নিয়ে বিয়োগ করলে হয় $aBn − $bBn = $corBn (যাচাই: $corBn + $bBn = $aBn)।",
            ),
            rng = rng,
            bnNums = bnNums,
        )
        return GeneratedPrimaryQuestion(
            step = step,
            audit = GeneratedQuestionAudit(
                domain = PrimarySkillDomain.SUBTRACTION,
                difficulty = difficulty,
                templateType = if (isAcrossZero) "SUBTRACTION_ZERO_BORROW" else "SUBTRACTION_STANDARD",
                operandA = a,
                operandB = b,
                expectedIntAnswer = correct,
                signature = "sub_${a}_$b",
            ),
        )
    }

    // -------------------------------------------------------------------------
    // 4. MULTIPLICATION
    // -------------------------------------------------------------------------

    private fun generateMultiplication(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        val isMissingFactor = difficulty >= 2 && rng.nextInt(3) == 0
        if (isMissingFactor) {
            val factorA = rng.nextInt(3, if (difficulty == 2) 10 else 15)
            val factorB = rng.nextInt(3, 12)
            val product = factorA * factorB
            val bBn = fmt(factorB, bnNums)
            val prodBn = fmt(product, bnNums)
            val corBn = fmt(factorA, bnNums)

            val distractors = listOf(
                DistractorSpec(
                    textEn = (factorA + 1).toString(),
                    textBn = fmt(factorA + 1, bnNums),
                    tag = "table_off_by_one",
                    explanation = VisualExplanation(
                        title = LocalizedText("Check the $factorB times table carefully", "$bBn-এর নামতা ভালো করে যাচাই করো"),
                        explanation = LocalizedText(
                            "${factorA + 1} × $factorB = ${(factorA + 1) * factorB}, which is too big. Since $factorA × $factorB = $product, the missing factor is $factorA.",
                            "${fmt(factorA + 1, bnNums)} × $bBn = ${fmt((factorA + 1) * factorB, bnNums)}, যা বেশি। $corBn × $bBn = $prodBn, তাই উত্তর $corBn।",
                        ),
                        latexBreakdown = "$factorA \\times $factorB = $product",
                    ),
                ),
                DistractorSpec(
                    textEn = (factorA - 1).coerceAtLeast(1).toString(),
                    textBn = fmt((factorA - 1).coerceAtLeast(1), bnNums),
                    tag = "table_off_by_one",
                    explanation = VisualExplanation(
                        title = LocalizedText("One group too few!", "এক দল কম হয়ে গেছে!"),
                        explanation = LocalizedText(
                            "${factorA - 1} × $factorB = ${(factorA - 1) * factorB}. Add one more $factorB to reach $product → $factorA.",
                            "${fmt(factorA - 1, bnNums)} × $bBn = ${fmt((factorA - 1) * factorB, bnNums)}। $prodBn পেতে আরও একটি $bBn যোগ করো → $corBn।",
                        ),
                        latexBreakdown = "$product \\div $factorB = $factorA",
                    ),
                ),
                DistractorSpec(
                    textEn = (product - factorB).toString(),
                    textBn = fmt(product - factorB, bnNums),
                    tag = "add_instead_of_multiply",
                    explanation = VisualExplanation(
                        title = LocalizedText("Divide to find a missing factor, don't subtract!", "অজানা গুণক বের করতে ভাগ করো, বিয়োগ নয়!"),
                        explanation = LocalizedText(
                            "To solve ? × $factorB = $product, divide: $product ÷ $factorB = $factorA.",
                            "? × $bBn = $prodBn সমাধান করতে ভাগ করো: $prodBn ÷ $bBn = $corBn।",
                        ),
                        latexBreakdown = "$product \\div $factorB = $factorA",
                    ),
                ),
            )

            val step = buildMcqStep(
                stepId = stepId,
                question = LocalizedText(
                    en = "Find the missing number: ? × $factorB = $product",
                    bn = "খালি ঘরের সংখ্যাটি কত? ? × $bBn = $prodBn",
                ),
                latexPrompt = "? \\times $factorB = $product",
                correctEn = factorA.toString(),
                correctBn = corBn,
                distractors = distractors,
                correctExplanation = LocalizedText(
                    en = "Since $factorA × $factorB = $product, the missing number is $factorA.",
                    bn = "যেহেতু $corBn × $bBn = $prodBn, তাই খালি ঘরে বসবে $corBn।",
                ),
                rng = rng,
                bnNums = bnNums,
            )
            return GeneratedPrimaryQuestion(
                step = step,
                audit = GeneratedQuestionAudit(
                    domain = PrimarySkillDomain.MULTIPLICATION,
                    difficulty = difficulty,
                    templateType = "MULTIPLICATION_MISSING_FACTOR",
                    operandA = product,
                    operandB = factorB,
                    expectedIntAnswer = factorA,
                    signature = "mul_miss_${factorA}_$factorB",
                ),
            )
        }

        val (a, b) = when (difficulty) {
            1 -> rng.nextInt(2, 10) to rng.nextInt(2, 10)
            2 -> if (rng.nextBoolean()) rng.nextInt(6, 16) to rng.nextInt(3, 10) else rng.nextInt(12, 35) to rng.nextInt(2, 6)
            else -> rng.nextInt(23, 89) to rng.nextInt(3, 9)
        }
        val correct = a * b
        val aBn = fmt(a, bnNums)
        val bBn = fmt(b, bnNums)
        val corBn = fmt(correct, bnNums)

        val addMistake = a + b
        val offByOne = (a - 1) * b
        val carryForget = if (a >= 10 && (a % 10) * b >= 10) {
            val carry = ((a % 10) * b) / 10
            (correct - carry * 10).coerceAtLeast(1)
        } else {
            (a + 1) * b
        }

        val distractors = listOf(
            DistractorSpec(
                textEn = addMistake.toString(),
                textBn = fmt(addMistake, bnNums),
                tag = "add_instead_of_multiply",
                explanation = VisualExplanation(
                    title = LocalizedText("Multiply (×), don't add (+)!", "যোগ (+) নয়, গুণ (×) করো!"),
                    explanation = LocalizedText(
                        "$a + $b = $addMistake is addition. Here × means $b equal groups of $a: $a × $b = $correct.",
                        "$aBn + $bBn = ${fmt(addMistake, bnNums)} হলো যোগফল। এখানে × মানে $bBn বার $aBn যোগ করা: $aBn × $bBn = $corBn।",
                    ),
                    latexBreakdown = "$a \\times $b = $correct",
                ),
            ),
            DistractorSpec(
                textEn = offByOne.toString(),
                textBn = fmt(offByOne, bnNums),
                tag = "table_off_by_one",
                explanation = VisualExplanation(
                    title = LocalizedText("Slipped by one multiple!", "নামতায় এক ধাপ কম পড়েছ!"),
                    explanation = LocalizedText(
                        "${a - 1} × $b = $offByOne. Add one more $b to get $a × $b = $correct.",
                        "${fmt(a - 1, bnNums)} × $bBn = ${fmt(offByOne, bnNums)}। এর সাথে আরও একটি $bBn যোগ করলে $aBn × $bBn = $corBn হয়।",
                    ),
                    latexBreakdown = "$offByOne + $b = $correct",
                ),
            ),
            DistractorSpec(
                textEn = carryForget.toString(),
                textBn = fmt(carryForget, bnNums),
                tag = if (a >= 10 && (a % 10) * b >= 10) "carry_forgotten" else "table_off_by_one",
                explanation = VisualExplanation(
                    title = LocalizedText(
                        if (a >= 10) "Remember to add the carry after multiplying tens" else "Slipped by one multiple!",
                        if (a >= 10) "দশকের গুণের পর হাতের সংখ্যা যোগ করতে ভুলো না" else "নামতায় এক ধাপ বেশি হয়ে গেছে!",
                    ),
                    explanation = LocalizedText(
                        "Multiply ones first, carry to tens, then multiply tens and add the carry: $a × $b = $correct.",
                        "আগে একক গুণ করে হাতের সংখ্যা রাখো, তারপর দশক গুণ করে হাতের সংখ্যা যোগ করো: $aBn × $bBn = $corBn।",
                    ),
                    latexBreakdown = "$a \\times $b = $correct",
                ),
            ),
        )

        val step = buildMcqStep(
            stepId = stepId,
            question = LocalizedText(
                en = "Multiply: $a × $b = ?",
                bn = "গুণ করো: $aBn × $bBn = ?",
            ),
            latexPrompt = "$a \\times $b = ?",
            correctEn = correct.toString(),
            correctBn = corBn,
            distractors = distractors,
            correctExplanation = LocalizedText(
                en = "$a × $b = $correct.",
                bn = "$aBn × $bBn = $corBn।",
            ),
            rng = rng,
            bnNums = bnNums,
        )
        return GeneratedPrimaryQuestion(
            step = step,
            audit = GeneratedQuestionAudit(
                domain = PrimarySkillDomain.MULTIPLICATION,
                difficulty = difficulty,
                templateType = "MULTIPLICATION_STANDARD",
                operandA = a,
                operandB = b,
                expectedIntAnswer = correct,
                signature = "mul_${a}_$b",
            ),
        )
    }

    // -------------------------------------------------------------------------
    // 5. DIVISION
    // -------------------------------------------------------------------------

    private fun generateDivision(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        val withRemainder = difficulty >= 2 && rng.nextBoolean()
        if (withRemainder) {
            val divisor = rng.nextInt(3, if (difficulty == 2) 8 else 12)
            val quotient = rng.nextInt(3, if (difficulty == 2) 10 else 15)
            val remainder = rng.nextInt(1, divisor)
            val dividend = divisor * quotient + remainder

            val divdBn = fmt(dividend, bnNums)
            val divsBn = fmt(divisor, bnNums)
            val qBn = fmt(quotient, bnNums)
            val rBn = fmt(remainder, bnNums)

            val corEn = "Quotient $quotient, Remainder $remainder"
            val corBn = "ভাগফল $qBn, ভাগশেষ $rBn"

            val badQ = quotient - 1
            val badR = remainder + divisor
            val wrongRem = if (remainder + 1 < divisor) remainder + 1 else (remainder - 1).coerceAtLeast(0)

            val distractors = listOf(
                DistractorSpec(
                    textEn = "Quotient $badQ, Remainder $badR",
                    textBn = "ভাগফল ${fmt(badQ, bnNums)}, ভাগশেষ ${fmt(badR, bnNums)}",
                    tag = "remainder_greater_than_divisor",
                    explanation = VisualExplanation(
                        title = LocalizedText("Remainder must be SMALLER than the divisor ($divisor)!", "ভাগশেষ সবসময় ভাজক ($divsBn)-এর চেয়ে ছোট হতে হবে!"),
                        explanation = LocalizedText(
                            "A remainder of $badR still holds another $divisor! Increase the quotient to $quotient ($divisor × $quotient = ${divisor * quotient}) so the remainder is $remainder (< $divisor).",
                            "ভাগশেষ ${fmt(badR, bnNums)}-এর মধ্যে আরও একবার $divsBn ভাগ যায়! তাই ভাগফল হবে $qBn ($divsBn × $qBn = ${fmt(divisor * quotient, bnNums)}) আর ভাগশেষ $rBn (< $divsBn)।",
                        ),
                        latexBreakdown = "$dividend = $divisor \\times $quotient + $remainder",
                    ),
                ),
                DistractorSpec(
                    textEn = "Quotient ${quotient + 1}, Remainder $remainder",
                    textBn = "ভাগফল ${fmt(quotient + 1, bnNums)}, ভাগশেষ $rBn",
                    tag = "table_off_by_one",
                    explanation = VisualExplanation(
                        title = LocalizedText("Check $divisor × ${quotient + 1} = ${divisor * (quotient + 1)}", "$divsBn × ${fmt(quotient + 1, bnNums)} = ${fmt(divisor * (quotient + 1), bnNums)} যা বড় হয়ে যায়"),
                        explanation = LocalizedText(
                            "$divisor × ${quotient + 1} = ${divisor * (quotient + 1)} exceeds $dividend! Stay below $dividend: $divisor × $quotient = ${divisor * quotient}, Remainder $remainder.",
                            "$divsBn × ${fmt(quotient + 1, bnNums)} করলে $divdBn-এর বেশি হয়ে যায়! তাই ভাগফল $qBn ও ভাগশেষ $rBn।",
                        ),
                        latexBreakdown = "$dividend = $divisor \\times $quotient + $remainder",
                    ),
                ),
                DistractorSpec(
                    textEn = "Quotient $quotient, Remainder $wrongRem",
                    textBn = "ভাগফল $qBn, ভাগশেষ ${fmt(wrongRem, bnNums)}",
                    tag = "remainder_subtraction_error",
                    explanation = VisualExplanation(
                        title = LocalizedText("Subtract carefully to find the remainder", "ভাগশেষ বের করতে ঠিকমতো বিয়োগ করো"),
                        explanation = LocalizedText(
                            "$divisor × $quotient = ${divisor * quotient}. Now subtract: $dividend − ${divisor * quotient} = $remainder.",
                            "$divsBn × $qBn = ${fmt(divisor * quotient, bnNums)}। এবার বিয়োগ করো: $divdBn − ${fmt(divisor * quotient, bnNums)} = $rBn।",
                        ),
                        latexBreakdown = "$dividend - ${divisor * quotient} = $remainder",
                    ),
                ),
            )

            val step = buildMcqStep(
                stepId = stepId,
                question = LocalizedText(
                    en = "Divide $dividend by $divisor. What are the quotient and remainder?",
                    bn = "$divdBn-কে $divsBn দিয়ে ভাগ করলে ভাগফল ও ভাগশেষ কত হবে?",
                ),
                latexPrompt = "$dividend \\div $divisor = ?",
                correctEn = corEn,
                correctBn = corBn,
                distractors = distractors,
                correctExplanation = LocalizedText(
                    en = "$divisor × $quotient = ${divisor * quotient}, leaving Remainder $remainder (< $divisor).",
                    bn = "$divsBn × $qBn = ${fmt(divisor * quotient, bnNums)}, আর ভাগশেষ $rBn (< $divsBn)।",
                ),
                rng = rng,
                bnNums = bnNums,
            )
            return GeneratedPrimaryQuestion(
                step = step,
                audit = GeneratedQuestionAudit(
                    domain = PrimarySkillDomain.DIVISION,
                    difficulty = difficulty,
                    templateType = "DIVISION_WITH_REMAINDER",
                    operandA = dividend,
                    operandB = divisor,
                    expectedIntAnswer = quotient,
                    expectedRemainder = remainder,
                    signature = "div_rem_${dividend}_$divisor",
                ),
            )
        }

        // Exact division (including equal-sharing framing)
        val divisor = rng.nextInt(2, if (difficulty == 1) 8 else 12)
        val quotient = when (difficulty) {
            1 -> rng.nextInt(2, 10)
            2 -> rng.nextInt(6, 16)
            else -> rng.nextInt(12, 28)
        }
        val dividend = divisor * quotient
        val divdBn = fmt(dividend, bnNums)
        val divsBn = fmt(divisor, bnNums)
        val corBn = fmt(quotient, bnNums)
        val isWordStyle = rng.nextBoolean()

        val qEn = if (isWordStyle) {
            "$dividend laddoos are shared equally among $divisor friends. How many laddoos does each friend get?"
        } else {
            "Divide: $dividend ÷ $divisor = ?"
        }
        val qBn = if (isWordStyle) {
            "${divdBn}টি লাড্ডু $divsBn জন বন্ধুর মধ্যে সমানভাবে ভাগ করে দেওয়া হলো। প্রত্যেকে কয়টি করে লাড্ডু পাবে?"
        } else {
            "ভাগ করো: $divdBn ÷ $divsBn = ?"
        }

        val distractors = listOf(
            DistractorSpec(
                textEn = (quotient + 1).toString(),
                textBn = fmt(quotient + 1, bnNums),
                tag = "table_off_by_one",
                explanation = VisualExplanation(
                    title = LocalizedText("Check by multiplying back!", "গুণ করে উত্তর যাচাই করো!"),
                    explanation = LocalizedText(
                        "${quotient + 1} × $divisor = ${(quotient + 1) * divisor}, which is larger than $dividend. Since $quotient × $divisor = $dividend, the answer is $quotient.",
                        "${fmt(quotient + 1, bnNums)} × $divsBn = ${fmt((quotient + 1) * divisor, bnNums)}, যা $divdBn-এর বেশি। $corBn × $divsBn = $divdBn, তাই উত্তর $corBn।",
                    ),
                    latexBreakdown = "$dividend \\div $divisor = $quotient",
                ),
            ),
            DistractorSpec(
                textEn = (quotient - 1).coerceAtLeast(1).toString(),
                textBn = fmt((quotient - 1).coerceAtLeast(1), bnNums),
                tag = "table_off_by_one",
                explanation = VisualExplanation(
                    title = LocalizedText("One group short!", "এক ভাগ কম পড়েছে!"),
                    explanation = LocalizedText(
                        "${quotient - 1} × $divisor = ${(quotient - 1) * divisor}, leaving $divisor still unshared! Adding 1 more gives $quotient.",
                        "${fmt(quotient - 1, bnNums)} × $divsBn = ${fmt((quotient - 1) * divisor, bnNums)} হলে আরও $divsBn বাকি থাকে! তাই সঠিক উত্তর $corBn।",
                    ),
                    latexBreakdown = "$quotient \\times $divisor = $dividend",
                ),
            ),
            DistractorSpec(
                textEn = (dividend - divisor).toString(),
                textBn = fmt(dividend - divisor, bnNums),
                tag = "word_problem_operation_swap",
                explanation = VisualExplanation(
                    title = LocalizedText("Equal sharing means DIVIDE, not subtract!", "সমান ভাগ করা মানে ভাগ (÷), বিয়োগ নয়!"),
                    explanation = LocalizedText(
                        "$dividend − $divisor = ${dividend - divisor} only removes one group. Splitting equally into $divisor parts gives $dividend ÷ $divisor = $quotient.",
                        "$divdBn − $divsBn = ${fmt(dividend - divisor, bnNums)} করলে মাত্র একবার কমে। সমান $divsBn ভাগে ভাগ করলে হয় $divdBn ÷ $divsBn = $corBn।",
                    ),
                    latexBreakdown = "$dividend \\div $divisor = $quotient",
                ),
            ),
        )

        val step = buildMcqStep(
            stepId = stepId,
            question = LocalizedText(qEn, qBn),
            latexPrompt = "$dividend \\div $divisor = ?",
            correctEn = quotient.toString(),
            correctBn = corBn,
            distractors = distractors,
            correctExplanation = LocalizedText(
                en = "Since $divisor × $quotient = $dividend, $dividend ÷ $divisor = $quotient.",
                bn = "যেহেতু $divsBn × $corBn = $divdBn, তাই $divdBn ÷ $divsBn = $corBn।",
            ),
            rng = rng,
            bnNums = bnNums,
        )
        return GeneratedPrimaryQuestion(
            step = step,
            audit = GeneratedQuestionAudit(
                domain = PrimarySkillDomain.DIVISION,
                difficulty = difficulty,
                templateType = "DIVISION_EXACT",
                operandA = dividend,
                operandB = divisor,
                expectedIntAnswer = quotient,
                signature = "div_ex_${dividend}_${divisor}_$isWordStyle",
            ),
        )
    }

    // -------------------------------------------------------------------------
    // 6. WORD_PROBLEMS (Indian real-life contexts: ₹, kg, litres, classrooms, pencils)
    // -------------------------------------------------------------------------

    private fun generateWordProblem(
        stepId: String,
        difficulty: Int,
        rng: Random,
        bnNums: Boolean,
    ): GeneratedPrimaryQuestion {
        val (nameEn, nameBn) = names[rng.nextInt(names.size)]
        return when (rng.nextInt(4)) {
            0 -> {
                // Rupees shopping change (₹)
                val note = when (difficulty) {
                    1 -> 50
                    2 -> 200
                    else -> 500
                }
                val cost = when (difficulty) {
                    1 -> rng.nextInt(14, 42)
                    2 -> rng.nextInt(65, 178)
                    else -> rng.nextInt(135, 445)
                }
                val correct = note - cost
                val noteBn = fmt(note, bnNums)
                val costBn = fmt(cost, bnNums)
                val corBn = fmt(correct, bnNums)
                val wrongFlip = columnWiseAbsDiff(note, cost).takeIf { it != correct } ?: (correct + 10)

                val distractors = listOf(
                    DistractorSpec(
                        textEn = "₹$wrongFlip",
                        textBn = "${fmt(wrongFlip, bnNums)} টাকা",
                        tag = "zero_borrow_error",
                        explanation = VisualExplanation(
                            title = LocalizedText("Borrow carefully from ₹$note!", "$noteBn টাকা থেকে ঠিকমতো ধার নিয়ে বিয়োগ করো!"),
                            explanation = LocalizedText(
                                "Change = ₹$note − ₹$cost = ₹$correct (check: $correct + $cost = $note).",
                                "ফেরত টাকা = $noteBn − $costBn = $corBn টাকা (যাচাই: $corBn + $costBn = $noteBn)।",
                            ),
                            latexBreakdown = "$note - $cost = $correct",
                        ),
                    ),
                    DistractorSpec(
                        textEn = "₹${note + cost}",
                        textBn = "${fmt(note + cost, bnNums)} টাকা",
                        tag = "word_problem_operation_swap",
                        explanation = VisualExplanation(
                            title = LocalizedText("Finding change means SUBTRACT, not add!", "ফেরত টাকা বের করতে বিয়োগ করতে হয়, যোগ নয়!"),
                            explanation = LocalizedText(
                                "The shopkeeper keeps ₹$cost out of ₹$note and returns ₹$note − ₹$cost = ₹$correct.",
                                "দোকানদার $noteBn টাকা থেকে $costBn টাকা রেখে বাকি $corBn টাকা ফেরত দেবেন।",
                            ),
                            latexBreakdown = "$note - $cost = $correct",
                        ),
                    ),
                    DistractorSpec(
                        textEn = "₹${correct + 10}",
                        textBn = "${fmt(correct + 10, bnNums)} টাকা",
                        tag = "borrow_not_decremented",
                        explanation = VisualExplanation(
                            title = LocalizedText("Check the tens digit after borrowing", "ধার নেওয়ার পর দশকের ঘর আবার গোনো"),
                            explanation = LocalizedText(
                                "$cost + $correct = $note, so the exact change is ₹$correct.",
                                "$costBn + $corBn = $noteBn, তাই সঠিক ফেরত টাকা হলো $corBn টাকা।",
                            ),
                            latexBreakdown = "$note - $cost = $correct",
                        ),
                    ),
                )

                val step = buildMcqStep(
                    stepId = stepId,
                    question = LocalizedText(
                        en = "$nameEn buys notebooks worth ₹$cost and gives a ₹$note note to the shopkeeper. How much change should $nameEn get back?",
                        bn = "$nameBn $costBn টাকার খাতা কিনে দোকানদারকে $noteBn টাকার একটি নোট দিল। সে কত টাকা ফেরত পাবে?",
                    ),
                    latexPrompt = "$note - $cost = ?",
                    correctEn = "₹$correct",
                    correctBn = "$corBn টাকা",
                    distractors = distractors,
                    correctExplanation = LocalizedText(
                        en = "₹$note − ₹$cost = ₹$correct change.",
                        bn = "$noteBn টাকা − $costBn টাকা = $corBn টাকা ফেরত পাবে।",
                    ),
                    rng = rng,
                    bnNums = bnNums,
                )
                GeneratedPrimaryQuestion(
                    step = step,
                    audit = GeneratedQuestionAudit(
                        domain = PrimarySkillDomain.WORD_PROBLEMS,
                        difficulty = difficulty,
                        templateType = "WP_RUPEES_CHANGE",
                        operandA = note,
                        operandB = cost,
                        expectedIntAnswer = correct,
                        signature = "wp_rs_${note}_$cost",
                    ),
                )
            }

            1 -> {
                // Grocery weight (kg) or milk (litres) addition
                val useLitres = rng.nextBoolean()
                val a = when (difficulty) {
                    1 -> rng.nextInt(12, 38)
                    2 -> rng.nextInt(25, 145)
                    else -> rng.nextInt(125, 385)
                }
                val b = when (difficulty) {
                    1 -> rng.nextInt(11, 29)
                    2 -> rng.nextInt(18, 95)
                    else -> rng.nextInt(85, 245)
                }
                val correct = a + b
                val unitEn = if (useLitres) "litres" else "kg"
                val unitBn = if (useLitres) "লিটার" else "কেজি"
                val aBn = fmt(a, bnNums)
                val bBn = fmt(b, bnNums)
                val corBn = fmt(correct, bnNums)

                val qEn = if (useLitres) {
                    "A dairy booth sold $a litres of milk in the morning and $b litres in the evening. How many litres of milk were sold in total?"
                } else {
                    "A shopkeeper sold $a kg of rice on Monday and $b kg on Tuesday. How many kg of rice did he sell altogether?"
                }
                val qBn = if (useLitres) {
                    "একটি দুধের দোকানে সকালে $aBn লিটার এবং সন্ধ্যায় $bBn লিটার দুধ বিক্রি হলো। মোট কত লিটার দুধ বিক্রি হলো?"
                } else {
                    "একজন দোকানদার সোমবার $aBn কেজি এবং মঙ্গলবার $bBn কেজি চাল বিক্রি করলেন। তিনি মোট কত কেজি চাল বিক্রি করলেন?"
                }

                val distractors = listOf(
                    DistractorSpec(
                        textEn = "${(correct - 10).coerceAtLeast(1)} $unitEn",
                        textBn = "${fmt((correct - 10).coerceAtLeast(1), bnNums)} $unitBn",
                        tag = "carry_forgotten",
                        explanation = VisualExplanation(
                            title = LocalizedText("Remember to carry into the tens place", "হাতের ১ দশকের ঘরে যোগ করো"),
                            explanation = LocalizedText(
                                "Adding $a + $b carefully with carry gives $correct $unitEn.",
                                "হাতে রেখে $aBn + $bBn যোগ করলে $corBn $unitBn হয়।",
                            ),
                            latexBreakdown = "$a + $b = $correct",
                        ),
                    ),
                    DistractorSpec(
                        textEn = "${abs(a - b).coerceAtLeast(1)} $unitEn",
                        textBn = "${fmt(abs(a - b).coerceAtLeast(1), bnNums)} $unitBn",
                        tag = "word_problem_operation_swap",
                        explanation = VisualExplanation(
                            title = LocalizedText("'Total / altogether' means ADD!", "'মোট' মানে যোগ করতে হবে!"),
                            explanation = LocalizedText(
                                "Subtracting gives the difference. Combine both amounts: $a + $b = $correct $unitEn.",
                                "বিয়োগ করলে পার্থক্য বেরোয়। মোট বের করতে যোগ করো: $aBn + $bBn = $corBn $unitBn।",
                            ),
                            latexBreakdown = "$a + $b = $correct",
                        ),
                    ),
                    DistractorSpec(
                        textEn = "${correct + 10} $unitEn",
                        textBn = "${fmt(correct + 10, bnNums)} $unitBn",
                        tag = "carry_added_twice",
                        explanation = VisualExplanation(
                            title = LocalizedText("Check the tens sum again", "দশকের ঘরের যোগফল আবার যাচাই করো"),
                            explanation = LocalizedText(
                                "$a + $b = $correct $unitEn.",
                                "$aBn + $bBn = $corBn $unitBn।",
                            ),
                            latexBreakdown = "$a + $b = $correct",
                        ),
                    ),
                )

                val step = buildMcqStep(
                    stepId = stepId,
                    question = LocalizedText(qEn, qBn),
                    latexPrompt = "$a + $b = ?",
                    correctEn = "$correct $unitEn",
                    correctBn = "$corBn $unitBn",
                    distractors = distractors,
                    correctExplanation = LocalizedText(
                        en = "Adding both quantities gives $a + $b = $correct $unitEn.",
                        bn = "দুই বেলার পরিমাণ যোগ করলে হয় $aBn + $bBn = $corBn $unitBn।",
                    ),
                    rng = rng,
                    bnNums = bnNums,
                )
                GeneratedPrimaryQuestion(
                    step = step,
                    audit = GeneratedQuestionAudit(
                        domain = PrimarySkillDomain.WORD_PROBLEMS,
                        difficulty = difficulty,
                        templateType = "WP_MEASUREMENT_ADD",
                        operandA = a,
                        operandB = b,
                        expectedIntAnswer = correct,
                        signature = "wp_add_${useLitres}_${a}_$b",
                    ),
                )
            }

            2 -> {
                // Classrooms & pencils multiplication
                val boxes = when (difficulty) {
                    1 -> rng.nextInt(3, 8)
                    2 -> rng.nextInt(5, 12)
                    else -> rng.nextInt(8, 16)
                }
                val perBox = when (difficulty) {
                    1 -> rng.nextInt(3, 9)
                    2 -> rng.nextInt(6, 13)
                    else -> rng.nextInt(12, 25)
                }
                val correct = boxes * perBox
                val bxBn = fmt(boxes, bnNums)
                val pbBn = fmt(perBox, bnNums)
                val corBn = fmt(correct, bnNums)

                val distractors = listOf(
                    DistractorSpec(
                        textEn = "${boxes + perBox} pencils",
                        textBn = "${fmt(boxes + perBox, bnNums)}টি পেন্সিল",
                        tag = "add_instead_of_multiply",
                        explanation = VisualExplanation(
                            title = LocalizedText("Equal groups need multiplication, not addition!", "সমান দল হলে যোগ নয়, গুণ করতে হয়!"),
                            explanation = LocalizedText(
                                "Each of the $boxes boxes has $perBox pencils, so multiply: $boxes × $perBox = $correct pencils.",
                                "${bxBn}টি বাক্সের প্রতিটিতে ${pbBn}টি করে পেন্সিল আছে, তাই গুণ করো: $bxBn × $pbBn = ${corBn}টি পেন্সিল।",
                            ),
                            latexBreakdown = "$boxes \\times $perBox = $correct",
                        ),
                    ),
                    DistractorSpec(
                        textEn = "${(boxes - 1) * perBox} pencils",
                        textBn = "${fmt((boxes - 1) * perBox, bnNums)}টি পেন্সিল",
                        tag = "table_off_by_one",
                        explanation = VisualExplanation(
                            title = LocalizedText("That counts only ${boxes - 1} boxes", "এতে মাত্র ${fmt(boxes - 1, bnNums)}টি বাক্স গোনা হয়েছে"),
                            explanation = LocalizedText(
                                "Add one more box of $perBox pencils: ${(boxes - 1) * perBox} + $perBox = $correct pencils.",
                                "আরও ১টি বাক্সের ${pbBn}টি পেন্সিল যোগ করো: ${fmt((boxes - 1) * perBox, bnNums)} + $pbBn = ${corBn}টি পেন্সিল।",
                            ),
                            latexBreakdown = "$boxes \\times $perBox = $correct",
                        ),
                    ),
                    DistractorSpec(
                        textEn = "${(boxes + 1) * perBox} pencils",
                        textBn = "${fmt((boxes + 1) * perBox, bnNums)}টি পেন্সিল",
                        tag = "table_off_by_one",
                        explanation = VisualExplanation(
                            title = LocalizedText("That counts ${boxes + 1} boxes instead of $boxes", "${bxBn}টির বদলে ${fmt(boxes + 1, bnNums)}টি বাক্স গোনা হয়েছে"),
                            explanation = LocalizedText(
                                "There are $boxes boxes with $perBox pencils each: $boxes × $perBox = $correct pencils.",
                                "এখানে ${bxBn}টি বাক্সে ${pbBn}টি করে পেন্সিল আছে: $bxBn × $pbBn = ${corBn}টি পেন্সিল।",
                            ),
                            latexBreakdown = "$boxes \\times $perBox = $correct",
                        ),
                    ),
                )

                val step = buildMcqStep(
                    stepId = stepId,
                    question = LocalizedText(
                        en = "A teacher brings $boxes boxes of pencils to the classroom. Each box has $perBox pencils. How many pencils are there in total?",
                        bn = "একজন শিক্ষক শ্রেণিকক্ষে ${bxBn}টি পেন্সিলের বাক্স আনলেন। প্রতিটি বাক্সে ${pbBn}টি করে পেন্সিল আছে। মোট কয়টি পেন্সিল আছে?",
                    ),
                    latexPrompt = "$boxes \\times $perBox = ?",
                    correctEn = "$correct pencils",
                    correctBn = "${corBn}টি পেন্সিল",
                    distractors = distractors,
                    correctExplanation = LocalizedText(
                        en = "$boxes boxes × $perBox pencils = $correct pencils.",
                        bn = "${bxBn}টি বাক্স × ${pbBn}টি পেন্সিল = ${corBn}টি পেন্সিল।",
                    ),
                    rng = rng,
                    bnNums = bnNums,
                )
                GeneratedPrimaryQuestion(
                    step = step,
                    audit = GeneratedQuestionAudit(
                        domain = PrimarySkillDomain.WORD_PROBLEMS,
                        difficulty = difficulty,
                        templateType = "WP_PENCILS_MUL",
                        operandA = boxes,
                        operandB = perBox,
                        expectedIntAnswer = correct,
                        signature = "wp_mul_${boxes}_$perBox",
                    ),
                )
            }

            else -> {
                // Classrooms equal seating division
                val perBench = rng.nextInt(3, if (difficulty == 1) 6 else 9)
                val benches = when (difficulty) {
                    1 -> rng.nextInt(3, 9)
                    2 -> rng.nextInt(6, 15)
                    else -> rng.nextInt(10, 22)
                }
                val students = perBench * benches
                val stuBn = fmt(students, bnNums)
                val pbBn = fmt(perBench, bnNums)
                val corBn = fmt(benches, bnNums)

                val distractors = listOf(
                    DistractorSpec(
                        textEn = "${benches + 1} benches",
                        textBn = "${fmt(benches + 1, bnNums)}টি বেঞ্চ",
                        tag = "table_off_by_one",
                        explanation = VisualExplanation(
                            title = LocalizedText("Check by multiplying: $benches × $perBench = $students", "গুণ করে দেখো: $corBn × $pbBn = $stuBn"),
                            explanation = LocalizedText(
                                "${benches + 1} benches would seat ${(benches + 1) * perBench} students. Exactly $benches benches seat $students students.",
                                "${fmt(benches + 1, bnNums)}টি বেঞ্চে ${fmt((benches + 1) * perBench, bnNums)} জন বসতে পারে। $stuBn জনের জন্য ঠিক ${corBn}টি বেঞ্চ লাগবে।",
                            ),
                            latexBreakdown = "$students \\div $perBench = $benches",
                        ),
                    ),
                    DistractorSpec(
                        textEn = "${(benches - 1).coerceAtLeast(1)} benches",
                        textBn = "${fmt((benches - 1).coerceAtLeast(1), bnNums)}টি বেঞ্চ",
                        tag = "table_off_by_one",
                        explanation = VisualExplanation(
                            title = LocalizedText("Some students would be left standing!", "কয়েকজন ছাত্রছাত্রী বসার জায়গা পাবে না!"),
                            explanation = LocalizedText(
                                "${benches - 1} × $perBench = ${(benches - 1) * perBench}, leaving $perBench students without seats. You need $benches benches.",
                                "${fmt(benches - 1, bnNums)} × $pbBn = ${fmt((benches - 1) * perBench, bnNums)}, তাই আরও $pbBn জনের জন্য ১টি বেঞ্চ যোগ করে মোট ${corBn}টি বেঞ্চ লাগবে।",
                            ),
                            latexBreakdown = "$students \\div $perBench = $benches",
                        ),
                    ),
                    DistractorSpec(
                        textEn = "${students - perBench} benches",
                        textBn = "${fmt(students - perBench, bnNums)}টি বেঞ্চ",
                        tag = "word_problem_operation_swap",
                        explanation = VisualExplanation(
                            title = LocalizedText("Grouping equally means DIVIDE, not subtract!", "সমান দলে ভাগ করতে ভাগ (÷) করো, বিয়োগ নয়!"),
                            explanation = LocalizedText(
                                "Divide total students by students per bench: $students ÷ $perBench = $benches benches.",
                                "মোট ছাত্রছাত্রীকে প্রতি বেঞ্চের সংখ্যা দিয়ে ভাগ করো: $stuBn ÷ $pbBn = ${corBn}টি বেঞ্চ।",
                            ),
                            latexBreakdown = "$students \\div $perBench = $benches",
                        ),
                    ),
                )

                val step = buildMcqStep(
                    stepId = stepId,
                    question = LocalizedText(
                        en = "There are $students students in a classroom. If $perBench students sit on each bench, how many benches are needed?",
                        bn = "একটি শ্রেণিকক্ষে $stuBn জন ছাত্রছাত্রী আছে। প্রতিটি বেঞ্চে $pbBn জন করে বসলে কয়টি বেঞ্চ লাগবে?",
                    ),
                    latexPrompt = "$students \\div $perBench = ?",
                    correctEn = "$benches benches",
                    correctBn = "${corBn}টি বেঞ্চ",
                    distractors = distractors,
                    correctExplanation = LocalizedText(
                        en = "$students ÷ $perBench = $benches benches.",
                        bn = "$stuBn ÷ $pbBn = ${corBn}টি বেঞ্চ লাগবে।",
                    ),
                    rng = rng,
                    bnNums = bnNums,
                )
                GeneratedPrimaryQuestion(
                    step = step,
                    audit = GeneratedQuestionAudit(
                        domain = PrimarySkillDomain.WORD_PROBLEMS,
                        difficulty = difficulty,
                        templateType = "WP_CLASSROOM_DIV",
                        operandA = students,
                        operandB = perBench,
                        expectedIntAnswer = benches,
                        signature = "wp_div_${students}_$perBench",
                    ),
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Option Builder & Helpers (Guarantees 4 Strictly Unique Options)
    // -------------------------------------------------------------------------

    private fun buildMcqStep(
        stepId: String,
        question: LocalizedText,
        latexPrompt: String?,
        correctEn: String,
        correctBn: String,
        distractors: List<DistractorSpec>,
        correctExplanation: LocalizedText,
        rng: Random,
        bnNums: Boolean,
    ): LessonStep.MultipleChoiceStep {
        val usedTexts = HashSet<String>().apply { add(correctEn) }
        val uniqueDistractors = ArrayList<DistractorSpec>(3)
        val explanationMap = LinkedHashMap<String, VisualExplanation>()

        for (d in distractors) {
            if (uniqueDistractors.size == 3) break
            if (d.textEn !in usedTexts) {
                usedTexts.add(d.textEn)
                uniqueDistractors.add(d)
                explanationMap[d.tag] = d.explanation
            }
        }

        // Deterministic fallback if two misconception formulas ever collide numerically
        var bump = 1
        while (uniqueDistractors.size < 3) {
            val baseNum = Regex("\\d+").find(correctEn)?.value?.toIntOrNull()
            val fallbackEn = if (baseNum != null) {
                correctEn.replaceFirst(baseNum.toString(), (baseNum + bump).toString())
            } else {
                "$correctEn (+$bump)"
            }
            val fallbackBn = if (baseNum != null) {
                correctBn.replaceFirst(fmt(baseNum, bnNums), fmt(baseNum + bump, bnNums))
            } else {
                "$correctBn (+${fmt(bump, bnNums)})"
            }
            if (fallbackEn !in usedTexts) {
                usedTexts.add(fallbackEn)
                val fallbackTag = "calculation_slip_$bump"
                val exp = VisualExplanation(
                    title = LocalizedText("Double-check your calculation step by step", "ধাপে ধাপে হিসাবটি আরেকবার যাচাই করো"),
                    explanation = LocalizedText(
                        "Your answer is slightly off from $correctEn. Re-check each digit carefully!",
                        "উত্তরটি সঠিক মান $correctBn থেকে একটু আলাদা হয়েছে। প্রতিটি ধাপ আবার দেখে নাও!",
                    ),
                )
                uniqueDistractors.add(DistractorSpec(fallbackEn, fallbackBn, fallbackTag, exp))
                explanationMap[fallbackTag] = exp
            }
            bump++
        }

        val rawOptions = ArrayList<Pair<ChoiceOption, Boolean>>(4)
        rawOptions.add(
            ChoiceOption(
                id = "${stepId}_opt_correct",
                text = LocalizedText(correctEn, correctBn),
                misconceptionTag = null,
            ) to true,
        )
        uniqueDistractors.forEachIndexed { idx, d ->
            rawOptions.add(
                ChoiceOption(
                    id = "${stepId}_opt_w$idx",
                    text = LocalizedText(d.textEn, d.textBn),
                    misconceptionTag = d.tag,
                ) to false,
            )
        }

        // Deterministic Fisher-Yates shuffle
        for (i in rawOptions.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = rawOptions[i]
            rawOptions[i] = rawOptions[j]
            rawOptions[j] = tmp
        }

        val finalOptions = rawOptions.mapIndexed { idx, (opt, isCorrect) ->
            val letterId = listOf("a", "b", "c", "d")[idx]
            opt.copy(id = letterId) to isCorrect
        }
        val correctId = finalOptions.first { it.second }.first.id

        return LessonStep.MultipleChoiceStep(
            id = stepId,
            question = question,
            latexPrompt = latexPrompt,
            options = finalOptions.map { it.first },
            correctOptionId = correctId,
            misconceptionExplanations = explanationMap,
            correctExplanation = correctExplanation,
        )
    }

    private fun fmt(value: Int, useBengaliNumerals: Boolean): String =
        formatNumberForTier(
            value = value.toString(),
            language = AppLanguage.BENGALI,
            tier = AcademicTier.FOUNDATIONAL,
            useBengaliNumerals = useBengaliNumerals,
        )

    private fun pow10(exp: Int): Int {
        var r = 1
        repeat(exp) { r *= 10 }
        return r
    }

    private fun placeNameEn(power: Int): String = when (power) {
        1 -> "Ones"
        10 -> "Tens"
        100 -> "Hundreds"
        1000 -> "Thousands"
        else -> "Place $power"
    }

    private fun placeNameBn(power: Int): String = when (power) {
        1 -> "একক"
        10 -> "দশক"
        100 -> "শতক"
        1000 -> "হাজার"
        else -> "স্থান $power"
    }

    private fun columnWiseAbsDiff(a: Int, b: Int): Int {
        var x = a
        var y = b
        var place = 1
        var result = 0
        while (x > 0 || y > 0) {
            result += abs((x % 10) - (y % 10)) * place
            x /= 10
            y /= 10
            place *= 10
        }
        return result
    }
}
