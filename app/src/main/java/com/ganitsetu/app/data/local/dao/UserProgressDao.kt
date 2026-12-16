package com.ganitsetu.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ganitsetu.app.data.local.entity.UserProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProgressDao {

    @Query("SELECT * FROM user_progress ORDER BY lastPracticedEpoch DESC")
    fun observeAllProgress(): Flow<List<UserProgressEntity>>

    @Query("SELECT * FROM user_progress WHERE courseId = :courseId ORDER BY lastPracticedEpoch DESC")
    fun observeCourseProgress(courseId: String): Flow<List<UserProgressEntity>>

    @Query("SELECT * FROM user_progress WHERE lessonId = :lessonId LIMIT 1")
    fun observeLessonProgress(lessonId: String): Flow<UserProgressEntity?>

    @Query("SELECT COUNT(*) FROM user_progress WHERE completed = 1")
    fun observeCompletedLessonCount(): Flow<Int>

    @Query("SELECT AVG(accuracy) FROM user_progress WHERE attempts > 0")
    fun observeAverageAccuracy(): Flow<Float?>

    @Query("SELECT * FROM user_progress WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getLessonProgress(lessonId: String): UserProgressEntity?

    @Upsert
    suspend fun upsertProgress(progress: UserProgressEntity)

    @Query("DELETE FROM user_progress")
    suspend fun clearAll()
}
