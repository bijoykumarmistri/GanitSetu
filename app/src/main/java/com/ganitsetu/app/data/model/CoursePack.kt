package com.ganitsetu.app.data.model

import kotlinx.serialization.Serializable

/**
 * Versioned container for offline asset JSON packs and future remote sync packs.
 */
@Serializable
data class CoursePack(
    val packId: String,
    val schemaVersion: Int = 1,
    val updatedEpochMs: Long = 0L,
    val courses: List<Course>,
)
