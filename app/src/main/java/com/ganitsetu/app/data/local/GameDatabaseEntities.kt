package com.ganitsetu.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity persisting per-level campaign progress (48 levels across 4 AcademicTiers).
 */
@Entity(tableName = "game_level_progress")
data class GameLevelProgressEntity(
    @PrimaryKey
    val levelId: Int,
    val tier: String,
    val starsEarned: Int = 0,
    val highScore: Int = 0,
    val bestAccuracy: Float = 0f,
    val unlocked: Boolean = false
)

/**
 * Singleton Room entity tracking cumulative Sankhya Pop stats and rolling Elo skill.
 */
@Entity(tableName = "game_stats")
data class GameStatsEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    val totalPops: Int = 0,
    val maxCombo: Int = 0,
    val currentEloSkill: Int = 1000
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
