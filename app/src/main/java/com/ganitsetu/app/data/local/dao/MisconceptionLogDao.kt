package com.ganitsetu.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ganitsetu.app.data.local.entity.MisconceptionLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MisconceptionLogDao {

    @Query("SELECT * FROM misconception_logs ORDER BY count DESC, lastTriggeredEpoch DESC")
    fun observeAllMisconceptions(): Flow<List<MisconceptionLogEntity>>

    @Query("SELECT * FROM misconception_logs WHERE resolved = 0 ORDER BY count DESC, lastTriggeredEpoch DESC")
    fun observeUnresolvedMisconceptions(): Flow<List<MisconceptionLogEntity>>

    @Query("SELECT * FROM misconception_logs WHERE tag = :tag LIMIT 1")
    suspend fun getByTag(tag: String): MisconceptionLogEntity?

    @Query("UPDATE misconception_logs SET resolved = 1 WHERE tag = :tag")
    suspend fun markResolved(tag: String)

    @Upsert
    suspend fun upsert(entity: MisconceptionLogEntity)

    @Query("DELETE FROM misconception_logs")
    suspend fun clearAll()
}
