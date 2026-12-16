package com.ganitsetu.app.data.source

import android.content.Context
import com.ganitsetu.app.data.model.CoursePack
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Reads offline-first JSON course packs bundled under `assets/courses/`.
 */
class AssetCurriculumDataSource(
    private val context: Context,
    private val json: Json = CurriculumJson.instance,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val coursesAssetDir: String = "courses",
) : CurriculumDataSource {

    override suspend fun loadCoursePacks(): List<CoursePack> = withContext(ioDispatcher) {
        val assetFiles = context.assets.list(coursesAssetDir)
            ?.filter { it.endsWith(".json", ignoreCase = true) }
            ?.sorted()
            .orEmpty()

        assetFiles.map { fileName ->
            val rawJson = context.assets.open("$coursesAssetDir/$fileName")
                .bufferedReader()
                .use { it.readText() }
            json.decodeFromString(CoursePack.serializer(), rawJson)
        }
    }
}
