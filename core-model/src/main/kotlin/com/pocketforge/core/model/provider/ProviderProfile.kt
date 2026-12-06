package com.pocketforge.core.model.provider

/**
 * A provider profile as the UI and agent layers see it.
 *
 * [apiKeyRef] is a vault reference, never a secret. [apiKeyHint] is the last four
 * characters of the key for masked display and is never persisted in Room.
 */
data class ProviderProfile(
    val id: String,
    val displayName: String,
    val kind: ProviderKind,
    val protocol: ProviderProtocol,
    val baseUrl: String,
    val apiKeyRef: String? = null,
    val apiKeyHint: String? = null,
    val authHeaderStyle: AuthHeaderStyle,
    val authHeaderName: String? = null,
    val customHeaders: Map<String, String> = emptyMap(),
    val defaultModelId: String,
    val logoUrl: String? = null,
    val timeoutSeconds: Int = 60,
    val contextWindowTokens: Long? = null,
    val isEnabled: Boolean = true,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
) {
    val hasApiKey: Boolean
        get() = !apiKeyRef.isNullOrBlank()
}

fun ProviderProfile.toDraft(): ProviderDraft = ProviderDraft(
    profileId = id,
    kind = kind,
    displayName = displayName,
    protocol = protocol,
    baseUrl = baseUrl,
    authHeaderStyle = authHeaderStyle,
    authHeaderName = authHeaderName.orEmpty(),
    customHeadersText = CustomHeadersParser.serialize(customHeaders),
    modelId = defaultModelId,
    logoUrl = logoUrl.orEmpty(),
    timeoutSeconds = timeoutSeconds.toString(),
    contextWindowTokens = contextWindowTokens?.toString().orEmpty(),
    existingApiKeyRef = apiKeyRef,
    existingApiKeyHint = apiKeyHint,
    isEnabled = isEnabled,
    createdAtEpochMillis = createdAtEpochMillis,
)
