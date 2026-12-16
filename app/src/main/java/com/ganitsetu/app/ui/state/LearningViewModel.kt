package com.ganitsetu.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ganitsetu.app.data.local.entity.MisconceptionLogEntity
import com.ganitsetu.app.data.local.entity.UserProgressEntity
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.CoursePack
import com.ganitsetu.app.data.repository.CurriculumRepository
import com.ganitsetu.app.data.repository.ProgressRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LearningViewModel(
    private val curriculumRepository: CurriculumRepository,
    private val progressRepository: ProgressRepository,
) : ViewModel() {

    private val selectedTier = MutableStateFlow<AcademicTier?>(null)
    private val selectedCourseIdForPath = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            curriculumRepository.ensureLoaded()
        }
    }

    private val userProgressSummary = combine(
        progressRepository.allProgress,
        progressRepository.unresolvedMisconceptions,
        progressRepository.currentStreakLength,
        progressRepository.recentStreakDays,
        progressRepository.averageAccuracy,
    ) { allProgress, misconceptions, streakDays, recentDays, averageAccuracy ->
        ProgressSummary(
            progressByLessonId = allProgress.associateBy { it.lessonId },
            unresolvedMisconceptions = misconceptions,
            streakDays = streakDays,
            totalXp = recentDays.sumOf { it.xpEarned },
            averageAccuracy = averageAccuracy,
        )
    }

    val uiState: StateFlow<LearningUiState> = combine(
        curriculumRepository.courses,
        userProgressSummary,
        selectedTier,
        selectedCourseIdForPath,
    ) { courses, summary, tier, selectedCourseId ->
        LearningUiState(
            courses = courses,
            progressByLessonId = summary.progressByLessonId,
            unresolvedMisconceptions = summary.unresolvedMisconceptions,
            streakDays = summary.streakDays,
            totalXp = summary.totalXp,
            averageAccuracy = summary.averageAccuracy,
            selectedTier = tier,
            selectedCourseIdForPath = selectedCourseId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = LearningUiState(),
    )

    fun selectTier(tier: AcademicTier?) {
        selectedTier.value = tier
    }

    fun selectCourseForPath(courseId: String) {
        selectedCourseIdForPath.value = courseId
    }

    fun resetLocalProgress(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            progressRepository.resetAllProgress()
            onComplete()
        }
    }

    fun importCoursePackJson(
        rawJson: String,
        onResult: (Result<CoursePack>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = curriculumRepository.importCoursePackFromJson(rawJson)
            onResult(result)
        }
    }

    private data class ProgressSummary(
        val progressByLessonId: Map<String, UserProgressEntity>,
        val unresolvedMisconceptions: List<MisconceptionLogEntity>,
        val streakDays: Int,
        val totalXp: Int,
        val averageAccuracy: Float,
    )

    companion object {
        fun provideFactory(
            curriculumRepository: CurriculumRepository,
            progressRepository: ProgressRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(LearningViewModel::class.java)) {
                    return LearningViewModel(
                        curriculumRepository = curriculumRepository,
                        progressRepository = progressRepository,
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
