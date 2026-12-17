package com.ganitsetu.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ganitsetu.app.game.car.engine.CarStyle

/**
 * Per-level progress record for GatiGanit (গতিগণিত) stored in Room (v4+).
 * Composite primary key (levelId, tier, mode) keeps Gate-Runner, Route-Accumulator,
 * and Endless Highway progress cleanly separated from Sankhya Pop's tables.
 */
@Entity(
    tableName = "car_game_progress",
    primaryKeys = ["levelId", "tier", "mode"]
)
data class CarGameProgressEntity(
    val levelId: Int,
    val tier: String,
    val mode: String,
    val starsEarned: Int = 0,
    val highScore: Int = 0,
    val bestAccuracy: Float = 0f,
    val unlocked: Boolean = false
)

/**
 * Singleton Garage & lifetime telemetry record for GatiGanit (v4+).
 * [unlockedCarStyles] stores a comma-separated list of unlocked [CarStyle.name] values.
 */
@Entity(tableName = "car_garage")
data class CarGarageEntity(
    @PrimaryKey
    val id: Int = 1,
    val selectedCarStyle: String = CarStyle.COMMUTER.name,
    val totalDistanceKm: Float = 0f,
    val totalGatesCleared: Int = 0,
    val unlockedCarStyles: String = CarStyle.COMMUTER.name
)
