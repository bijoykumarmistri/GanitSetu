package com.ganitsetu.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ganitsetu.app.data.local.entity.DailyStreakEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyStreakDao {

    @Query("SELECT * FROM daily_streaks ORDER BY epochDay DESC")
    fun observeAllStreakDays(): Flow<List<DailyStreakEntity>>

    @Query("SELECT * FROM daily_streaks ORDER BY epochDay DESC LIMIT :limit")
    fun observeRecentStreakDays(limit: Int = 30): Flow<List<DailyStreakEntity>>

    @Query("SELECT * FROM daily_streaks WHERE epochDay = :epochDay LIMIT 1")
    suspend fun getStreakDay(epochDay: Long): DailyStreakEntity?

    @Upsert
    suspend fun upsertStreakDay(entity: DailyStreakEntity)

    @Query("DELETE FROM daily_streaks")
    suspend fun clearAll()
}
