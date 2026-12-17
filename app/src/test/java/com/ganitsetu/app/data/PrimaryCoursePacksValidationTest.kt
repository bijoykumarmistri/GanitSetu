package com.ganitsetu.app.data

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.CoursePack
import com.ganitsetu.app.data.model.LessonStep
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.repository.CurriculumRepository
import com.ganitsetu.app.data.source.CurriculumDataSource
import com.ganitsetu.app.data.source.CurriculumJson
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Strict validation suite for all offline curriculum packs under `src/main/assets/courses/`,
 * with targeted checks for GanitSetu's 4 modular FOUNDATIONAL (Primary Classes 1–5) packs.
 */
class PrimaryCoursePacksValidationTest {

    private val expectedPrimaryPacks = mapOf(
        "primary_01_number_sense_place_value.json" to 25,
        "primary_02_addition_subtraction.json" to 30,
        "primary_03_multiplication_division.json" to 30,
        "primary_04_fractions_time_measurement.json" to 25,
    )

    private val requiredMisconceptionTags = mapOf(
        "primary_01_number_sense_place_value.json" to setOf(
            "place_value_face_value_confusion",
            "zero_placeholder_omission",
            "digit_reversal",
        ),
        "primary_02_addition_subtraction.json" to setOf(
            "carry_forgotten",
            "smaller_from_larger_borrow_error",
            "zero_borrow_error",
            "word_problem_operation_swap",
        ),
        "primary_03_multiplication_division.json" to setOf(
            "multiply_instead_of_add",
            "zero_property_confusion",
            "remainder_greater_than_divisor",
            "partial_product_shift_error",
        ),
        "primary_04_fractions_time_measurement.json" to setOf(
            "larger_denominator_means_larger_fraction",
            "time_base_100_error",
            "perimeter_area_confusion",
        ),
    )

    private fun resolveCoursesDir(): File {
        return listOf(
            File("src/main/assets/courses"),
            File("app/src/main/assets/courses"),
        ).firstOrNull { it.exists() && it.isDirectory }
            ?: error("Could not locate assets/courses directory from ${File(".").absolutePath}")
    }

    private fun assertBilingual(text: LocalizedText, context: String, allowEmpty: Boolean = false) {
        if (allowEmpty && text.en.isBlank() && text.bn.isBlank()) return
        assertTrue("Missing English text at $context", text.en.isNotBlank())
        assertTrue("Missing Bengali (bn) translation at $context", text.bn.isNotBlank())
    }

    @Test
    fun allCoursePacks_parseCleanlyWithUniqueIdsAndValidStructure() {
        val coursesDir = resolveCoursesDir()
        val jsonFiles = coursesDir.listFiles { file ->
            file.isFile && file.name.endsWith(".json", ignoreCase = true)
        }?.sortedBy { it.name }.orEmpty()

        assertTrue("Expected at least 4 course pack JSON files", jsonFiles.size >= 4)

        val discoveredNames = jsonFiles.map { it.name }.toSet()
        expectedPrimaryPacks.keys.forEach { packFile ->
            assertTrue("Missing required primary pack: $packFile", packFile in discoveredNames)
        }

        val seenPackIds = mutableSetOf<String>()
        val seenCourseIds = mutableSetOf<String>()
        val seenModuleIds = mutableSetOf<String>()
        val seenLessonIds = mutableSetOf<String>()
        val seenStepIds = mutableSetOf<String>()

        jsonFiles.forEach { file ->
            val rawJson = file.readText(Charsets.UTF_8)
            val pack = CurriculumJson.instance.decodeFromString(CoursePack.serializer(), rawJson)
            val isPrimaryPack = file.name.startsWith("primary_")

            assertTrue("Duplicate packId '${pack.packId}' in ${file.name}", seenPackIds.add(pack.packId))
            assertTrue("Pack ${file.name} has no courses", pack.courses.isNotEmpty())

            var questionCount = 0
            val discoveredTags = mutableSetOf<String>()

            pack.courses.forEach { course ->
                assertTrue("Duplicate course.id '${course.id}' in ${file.name}", seenCourseIds.add(course.id))
                assertBilingual(course.title, "${file.name}:${course.id}.title")
                assertBilingual(course.subtitle, "${file.name}:${course.id}.subtitle")
                assertBilingual(course.domain, "${file.name}:${course.id}.domain")

                if (isPrimaryPack) {
                    assertEquals(
                        "Primary pack ${file.name} must use AcademicTier.FOUNDATIONAL",
                        AcademicTier.FOUNDATIONAL,
                        course.tier,
                    )
                }

                course.modules.forEach { module ->
                    assertTrue("Duplicate module.id '${module.id}' in ${file.name}", seenModuleIds.add(module.id))
                    assertEquals(
                        "Module ${module.id} courseId mismatch",
                        course.id,
                        module.courseId,
                    )
                    assertBilingual(module.title, "${file.name}:${module.id}.title")

                    module.lessons.forEach { lesson ->
                        assertTrue("Duplicate lesson.id '${lesson.id}' in ${file.name}", seenLessonIds.add(lesson.id))
                        assertEquals(
                            "Lesson ${lesson.id} moduleId mismatch",
                            module.id,
                            lesson.moduleId,
                        )
                        assertBilingual(lesson.title, "${file.name}:${lesson.id}.title")
                        assertBilingual(lesson.conceptSummary, "${file.name}:${lesson.id}.conceptSummary")

                        lesson.steps.forEach { step ->
                            assertTrue("Duplicate step.id '${step.id}' in ${file.name}", seenStepIds.add(step.id))
                            val ctx = "${file.name}:${lesson.id}:${step.id}"

                            when (step) {
                                is LessonStep.ConceptCard -> {
                                    assertBilingual(step.title, "$ctx.title")
                                    assertBilingual(step.text, "$ctx.text")
                                    step.widgetConfig?.caption?.let {
                                        assertBilingual(it, "$ctx.widgetConfig.caption")
                                    }
                                }

                                is LessonStep.MultipleChoiceStep -> {
                                    questionCount++
                                    assertBilingual(step.question, "$ctx.question")
                                    assertBilingual(step.correctExplanation, "$ctx.correctExplanation")
                                    assertTrue("$ctx must have at least 2 options", step.options.size >= 2)

                                    val optionIds = step.options.map { it.id }
                                    assertEquals(
                                        "$ctx has duplicate option IDs",
                                        optionIds.size,
                                        optionIds.toSet().size,
                                    )
                                    assertTrue(
                                        "$ctx correctOptionId '${step.correctOptionId}' not in options $optionIds",
                                        step.correctOptionId in optionIds,
                                    )

                                    step.options.forEach { option ->
                                        assertBilingual(option.text, "$ctx.option.${option.id}")
                                        if (option.id != step.correctOptionId && isPrimaryPack) {
                                            val tag = option.misconceptionTag
                                            assertFalse(
                                                "Wrong option '${option.id}' in $ctx is missing misconceptionTag",
                                                tag.isNullOrBlank(),
                                            )
                                            discoveredTags.add(tag!!)
                                            val remediation = step.misconceptionExplanations[tag]
                                            assertNotNull(
                                                "Missing VisualExplanation for tag '$tag' in $ctx",
                                                remediation,
                                            )
                                            assertBilingual(remediation!!.title, "$ctx.misconception.$tag.title")
                                            assertBilingual(remediation.explanation, "$ctx.misconception.$tag.explanation")
                                            remediation.visualCue?.let {
                                                assertBilingual(it, "$ctx.misconception.$tag.visualCue")
                                            }
                                        }
                                    }
                                }

                                is LessonStep.NumericInputStep -> {
                                    questionCount++
                                    assertBilingual(step.question, "$ctx.question")
                                    assertBilingual(step.unit, "$ctx.unit", allowEmpty = true)
                                    step.stepByStepHints.forEachIndexed { idx, hint ->
                                        assertBilingual(hint, "$ctx.hint[$idx]")
                                    }
                                }

                                is LessonStep.InteractiveWidgetStep -> {
                                    assertBilingual(step.prompt, "$ctx.prompt")
                                    assertBilingual(step.targetCondition.description, "$ctx.targetCondition.description")
                                }

                                is LessonStep.MasteryCheckStep -> {
                                    questionCount++
                                    assertTrue("$ctx missing triggerMisconceptionTag", step.triggerMisconceptionTag.isNotBlank())
                                    discoveredTags.add(step.triggerMisconceptionTag)
                                    assertBilingual(step.question, "$ctx.question")
                                    assertBilingual(step.explanation, "$ctx.explanation")
                                    val optionIds = step.options.map { it.id }
                                    assertTrue(
                                        "$ctx correctOptionId '${step.correctOptionId}' not in options $optionIds",
                                        step.correctOptionId in optionIds,
                                    )
                                    step.options.forEach { option ->
                                        assertBilingual(option.text, "$ctx.option.${option.id}")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isPrimaryPack) {
                val minQuestions = expectedPrimaryPacks.getValue(file.name)
                assertTrue(
                    "Pack ${file.name} has only $questionCount questions (expected >= $minQuestions)",
                    questionCount >= minQuestions,
                )
                val expectedTags = requiredMisconceptionTags.getValue(file.name)
                expectedTags.forEach { requiredTag ->
                    assertTrue(
                        "Pack ${file.name} missing required misconceptionTag '$requiredTag'",
                        requiredTag in discoveredTags,
                    )
                }
            }
        }
    }

    @Test
    fun curriculumRepository_mergesAllDiscoveredPacksWithoutDuplicateCourseIds() = runBlocking {
        val coursesDir = resolveCoursesDir()
        val allPacks = coursesDir.listFiles { file ->
            file.isFile && file.name.endsWith(".json", ignoreCase = true)
        }?.sortedBy { it.name }.orEmpty().map { file ->
            CurriculumJson.instance.decodeFromString(CoursePack.serializer(), file.readText(Charsets.UTF_8))
        }

        // Inject a duplicate copy of the first pack to verify deduplication by course.id
        val duplicatedSource = object : CurriculumDataSource {
            override suspend fun loadCoursePacks(): List<CoursePack> = allPacks + allPacks.first()
        }

        val repository = CurriculumRepository(localDataSource = duplicatedSource)
        repository.ensureLoaded()

        val loadedCourses = repository.courses.value
        val expectedUniqueCourseIds = allPacks.flatMap { it.courses }.map { it.id }.toSet()

        assertEquals(
            "Repository should deduplicate courses by course.id",
            expectedUniqueCourseIds.size,
            loadedCourses.size,
        )
        assertEquals(expectedUniqueCourseIds, loadedCourses.map { it.id }.toSet())
    }
}
