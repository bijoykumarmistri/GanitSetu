package com.ganitsetu.app.data.repository

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.data.model.Course
import com.ganitsetu.app.data.model.CoursePack
import com.ganitsetu.app.data.model.Lesson
import com.ganitsetu.app.data.source.CurriculumDataSource
import com.ganitsetu.app.data.source.CurriculumJson
import com.ganitsetu.app.data.source.NoOpRemoteCurriculumSyncSource
import com.ganitsetu.app.data.source.RemoteCurriculumSyncSource
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Offline-first curriculum repository backed by bundled `assets/courses/` JSON packs,
 * persisted user-imported SAF JSON packs, and a remote sync extension point.
 */
class CurriculumRepository(
    private val localDataSource: CurriculumDataSource,
    private val importedPacksDir: File? = null,
    private val remoteSyncSource: RemoteCurriculumSyncSource = NoOpRemoteCurriculumSyncSource(),
    private val json: Json = CurriculumJson.instance,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val loadMutex = Mutex()
    private val packsById = LinkedHashMap<String, CoursePack>()
    private var isInitialized = false

    private val _courses = MutableStateFlow<List<Course>>(emptyList())
    val courses: StateFlow<List<Course>> = _courses.asStateFlow()

    suspend fun ensureLoaded() {
        if (isInitialized) return
        loadMutex.withLock {
            if (isInitialized) return
            val localPacks = localDataSource.loadCoursePacks()
            val importedPacks = loadPersistedImportedPacks()
            mergePacksLocked(localPacks + importedPacks)
            isInitialized = true
        }
    }

    suspend fun importCoursePackFromJson(rawJson: String): Result<CoursePack> = runCatching {
        ensureLoaded()
        val pack = withContext(ioDispatcher) {
            val decoded = json.decodeFromString(CoursePack.serializer(), rawJson)
            require(decoded.courses.isNotEmpty()) { "Course pack contains no courses." }
            importedPacksDir?.let { dir ->
                dir.mkdirs()
                val safeName = decoded.packId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                File(dir, "$safeName.json").writeText(rawJson, Charsets.UTF_8)
            }
            decoded
        }
        loadMutex.withLock {
            mergePacksLocked(listOf(pack))
        }
        pack
    }

    suspend fun syncRemotePacks(): Result<Int> = runCatching {
        ensureLoaded()
        val remotePacks = remoteSyncSource.fetchRemotePacks()
        loadMutex.withLock {
            mergePacksLocked(remotePacks)
        }
        remotePacks.size
    }

    fun observeCoursesByTier(tier: AcademicTier): Flow<List<Course>> {
        return courses.map { allCourses ->
            allCourses.filter { it.tier == tier }
        }
    }

    fun observeCourse(courseId: String): Flow<Course?> {
        return courses.map { allCourses ->
            allCourses.firstOrNull { it.id == courseId }
        }
    }

    fun observeLesson(lessonId: String): Flow<Lesson?> {
        return courses.map { allCourses ->
            allCourses
                .asSequence()
                .flatMap { it.modules.asSequence() }
                .flatMap { it.lessons.asSequence() }
                .firstOrNull { it.id == lessonId }
        }
    }

    private suspend fun loadPersistedImportedPacks(): List<CoursePack> = withContext(ioDispatcher) {
        val dir = importedPacksDir ?: return@withContext emptyList()
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        dir.listFiles { file -> file.isFile && file.name.endsWith(".json", ignoreCase = true) }
            ?.sortedBy { it.name }
            ?.mapNotNull { file ->
                runCatching {
                    json.decodeFromString(CoursePack.serializer(), file.readText(Charsets.UTF_8))
                }.getOrNull()
            }
            .orEmpty()
    }

    private fun mergePacksLocked(incomingPacks: List<CoursePack>) {
        incomingPacks.forEach { pack ->
            val existing = packsById[pack.packId]
            if (existing == null || pack.updatedEpochMs >= existing.updatedEpochMs) {
                packsById[pack.packId] = pack
            }
        }
        val mergedCourses = LinkedHashMap<String, Course>()
        packsById.values.forEach { pack ->
            pack.courses.forEach { course ->
                mergedCourses[course.id] = course.copy(
                    modules = course.modules.sortedBy { it.orderIndex },
                )
            }
        }
        _courses.value = mergedCourses.values.toList()
    }
}
