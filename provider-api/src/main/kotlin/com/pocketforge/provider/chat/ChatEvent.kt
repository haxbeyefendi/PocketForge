package com.pocketforge.provider.chat

import com.pocketforge.core.model.chat.ToolCall
import com.pocketforge.core.model.provider.ProviderError

/** Normalized stream events; every adapter produces only these. */
sealed interface ChatEvent {
    data object Started : ChatEvent

    data class TextDelta(val text: String) : ChatEvent

    data class ToolCallDelta(val call: ToolCall) : ChatEvent

    data class Usage(val inputTokens: Long?, val outputTokens: Long?) : ChatEvent

    data object Completed : ChatEvent

    data class Failed(val error: ProviderError) : ChatEvent
}
