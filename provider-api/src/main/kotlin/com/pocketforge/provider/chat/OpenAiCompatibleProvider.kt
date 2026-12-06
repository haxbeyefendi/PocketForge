package com.pocketforge.provider.chat

import com.pocketforge.core.model.chat.MessageRole
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient

/**
 * OpenAI-compatible `/chat/completions` streaming. Effort maps to
 * `reasoning.effort`, per the provider protocol contract.
 */
class OpenAiCompatibleProvider(
    config: ChatProviderConfig,
    client: OkHttpClient,
) : StreamingLlmProvider(config, client) {

    override fun buildBody(request: ChatRequest): String = buildJsonObject {
        put("model", request.modelId)
        put("stream", true)
        put("messages", buildJsonArray {
            request.systemPrompt?.takeIf { it.isNotBlank() }?.let { prompt ->
                add(buildJsonObject {
                    put("role", "system")
                    put("content", prompt)
                })
            }
            request.messages.forEach { message ->
                val role = when (message.role) {
                    MessageRole.USER -> "user"
                    MessageRole.ASSISTANT -> "assistant"
                    MessageRole.SYSTEM -> "system"
                    // Tool results only make sense once tool orchestration owns
                    // the conversation; chat sends plain turns.
                    MessageRole.TOOL -> return@forEach
                }
                add(buildJsonObject {
                    put("role", role)
                    put("content", message.content)
                })
            }
        })
        request.effort?.let { effort ->
            put("reasoning", buildJsonObject { put("effort", effort.wireValue) })
        }
        request.maxOutputTokens?.let { put("max_tokens", it) }
    }.toString()

    override fun parseEvent(eventName: String?, data: String): List<ChatEvent> {
        val root = try {
            json.parseToJsonElement(data) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return emptyList()

        (root["error"] as? JsonObject)?.let { error ->
            return listOf(
                ChatEvent.Failed(ChatProviderErrors.fromStreamError(error.stringField("type"))),
            )
        }

        val events = mutableListOf<ChatEvent>()

        (root["usage"] as? JsonObject)?.let { usage ->
            val input = usage.longField("prompt_tokens")
            val output = usage.longField("completion_tokens")
            if (input != null || output != null) {
                events += ChatEvent.Usage(inputTokens = input, outputTokens = output)
            }
        }

        val choice = (root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
        val text = (choice?.get("delta") as? JsonObject)?.get("content").stringOrNull()
        if (!text.isNullOrEmpty()) events += ChatEvent.TextDelta(text)

        return events
    }
}
