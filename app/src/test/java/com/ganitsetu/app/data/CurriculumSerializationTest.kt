package com.ganitsetu.app.data

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.CoursePack
import com.ganitsetu.app.data.model.LocalizedText
import com.ganitsetu.app.data.preferences.AppLanguage
import com.ganitsetu.app.data.source.CurriculumJson
import com.ganitsetu.app.ui.i18n.formatNumberForTier
import com.ganitsetu.app.ui.i18n.normalizeDigitsToAscii
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurriculumSerializationTest {

    @Test
    fun localizedText_decodesBilingualObjectAndPlainStringFallback() {
        val bilingualJson = """{"en": "Linear Algebra", "bn": "লিনিয়ার অ্যালজেব্রা"}"""
        val plainJson = """"Legacy English Only Title""""

        val bilingual = CurriculumJson.instance.decodeFromString<LocalizedText>(bilingualJson)
        val plain = CurriculumJson.instance.decodeFromString<LocalizedText>(plainJson)

        assertEquals("Linear Algebra", bilingual.resolve(AppLanguage.ENGLISH))
        assertEquals("লিনিয়ার অ্যালজেব্রা", bilingual.resolve(AppLanguage.BENGALI))

        assertEquals("Legacy English Only Title", plain.resolve(AppLanguage.ENGLISH))
        assertEquals("Legacy English Only Title", plain.resolve(AppLanguage.BENGALI))
    }

    @Test
    fun starterPack_deserializesAllFourTiersWithBengaliTranslations() {
        val assetFile = listOf(
            File("src/main/assets/courses/starter_pack.json"),
            File("app/src/main/assets/courses/starter_pack.json"),
        ).first { it.exists() }

        val pack = CurriculumJson.instance.decodeFromString<CoursePack>(assetFile.readText())
        assertEquals(4, pack.courses.size)

        val tiers = pack.courses.map { it.tier }.toSet()
        assertTrue(AcademicTier.FOUNDATIONAL in tiers)
        assertTrue(AcademicTier.HIGH_SCHOOL in tiers)
        assertTrue(AcademicTier.UNDERGRADUATE in tiers)
        assertTrue(AcademicTier.RESEARCH_PHD in tiers)

        pack.courses.forEach { course ->
            assertTrue(course.title.en.isNotBlank())
            assertTrue(course.title.bn.isNotBlank())
            assertTrue(course.domain.bn.isNotBlank())
        }
    }

    @Test
    fun formatNumberForTier_convertsOnlyFoundationalBengaliWhenEnabled() {
        assertEquals(
            "২৫",
            formatNumberForTier("25", AppLanguage.BENGALI, AcademicTier.FOUNDATIONAL, true),
        )
        assertEquals(
            "25",
            formatNumberForTier("25", AppLanguage.BENGALI, AcademicTier.FOUNDATIONAL, false),
        )
        assertEquals(
            "40",
            formatNumberForTier("40", AppLanguage.BENGALI, AcademicTier.UNDERGRADUATE, true),
        )
        assertEquals(
            "55",
            formatNumberForTier("55", AppLanguage.BENGALI, AcademicTier.RESEARCH_PHD, true),
        )
        assertEquals(
            "25",
            formatNumberForTier("25", AppLanguage.ENGLISH, AcademicTier.FOUNDATIONAL, true),
        )
    }

    @Test
    fun normalizeDigitsToAscii_acceptsBengaliAndAsciiNumerals() {
        assertEquals("1.25", normalizeDigitsToAscii("১.২৫"))
        assertEquals("-0.25", normalizeDigitsToAscii("−০.২৫"))
        assertEquals("10.5", normalizeDigitsToAscii("10.5"))
    }
}
