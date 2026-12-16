package com.ganitsetu.app

import android.app.Application
import com.ganitsetu.app.data.local.GanitSetuDatabase
import com.ganitsetu.app.data.preferences.ThemePreferencesRepository
import com.ganitsetu.app.data.repository.CurriculumRepository
import com.ganitsetu.app.data.repository.ProgressRepository
import com.ganitsetu.app.data.repository.SankhyaPopSyncRepository
import com.ganitsetu.app.data.source.AssetCurriculumDataSource
import java.io.File

class GanitSetuApplication : Application() {

    val database: GanitSetuDatabase by lazy {
        GanitSetuDatabase.getInstance(applicationContext)
    }

    val themePreferencesRepository: ThemePreferencesRepository by lazy {
        ThemePreferencesRepository(applicationContext)
    }

    val curriculumRepository: CurriculumRepository by lazy {
        CurriculumRepository(
            localDataSource = AssetCurriculumDataSource(applicationContext),
            importedPacksDir = File(filesDir, "imported_courses"),
        )
    }

    val progressRepository: ProgressRepository by lazy {
        ProgressRepository(
            userProgressDao = database.userProgressDao(),
            misconceptionLogDao = database.misconceptionLogDao(),
            dailyStreakDao = database.dailyStreakDao(),
        )
    }

    val sankhyaPopSyncRepository: SankhyaPopSyncRepository by lazy {
        SankhyaPopSyncRepository(
            gameDao = database.gameDao(),
            onAwardXpAndUpdateDailyStreak = { xp ->
                progressRepository.awardGameXpAndUpdateStreak(xpEarned = xp)
            },
            onLogRepeatedMisconception = { record ->
                progressRepository.recordMisconception(tag = record.misconceptionTag)
            },
        )
    }
}
