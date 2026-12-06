package com.pocketforge.core.model.provider

/**
 * Raw editor state. No secret is ever held here; the API-key input lives only in
 * the composition until it is handed to the view model for saving or testing.
 */
data class ProviderDraft(
    val profileId: String? = null,
    val kind: ProviderKind = ProviderKind.CUSTOM,
    val displayName: String = "",
    val protocol: ProviderProtocol = ProviderProtocol.OPENAI_COMPATIBLE,
    val baseUrl: String = "",
    val authHeaderStyle: AuthHeaderStyle = AuthHeaderStyle.BEARER,
    val authHeaderName: String = "",
    val customHeadersText: String = "",
    val modelId: String = "",
    val logoUrl: String = "",
    val timeoutSeconds: String = "60",
    val contextWindowTokens: String = "",
    val existingApiKeyRef: String? = null,
    val existingApiKeyHint: String? = null,
    val isEnabled: Boolean = true,
    val createdAtEpochMillis: Long? = null,
) {
    val hasStoredApiKey: Boolean
        get() = !existingApiKeyRef.isNullOrBlank()

    val requiresApiKey: Boolean
        get() = kind != ProviderKind.CUSTOM
}

fun ProviderPreset.toDraft(): ProviderDraft = ProviderDraft(
    kind = kind,
    displayName = brandName,
    protocol = protocol,
    baseUrl = baseUrl,
    authHeaderStyle = authHeaderStyle,
)
