package com.ganitsetu.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.ganitsetu.app.data.local.dao.DailyStreakDao
import com.ganitsetu.app.data.local.dao.LearningTopicDao
import com.ganitsetu.app.data.local.dao.MisconceptionLogDao
import com.ganitsetu.app.data.local.dao.UserProgressDao
import com.ganitsetu.app.data.local.entity.DailyStreakEntity
import com.ganitsetu.app.data.local.entity.LearningTopicEntity
import com.ganitsetu.app.data.local.entity.MisconceptionLogEntity
import com.ganitsetu.app.data.local.entity.UserProgressEntity

@Database(
    entities = [
        LearningTopicEntity::class,
        UserProgressEntity::class,
        MisconceptionLogEntity::class,
        DailyStreakEntity::class,
        GameLevelProgressEntity::class,
        GameStatsEntity::class,
        CarGameProgressEntity::class,
        CarGarageEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class GanitSetuDatabase : RoomDatabase() {

    abstract fun learningTopicDao(): LearningTopicDao
    abstract fun userProgressDao(): UserProgressDao
    abstract fun misconceptionLogDao(): MisconceptionLogDao
    abstract fun dailyStreakDao(): DailyStreakDao
    abstract fun gameDao(): GameDao
    abstract fun carGameDao(): CarGameDao

    companion object {
        private const val DATABASE_NAME = "ganitsetu.db"

        @Volatile
        private var instance: GanitSetuDatabase? = null

        fun getInstance(context: Context): GanitSetuDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GanitSetuDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
