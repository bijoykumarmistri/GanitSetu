package com.ganitsetu.app.data

import com.ganitsetu.app.data.generator.GeneratedPrimaryQuestion
import com.ganitsetu.app.data.generator.PrimaryQuestionBankEngine
import com.ganitsetu.app.data.generator.PrimarySkillDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mathematical correctness, misconception completeness, and determinism test suite
 * for [PrimaryQuestionBankEngine] across 540 generated questions (6 domains × 3 levels × 30).
 */
class PrimaryQuestionBankEngineTest {

    private val engine = PrimaryQuestionBankEngine()

    @Test
    fun generates540Questions_acrossAll6DomainsAnd3Difficulties_withExactMathAndUniqueOptions() {
        var totalGenerated = 0

        for (domain in PrimarySkillDomain.entries) {
            for (difficulty in 1..3) {
                val questions = engine.generateQuestionSet(
                    domain = domain,
                    difficulty = difficulty,
                    count = 30,
                    seed = 202600L + domain.ordinal * 100L + difficulty * 10L,
                    useBengaliNumerals = true,
                )
                assertEquals(
                    "Expected 30 questions for $domain level $difficulty",
                    30,
                    questions.size,
                )

                questions.forEachIndexed { idx, generated ->
                    totalGenerated++
                    verifySingleQuestion(generated, idx)
                }

                // Verify zero back-to-back repeated questions
                for (i in 1 until questions.size) {
                    assertFalse(
                        "Back-to-back duplicate in $domain L$difficulty at index $i",
                        questions[i].audit.signature == questions[i - 1].audit.signature,
                    )
                }
            }
        }

        assertTrue("Expected at least 500 generated questions, got $totalGenerated", totalGenerated >= 500)
    }

    @Test
    fun seededGeneration_isStrictlyReproducibleAndMixedDrillCoversAllDomains() {
        val seed = 987654321L
        val sessionA = engine.generateSessionLesson(
            domain = null,
            difficulty = 2,
            questionCount = 20,
            seed = seed,
            useBengaliNumerals = true,
        )
        val sessionB = engine.generateSessionLesson(
            domain = null,
            difficulty = 2,
            questionCount = 20,
            seed = seed,
            useBengaliNumerals = true,
        )

        assertEquals(20, sessionA.steps.size)
        assertEquals(sessionA, sessionB)

        val set = engine.generateQuestionSet(
            domain = null,
            difficulty = 2,
            count = 18,
            seed = seed,
        )
        val coveredDomains = set.map { it.audit.domain }.toSet()
        assertEquals(
            "Mixed Primary Drill should cover all 6 skill domains",
            PrimarySkillDomain.entries.toSet(),
            coveredDomains,
        )
    }

    private fun verifySingleQuestion(generated: GeneratedPrimaryQuestion, index: Int) {
        val step = generated.step
        val audit = generated.audit
        val ctx = "${audit.domain}/L${audit.difficulty}/#${index}/${audit.templateType}"

        // 1. Bilingual non-blank text checks
        assertTrue("Blank EN question at $ctx", step.question.en.isNotBlank())
        assertTrue("Blank BN question at $ctx", step.question.bn.isNotBlank())
        assertTrue("Blank EN correctExplanation at $ctx", step.correctExplanation.en.isNotBlank())
        assertTrue("Blank BN correctExplanation at $ctx", step.correctExplanation.bn.isNotBlank())

        // 2. Exactly 4 strictly unique options (both EN and BN)
        assertEquals("Expected exactly 4 options at $ctx", 4, step.options.size)
        assertEquals(
            "Duplicate option IDs at $ctx",
            4,
            step.options.map { it.id }.toSet().size,
        )
        assertEquals(
            "Duplicate EN option text at $ctx: ${step.options.map { it.text.en }}",
            4,
            step.options.map { it.text.en }.toSet().size,
        )
        assertEquals(
            "Duplicate BN option text at $ctx: ${step.options.map { it.text.bn }}",
            4,
            step.options.map { it.text.bn }.toSet().size,
        )

        // 3. Valid correctOptionId & misconception coverage for all 3 wrong options
        val correctOption = step.options.firstOrNull { it.id == step.correctOptionId }
        assertNotNull("correctOptionId '${step.correctOptionId}' missing at $ctx", correctOption)

        step.options.forEach { option ->
            assertTrue("Blank EN option at $ctx", option.text.en.isNotBlank())
            assertTrue("Blank BN option at $ctx", option.text.bn.isNotBlank())
            if (option.id != step.correctOptionId) {
                val tag = option.misconceptionTag
                assertFalse("Wrong option '${option.id}' missing misconceptionTag at $ctx", tag.isNullOrBlank())
                val explanation = step.misconceptionExplanations[tag]
                assertNotNull("Missing VisualExplanation for tag '$tag' at $ctx", explanation)
                assertTrue("Blank EN misconception title at $ctx", explanation!!.title.en.isNotBlank())
                assertTrue("Blank BN misconception title at $ctx", explanation.title.bn.isNotBlank())
                assertTrue("Blank EN misconception body at $ctx", explanation.explanation.en.isNotBlank())
                assertTrue("Blank BN misconception body at $ctx", explanation.explanation.bn.isNotBlank())
            }
        }

        // 4. Independent arithmetic recomputation & safety invariants
        val recomputed = when (audit.templateType) {
            "PLACE_VALUE_DIGIT" -> audit.operandB * audit.operandC
            "PLACE_VALUE_EXPANDED" -> audit.operandA
            "PLACE_VALUE_AFTER" -> audit.operandA + 1
            "PLACE_VALUE_BEFORE" -> {
                assertTrue("Predecessor must be >= 0 at $ctx", audit.operandA - 1 >= 0)
                audit.operandA - 1
            }
            "PLACE_VALUE_COMPARE_MAX" -> maxOf(audit.operandA, audit.operandB, audit.operandC)
            "ADDITION_2TERM" -> audit.operandA + audit.operandB
            "ADDITION_3TERM" -> audit.operandA + audit.operandB + audit.operandC
            "SUBTRACTION_STANDARD",
            "SUBTRACTION_ZERO_BORROW" -> {
                val diff = audit.operandA - audit.operandB
                assertTrue("Negative subtraction result $diff at $ctx", diff >= 0)
                diff
            }
            "MULTIPLICATION_STANDARD" -> audit.operandA * audit.operandB
            "MULTIPLICATION_MISSING_FACTOR" -> {
                assertTrue("Division by zero at $ctx", audit.operandB > 0)
                assertEquals("Non-exact missing factor at $ctx", 0, audit.operandA % audit.operandB)
                audit.operandA / audit.operandB
            }
            "DIVISION_EXACT" -> {
                assertTrue("Division by zero at $ctx", audit.operandB > 0)
                assertEquals("Non-exact division at $ctx", 0, audit.operandA % audit.operandB)
                audit.operandA / audit.operandB
            }
            "DIVISION_WITH_REMAINDER" -> {
                assertTrue("Division by zero at $ctx", audit.operandB > 0)
                val q = audit.operandA / audit.operandB
                val r = audit.operandA % audit.operandB
                assertTrue("Remainder must be < divisor at $ctx", r in 1 until audit.operandB)
                assertEquals("Remainder mismatch at $ctx", r, audit.expectedRemainder)
                q
            }
            "WP_RUPEES_CHANGE" -> {
                val change = audit.operandA - audit.operandB
                assertTrue("Negative rupee change at $ctx", change >= 0)
                change
            }
            "WP_MEASUREMENT_ADD" -> audit.operandA + audit.operandB
            "WP_PENCILS_MUL" -> audit.operandA * audit.operandB
            "WP_CLASSROOM_DIV" -> {
                assertTrue("Division by zero at $ctx", audit.operandB > 0)
                assertEquals("Non-exact classroom division at $ctx", 0, audit.operandA % audit.operandB)
                audit.operandA / audit.operandB
            }
            else -> error("Unhandled templateType '${audit.templateType}' at $ctx")
        }

        assertEquals("Recomputed answer mismatch at $ctx", recomputed, audit.expectedIntAnswer)

        // Verify the marked correct option's displayed text actually contains the recomputed answer
        val correctTextEn = correctOption!!.text.en
        if (audit.templateType == "DIVISION_WITH_REMAINDER") {
            assertEquals(
                "Quotient/Remainder display mismatch at $ctx",
                "Quotient $recomputed, Remainder ${audit.expectedRemainder}",
                correctTextEn,
            )
        } else {
            val extractedNumber = Regex("\\d+").find(correctTextEn)?.value?.toIntOrNull()
            assertEquals(
                "Marked correct option text '$correctTextEn' does not match recomputed $recomputed at $ctx",
                recomputed,
                extractedNumber,
            )
        }
    }
}
