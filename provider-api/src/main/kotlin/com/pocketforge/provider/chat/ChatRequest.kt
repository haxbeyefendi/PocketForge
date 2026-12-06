package com.pocketforge.provider.chat

import com.pocketforge.core.model.chat.MessageRole
import com.pocketforge.core.model.chat.ReasoningEffort

data class ChatRequestMessage(
    val role: MessageRole,
    val content: String,
)

data class ChatRequest(
    val modelId: String,
    val messages: List<ChatRequestMessage>,
    val systemPrompt: String? = null,
    val effort: ReasoningEffort? = null,
    val maxOutputTokens: Int? = null,
)
