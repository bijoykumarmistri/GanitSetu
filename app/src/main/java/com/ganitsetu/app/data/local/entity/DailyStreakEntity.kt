package com.ganitsetu.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Tracks daily study activity keyed by LocalDate.toEpochDay() for deterministic streak computation.
 */
@Entity(tableName = "daily_streaks")
data class DailyStreakEntity(
    @PrimaryKey val epochDay: Long,
    val lessonsCompleted: Int = 0,
    val minutesStudied: Int = 0,
    val xpEarned: Int = 0,
)
