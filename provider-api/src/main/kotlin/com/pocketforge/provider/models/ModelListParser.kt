package com.pocketforge.provider.models

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Tolerant reader for OpenAI-style (`{"data":[{"id":...}]}`), Anthropic-style
 * (`{"data":[{"id","display_name"}]}`), OpenRouter-style (`name`,
 * `context_length`) and bare-array responses. Returns null when the body is
 * not a model list at all.
 */
internal object ModelListParser {
    private const val MAX_TEXT_LENGTH = 512

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(body: String): List<DiscoveredModel>? {
        val root = try {
            json.parseToJsonElement(body)
        } catch (_: SerializationException) {
            return null
        }

        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> (root["data"] ?: root["models"]) as? JsonArray ?: return null
            else -> return null
        }

        val seen = HashSet<String>()
        val models = ArrayList<DiscoveredModel>()
        for (element in array) {
            val obj = element as? JsonObject ?: continue
            val id = obj.text("id") ?: obj.text("name") ?: continue
            if (!seen.add(id)) continue

            val name = obj.text("name")
            val displayName = obj.text("display_name") ?: name?.takeIf { it != id }

            models += DiscoveredModel(
                id = id,
                displayName = displayName,
                contextWindowTokens = obj.number("context_length") ?: obj.number("context_window"),
                metadata = buildMetadata(obj),
            )
        }
        return models
    }

    private fun buildMetadata(obj: JsonObject): Map<String, String> {
        val metadata = LinkedHashMap<String, String>()
        obj.text("owned_by")?.let { metadata["owned_by"] = it }
        obj.number("created")?.let { metadata["created"] = it.toString() }
        obj.text("created_at")?.let { metadata["created_at"] = it }
        return metadata
    }

    private fun JsonObject.text(key: String): String? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return primitive.content.trim().take(MAX_TEXT_LENGTH).takeIf { it.isNotEmpty() }
    }

    private fun JsonObject.number(key: String): Long? =
        (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
}
