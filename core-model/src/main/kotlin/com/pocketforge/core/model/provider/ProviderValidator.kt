package com.pocketforge.core.model.provider

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

enum class ProviderField {
    DISPLAY_NAME,
    BASE_URL,
    API_KEY,
    AUTH_HEADER_NAME,
    CUSTOM_HEADERS,
    MODEL_ID,
    LOGO_URL,
    TIMEOUT,
    CONTEXT_WINDOW,
}

enum class ProviderValidationError {
    REQUIRED,
    TOO_LONG,
    INVALID_URL,
    INSECURE_URL,
    INVALID_NUMBER,
    OUT_OF_RANGE,
    INVALID_HEADER,
    INVALID_LOGO_URL,
    API_KEY_REQUIRED,
    AUTH_HEADER_NAME_REQUIRED,
}

data class ProviderValidationResult(
    val errors: Map<ProviderField, ProviderValidationError> = emptyMap(),
    val normalizedBaseUrl: String? = null,
    val parsedCustomHeaders: Map<String, String> = emptyMap(),
    val timeoutSeconds: Int = 60,
    val contextWindowTokens: Long? = null,
    val trimmedDisplayName: String? = null,
    val trimmedModelId: String? = null,
    val trimmedLogoUrl: String? = null,
    val trimmedAuthHeaderName: String? = null,
) {
    val isValid: Boolean
        get() = errors.isEmpty()
}

object ProviderValidator {
    private val headerNamePattern = Regex("""^[!#$%&'*+\-.^_`|~0-9A-Za-z]+$""")
    private const val maxDisplayNameLength = 80
    private const val maxModelIdLength = 200
    private const val maxLogoUrlLength = 2048
    private const val minTimeoutSeconds = 5
    private const val maxTimeoutSeconds = 600
    private const val minContextTokens = 1_024L
    private const val maxContextTokens = 16_000_000L

    fun validate(
        draft: ProviderDraft,
        hasStoredApiKey: Boolean,
        hasNewApiKey: Boolean,
        replacingApiKey: Boolean,
    ): ProviderValidationResult {
        val errors = linkedMapOf<ProviderField, ProviderValidationError>()

        val displayName = draft.displayName.trim()
        when {
            displayName.isEmpty() -> errors[ProviderField.DISPLAY_NAME] = ProviderValidationError.REQUIRED
            displayName.length > maxDisplayNameLength ->
                errors[ProviderField.DISPLAY_NAME] = ProviderValidationError.TOO_LONG
        }

        val urlResult = BaseUrlNormalizer.normalize(draft.baseUrl)
        val normalizedBaseUrl = (urlResult as? BaseUrlResult.Valid)?.url
        if (urlResult is BaseUrlResult.Invalid) {
            errors[ProviderField.BASE_URL] = when (urlResult.error) {
                UrlError.INSECURE_HTTP, UrlError.UNSUPPORTED_SCHEME ->
                    ProviderValidationError.INSECURE_URL
                else -> ProviderValidationError.INVALID_URL
            }
        }

        val modelId = draft.modelId.trim()
        when {
            modelId.isEmpty() -> errors[ProviderField.MODEL_ID] = ProviderValidationError.REQUIRED
            modelId.length > maxModelIdLength -> errors[ProviderField.MODEL_ID] = ProviderValidationError.TOO_LONG
        }

        val timeoutResult = parseTimeout(draft.timeoutSeconds)
        if (timeoutResult.error != null) errors[ProviderField.TIMEOUT] = timeoutResult.error

        val contextResult = parseContextWindow(draft.contextWindowTokens)
        if (contextResult.error != null) errors[ProviderField.CONTEXT_WINDOW] = contextResult.error

        val logo = draft.logoUrl.trim()
        if (logo.isNotEmpty() && !isValidLogoUrl(logo)) {
            errors[ProviderField.LOGO_URL] = ProviderValidationError.INVALID_LOGO_URL
        }

        val headersResult = CustomHeadersParser.parse(draft.customHeadersText)
        val headers = (headersResult as? CustomHeadersResult.Valid)?.headers.orEmpty()
        if (headersResult is CustomHeadersResult.Invalid) {
            errors[ProviderField.CUSTOM_HEADERS] = ProviderValidationError.INVALID_HEADER
        }

        val authHeaderName = validateAuthHeaderName(draft, errors)

        if (authHeaderName != null &&
            headers.keys.any { it.equals(authHeaderName, ignoreCase = true) }
        ) {
            errors[ProviderField.CUSTOM_HEADERS] = ProviderValidationError.INVALID_HEADER
        }

        val storedKeyAvailable = hasStoredApiKey && !replacingApiKey
        val keyAvailable = storedKeyAvailable || hasNewApiKey
        if ((draft.requiresApiKey || replacingApiKey) && !keyAvailable) {
            errors[ProviderField.API_KEY] = ProviderValidationError.API_KEY_REQUIRED
        }

        return ProviderValidationResult(
            errors = errors,
            normalizedBaseUrl = normalizedBaseUrl,
            parsedCustomHeaders = headers,
            timeoutSeconds = timeoutResult.value,
            contextWindowTokens = contextResult.value,
            trimmedDisplayName = displayName.ifEmpty { null },
            trimmedModelId = modelId.ifEmpty { null },
            trimmedLogoUrl = logo.ifEmpty { null },
            trimmedAuthHeaderName = authHeaderName,
        )
    }

    /**
     * Validation required before probing a connection. Display name and model ID
     * are not needed to reach the endpoint, so they do not block the test.
     */
    fun validateConnection(
        draft: ProviderDraft,
        hasStoredApiKey: Boolean,
        hasNewApiKey: Boolean,
        replacingApiKey: Boolean,
    ): ProviderValidationResult {
        val errors = linkedMapOf<ProviderField, ProviderValidationError>()

        val urlResult = BaseUrlNormalizer.normalize(draft.baseUrl)
        val normalizedBaseUrl = (urlResult as? BaseUrlResult.Valid)?.url
        if (urlResult is BaseUrlResult.Invalid) {
            errors[ProviderField.BASE_URL] = when (urlResult.error) {
                UrlError.INSECURE_HTTP, UrlError.UNSUPPORTED_SCHEME ->
                    ProviderValidationError.INSECURE_URL
                else -> ProviderValidationError.INVALID_URL
            }
        }

        val timeoutResult = parseTimeout(draft.timeoutSeconds)
        if (timeoutResult.error != null) errors[ProviderField.TIMEOUT] = timeoutResult.error

        val headersResult = CustomHeadersParser.parse(draft.customHeadersText)
        val headers = (headersResult as? CustomHeadersResult.Valid)?.headers.orEmpty()
        if (headersResult is CustomHeadersResult.Invalid) {
            errors[ProviderField.CUSTOM_HEADERS] = ProviderValidationError.INVALID_HEADER
        }

        val authHeaderName = validateAuthHeaderName(draft, errors)
        if (authHeaderName != null &&
            headers.keys.any { it.equals(authHeaderName, ignoreCase = true) }
        ) {
            errors[ProviderField.CUSTOM_HEADERS] = ProviderValidationError.INVALID_HEADER
        }

        val storedKeyAvailable = hasStoredApiKey && !replacingApiKey
        val keyAvailable = storedKeyAvailable || hasNewApiKey
        if ((draft.requiresApiKey || replacingApiKey) && !keyAvailable) {
            errors[ProviderField.API_KEY] = ProviderValidationError.API_KEY_REQUIRED
        }

        return ProviderValidationResult(
            errors = errors,
            normalizedBaseUrl = normalizedBaseUrl,
            parsedCustomHeaders = headers,
            timeoutSeconds = timeoutResult.value,
            trimmedAuthHeaderName = authHeaderName,
        )
    }

    private fun validateAuthHeaderName(
        draft: ProviderDraft,
        errors: MutableMap<ProviderField, ProviderValidationError>,
    ): String? {
        if (draft.authHeaderStyle != AuthHeaderStyle.CUSTOM) return null

        val name = draft.authHeaderName.trim()
        return when {
            name.isEmpty() -> {
                errors[ProviderField.AUTH_HEADER_NAME] = ProviderValidationError.AUTH_HEADER_NAME_REQUIRED
                null
            }
            name.length > 128 || !headerNamePattern.matches(name) -> {
                errors[ProviderField.AUTH_HEADER_NAME] = ProviderValidationError.INVALID_HEADER
                null
            }
            else -> name
        }
    }

    private fun parseTimeout(raw: String): TimeoutResult {
        val text = raw.trim()
        if (text.isEmpty()) return TimeoutResult(60, null)
        val value = text.toIntOrNull()
            ?: return TimeoutResult(60, ProviderValidationError.INVALID_NUMBER)
        if (value !in minTimeoutSeconds..maxTimeoutSeconds) {
            return TimeoutResult(value, ProviderValidationError.OUT_OF_RANGE)
        }
        return TimeoutResult(value, null)
    }

    private fun parseContextWindow(raw: String): ContextResult {
        val text = raw.trim()
        if (text.isEmpty()) return ContextResult(null, null)
        val value = text.toLongOrNull()
            ?: return ContextResult(null, ProviderValidationError.INVALID_NUMBER)
        if (value !in minContextTokens..maxContextTokens) {
            return ContextResult(value, ProviderValidationError.OUT_OF_RANGE)
        }
        return ContextResult(value, null)
    }

    private fun isValidLogoUrl(value: String): Boolean {
        if (value.length > maxLogoUrlLength) return false
        if (value.any { it.isWhitespace() || it.isISOControl() }) return false
        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            return false
        }
        return uri.scheme?.lowercase(Locale.ROOT) == "https" &&
            !uri.host.isNullOrBlank() &&
            uri.rawUserInfo == null &&
            uri.rawFragment == null
    }

    private data class TimeoutResult(val value: Int, val error: ProviderValidationError?)
    private data class ContextResult(val value: Long?, val error: ProviderValidationError?)
}
