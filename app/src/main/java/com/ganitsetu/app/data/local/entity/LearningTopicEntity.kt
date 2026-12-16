package com.ganitsetu.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Baseline Room entity for STEM learning topics, verifying Room + KSP compilation in Stage 1.
 */
@Entity(tableName = "learning_topics")
data class LearningTopicEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subject: String,
    val masteryPercent: Int = 0,
    val lastStudiedEpochMs: Long = 0L,
)
