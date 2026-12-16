package com.ganitsetu.app.data.repository

import com.ganitsetu.app.data.local.GameDao
import com.ganitsetu.app.data.local.GameLevelProgressEntity
import com.ganitsetu.app.data.local.GameStatsEntity
import com.ganitsetu.app.game.engine.AcademicTier
import com.ganitsetu.app.game.engine.GameCampaignCatalog
import com.ganitsetu.app.game.engine.GameMode
import com.ganitsetu.app.game.engine.GameSessionSyncCalculator
import com.ganitsetu.app.game.engine.MissedMathPair
import com.ganitsetu.app.game.engine.RepeatedMisconceptionRecord
import com.ganitsetu.app.game.engine.SessionSyncResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Coordinates Sankhya Pop Room persistence (`GameDao`) with GanitSetu's existing
 * `DailyStreakEntity` XP/streak tracker and `MisconceptionLogEntity` review queue.
 */
class SankhyaPopSyncRepository(
    private val gameDao: GameDao,
    private val onAwardXpAndUpdateDailyStreak: suspend (xpEarned: Int) -> Unit = {},
    private val onLogRepeatedMisconception: suspend (RepeatedMisconceptionRecord) -> Unit = {}
) {

    /**
     * Ensures Level 1 of every AcademicTier is unlocked on first launch.
     */
    suspend fun ensureInitialLevelsSeeded() {
        val toInsert = mutableListOf<GameLevelProgressEntity>()
        for (spec in GameCampaignCatalog.allLevels()) {
            if (gameDao.getLevelProgress(spec.levelId) == null) {
                toInsert.add(
                    GameLevelProgressEntity(
                        levelId = spec.levelId,
                        tier = spec.tier.name,
                        starsEarned = 0,
                        highScore = 0,
                        bestAccuracy = 0f,
                        unlocked = spec.levelNumber == 1
                    )
                )
            }
        }
        if (toInsert.isNotEmpty()) {
            gameDao.upsertAllLevelProgress(toInsert)
        }
        if (gameDao.getGameStats() == null) {
            gameDao.upsertGameStats(GameStatsEntity())
        }
    }

    fun observeLevelProgress(tier: AcademicTier): Flow<Map<Int, GameLevelProgressEntity>> {
        return gameDao.observeLevelProgressForTier(tier.name).map { list ->
            list.associateBy { it.levelId }
        }
    }

    fun observeAllLevelProgress(): Flow<List<GameLevelProgressEntity>> {
        return gameDao.observeAllLevelProgress()
    }

    fun observeGameStats(): Flow<GameStatsEntity> {
        return gameDao.observeGameStats().map { it ?: GameStatsEntity() }
    }

    /**
     * Persists a completed or failed game session:
     * 1. Computes 1–3 stars from accuracy, XP award, and updated Elo skill.
     * 2. Updates `GameLevelProgressEntity` (and unlocks the next campaign level on win).
     * 3. Updates `GameStatsEntity` (totalPops, maxCombo, currentEloSkill).
     * 4. Awards XP & updates `DailyStreakEntity`.
     * 5. Logs repeated `MissedMathPair` errors (>= 2 misses) into `MisconceptionLogEntity`.
     */
    suspend fun recordSessionResult(
        levelId: Int,
        tier: AcademicTier,
        mode: GameMode,
        isBlitz: Boolean,
        won: Boolean,
        score: Int,
        validShots: Int,
        totalShots: Int,
        totalPopsInSession: Int,
        bestComboInSession: Int,
        missedPairs: List<MissedMathPair>
    ): SessionSyncResult {
        val currentStats = gameDao.getGameStats() ?: GameStatsEntity()
        val syncResult = GameSessionSyncCalculator.evaluateSession(
            levelId = levelId,
            tier = tier,
            mode = mode,
            isBlitz = isBlitz,
            won = won,
            score = score,
            validShots = validShots,
            totalShots = totalShots,
            totalPopsInSession = totalPopsInSession,
            currentElo = currentStats.currentEloSkill,
            missedPairs = missedPairs
        )

        // 1. Update Campaign level progress
        if (mode == GameMode.CLASSIC && GameCampaignCatalog.findLevel(levelId) != null) {
            val existing = gameDao.getLevelProgress(levelId)
            gameDao.upsertLevelProgress(
                GameLevelProgressEntity(
                    levelId = levelId,
                    tier = tier.name,
                    starsEarned = maxOf(existing?.starsEarned ?: 0, syncResult.starsEarned),
                    highScore = maxOf(existing?.highScore ?: 0, score),
                    bestAccuracy = maxOf(existing?.bestAccuracy ?: 0f, syncResult.accuracy),
                    unlocked = true
                )
            )

            // Unlock next campaign level if won
            syncResult.nextLevelIdToUnlock?.let { nextId ->
                val nextExisting = gameDao.getLevelProgress(nextId)
                gameDao.upsertLevelProgress(
                    GameLevelProgressEntity(
                        levelId = nextId,
                        tier = tier.name,
                        starsEarned = nextExisting?.starsEarned ?: 0,
                        highScore = nextExisting?.highScore ?: 0,
                        bestAccuracy = nextExisting?.bestAccuracy ?: 0f,
                        unlocked = true
                    )
                )
            }
        }

        // 2. Update cumulative GameStatsEntity
        gameDao.upsertGameStats(
            currentStats.copy(
                totalPops = currentStats.totalPops + totalPopsInSession,
                maxCombo = maxOf(currentStats.maxCombo, bestComboInSession),
                currentEloSkill = syncResult.newEloSkill
            )
        )

        // 3. Award XP & count toward GanitSetu's DailyStreakEntity
        onAwardXpAndUpdateDailyStreak(syncResult.xpAwarded)

        // 4. Log repeated missed math pairs into MisconceptionLogEntity
        for (misconception in syncResult.repeatedMisconceptions) {
            onLogRepeatedMisconception(misconception)
        }

        return syncResult
    }
}
