package com.ganitsetu.app.data.source

import com.ganitsetu.app.data.model.CoursePack

/**
 * Extension point for syncing remote JSON course packs without altering UI or repository contracts.
 */
interface RemoteCurriculumSyncSource {
    suspend fun fetchRemotePacks(): List<CoursePack>
}

class NoOpRemoteCurriculumSyncSource : RemoteCurriculumSyncSource {
    override suspend fun fetchRemotePacks(): List<CoursePack> = emptyList()
}
