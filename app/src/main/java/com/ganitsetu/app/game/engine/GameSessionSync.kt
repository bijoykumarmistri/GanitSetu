package com.ganitsetu.app.game.engine

import kotlin.math.roundToInt

/**
 * Aggregated repeated misconception ready to log into GanitSetu's Room `MisconceptionLogEntity`.
 */
data class RepeatedMisconceptionRecord(
    val misconceptionTag: String,
    val description: String,
    val occurrenceCount: Int,
    val ruleTag: String
)

/**
 * Summary computed at the end of any Sankhya Pop session for Room persistence and UI display.
 */
data class SessionSyncResult(
    val levelId: Int,
    val tier: AcademicTier,
    val won: Boolean,
    val score: Int,
    val accuracy: Float,
    val starsEarned: Int,
    val xpAwarded: Int,
    val newEloSkill: Int,
    val nextLevelIdToUnlock: Int?,
    val repeatedMisconceptions: List<RepeatedMisconceptionRecord>
)

/**
 * Pure-Kotlin progression, star rating, XP, Elo, and misconception-aggregation calculator.
 */
object GameSessionSyncCalculator {

    const val MIN_ELO = 600
    const val MAX_ELO = 2200
    const val DEFAULT_ELO = 1000

    fun calculateAccuracy(validShots: Int, totalShots: Int): Float {
        if (totalShots <= 0) return 0f
        return (validShots.toFloat() / totalShots.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Awards 1–3 stars on level completion based on accuracy (0 stars if not completed).
     */
    fun calculateStars(won: Boolean, accuracy: Float): Int {
        if (!won) return 0
        return when {
            accuracy >= 0.85f -> 3
            accuracy >= 0.65f -> 2
            else -> 1
        }
    }

    /**
     * Computes XP earned for GanitSetu's progression & DailyStreakEntity.
     */
    fun calculateXpAward(
        score: Int,
        stars: Int,
        validPops: Int,
        isBlitz: Boolean
    ): Int {
        val base = 15 + (validPops * 2) + (stars * 15) + (score / 120)
        val scaled = if (isBlitz) (base * 1.2f).roundToInt() else base
        return scaled.coerceIn(10, 250)
    }

    /**
     * Updates the learner's rolling Elo skill rating for Endless Adaptive Arcade.
     */
    fun computeNextEloSkill(
        currentElo: Int,
        accuracy: Float,
        won: Boolean
    ): Int {
        val clampedAcc = accuracy.coerceIn(0f, 1f)
        val expectedScore = 0.68f
        val kFactor = 48f
        val winBonus = if (won) 12f else -10f
        val delta = ((clampedAcc - expectedScore) * kFactor + winBonus).roundToInt()
        return (currentElo + delta).coerceIn(MIN_ELO, MAX_ELO)
    }

    /**
     * Groups missed math pairs and returns pairs missed at least [minRepeats] times
     * so they surface in `PracticeScreen`'s Misconception Review queue.
     */
    fun extractRepeatedMisconceptions(
        missedPairs: List<MissedMathPair>,
        minRepeats: Int = 2
    ): List<RepeatedMisconceptionRecord> {
        if (missedPairs.isEmpty()) return emptyList()

        val grouped = LinkedHashMap<String, MutableList<MissedMathPair>>()
        for (pair in missedPairs) {
            val canonicalPair = canonicalPairKey(pair)
            val bucket = grouped.getOrPut(canonicalPair) { mutableListOf() }
            bucket.add(pair)
        }

        val records = mutableListOf<RepeatedMisconceptionRecord>()
        for ((_, list) in grouped) {
            if (list.size >= minRepeats) {
                val sample = list.first()
                val tag = "sankhya_pop:${sample.ruleTag.lowercase(java.util.Locale.US)}"
                val desc = formatMisconceptionDescription(sample, list.size)
                records.add(
                    RepeatedMisconceptionRecord(
                        misconceptionTag = tag,
                        description = desc,
                        occurrenceCount = list.size,
                        ruleTag = sample.ruleTag
                    )
                )
            }
        }
        return records
    }

    /**
     * Computes the full [SessionSyncResult] at the end of a game round.
     */
    fun evaluateSession(
        levelId: Int,
        tier: AcademicTier,
        mode: GameMode,
        isBlitz: Boolean,
        won: Boolean,
        score: Int,
        validShots: Int,
        totalShots: Int,
        totalPopsInSession: Int,
        currentElo: Int,
        missedPairs: List<MissedMathPair>
    ): SessionSyncResult {
        val accuracy = calculateAccuracy(validShots, totalShots)
        val stars = calculateStars(won, accuracy)
        val xp = calculateXpAward(score, stars, totalPopsInSession, isBlitz)
        val newElo = computeNextEloSkill(currentElo, accuracy, won)
        val repeated = extractRepeatedMisconceptions(missedPairs, minRepeats = 2)

        val nextUnlock = if (won && mode == GameMode.CLASSIC) {
            val currentSpec = GameCampaignCatalog.findLevel(levelId)
            if (currentSpec != null && currentSpec.levelNumber < GameCampaignCatalog.LEVELS_PER_TIER) {
                GameCampaignCatalog.levelIdFor(tier, currentSpec.levelNumber + 1)
            } else {
                null
            }
        } else {
            null
        }

        return SessionSyncResult(
            levelId = levelId,
            tier = tier,
            won = won,
            score = score,
            accuracy = accuracy,
            starsEarned = stars,
            xpAwarded = xp,
            newEloSkill = newElo,
            nextLevelIdToUnlock = nextUnlock,
            repeatedMisconceptions = repeated
        )
    }

    private fun canonicalPairKey(pair: MissedMathPair): String {
        val a = pair.cannonLabel.trim()
        val b = pair.hitLabel.trim()
        val ordered = if (a <= b) "$a|$b" else "$b|$a"
        return "${pair.ruleTag}::$ordered"
    }

    private fun formatMisconceptionDescription(sample: MissedMathPair, count: Int): String {
        return when {
            sample.ruleTag.startsWith("TARGET_SUM_") -> {
                val target = sample.ruleTag.removePrefix("TARGET_SUM_")
                "Repeatedly mismatched ${sample.cannonLabel} + ${sample.hitLabel} for Make $target ($count times)"
            }
            sample.ruleTag.startsWith("TARGET_DIFFERENCE_") -> {
                val target = sample.ruleTag.removePrefix("TARGET_DIFFERENCE_")
                "Repeatedly mismatched |${sample.cannonLabel} - ${sample.hitLabel}| for Diff $target ($count times)"
            }
            sample.ruleTag.startsWith("TARGET_PRODUCT_") -> {
                val target = sample.ruleTag.removePrefix("TARGET_PRODUCT_")
                "Repeatedly mismatched ${sample.cannonLabel} × ${sample.hitLabel} for Product $target ($count times)"
            }
            else -> {
                "Repeatedly confused ${sample.cannonLabel} with ${sample.hitLabel} under Equivalent Match ($count times)"
            }
        }
    }
}
