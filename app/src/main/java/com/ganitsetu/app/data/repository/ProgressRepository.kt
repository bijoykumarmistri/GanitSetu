package com.ganitsetu.app.data.repository

import com.ganitsetu.app.data.local.dao.DailyStreakDao
import com.ganitsetu.app.data.local.dao.MisconceptionLogDao
import com.ganitsetu.app.data.local.dao.UserProgressDao
import com.ganitsetu.app.data.local.entity.DailyStreakEntity
import com.ganitsetu.app.data.local.entity.MisconceptionLogEntity
import com.ganitsetu.app.data.local.entity.UserProgressEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProgressRepository(
    private val userProgressDao: UserProgressDao,
    private val misconceptionLogDao: MisconceptionLogDao,
    private val dailyStreakDao: DailyStreakDao,
) {

    val allProgress: Flow<List<UserProgressEntity>> = userProgressDao.observeAllProgress()
    val completedLessonCount: Flow<Int> = userProgressDao.observeCompletedLessonCount()
    val averageAccuracy: Flow<Float> = userProgressDao.observeAverageAccuracy().map { it ?: 0f }
    val unresolvedMisconceptions: Flow<List<MisconceptionLogEntity>> =
        misconceptionLogDao.observeUnresolvedMisconceptions()
    val recentStreakDays: Flow<List<DailyStreakEntity>> = dailyStreakDao.observeRecentStreakDays()

    val currentStreakLength: Flow<Int> = dailyStreakDao.observeAllStreakDays().map { days ->
        computeActiveStreak(days.map { it.epochDay }.toSet(), LocalDate.now().toEpochDay())
    }

    fun observeLessonProgress(lessonId: String): Flow<UserProgressEntity?> =
        userProgressDao.observeLessonProgress(lessonId)

    suspend fun recordLessonAttempt(
        lessonId: String,
        courseId: String,
        completed: Boolean,
        accuracy: Float,
        minutesStudied: Int = 5,
        xpEarned: Int = 25,
        nowEpochMs: Long = System.currentTimeMillis(),
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
    ) {
        val existing = userProgressDao.getLessonProgress(lessonId)
        val clampedAccuracy = accuracy.coerceIn(0f, 1f)
        val updated = UserProgressEntity(
            lessonId = lessonId,
            courseId = courseId,
            completed = (existing?.completed == true) || completed,
            accuracy = if (existing == null) clampedAccuracy else maxOf(existing.accuracy, clampedAccuracy),
            attempts = (existing?.attempts ?: 0) + 1,
            lastPracticedEpoch = nowEpochMs,
        )
        userProgressDao.upsertProgress(updated)

        val existingDay = dailyStreakDao.getStreakDay(todayEpochDay)
        dailyStreakDao.upsertStreakDay(
            DailyStreakEntity(
                epochDay = todayEpochDay,
                lessonsCompleted = (existingDay?.lessonsCompleted ?: 0) + if (completed) 1 else 0,
                minutesStudied = (existingDay?.minutesStudied ?: 0) + minutesStudied.coerceAtLeast(1),
                xpEarned = (existingDay?.xpEarned ?: 0) + xpEarned.coerceAtLeast(0),
            ),
        )
    }

    suspend fun recordMisconception(
        tag: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        val existing = misconceptionLogDao.getByTag(tag)
        misconceptionLogDao.upsert(
            MisconceptionLogEntity(
                tag = tag,
                count = (existing?.count ?: 0) + 1,
                resolved = false,
                lastTriggeredEpoch = nowEpochMs,
            ),
        )
    }

    suspend fun resolveMisconception(tag: String) {
        misconceptionLogDao.markResolved(tag)
    }

    suspend fun awardGameXpAndUpdateStreak(
        xpEarned: Int,
        minutesPlayed: Int = 1,
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
    ) {
        val existingDay = dailyStreakDao.getStreakDay(todayEpochDay)
        dailyStreakDao.upsertStreakDay(
            DailyStreakEntity(
                epochDay = todayEpochDay,
                lessonsCompleted = existingDay?.lessonsCompleted ?: 0,
                minutesStudied = (existingDay?.minutesStudied ?: 0) + minutesPlayed.coerceAtLeast(1),
                xpEarned = (existingDay?.xpEarned ?: 0) + xpEarned.coerceAtLeast(0),
            ),
        )
    }

    suspend fun resetAllProgress() {
        userProgressDao.clearAll()
        misconceptionLogDao.clearAll()
        dailyStreakDao.clearAll()
    }

    companion object {
        internal fun computeActiveStreak(activeDays: Set<Long>, todayEpochDay: Long): Int {
            if (activeDays.isEmpty()) return 0
            var cursor = when {
                todayEpochDay in activeDays -> todayEpochDay
                (todayEpochDay - 1L) in activeDays -> todayEpochDay - 1L
                else -> return 0
            }
            var streak = 0
            while (cursor in activeDays) {
                streak++
                cursor--
            }
            return streak
        }
    }
}
