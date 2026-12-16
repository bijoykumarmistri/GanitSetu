package com.ganitsetu.app.game.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameCampaignAndSyncTest {

    @Test
    fun campaignCatalog_has12StructuredLevelsPerTierTotaling48() {
        assertEquals(48, GameCampaignCatalog.allLevels().size)
        for (tier in AcademicTier.values()) {
            val levels = GameCampaignCatalog.levelsForTier(tier)
            assertEquals("Tier $tier must have 12 levels", 12, levels.size)
            assertEquals((1..12).toList(), levels.map { it.levelNumber })
            // Verify progression: early levels are EASY, late levels are HARD
            assertEquals(Difficulty.EASY, levels.first().difficulty)
            assertEquals(Difficulty.HARD, levels.last().difficulty)
            assertTrue("Late levels should tighten board columns", levels.last().columns <= 7)
        }
    }

    @Test
    fun adaptiveEndless_scalesDifficultyAndColumnsWithElo() {
        val low = GameCampaignCatalog.adaptiveEndlessFor(AcademicTier.FOUNDATIONAL, 800)
        val mid = GameCampaignCatalog.adaptiveEndlessFor(AcademicTier.FOUNDATIONAL, 1100)
        val high = GameCampaignCatalog.adaptiveEndlessFor(AcademicTier.FOUNDATIONAL, 1650)

        assertEquals(Difficulty.EASY, low.difficulty)
        assertEquals(Difficulty.MEDIUM, mid.difficulty)
        assertEquals(Difficulty.HARD, high.difficulty)
        assertEquals(7, high.columns)
    }

    @Test
    fun sessionSync_calculatesStarsXpEloUnlockAndRepeatedMisconceptions() {
        val missed = listOf(
            MissedMathPair("7", "2", "TARGET_SUM_10"),
            MissedMathPair("2", "7", "TARGET_SUM_10"), // symmetric duplicate -> count 2
            MissedMathPair("4", "5", "TARGET_SUM_10")  // only once -> should NOT be flagged
        )

        val result = GameSessionSyncCalculator.evaluateSession(
            levelId = 101,
            tier = AcademicTier.FOUNDATIONAL,
            mode = GameMode.CLASSIC,
            isBlitz = false,
            won = true,
            score = 1800,
            validShots = 17,
            totalShots = 20, // 85% accuracy -> 3 stars
            totalPopsInSession = 22,
            currentElo = 1000,
            missedPairs = missed
        )

        assertEquals(3, result.starsEarned)
        assertTrue(result.xpAwarded >= 50)
        assertTrue("High accuracy win should raise Elo", result.newEloSkill > 1000)
        assertEquals(102, result.nextLevelIdToUnlock)
        assertEquals(1, result.repeatedMisconceptions.size)
        assertEquals(2, result.repeatedMisconceptions.first().occurrenceCount)
        assertTrue(result.repeatedMisconceptions.first().description.contains("Make 10"))
    }

    @Test
    fun sessionSync_awardsZeroStarsAndLowersEloOnLoss() {
        val result = GameSessionSyncCalculator.evaluateSession(
            levelId = 112,
            tier = AcademicTier.FOUNDATIONAL,
            mode = GameMode.CLASSIC,
            isBlitz = true,
            won = false,
            score = 400,
            validShots = 4,
            totalShots = 10, // 40% accuracy
            totalPopsInSession = 5,
            currentElo = 1000,
            missedPairs = emptyList()
        )

        assertEquals(0, result.starsEarned)
        assertNull(result.nextLevelIdToUnlock)
        assertTrue("Low accuracy loss should lower Elo", result.newEloSkill < 1000)
        assertNotNull(GameCampaignCatalog.findLevel(112))
    }
}
