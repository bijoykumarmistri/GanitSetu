package com.ganitsetu.app.data.source

import kotlinx.serialization.json.Json

/**
 * Shared Kotlinx Serialization Json instance configured for polymorphic LessonStep decoding.
 */
object CurriculumJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        classDiscriminator = "type"
        encodeDefaults = true
        isLenient = false
    }
}
