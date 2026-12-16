package com.ganitsetu.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Course(
    val id: String,
    val title: LocalizedText,
    val subtitle: LocalizedText,
    val tier: AcademicTier,
    val domain: LocalizedText,
    val accentTag: String,
    val estimatedMinutes: Int,
    val modules: List<Module>,
)
