package com.ganitsetu.app.ui.i18n

import androidx.annotation.StringRes
import com.ganitsetu.app.R
import com.ganitsetu.app.data.model.AcademicTier

@StringRes
fun AcademicTier.shortLabelRes(): Int = when (this) {
    AcademicTier.FOUNDATIONAL -> R.string.tier_foundational
    AcademicTier.HIGH_SCHOOL -> R.string.tier_high_school
    AcademicTier.UNDERGRADUATE -> R.string.tier_undergraduate
    AcademicTier.RESEARCH_PHD -> R.string.tier_research_phd
}

@StringRes
fun AcademicTier.fullLabelRes(): Int = when (this) {
    AcademicTier.FOUNDATIONAL -> R.string.tier_foundational
    AcademicTier.HIGH_SCHOOL -> R.string.tier_high_school
    AcademicTier.UNDERGRADUATE -> R.string.tier_undergraduate_full
    AcademicTier.RESEARCH_PHD -> R.string.tier_research_phd_full
}

@StringRes
fun AcademicTier.levelRangeRes(): Int = when (this) {
    AcademicTier.FOUNDATIONAL -> R.string.tier_foundational_range
    AcademicTier.HIGH_SCHOOL -> R.string.tier_high_school_range
    AcademicTier.UNDERGRADUATE -> R.string.tier_undergraduate_range
    AcademicTier.RESEARCH_PHD -> R.string.tier_research_phd_range
}
