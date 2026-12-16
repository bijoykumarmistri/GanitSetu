package com.ganitsetu.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_progress")
data class UserProgressEntity(
    @PrimaryKey val lessonId: String,
    val courseId: String = "",
    val completed: Boolean = false,
    val accuracy: Float = 0f,
    val attempts: Int = 0,
    val lastPracticedEpoch: Long = 0L,
)
