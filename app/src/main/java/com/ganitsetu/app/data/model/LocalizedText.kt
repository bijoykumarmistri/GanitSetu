package com.ganitsetu.app.data.model

import com.ganitsetu.app.data.preferences.AppLanguage
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Bilingual text value supporting both:
 * - JSON object: `{"en": "Arithmetic", "bn": "পাটিগণিত"}`
 * - Plain JSON string: `"Arithmetic"` (mapped to `en`, keeping legacy/English-only course packs crash-free)
 */
@Serializable(with = LocalizedTextSerializer::class)
data class LocalizedText(
    val en: String,
    val bn: String = "",
) {
    fun resolve(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> bn.ifBlank { en }
        AppLanguage.ENGLISH -> en
    }

    fun matchesQuery(query: String): Boolean {
        if (query.isBlank()) return true
        return en.contains(query, ignoreCase = true) || bn.contains(query, ignoreCase = true)
    }

    fun isBlank(): Boolean = en.isBlank() && bn.isBlank()

    fun isNotBlank(): Boolean = !isBlank()

    companion object {
        val EMPTY = LocalizedText(en = "", bn = "")
        fun plain(text: String): LocalizedText = LocalizedText(en = text, bn = "")
    }
}

object LocalizedTextSerializer : KSerializer<LocalizedText> {

    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("LocalizedText") {
        element<String>("en")
        element<String>("bn", isOptional = true)
    }

    override fun deserialize(decoder: Decoder): LocalizedText {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return LocalizedText(en = decoder.decodeString())

        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonPrimitive -> {
                if (!element.isString) {
                    throw SerializationException("Expected string or bilingual object for LocalizedText")
                }
                LocalizedText(en = element.content, bn = "")
            }

            is JsonObject -> {
                val en = element["en"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val bn = element["bn"]?.jsonPrimitive?.contentOrNull.orEmpty()
                LocalizedText(en = en, bn = bn)
            }

            else -> throw SerializationException(
                "LocalizedText must be a JSON string or object with 'en'/'bn' fields",
            )
        }
    }

    override fun serialize(encoder: Encoder, value: LocalizedText) {
        val jsonEncoder = encoder as? JsonEncoder
        if (jsonEncoder == null) {
            encoder.encodeString(value.en)
            return
        }
        val obj = buildJsonObject {
            put("en", value.en)
            if (value.bn.isNotEmpty()) {
                put("bn", value.bn)
            }
        }
        jsonEncoder.encodeJsonElement(obj)
    }
}
