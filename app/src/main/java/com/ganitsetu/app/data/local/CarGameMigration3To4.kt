package com.ganitsetu.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Safe Room database migration from v3 (Sankhya Pop + core GanitSetu tables)
 * to v4 (adds GatiGanit's car_game_progress and car_garage tables).
 *
 * Preserves all existing lesson progress, daily streaks, misconception logs,
 * and Sankhya Pop tables untouched.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `car_game_progress` (
                `levelId` INTEGER NOT NULL,
                `tier` TEXT NOT NULL,
                `mode` TEXT NOT NULL,
                `starsEarned` INTEGER NOT NULL,
                `highScore` INTEGER NOT NULL,
                `bestAccuracy` REAL NOT NULL,
                `unlocked` INTEGER NOT NULL,
                PRIMARY KEY(`levelId`, `tier`, `mode`)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `car_garage` (
                `id` INTEGER NOT NULL,
                `selectedCarStyle` TEXT NOT NULL,
                `totalDistanceKm` REAL NOT NULL,
                `totalGatesCleared` INTEGER NOT NULL,
                `unlockedCarStyles` TEXT NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            INSERT OR IGNORE INTO `car_garage` (
                `id`, `selectedCarStyle`, `totalDistanceKm`, `totalGatesCleared`, `unlockedCarStyles`
            ) VALUES (1, 'COMMUTER', 0.0, 0, 'COMMUTER')
            """.trimIndent()
        )
    }
}
