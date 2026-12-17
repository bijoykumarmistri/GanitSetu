package com.ganitsetu.app.game.car.data

import com.ganitsetu.app.data.local.CarGameDao
import com.ganitsetu.app.data.local.CarGameProgressEntity
import com.ganitsetu.app.data.local.CarGarageEntity
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.game.car.engine.CarGameMode
import com.ganitsetu.app.game.car.engine.CarGameState
import com.ganitsetu.app.game.car.engine.CarStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Decoupled callbacks allowing [CarGameRepository] to sync XP, daily streaks,
 * and repeated misconceptions into GanitSetu's existing Room tables (`DailyStreakEntity`,
 * `MisconceptionLogEntity`) without hard-coding existing DAO method signatures.
 */
interface CarGanitSetuSyncHooks {
    suspend fun onAwardXpAndRecordStreak(xpDelta: Int)
    suspend fun onLogRepeatedMisconception(item: CarMisconceptionSyncItem)
}

/**
 * Coordinates Room persistence for GatiGanit progress, vehicle garage unlocks,
 * daily streak updates, and misconception review logging.
 */
class CarGameRepository(
    private val carGameDao: CarGameDao,
    private val syncHooks: CarGanitSetuSyncHooks? = null
) {

    fun observeProgressForTierAndMode(
        tier: AcademicTier,
        mode: CarGameMode
    ): Flow<List<CarGameProgressEntity>> {
        return carGameDao.observeProgressForTierAndMode(tier.name, mode.name)
    }

    fun observeTotalStars(): Flow<Int> = carGameDao.observeTotalStars()

    fun observeBestScore(): Flow<Int> = carGameDao.observeBestScore()

    fun observeGarage(): Flow<CarGarageEntity> {
        return carGameDao.observeGarage().map { it ?: CarGarageEntity() }
    }

    suspend fun equipCarStyle(style: CarStyle) {
        val garage = carGameDao.getGarage() ?: CarGarageEntity()
        val unlocked = CarSessionResultEvaluator.parseUnlockedStyles(garage.unlockedCarStyles)
        if (style in unlocked) {
            carGameDao.upsertGarage(garage.copy(selectedCarStyle = style.name))
        }
    }

    /**
     * Persists a completed GatiGanit session:
     * - Updates `car_game_progress` (stars, high score, best accuracy) and unlocks the next stage
     * - Updates `car_garage` (cumulative distance km, total gates cleared, auto-unlocked CarStyles)
     * - Syncs XP + `DailyStreakEntity` and logs repeated `MissedCarProblem`s to `MisconceptionLogEntity`
     */
    suspend fun recordCompletedSession(
        levelId: Int,
        finalState: CarGameState
    ): CarSessionEvaluation {
        val tierName = finalState.tier.name
        val modeName = finalState.mode.name

        val existingProgress = carGameDao.getProgress(levelId, tierName, modeName)
        val totalStarsBefore = carGameDao.getTotalStars()
        val garage = carGameDao.getGarage() ?: CarGarageEntity()
        val currentlyUnlocked = CarSessionResultEvaluator.parseUnlockedStyles(garage.unlockedCarStyles)

        val evaluation = CarSessionResultEvaluator.evaluateSession(
            finalState = finalState,
            previousLevelStars = existingProgress?.starsEarned ?: 0,
            currentTotalStarsBeforeRound = totalStarsBefore,
            currentTotalDistanceKm = garage.totalDistanceKm,
            currentlyUnlockedStyles = currentlyUnlocked
        )

        // 1. Upsert current level progress
        val updatedProgress = CarGameProgressEntity(
            levelId = levelId,
            tier = tierName,
            mode = modeName,
            starsEarned = maxOf(existingProgress?.starsEarned ?: 0, evaluation.starsEarned),
            highScore = maxOf(existingProgress?.highScore ?: 0, finalState.score),
            bestAccuracy = maxOf(existingProgress?.bestAccuracy ?: 0f, evaluation.accuracy),
            unlocked = true
        )
        carGameDao.upsertProgress(updatedProgress)

        // 2. Unlock the next campaign level when won
        if (evaluation.shouldUnlockNextLevel && levelId < CarCampaignCatalog.LEVELS_PER_TIER) {
            val nextId = levelId + 1
            val nextExisting = carGameDao.getProgress(nextId, tierName, modeName)
            if (nextExisting == null) {
                carGameDao.upsertProgress(
                    CarGameProgressEntity(
                        levelId = nextId,
                        tier = tierName,
                        mode = modeName,
                        unlocked = true
                    )
                )
            } else if (!nextExisting.unlocked) {
                carGameDao.upsertProgress(nextExisting.copy(unlocked = true))
            }
        }

        // 3. Upsert garage stats and any newly unlocked CarStyles
        val updatedGarage = garage.copy(
            totalDistanceKm = garage.totalDistanceKm + evaluation.distanceKmAdded,
            totalGatesCleared = garage.totalGatesCleared + finalState.gatesCleared,
            unlockedCarStyles = CarSessionResultEvaluator.serializeUnlockedStyles(evaluation.allUnlockedCarStyles)
        )
        carGameDao.upsertGarage(updatedGarage)

        // 4. Sync XP, DailyStreakEntity, and repeated MisconceptionLogEntity items
        syncHooks?.let { hooks ->
            if (evaluation.xpAwarded > 0) {
                hooks.onAwardXpAndRecordStreak(evaluation.xpAwarded)
            }
            for (misconception in evaluation.repeatedMisconceptions) {
                hooks.onLogRepeatedMisconception(misconception)
            }
        }

        return evaluation
    }
}
