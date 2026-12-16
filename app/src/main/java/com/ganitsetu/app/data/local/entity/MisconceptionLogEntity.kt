package com.ganitsetu.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "misconception_logs")
data class MisconceptionLogEntity(
    @PrimaryKey val tag: String,
    val count: Int = 0,
    val resolved: Boolean = false,
    val lastTriggeredEpoch: Long = 0L,
)
