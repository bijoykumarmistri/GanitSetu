package com.ganitsetu.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Lesson(
    val id: String,
    val moduleId: String,
    val title: LocalizedText,
    val conceptSummary: LocalizedText,
    val steps: List<LessonStep>,
)
