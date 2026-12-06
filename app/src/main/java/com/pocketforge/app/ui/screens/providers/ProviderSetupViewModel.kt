package com.pocketforge.app.ui.screens.providers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketforge.core.model.provider.ConnectionTestState
import com.pocketforge.core.model.provider.ProviderDraft
import com.pocketforge.core.model.provider.ProviderField
import com.pocketforge.core.model.provider.ProviderPreset
import com.pocketforge.core.model.provider.ProviderProfile
import com.pocketforge.core.model.provider.ProviderValidationError
import com.pocketforge.core.model.provider.ProviderValidator
import com.pocketforge.core.model.provider.toDraft
import com.pocketforge.data.provider.ApiKeyVault
import com.pocketforge.data.provider.ProviderProfileRepository
import com.pocketforge.provider.connection.ConnectionTestOutcome
import com.pocketforge.provider.connection.ConnectionTestRequest
import com.pocketforge.provider.connection.ProviderConnectionTester
import com.pocketforge.safety.SecretRedactor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ProviderEditorState(
    val sessionId: String,
    val draft: ProviderDraft,
    val isNew: Boolean,
    val replacingApiKey: Boolean = false,
    val isSaving: Boolean = false,
)

data class ProviderSetupUiState(
    val isLoading: Boolean = true,
    val profiles: List<ProviderProfile> = emptyList(),
    val editor: ProviderEditorState? = null,
    val connectionTest: ConnectionTestState = ConnectionTestState.Idle,
    val validationErrors: Map<ProviderField, ProviderValidationError> = emptyMap(),
    val message: ProviderSetupMessage? = null,
)

enum class ProviderSetupMessage {
    PROFILE_SAVED,
    PROFILE_DELETED,
    PROFILE_DUPLICATED,
    SAVE_FAILED,
    DELETE_FAILED,
    DUPLICATE_FAILED,
    TOGGLE_FAILED,
}

class ProviderSetupViewModel(
    private val repository: ProviderProfileRepository,
    private val vault: ApiKeyVault,
    private val connectionTester: ProviderConnectionTester,
    private val redactor: SecretRedactor,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {

    private val mutableState = MutableStateFlow(ProviderSetupUiState())
    val uiState: StateFlow<ProviderSetupUiState> = mutableState.asStateFlow()

    private var connectionJob: Job? = null
    private var editorSessionCounter = 0L

    init {
        viewModelScope.launch {
            try {
                repository.profiles.collect { profiles ->
                    mutableState.update { it.copy(profiles = profiles, isLoading = false) }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                mutableState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun openPreset(preset: ProviderPreset) {
        connectionJob?.cancel()
        mutableState.update {
            it.copy(
                editor = ProviderEditorState(
                    sessionId = nextEditorSession(),
                    draft = preset.toDraft(),
                    isNew = true,
                ),
                connectionTest = ConnectionTestState.Idle,
                validationErrors = emptyMap(),
                message = null,
            )
        }
    }

    fun openCustomProvider() {
        connectionJob?.cancel()
        mutableState.update {
            it.copy(
                editor = ProviderEditorState(
                    sessionId = nextEditorSession(),
                    draft = ProviderDraft(),
                    isNew = true,
                ),
                connectionTest = ConnectionTestState.Idle,
                validationErrors = emptyMap(),
                message = null,
            )
        }
    }

    fun openProfile(profile: ProviderProfile) {
        connectionJob?.cancel()
        mutableState.update {
            it.copy(
                editor = ProviderEditorState(
                    sessionId = nextEditorSession(),
                    draft = profile.toDraft(),
                    isNew = false,
                ),
                connectionTest = ConnectionTestState.Idle,
                validationErrors = emptyMap(),
                message = null,
            )
        }
    }

    fun closeEditor() {
        connectionJob?.cancel()
        mutableState.update {
            it.copy(
                editor = null,
                connectionTest = ConnectionTestState.Idle,
                validationErrors = emptyMap(),
            )
        }
    }

    fun updateDraft(draft: ProviderDraft) {
        val editor = mutableState.value.editor ?: return
        if (editor.isSaving) return
        connectionJob?.cancel()
        mutableState.update {
            it.copy(
                editor = editor.copy(draft = draft),
                connectionTest = ConnectionTestState.Idle,
                validationErrors = emptyMap(),
            )
        }
    }

    fun beginReplaceApiKey() {
        val editor = mutableState.value.editor ?: return
        if (!editor.draft.hasStoredApiKey || editor.isSaving) return
        connectionJob?.cancel()
        mutableState.update {
            it.copy(
                editor = editor.copy(replacingApiKey = true),
                connectionTest = ConnectionTestState.Idle,
                validationErrors = it.validationErrors - ProviderField.API_KEY,
            )
        }
    }

    fun cancelReplaceApiKey() {
        val editor = mutableState.value.editor ?: return
        if (editor.isSaving) return
        connectionJob?.cancel()
        mutableState.update {
            it.copy(
                editor = editor.copy(replacingApiKey = false),
                connectionTest = ConnectionTestState.Idle,
                validationErrors = it.validationErrors - ProviderField.API_KEY,
            )
        }
    }

    fun testConnection(apiKey: CharArray?) {
        val editor = mutableState.value.editor ?: return
        if (editor.isSaving || mutableState.value.connectionTest is ConnectionTestState.InProgress) return

        val hasNewKey = apiKey != null && apiKey.any { !it.isWhitespace() }
        val validation = ProviderValidator.validateConnection(
            draft = editor.draft,
            hasStoredApiKey = editor.draft.hasStoredApiKey,
            hasNewApiKey = hasNewKey,
            replacingApiKey = editor.replacingApiKey,
        )
        if (!validation.isValid) {
            val state = if (validation.errors.containsKey(ProviderField.BASE_URL)) {
                ConnectionTestState.InvalidUrl()
            } else {
                ConnectionTestState.Idle
            }
            mutableState.update {
                it.copy(validationErrors = validation.errors, connectionTest = state)
            }
            return
        }

        val baseUrl = validation.normalizedBaseUrl ?: return
        connectionJob?.cancel()
        mutableState.update {
            it.copy(validationErrors = emptyMap(), connectionTest = ConnectionTestState.InProgress)
        }

        connectionJob = viewModelScope.launch {
            try {
                val keyText = resolveTestKey(apiKey, hasNewKey, editor)
                if (editor.draft.requiresApiKey && keyText.isNullOrBlank()) {
                    mutableState.update {
                        it.copy(
                            connectionTest = ConnectionTestState.Idle,
                            validationErrors = mapOf(
                                ProviderField.API_KEY to ProviderValidationError.API_KEY_REQUIRED,
                            ),
                        )
                    }
                    return@launch
                }

                val outcome = connectionTester.test(
                    ConnectionTestRequest(
                        protocol = editor.draft.protocol,
                        baseUrl = baseUrl,
                        authHeaderStyle = editor.draft.authHeaderStyle,
                        authHeaderName = validation.trimmedAuthHeaderName,
                        apiKey = keyText,
                        customHeaders = validation.parsedCustomHeaders,
                        timeoutMillis = validation.timeoutSeconds * 1_000L,
                    ),
                )
                mutableState.update { it.copy(connectionTest = mapOutcome(outcome)) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                mutableState.update {
                    it.copy(
                        connectionTest = ConnectionTestState.ProviderError(
                            detail = redactDetail(error.message),
                        ),
                    )
                }
            }
        }
    }

    fun save(apiKey: CharArray?) {
        val editor = mutableState.value.editor ?: return
        if (editor.isSaving) return

        connectionJob?.cancel()
        val hasNewKey = apiKey != null && apiKey.any { !it.isWhitespace() }
        val validation = ProviderValidator.validate(
            draft = editor.draft,
            hasStoredApiKey = editor.draft.hasStoredApiKey,
            hasNewApiKey = hasNewKey,
            replacingApiKey = editor.replacingApiKey,
        )
        if (!validation.isValid) {
            apiKey?.fill('\u0000')
            mutableState.update {
                it.copy(validationErrors = validation.errors, connectionTest = ConnectionTestState.Idle)
            }
            return
        }

        val baseUrl = validation.normalizedBaseUrl
        val displayName = validation.trimmedDisplayName
        val modelId = validation.trimmedModelId
        if (baseUrl == null || displayName == null || modelId == null) {
            apiKey?.fill('\u0000')
            return
        }

        val timestamp = now()
        val profile = ProviderProfile(
            id = editor.draft.profileId ?: newId(),
            displayName = displayName,
            kind = editor.draft.kind,
            protocol = editor.draft.protocol,
            baseUrl = baseUrl,
            apiKeyRef = if (editor.replacingApiKey) null else editor.draft.existingApiKeyRef,
            apiKeyHint = null,
            authHeaderStyle = editor.draft.authHeaderStyle,
            authHeaderName = validation.trimmedAuthHeaderName,
            customHeaders = validation.parsedCustomHeaders,
            defaultModelId = modelId,
            logoUrl = validation.trimmedLogoUrl,
            timeoutSeconds = validation.timeoutSeconds,
            contextWindowTokens = validation.contextWindowTokens,
            isEnabled = editor.draft.isEnabled,
            createdAtEpochMillis = editor.draft.createdAtEpochMillis ?: timestamp,
            updatedAtEpochMillis = timestamp,
        )

        mutableState.update {
            it.copy(
                editor = editor.copy(isSaving = true),
                connectionTest = ConnectionTestState.Idle,
                validationErrors = emptyMap(),
            )
        }

        viewModelScope.launch {
            try {
                repository.save(profile, if (hasNewKey) apiKey else null)
                mutableState.update {
                    it.copy(
                        editor = null,
                        connectionTest = ConnectionTestState.Idle,
                        validationErrors = emptyMap(),
                        message = ProviderSetupMessage.PROFILE_SAVED,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                mutableState.update {
                    it.copy(
                        editor = it.editor?.copy(isSaving = false),
                        message = ProviderSetupMessage.SAVE_FAILED,
                    )
                }
            } finally {
                apiKey?.fill('\u0000')
            }
        }
    }

    fun duplicate(profile: ProviderProfile, duplicateName: String) {
        viewModelScope.launch {
            try {
                val copy = repository.duplicate(profile.id, duplicateName)
                mutableState.update {
                    it.copy(
                        message = if (copy != null) {
                            ProviderSetupMessage.PROFILE_DUPLICATED
                        } else {
                            ProviderSetupMessage.DUPLICATE_FAILED
                        },
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                mutableState.update { it.copy(message = ProviderSetupMessage.DUPLICATE_FAILED) }
            }
        }
    }

    fun setEnabled(profile: ProviderProfile, enabled: Boolean) {
        viewModelScope.launch {
            try {
                val updated = repository.setEnabled(profile.id, enabled)
                if (!updated) {
                    mutableState.update { it.copy(message = ProviderSetupMessage.TOGGLE_FAILED) }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                mutableState.update { it.copy(message = ProviderSetupMessage.TOGGLE_FAILED) }
            }
        }
    }

    fun delete(profile: ProviderProfile) {
        viewModelScope.launch {
            try {
                val deleted = repository.delete(profile.id)
                if (deleted) connectionJob?.cancel()
                mutableState.update {
                    val closedEditor = deleted && it.editor?.draft?.profileId == profile.id
                    it.copy(
                        editor = if (closedEditor) null else it.editor,
                        connectionTest = if (closedEditor) {
                            ConnectionTestState.Idle
                        } else {
                            it.connectionTest
                        },
                        validationErrors = if (closedEditor) emptyMap() else it.validationErrors,
                        message = if (deleted) {
                            ProviderSetupMessage.PROFILE_DELETED
                        } else {
                            ProviderSetupMessage.DELETE_FAILED
                        },
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                mutableState.update { it.copy(message = ProviderSetupMessage.DELETE_FAILED) }
            }
        }
    }

    fun dismissMessage() {
        mutableState.update { it.copy(message = null) }
    }

    private fun nextEditorSession(): String = "editor-${++editorSessionCounter}"

    private suspend fun resolveTestKey(
        apiKey: CharArray?,
        hasNewKey: Boolean,
        editor: ProviderEditorState,
    ): String? {
        if (hasNewKey && apiKey != null) return apiKey.concatToString().trim()

        if (!editor.draft.hasStoredApiKey || editor.replacingApiKey) return null
        val reference = editor.draft.existingApiKeyRef ?: return null
        val revealed = vault.reveal(reference) ?: return null
        return try {
            revealed.concatToString().trim()
        } finally {
            revealed.fill('\u0000')
        }
    }

    private fun mapOutcome(outcome: ConnectionTestOutcome): ConnectionTestState = when (outcome) {
        is ConnectionTestOutcome.Success -> ConnectionTestState.Success(outcome.latencyMillis)
        ConnectionTestOutcome.InvalidUrl -> ConnectionTestState.InvalidUrl()
        is ConnectionTestOutcome.Timeout -> ConnectionTestState.Timeout(redactDetail(outcome.detail))
        is ConnectionTestOutcome.NetworkUnavailable ->
            ConnectionTestState.NetworkUnavailable(redactDetail(outcome.detail))
        is ConnectionTestOutcome.Unexpected ->
            ConnectionTestState.ProviderError(detail = redactDetail(outcome.detail))
        is ConnectionTestOutcome.HttpError -> when (outcome.statusCode) {
            401, 403 -> ConnectionTestState.AuthenticationFailure(redactDetail(outcome.detail))
            408 -> ConnectionTestState.Timeout(redactDetail(outcome.detail))
            else -> ConnectionTestState.ProviderError(
                statusCode = outcome.statusCode,
                detail = redactDetail(outcome.detail),
            )
        }
    }

    private fun redactDetail(detail: String?): String? =
        redactor.redact(detail)
            ?.take(512)
            ?.takeIf { it.isNotBlank() }
}
