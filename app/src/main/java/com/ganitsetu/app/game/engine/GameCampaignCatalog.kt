package com.ganitsetu.app.game.engine

/**
 * Specification for one structured Campaign level in Sankhya Pop (সংখ্যা পপ).
 */
data class CampaignLevelSpec(
    val levelId: Int,
    val tier: AcademicTier,
    val levelNumber: Int,
    val titleEn: String,
    val titleBn: String,
    val rule: GameRule,
    val difficulty: Difficulty,
    val initialRows: Int,
    val columns: Int = BoardConfig.DEFAULT_COLUMNS,
    val isMixedChallenge: Boolean = false
)

/**
 * Adaptive configuration produced from a learner's rolling [currentEloSkill] for Endless Arcade.
 */
data class AdaptiveEndlessSpec(
    val eloSkill: Int,
    val rule: GameRule,
    val difficulty: Difficulty,
    val columns: Int,
    val initialRows: Int,
    val skillBandLabelEn: String,
    val skillBandLabelBn: String
)

/**
 * Structured 48-level Campaign catalog (12 levels per AcademicTier) plus Endless Adaptive
 * and 60-Second Blitz mode configurations.
 */
object GameCampaignCatalog {

    const val LEVELS_PER_TIER = 12
    const val BLITZ_DURATION_SECONDS = 60

    fun levelIdFor(tier: AcademicTier, levelNumber: Int): Int {
        require(levelNumber in 1..LEVELS_PER_TIER) { "Level number must be in 1..$LEVELS_PER_TIER" }
        val base = when (tier) {
            AcademicTier.FOUNDATIONAL -> 100
            AcademicTier.HIGH_SCHOOL -> 200
            AcademicTier.UNDERGRADUATE -> 300
            AcademicTier.RESEARCH_PHD -> 400
        }
        return base + levelNumber
    }

    fun levelsForTier(tier: AcademicTier): List<CampaignLevelSpec> = when (tier) {
        AcademicTier.FOUNDATIONAL -> FOUNDATIONAL_LEVELS
        AcademicTier.HIGH_SCHOOL -> HIGH_SCHOOL_LEVELS
        AcademicTier.UNDERGRADUATE -> UNDERGRADUATE_LEVELS
        AcademicTier.RESEARCH_PHD -> RESEARCH_PHD_LEVELS
    }

    fun allLevels(): List<CampaignLevelSpec> =
        FOUNDATIONAL_LEVELS + HIGH_SCHOOL_LEVELS + UNDERGRADUATE_LEVELS + RESEARCH_PHD_LEVELS

    fun findLevel(levelId: Int): CampaignLevelSpec? = allLevels().firstOrNull { it.levelId == levelId }

    /**
     * Dynamically scales rule complexity, ceiling-drop cadence, and board tightness
     * based on the player's rolling [eloSkill] in Endless Adaptive Arcade.
     */
    fun adaptiveEndlessFor(tier: AcademicTier, eloSkill: Int): AdaptiveEndlessSpec {
        val clamped = eloSkill.coerceIn(600, 2200)
        return when {
            clamped < 950 -> AdaptiveEndlessSpec(
                eloSkill = clamped,
                rule = if (tier == AcademicTier.FOUNDATIONAL) GameRule.TargetSum(10) else GameRule.EquivalentMatch,
                difficulty = Difficulty.EASY,
                columns = 8,
                initialRows = 4,
                skillBandLabelEn = "Warm-Up",
                skillBandLabelBn = "সহজ অনুশীলন"
            )
            clamped < 1200 -> AdaptiveEndlessSpec(
                eloSkill = clamped,
                rule = if (tier == AcademicTier.FOUNDATIONAL) GameRule.TargetSum(15) else GameRule.EquivalentMatch,
                difficulty = Difficulty.MEDIUM,
                columns = 8,
                initialRows = 5,
                skillBandLabelEn = "Steady Flow",
                skillBandLabelBn = "মাঝারি গতি"
            )
            clamped < 1500 -> AdaptiveEndlessSpec(
                eloSkill = clamped,
                rule = if (tier == AcademicTier.FOUNDATIONAL) GameRule.TargetProduct(24) else GameRule.EquivalentMatch,
                difficulty = Difficulty.HARD,
                columns = 8,
                initialRows = 5,
                skillBandLabelEn = "Sharp Focus",
                skillBandLabelBn = "তীক্ষ্ণ চ্যালেঞ্জ"
            )
            else -> AdaptiveEndlessSpec(
                eloSkill = clamped,
                rule = if (tier == AcademicTier.FOUNDATIONAL) GameRule.TargetProduct(36) else GameRule.EquivalentMatch,
                difficulty = Difficulty.HARD,
                columns = 7,
                initialRows = 6,
                skillBandLabelEn = "Grandmaster",
                skillBandLabelBn = "মাস্টার স্তর"
            )
        }
    }

    private val FOUNDATIONAL_LEVELS: List<CampaignLevelSpec> = listOf(
        CampaignLevelSpec(101, AcademicTier.FOUNDATIONAL, 1, "Make 10 Warm-Up", "১০ তৈরির শুরু", GameRule.TargetSum(10), Difficulty.EASY, 4),
        CampaignLevelSpec(102, AcademicTier.FOUNDATIONAL, 2, "Bonds of 12", "১২-এর যোগফল", GameRule.TargetSum(12), Difficulty.EASY, 4),
        CampaignLevelSpec(103, AcademicTier.FOUNDATIONAL, 3, "Make 15", "১৫ বানাও", GameRule.TargetSum(15), Difficulty.EASY, 5),
        CampaignLevelSpec(104, AcademicTier.FOUNDATIONAL, 4, "Gap of 3", "পার্থক্য ৩", GameRule.TargetDifference(3), Difficulty.EASY, 5),
        CampaignLevelSpec(105, AcademicTier.FOUNDATIONAL, 5, "Gap of 5", "পার্থক্য ৫", GameRule.TargetDifference(5), Difficulty.MEDIUM, 5),
        CampaignLevelSpec(106, AcademicTier.FOUNDATIONAL, 6, "Factor 12", "গুণফল ১২", GameRule.TargetProduct(12), Difficulty.MEDIUM, 5),
        CampaignLevelSpec(107, AcademicTier.FOUNDATIONAL, 7, "Factor 18", "গুণফল ১৮", GameRule.TargetProduct(18), Difficulty.MEDIUM, 5),
        CampaignLevelSpec(108, AcademicTier.FOUNDATIONAL, 8, "Fraction Twins", "ভগ্নাংশ জুটি", GameRule.EquivalentMatch, Difficulty.MEDIUM, 5),
        CampaignLevelSpec(109, AcademicTier.FOUNDATIONAL, 9, "Make 20 Sprint", "২০-এর গতি", GameRule.TargetSum(20), Difficulty.HARD, 6),
        CampaignLevelSpec(110, AcademicTier.FOUNDATIONAL, 10, "Factor 24", "গুণফল ২৪", GameRule.TargetProduct(24), Difficulty.HARD, 6),
        CampaignLevelSpec(111, AcademicTier.FOUNDATIONAL, 11, "Tight Bonds 36", "গুণফল ৩৬ চ্যালেঞ্জ", GameRule.TargetProduct(36), Difficulty.HARD, 6, columns = 7, isMixedChallenge = true),
        CampaignLevelSpec(112, AcademicTier.FOUNDATIONAL, 12, "Foundational Boss", "ভিত্তি স্তর চ্যাম্পিয়ন", GameRule.EquivalentMatch, Difficulty.HARD, 6, columns = 7, isMixedChallenge = true)
    )

    private val HIGH_SCHOOL_LEVELS: List<CampaignLevelSpec> = listOf(
        CampaignLevelSpec(201, AcademicTier.HIGH_SCHOOL, 1, "Fraction & Decimal", "ভগ্নাংশ ও দশমিক", GameRule.EquivalentMatch, Difficulty.EASY, 4),
        CampaignLevelSpec(202, AcademicTier.HIGH_SCHOOL, 2, "Trig Basics", "ত্রিকোণমিতি শুরু", GameRule.EquivalentMatch, Difficulty.EASY, 4),
        CampaignLevelSpec(203, AcademicTier.HIGH_SCHOOL, 3, "Powers & Roots", "সূচক ও বর্গমূল", GameRule.EquivalentMatch, Difficulty.EASY, 5),
        CampaignLevelSpec(204, AcademicTier.HIGH_SCHOOL, 4, "Logarithm Pairs", "লগারিদম জুটি", GameRule.EquivalentMatch, Difficulty.EASY, 5),
        CampaignLevelSpec(205, AcademicTier.HIGH_SCHOOL, 5, "Algebraic Factors", "বীজগণিতের উৎপাদক", GameRule.EquivalentMatch, Difficulty.MEDIUM, 5),
        CampaignLevelSpec(206, AcademicTier.HIGH_SCHOOL, 6, "Mental Sum 25", "মানসিক যোগ ২৫", GameRule.TargetSum(25), Difficulty.MEDIUM, 5),
        CampaignLevelSpec(207, AcademicTier.HIGH_SCHOOL, 7, "Trig Identities", "ত্রিকোণমিতিক অভেদ", GameRule.EquivalentMatch, Difficulty.MEDIUM, 5),
        CampaignLevelSpec(208, AcademicTier.HIGH_SCHOOL, 8, "Product 48", "গুণফল ৪৮", GameRule.TargetProduct(48), Difficulty.MEDIUM, 6),
        CampaignLevelSpec(209, AcademicTier.HIGH_SCHOOL, 9, "Rapid Logs & Roots", "দ্রুত লগ ও মূল", GameRule.EquivalentMatch, Difficulty.HARD, 6),
        CampaignLevelSpec(210, AcademicTier.HIGH_SCHOOL, 10, "Difference 7", "পার্থক্য ৭", GameRule.TargetDifference(7), Difficulty.HARD, 6),
        CampaignLevelSpec(211, AcademicTier.HIGH_SCHOOL, 11, "Mixed High School", "মিশ্র উচ্চ-মাধ্যমিক", GameRule.EquivalentMatch, Difficulty.HARD, 6, columns = 7, isMixedChallenge = true),
        CampaignLevelSpec(212, AcademicTier.HIGH_SCHOOL, 12, "High School Boss", "উচ্চ-মাধ্যমিক চ্যাম্পিয়ন", GameRule.EquivalentMatch, Difficulty.HARD, 6, columns = 7, isMixedChallenge = true)
    )

    private val UNDERGRADUATE_LEVELS: List<CampaignLevelSpec> = listOf(
        CampaignLevelSpec(301, AcademicTier.UNDERGRADUATE, 1, "Power Rule Derivatives", "অবকলনের ঘাত সূত্র", GameRule.EquivalentMatch, Difficulty.EASY, 4),
        CampaignLevelSpec(302, AcademicTier.UNDERGRADUATE, 2, "Trig Derivatives", "ত্রিকোণমিতিক অবকলন", GameRule.EquivalentMatch, Difficulty.EASY, 4),
        CampaignLevelSpec(303, AcademicTier.UNDERGRADUATE, 3, "Indefinite Integrals", "অনির্দিষ্ট সমাকলন", GameRule.EquivalentMatch, Difficulty.EASY, 5),
        CampaignLevelSpec(304, AcademicTier.UNDERGRADUATE, 4, "Complex Units", "জটিল সংখ্যা", GameRule.EquivalentMatch, Difficulty.EASY, 5),
        CampaignLevelSpec(305, AcademicTier.UNDERGRADUATE, 5, "Determinants & Limits", "নির্ণায়ক ও সীমা", GameRule.EquivalentMatch, Difficulty.MEDIUM, 5),
        CampaignLevelSpec(306, AcademicTier.UNDERGRADUATE, 6, "Infinite Series", "অসীম শ্রেণি", GameRule.EquivalentMatch, Difficulty.MEDIUM, 5),
        CampaignLevelSpec(307, AcademicTier.UNDERGRADUATE, 7, "Euler Identities", "অয়লারের অভেদ", GameRule.EquivalentMatch, Difficulty.MEDIUM, 5),
        CampaignLevelSpec(308, AcademicTier.UNDERGRADUATE, 8, "Calculus Sprint", "ক্যালকুলাস স্প্রিন্ট", GameRule.EquivalentMatch, Difficulty.MEDIUM, 6),
        CampaignLevelSpec(309, AcademicTier.UNDERGRADUATE, 9, "Linear & Complex Mix", "রৈখিক ও জটিল মিশ্রণ", GameRule.EquivalentMatch, Difficulty.HARD, 6),
        CampaignLevelSpec(310, AcademicTier.UNDERGRADUATE, 10, "Rapid Derivatives", "দ্রুত অবকলন", GameRule.EquivalentMatch, Difficulty.HARD, 6),
        CampaignLevelSpec(311, AcademicTier.UNDERGRADUATE, 11, "Tight Undergrad Grid", "কঠিন স্নাতক বোর্ড", GameRule.EquivalentMatch, Difficulty.HARD, 6, columns = 7, isMixedChallenge = true),
        CampaignLevelSpec(312, AcademicTier.UNDERGRADUATE, 12, "Undergrad Boss", "স্নাতক চ্যাম্পিয়ন", GameRule.EquivalentMatch, Difficulty.HARD, 6, columns = 7, isMixedChallenge = true)
    )

    private val RESEARCH_PHD_LEVELS: List<CampaignLevelSpec> = listOf(
        CampaignLevelSpec(401, AcademicTier.RESEARCH_PHD, 1, "Basel & Zeta", "বাসেল ও জিটা ফাংশন", GameRule.EquivalentMatch, Difficulty.EASY, 4),
        CampaignLevelSpec(402, AcademicTier.RESEARCH_PHD, 2, "Gamma & Gaussian", "গামা ও গাউসিয়ান", GameRule.EquivalentMatch, Difficulty.EASY, 4),
        CampaignLevelSpec(403, AcademicTier.RESEARCH_PHD, 3, "Euler Characteristic", "অয়লার বৈশিষ্ট্য", GameRule.EquivalentMatch, Difficulty.EASY, 5),
        CampaignLevelSpec(404, AcademicTier.RESEARCH_PHD, 4, "Exterior Calculus", "বাহ্যিক ক্যালকুলাস", GameRule.EquivalentMatch, Difficulty.EASY, 5),
        CampaignLevelSpec(405, AcademicTier.RESEARCH_PHD, 5, "Complex Residues", "জটিল অবশেষ", GameRule.EquivalentMatch, Difficulty.MEDIUM, 5),
        CampaignLevelSpec(406, AcademicTier.RESEARCH_PHD, 6, "Plancherel & Norms", "প্ল্যাঞ্চারেল ও নর্ম", GameRule.EquivalentMatch, Difficulty.MEDIUM, 5),
        CampaignLevelSpec(407, AcademicTier.RESEARCH_PHD, 7, "Cyclic Trace", "ম্যাট্রিক্স ট্রেস", GameRule.EquivalentMatch, Difficulty.MEDIUM, 5),
        CampaignLevelSpec(408, AcademicTier.RESEARCH_PHD, 8, "Vector Calculus Zeroes", "ভেক্টর ক্যালকুলাস", GameRule.EquivalentMatch, Difficulty.MEDIUM, 6),
        CampaignLevelSpec(409, AcademicTier.RESEARCH_PHD, 9, "Spectral Synthesis", "বর্ণালি সংশ্লেষণ", GameRule.EquivalentMatch, Difficulty.HARD, 6),
        CampaignLevelSpec(410, AcademicTier.RESEARCH_PHD, 10, "Topology & Analysis", "টপোলজি ও বিশ্লেষণ", GameRule.EquivalentMatch, Difficulty.HARD, 6),
        CampaignLevelSpec(411, AcademicTier.RESEARCH_PHD, 11, "Tight Research Grid", "গবেষণা চ্যালেঞ্জ", GameRule.EquivalentMatch, Difficulty.HARD, 6, columns = 7, isMixedChallenge = true),
        CampaignLevelSpec(412, AcademicTier.RESEARCH_PHD, 12, "Fields Medal Boss", "গবেষণা স্তর চ্যাম্পিয়ন", GameRule.EquivalentMatch, Difficulty.HARD, 6, columns = 7, isMixedChallenge = true)
    )
}
