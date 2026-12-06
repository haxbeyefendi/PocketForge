package com.pocketforge.provider.chat

import com.pocketforge.core.model.chat.MessageRole
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient

/**
 * Anthropic `/v1/messages` streaming. Effort maps to `output_config.effort`
 * and the system prompt travels in the top-level `system` field.
 */
class AnthropicMessagesProvider(
    config: ChatProviderConfig,
    client: OkHttpClient,
) : StreamingLlmProvider(config, client) {

    override fun buildBody(request: ChatRequest): String = buildJsonObject {
        put("model", request.modelId)
        put("max_tokens", request.maxOutputTokens ?: DEFAULT_MAX_OUTPUT_TOKENS)
        put("stream", true)
        request.systemPrompt?.takeIf { it.isNotBlank() }?.let { put("system", it) }
        put("messages", buildJsonArray {
            conversation(request).forEach { (role, content) ->
                add(buildJsonObject {
                    put("role", role)
                    put("content", content)
                })
            }
        })
        request.effort?.let { effort ->
            put("output_config", buildJsonObject { put("effort", effort.wireValue) })
        }
    }.toString()

    override fun parseEvent(eventName: String?, data: String): List<ChatEvent> {
        val root = try {
            json.parseToJsonElement(data) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return emptyList()

        val type = root.stringField("type") ?: eventName
        return when (type) {
            "message_start" -> {
                val usage = (root["message"] as? JsonObject)?.get("usage") as? JsonObject
                if (usage == null) {
                    emptyList()
                } else {
                    listOf(
                        ChatEvent.Usage(
                            inputTokens = usage.longField("input_tokens"),
                            outputTokens = usage.longField("output_tokens"),
                        ),
                    )
                }
            }
            "content_block_delta" -> {
                val delta = root["delta"] as? JsonObject
                if (delta?.stringField("type") == "text_delta") {
                    val text = delta.stringField("text")
                    if (!text.isNullOrEmpty()) listOf(ChatEvent.TextDelta(text)) else emptyList()
                } else {
                    emptyList()
                }
            }
            "message_delta" -> {
                val usage = root["usage"] as? JsonObject
                val output = usage?.longField("output_tokens")
                if (output == null) {
                    emptyList()
                } else {
                    listOf(ChatEvent.Usage(inputTokens = null, outputTokens = output))
                }
            }
            "message_stop" -> listOf(ChatEvent.Completed)
            "error" -> {
                val error = root["error"] as? JsonObject
                listOf(ChatEvent.Failed(ChatProviderErrors.fromStreamError(error?.stringField("type"))))
            }
            else -> emptyList()
        }
    }

    /**
     * Anthropic requires alternating roles, so consecutive turns from the same
     * side are merged instead of rejected by the API.
     */
    private fun conversation(request: ChatRequest): List<Pair<String, String>> {
        val turns = mutableListOf<Pair<String, String>>()
        for (message in request.messages) {
            val role = when (message.role) {
                MessageRole.USER -> "user"
                MessageRole.ASSISTANT -> "assistant"
                MessageRole.SYSTEM, MessageRole.TOOL -> null
            } ?: continue

            val previous = turns.lastOrNull()
            if (previous != null && previous.first == role) {
                turns[turns.lastIndex] = role to (previous.second + "\n\n" + message.content)
            } else {
                turns += role to message.content
            }
        }
        return turns
    }

    private companion object {
        const val DEFAULT_MAX_OUTPUT_TOKENS = 4096
    }
}
