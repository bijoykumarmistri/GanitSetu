package com.ganitsetu.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Safe Room migration from GanitSetu DB v2 -> v3 adding `game_level_progress` and `game_stats`
 * without altering existing `UserProgressEntity`, `MisconceptionLogEntity`, or `DailyStreakEntity` tables.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `game_level_progress` (
                `levelId` INTEGER NOT NULL,
                `tier` TEXT NOT NULL,
                `starsEarned` INTEGER NOT NULL,
                `highScore` INTEGER NOT NULL,
                `bestAccuracy` REAL NOT NULL,
                `unlocked` INTEGER NOT NULL,
                PRIMARY KEY(`levelId`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `game_stats` (
                `id` INTEGER NOT NULL,
                `totalPops` INTEGER NOT NULL,
                `maxCombo` INTEGER NOT NULL,
                `currentEloSkill` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
    }
}
