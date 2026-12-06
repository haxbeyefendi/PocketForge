package com.pocketforge.core.model.chat

import com.pocketforge.core.model.provider.ProviderError
import java.time.Instant

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM,
    TOOL,
}

enum class MessageStatus {
    PENDING,
    STREAMING,
    COMPLETE,
    FAILED,
    CANCELLED,
}

enum class ToolCallStatus {
    PENDING,
    RUNNING,
    AWAITING_APPROVAL,
    SUCCEEDED,
    FAILED,
    REJECTED,
}

data class ToolResult(
    val success: Boolean,
    val output: String,
    val truncated: Boolean,
    val error: ProviderError?,
)

data class ToolCall(
    val id: String,
    val name: String,
    val arguments: Map<String, String>,
    val status: ToolCallStatus,
    val result: ToolResult?,
)

data class Message(
    val id: String,
    val sessionId: String,
    val role: MessageRole,
    val content: String,
    val createdAt: Instant,
    val status: MessageStatus,
    val toolCalls: List<ToolCall> = emptyList(),
)
