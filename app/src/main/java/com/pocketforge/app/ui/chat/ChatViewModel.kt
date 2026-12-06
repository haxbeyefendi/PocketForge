package com.pocketforge.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketforge.core.model.chat.Message
import com.pocketforge.core.model.chat.MessageRole
import com.pocketforge.core.model.chat.MessageStatus
import com.pocketforge.core.model.chat.ReasoningEffort
import com.pocketforge.core.model.connectivity.ConnectionStatus
import com.pocketforge.core.model.connectivity.ConnectivityObserver
import com.pocketforge.core.model.provider.ProviderError
import com.pocketforge.core.model.provider.ProviderProfile
import com.pocketforge.data.provider.ApiKeyVault
import com.pocketforge.data.provider.ProviderProfileRepository
import com.pocketforge.provider.chat.ChatEvent
import com.pocketforge.provider.chat.ChatProviderConfig
import com.pocketforge.provider.chat.ChatRequest
import com.pocketforge.provider.chat.ChatRequestMessage
import com.pocketforge.provider.chat.LlmProviderFactory
import com.pocketforge.safety.SecretRedactor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

class ChatViewModel(
    private val repository: ProviderProfileRepository,
    private val vault: ApiKeyVault,
    private val connectivity: ConnectivityObserver,
    private val providerFactory: LlmProviderFactory,
    private val redactor: SecretRedactor,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {

    private val mutableState = MutableStateFlow(ChatUiState(sessionId = newId()))
    val uiState: StateFlow<ChatUiState> = mutableState.asStateFlow()

    private var streamingJob: Job? = null
    private var activeProvider: ProviderProfile? = null

    init {
        observeProviders()
        observeConnectivity()
    }

    fun onDraftChange(text: String) {
        mutableState.update { it.copy(draft = text) }
    }

    fun send() {
        val state = mutableState.value
        if (state.isStreaming) return
        val text = state.draft.trim()
        if (text.isEmpty()) return

        if (!state.hasProvider) {
            showFailure(ChatFailure(ChatFailureKind.NO_PROVIDER))
            return
        }
        if (state.isOffline) {
            showFailure(ChatFailure(ChatFailureKind.OFFLINE))
            return
        }

        val userMessage = Message(
            id = newId(),
            sessionId = state.sessionId,
            role = MessageRole.USER,
            content = text,
            createdAt = Instant.ofEpochMilli(now()),
            status = MessageStatus.COMPLETE,
        )
        val history = state.messages + userMessage
        mutableState.update { it.copy(messages = history, draft = "") }
        beginStreaming(history)
    }

    fun stop() {
        if (!mutableState.value.isStreaming) return
        streamingJob?.cancel()
        streamingJob = null
    }

    fun retry() {
        val state = mutableState.value
        if (state.isStreaming || state.failure == null) return
        if (!state.hasProvider) {
            showFailure(ChatFailure(ChatFailureKind.NO_PROVIDER))
            return
        }
        if (state.isOffline) {
            showFailure(ChatFailure(ChatFailureKind.OFFLINE))
            return
        }

        val history = state.messages.dropLastWhile {
            it.role == MessageRole.ASSISTANT && it.status == MessageStatus.FAILED
        }
        if (history.none { it.role == MessageRole.USER }) {
            mutableState.update { it.copy(failure = null) }
            return
        }
        beginStreaming(history)
    }

    fun dismissFailure() {
        mutableState.update { it.copy(failure = null) }
    }

    fun startNewChat() {
        streamingJob?.cancel()
        streamingJob = null
        mutableState.value = ChatUiState(
            sessionId = newId(),
            connectionStatus = mutableState.value.connectionStatus,
            activeProviderName = activeProvider?.displayName,
            activeModelId = activeProvider?.defaultModelId,
            hasProvider = activeProvider != null,
            isLoadingProviders = mutableState.value.isLoadingProviders,
        )
    }

    fun openEffortSheet() {
        mutableState.update { it.copy(isEffortSheetVisible = true) }
    }

    fun dismissEffortSheet() {
        mutableState.update { it.copy(isEffortSheetVisible = false) }
    }

    fun setEffort(effort: ReasoningEffort) {
        // Applies to the next user-initiated message; never sends on its own.
        mutableState.update { it.copy(effort = effort, isEffortSheetVisible = false) }
    }

    fun retryConnectivity() {
        viewModelScope.launch {
            val refreshed = try {
                connectivity.refresh()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                null
            }
            if (refreshed != null) {
                mutableState.update { it.copy(connectionStatus = refreshed.status) }
            }
        }
    }

    private fun observeProviders() {
        viewModelScope.launch {
            try {
                repository.profiles.collect { profiles ->
                    val active = profiles.firstOrNull {
                        it.isEnabled && it.defaultModelId.isNotBlank()
                    }
                    activeProvider = active
                    mutableState.update {
                        it.copy(
                            activeProviderName = active?.displayName,
                            activeModelId = active?.defaultModelId,
                            hasProvider = active != null,
                            isLoadingProviders = false,
                        )
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                mutableState.update { it.copy(isLoadingProviders = false) }
            }
        }
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            try {
                connectivity.state.collect { state ->
                    mutableState.update { it.copy(connectionStatus = state.status) }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                // Keep the last known status; the banner is driven by it.
            }
        }
    }

    private fun beginStreaming(history: List<Message>) {
        val provider = activeProvider
        if (provider == null) {
            showFailure(ChatFailure(ChatFailureKind.NO_PROVIDER))
            return
        }
        if (mutableState.value.connectionStatus == ConnectionStatus.OFFLINE) {
            showFailure(ChatFailure(ChatFailureKind.OFFLINE))
            return
        }

        val sessionId = mutableState.value.sessionId
        val assistant = Message(
            id = newId(),
            sessionId = sessionId,
            role = MessageRole.ASSISTANT,
            content = "",
            createdAt = Instant.ofEpochMilli(now()),
            status = MessageStatus.STREAMING,
        )
        mutableState.update { it.copy(messages = history + assistant, isStreaming = true, failure = null) }

        streamingJob?.cancel()
        streamingJob = viewModelScope.launch {
            stream(provider, history, assistant.id)
        }
    }

    private suspend fun stream(
        provider: ProviderProfile,
        history: List<Message>,
        assistantId: String,
    ) {
        var apiKey: CharArray? = null
        try {
            apiKey = provider.apiKeyRef?.let { reference -> vault.reveal(reference) }
            val config = ChatProviderConfig(
                id = provider.id,
                protocol = provider.protocol,
                baseUrl = provider.baseUrl,
                apiKey = apiKey?.concatToString()?.trim()?.takeIf { it.isNotEmpty() },
                authHeaderStyle = provider.authHeaderStyle,
                authHeaderName = provider.authHeaderName,
                customHeaders = provider.customHeaders,
                timeoutMillis = provider.timeoutSeconds * 1_000L,
            )
            val llm = providerFactory.create(config)
            if (llm == null) {
                failAssistant(assistantId, ChatFailure(ChatFailureKind.UNSUPPORTED_PROTOCOL))
                return
            }

            val request = ChatRequest(
                modelId = provider.defaultModelId,
                messages = history.toChatRequestMessages(),
                effort = mutableState.value.effort,
            )

            var terminal = false
            llm.stream(request).collect { event ->
                when (event) {
                    ChatEvent.Started -> Unit
                    is ChatEvent.TextDelta -> appendDelta(assistantId, event.text)
                    is ChatEvent.ToolCallDelta -> Unit
                    is ChatEvent.Usage -> Unit
                    ChatEvent.Completed -> {
                        terminal = true
                        completeAssistant(assistantId)
                    }
                    is ChatEvent.Failed -> {
                        terminal = true
                        failAssistant(assistantId, event.error.toChatFailure())
                    }
                }
            }
            if (!terminal) completeAssistant(assistantId)
        } catch (cancellation: CancellationException) {
            markCancelled(assistantId)
            throw cancellation
        } catch (error: Throwable) {
            failAssistant(assistantId, unexpectedFailure(error))
        } finally {
            apiKey?.fill('\u0000')
        }
    }

    private fun appendDelta(assistantId: String, text: String) {
        if (text.isEmpty()) return
        mutableState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.id == assistantId) {
                        message.copy(content = message.content + text)
                    } else {
                        message
                    }
                },
            )
        }
    }

    private fun completeAssistant(assistantId: String) {
        mutableState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.id == assistantId) {
                        message.copy(status = MessageStatus.COMPLETE)
                    } else {
                        message
                    }
                },
                isStreaming = false,
            )
        }
    }

    private fun markCancelled(assistantId: String) {
        mutableState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.id == assistantId) {
                        message.copy(status = MessageStatus.CANCELLED)
                    } else {
                        message
                    }
                },
                isStreaming = false,
            )
        }
    }

    private fun failAssistant(assistantId: String, failure: ChatFailure) {
        mutableState.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.id == assistantId) {
                        message.copy(status = MessageStatus.FAILED)
                    } else {
                        message
                    }
                },
                isStreaming = false,
                failure = failure,
            )
        }
    }

    private fun showFailure(failure: ChatFailure) {
        mutableState.update { it.copy(failure = failure) }
    }

    private fun ProviderError.toChatFailure(): ChatFailure = ChatFailure(
        kind = ChatFailureKind.PROVIDER,
        message = redactor.redact(userMessage)?.takeIf { it.isNotBlank() } ?: userMessage,
        technicalDetail = redactor.redact(technicalDetail)
            ?.take(MAX_DETAIL_LENGTH)
            ?.takeIf { it.isNotBlank() },
    )

    private fun unexpectedFailure(error: Throwable): ChatFailure = ChatFailure(
        kind = ChatFailureKind.UNEXPECTED,
        technicalDetail = redactor.redact(error.message)
            ?.take(MAX_DETAIL_LENGTH)
            ?.takeIf { it.isNotBlank() },
    )

    private fun List<Message>.toChatRequestMessages(): List<ChatRequestMessage> = mapNotNull { message ->
        if (message.content.isBlank()) return@mapNotNull null
        when (message.role) {
            MessageRole.USER, MessageRole.ASSISTANT ->
                ChatRequestMessage(role = message.role, content = message.content)
            else -> null
        }
    }

    private companion object {
        const val MAX_DETAIL_LENGTH = 512
    }
}
