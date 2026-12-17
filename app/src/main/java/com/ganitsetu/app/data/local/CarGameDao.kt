package com.ganitsetu.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for GatiGanit (গতিগণিত) progress and vehicle garage tables.
 * Completely independent from Sankhya Pop's DAOs.
 */
@Dao
interface CarGameDao {

    @Query(
        "SELECT * FROM car_game_progress WHERE tier = :tier AND mode = :mode ORDER BY levelId ASC"
    )
    fun observeProgressForTierAndMode(
        tier: String,
        mode: String
    ): Flow<List<CarGameProgressEntity>>

    @Query("SELECT * FROM car_game_progress")
    fun observeAllProgress(): Flow<List<CarGameProgressEntity>>

    @Query(
        "SELECT * FROM car_game_progress WHERE levelId = :levelId AND tier = :tier AND mode = :mode LIMIT 1"
    )
    suspend fun getProgress(
        levelId: Int,
        tier: String,
        mode: String
    ): CarGameProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: CarGameProgressEntity)

    @Query("SELECT COALESCE(SUM(starsEarned), 0) FROM car_game_progress")
    fun observeTotalStars(): Flow<Int>

    @Query("SELECT COALESCE(SUM(starsEarned), 0) FROM car_game_progress")
    suspend fun getTotalStars(): Int

    @Query("SELECT COALESCE(MAX(highScore), 0) FROM car_game_progress")
    fun observeBestScore(): Flow<Int>

    @Query("SELECT * FROM car_garage WHERE id = 1 LIMIT 1")
    fun observeGarage(): Flow<CarGarageEntity?>

    @Query("SELECT * FROM car_garage WHERE id = 1 LIMIT 1")
    suspend fun getGarage(): CarGarageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGarage(entity: CarGarageEntity)
}
