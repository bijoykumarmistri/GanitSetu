package com.ganitsetu.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {

    @Query("SELECT * FROM game_level_progress WHERE tier = :tier ORDER BY levelId ASC")
    fun observeLevelProgressForTier(tier: String): Flow<List<GameLevelProgressEntity>>

    @Query("SELECT * FROM game_level_progress ORDER BY levelId ASC")
    fun observeAllLevelProgress(): Flow<List<GameLevelProgressEntity>>

    @Query("SELECT * FROM game_level_progress WHERE levelId = :levelId LIMIT 1")
    suspend fun getLevelProgress(levelId: Int): GameLevelProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLevelProgress(progress: GameLevelProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllLevelProgress(progressList: List<GameLevelProgressEntity>)

    @Query("SELECT * FROM game_stats WHERE id = 1 LIMIT 1")
    fun observeGameStats(): Flow<GameStatsEntity?>

    @Query("SELECT * FROM game_stats WHERE id = 1 LIMIT 1")
    suspend fun getGameStats(): GameStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGameStats(stats: GameStatsEntity)
}
