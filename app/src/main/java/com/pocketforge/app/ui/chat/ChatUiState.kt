package com.pocketforge.app.ui.chat

import com.pocketforge.core.model.chat.Message
import com.pocketforge.core.model.chat.ReasoningEffort
import com.pocketforge.core.model.connectivity.ConnectionStatus

/** Why the last request did not produce a usable response. */
enum class ChatFailureKind {
    NO_PROVIDER,
    OFFLINE,
    UNSUPPORTED_PROTOCOL,
    PROVIDER,
    UNEXPECTED,
}

data class ChatFailure(
    val kind: ChatFailureKind,
    /** Provider-supplied text, already redacted. */
    val message: String? = null,
    /** Redacted diagnostic detail; collapsed behind a disclosure in the UI. */
    val technicalDetail: String? = null,
)

data class ChatUiState(
    val sessionId: String,
    val messages: List<Message> = emptyList(),
    val draft: String = "",
    val isStreaming: Boolean = false,
    val effort: ReasoningEffort = ReasoningEffort.DEFAULT,
    val isEffortSheetVisible: Boolean = false,
    val connectionStatus: ConnectionStatus = ConnectionStatus.UNKNOWN,
    val activeProviderName: String? = null,
    val activeModelId: String? = null,
    val hasProvider: Boolean = false,
    val isLoadingProviders: Boolean = true,
    val failure: ChatFailure? = null,
) {
    val isOffline: Boolean get() = connectionStatus == ConnectionStatus.OFFLINE

    val canSend: Boolean
        get() = hasProvider && draft.isNotBlank() && !isStreaming && !isOffline
}
