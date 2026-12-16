package com.ganitsetu.app.ui.state

import com.ganitsetu.app.data.local.entity.MisconceptionLogEntity
import com.ganitsetu.app.data.local.entity.UserProgressEntity
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.Course
import com.ganitsetu.app.data.model.Lesson
import com.ganitsetu.app.data.model.LessonStep
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.preferences.AppLanguage

enum class PathNodeState {
    MASTERED,
    ACTIVE,
    LOCKED,
}

data class PathLessonItem(
    val courseId: String,
    val courseTier: AcademicTier,
    val moduleTitle: LocalizedText,
    val moduleOrderIndex: Int,
    val lesson: Lesson,
    val state: PathNodeState,
)

data class LearningUiState(
    val courses: List<Course> = emptyList(),
    val progressByLessonId: Map<String, UserProgressEntity> = emptyMap(),
    val unresolvedMisconceptions: List<MisconceptionLogEntity> = emptyList(),
    val streakDays: Int = 0,
    val totalXp: Int = 0,
    val averageAccuracy: Float = 0f,
    val selectedTier: AcademicTier? = null,
    val selectedCourseIdForPath: String? = null,
) {
    val filteredCourses: List<Course>
        get() = if (selectedTier == null) {
            courses
        } else {
            courses.filter { it.tier == selectedTier }
        }

    val totalLessonsCount: Int
        get() = courses.sumOf { course -> course.modules.sumOf { it.lessons.size } }

    val completedLessonsCount: Int
        get() = progressByLessonId.values.count { it.completed }

    val overallMasteryFraction: Float
        get() = if (totalLessonsCount == 0) {
            0f
        } else {
            (completedLessonsCount.toFloat() / totalLessonsCount.toFloat()).coerceIn(0f, 1f)
        }

    val masteryByTier: Map<AcademicTier, Float>
        get() = AcademicTier.entries.associateWith { tier ->
            val tierLessons = courses
                .filter { it.tier == tier }
                .flatMap { it.modules }
                .flatMap { it.lessons }
            if (tierLessons.isEmpty()) {
                0f
            } else {
                val done = tierLessons.count { progressByLessonId[it.id]?.completed == true }
                (done.toFloat() / tierLessons.size.toFloat()).coerceIn(0f, 1f)
            }
        }

    fun masteryByDomain(language: AppLanguage): Map<String, Float> = courses
        .groupBy { it.domain.resolve(language) }
        .mapValues { (_, domainCourses) ->
            val lessons = domainCourses.flatMap { it.modules }.flatMap { it.lessons }
            if (lessons.isEmpty()) {
                0f
            } else {
                val done = lessons.count { progressByLessonId[it.id]?.completed == true }
                (done.toFloat() / lessons.size.toFloat()).coerceIn(0f, 1f)
            }
        }

    val lastActiveCourse: Course?
        get() {
            val latestProgress = progressByLessonId.values
                .maxByOrNull { it.lastPracticedEpoch }
            val byProgress = latestProgress?.let { progress ->
                courses.firstOrNull { it.id == progress.courseId }
                    ?: courses.firstOrNull { course ->
                        course.modules.any { mod -> mod.lessons.any { it.id == progress.lessonId } }
                    }
            }
            return byProgress ?: courses.firstOrNull()
        }

    val activePathCourse: Course?
        get() {
            val pool = filteredCourses
            if (pool.isEmpty()) return null
            return pool.firstOrNull { it.id == selectedCourseIdForPath }
                ?: pool.firstOrNull { it.id == lastActiveCourse?.id }
                ?: pool.first()
        }

    fun courseMasteryFraction(course: Course): Float {
        val lessons = course.modules.flatMap { it.lessons }
        if (lessons.isEmpty()) return 0f
        val completed = lessons.count { progressByLessonId[it.id]?.completed == true }
        return (completed.toFloat() / lessons.size.toFloat()).coerceIn(0f, 1f)
    }

    fun nextLessonForCourse(course: Course): Lesson? {
        val orderedLessons = course.modules
            .sortedBy { it.orderIndex }
            .flatMap { it.lessons }
        return orderedLessons.firstOrNull { progressByLessonId[it.id]?.completed != true }
            ?: orderedLessons.firstOrNull()
    }

    fun findLessonForMisconception(tag: String): Pair<Course, Lesson>? {
        for (course in courses) {
            for (module in course.modules) {
                for (lesson in module.lessons) {
                    val hasTag = lesson.steps.any { step ->
                        when (step) {
                            is LessonStep.MultipleChoiceStep ->
                                step.options.any { it.misconceptionTag == tag }
                            is LessonStep.MasteryCheckStep ->
                                step.triggerMisconceptionTag == tag
                            else -> false
                        }
                    }
                    if (hasTag) return course to lesson
                }
            }
        }
        val fallbackCourse = courses.firstOrNull() ?: return null
        val fallbackLesson = nextLessonForCourse(fallbackCourse) ?: return null
        return fallbackCourse to fallbackLesson
    }

    fun buildWindingPathItems(course: Course): List<PathLessonItem> {
        var foundActive = false
        val items = mutableListOf<PathLessonItem>()
        course.modules.sortedBy { it.orderIndex }.forEach { module ->
            module.lessons.forEach { lesson ->
                val isCompleted = progressByLessonId[lesson.id]?.completed == true
                val state = when {
                    isCompleted -> PathNodeState.MASTERED
                    !foundActive -> {
                        foundActive = true
                        PathNodeState.ACTIVE
                    }
                    else -> PathNodeState.LOCKED
                }
                items += PathLessonItem(
                    courseId = course.id,
                    courseTier = course.tier,
                    moduleTitle = module.title,
                    moduleOrderIndex = module.orderIndex,
                    lesson = lesson,
                    state = state,
                )
            }
        }
        return items
    }
}
