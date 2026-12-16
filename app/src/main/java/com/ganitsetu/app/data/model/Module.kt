package com.ganitsetu.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Module(
    val id: String,
    val courseId: String,
    val title: LocalizedText,
    val orderIndex: Int,
    val lessons: List<Lesson>,
)
