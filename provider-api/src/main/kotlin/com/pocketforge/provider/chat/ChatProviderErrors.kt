package com.pocketforge.provider.chat

import com.pocketforge.core.model.provider.ProviderError
import com.pocketforge.core.model.provider.ProviderErrorKind
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.Response

/**
 * Maps provider failures onto the normalized taxonomy. Only error types are
 * carried forward as technical detail; response bodies are never surfaced.
 */
internal object ChatProviderErrors {
    private const val MAX_ERROR_BODY_BYTES = 8 * 1024L

    private val json = Json { ignoreUnknownKeys = true }

    fun fromHttp(statusCode: Int, body: String?): ProviderError {
        val type = errorType(body)
        val kind = kindFor(type, statusCode)
        return ProviderError(
            kind = kind,
            httpStatus = statusCode,
            providerErrorCode = type,
            userMessage = messageFor(kind),
            technicalDetail = buildString {
                append("HTTP ").append(statusCode)
                if (!type.isNullOrBlank()) append(" · ").append(type)
            },
            retryable = isRetryable(kind),
            retryAfterSeconds = null,
            modelId = null,
            providerProfileId = null,
        )
    }

    /**
     * Errors delivered inside a 200 stream carry a type but no status, so the
     * type is the only signal available.
     */
    fun fromStreamError(type: String?): ProviderError {
        val kind = kindFor(type, statusCode = 0)
        return ProviderError(
            kind = kind,
            httpStatus = null,
            providerErrorCode = type,
            userMessage = messageFor(kind),
            technicalDetail = type?.take(80)?.let { "Stream error · $it" },
            retryable = isRetryable(kind),
            retryAfterSeconds = null,
            modelId = null,
            providerProfileId = null,
        )
    }

    fun invalidUrl(): ProviderError = simple(
        ProviderErrorKind.INVALID_REQUEST,
        "The base URL is incorrect.",
        "Invalid base URL",
    )

    fun emptyResponse(): ProviderError = simple(
        ProviderErrorKind.INVALID_REQUEST,
        "The provider returned an empty response.",
        "Empty response body",
    )

    fun timeout(detail: String?): ProviderError = simple(
        ProviderErrorKind.TIMEOUT,
        "The provider did not respond in time.",
        detail,
        retryable = true,
    )

    fun network(detail: String?): ProviderError = simple(
        ProviderErrorKind.NETWORK_ERROR,
        "Could not reach the provider. Check your connection.",
        detail,
        retryable = true,
    )

    /** Reads at most [MAX_ERROR_BODY_BYTES]; larger bodies are not inspected. */
    fun readBoundedBody(response: Response): String? {
        val source = response.body?.source() ?: return null
        if (source.request(MAX_ERROR_BODY_BYTES + 1)) return null
        return source.buffer.readUtf8()
    }

    fun errorType(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val root = try {
            json.parseToJsonElement(body) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return null
        val error = root["error"] as? JsonObject
        return (error?.stringField("type")
            ?: error?.stringField("code")
            ?: root.stringField("type"))?.take(80)
    }

    private fun simple(
        kind: ProviderErrorKind,
        message: String,
        detail: String?,
        retryable: Boolean = false,
    ) = ProviderError(
        kind = kind,
        httpStatus = null,
        providerErrorCode = null,
        userMessage = message,
        technicalDetail = detail,
        retryable = retryable,
        retryAfterSeconds = null,
        modelId = null,
        providerProfileId = null,
    )

    private fun isRetryable(kind: ProviderErrorKind): Boolean = when (kind) {
        ProviderErrorKind.RATE_LIMITED,
        ProviderErrorKind.SERVER_ERROR,
        ProviderErrorKind.GATEWAY_UNAVAILABLE,
        ProviderErrorKind.TIMEOUT,
        ProviderErrorKind.NETWORK_ERROR -> true
        else -> false
    }

    private fun kindFor(type: String?, statusCode: Int): ProviderErrorKind {
        when (type?.lowercase()) {
            "authentication_error", "invalid_api_key", "unauthorized" ->
                return ProviderErrorKind.INVALID_API_KEY
            "permission_error", "permission_denied" -> return ProviderErrorKind.FORBIDDEN
            "rate_limit_error", "rate_limit_exceeded" -> return ProviderErrorKind.RATE_LIMITED
            "insufficient_quota" -> return ProviderErrorKind.QUOTA_EXCEEDED
            "insufficient_credits" -> return ProviderErrorKind.INSUFFICIENT_CREDITS
            "billing_hard_limit_reached" -> return ProviderErrorKind.PAYMENT_REQUIRED
            "overloaded_error", "server_error", "api_error" -> return ProviderErrorKind.SERVER_ERROR
            "not_found_error" -> return ProviderErrorKind.MODEL_NOT_FOUND
            "context_length_exceeded" -> return ProviderErrorKind.CONTEXT_TOO_LARGE
        }
        return when {
            statusCode == 401 -> ProviderErrorKind.INVALID_API_KEY
            statusCode == 403 -> ProviderErrorKind.FORBIDDEN
            statusCode == 404 -> ProviderErrorKind.MODEL_NOT_FOUND
            statusCode == 402 -> ProviderErrorKind.PAYMENT_REQUIRED
            statusCode == 429 -> ProviderErrorKind.RATE_LIMITED
            statusCode == 400 -> ProviderErrorKind.INVALID_REQUEST
            statusCode in 500..599 -> ProviderErrorKind.SERVER_ERROR
            else -> ProviderErrorKind.UNKNOWN
        }
    }

    private fun messageFor(kind: ProviderErrorKind): String = when (kind) {
        ProviderErrorKind.INVALID_API_KEY -> "Invalid or expired API key."
        ProviderErrorKind.UNAUTHORIZED -> "Authentication required."
        ProviderErrorKind.FORBIDDEN -> "This API key does not have access to this model."
        ProviderErrorKind.MODEL_NOT_FOUND ->
            "Model not found. Check the model ID or refresh the model list."
        ProviderErrorKind.MODEL_ACCESS_DENIED -> "This API key does not have access to this model."
        ProviderErrorKind.QUOTA_EXCEEDED -> "Quota exceeded for this API key."
        ProviderErrorKind.RATE_LIMITED -> "Rate limit reached. Try again shortly."
        ProviderErrorKind.PAYMENT_REQUIRED -> "This provider requires a paid plan or credits."
        ProviderErrorKind.INSUFFICIENT_CREDITS -> "Insufficient credits on this account."
        ProviderErrorKind.ORGANIZATION_RESTRICTED -> "The organization restricts this request."
        ProviderErrorKind.INVALID_REQUEST -> "The provider rejected the request."
        ProviderErrorKind.CONTEXT_TOO_LARGE ->
            "The conversation exceeds the model context window."
        ProviderErrorKind.SERVER_ERROR -> "The provider is temporarily unavailable."
        ProviderErrorKind.NETWORK_ERROR ->
            "Could not reach the provider. Check your connection."
        ProviderErrorKind.TIMEOUT -> "The provider did not respond in time."
        ProviderErrorKind.EFFORT_UNSUPPORTED -> "This model does not support reasoning effort."
        ProviderErrorKind.EFFORT_LEVEL_UNSUPPORTED ->
            "This model does not support the selected effort level."
        ProviderErrorKind.REASONING_NOT_SUPPORTED -> "This model does not support reasoning."
        ProviderErrorKind.TRIAL_LIMIT_REACHED -> "You reached today's free message limit."
        ProviderErrorKind.TRIAL_RATE_LIMITED -> "Too many requests. Try again shortly."
        ProviderErrorKind.TRIAL_TOKEN_INVALID_OR_EXPIRED -> "Your free trial has expired."
        ProviderErrorKind.TRIAL_MODEL_NOT_ALLOWED ->
            "This model is not available on the free trial."
        ProviderErrorKind.GATEWAY_UNAVAILABLE -> "The gateway is temporarily unavailable."
        ProviderErrorKind.OFFLINE -> "No internet connection."
        ProviderErrorKind.UNKNOWN -> "The provider reported an error."
    }
}
