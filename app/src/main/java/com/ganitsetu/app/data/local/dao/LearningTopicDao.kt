package com.ganitsetu.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ganitsetu.app.data.local.entity.LearningTopicEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LearningTopicDao {

    @Query("SELECT * FROM learning_topics ORDER BY title ASC")
    fun observeAllTopics(): Flow<List<LearningTopicEntity>>

    @Upsert
    suspend fun upsertTopics(topics: List<LearningTopicEntity>)
}
