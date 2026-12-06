package com.pocketforge.provider.models

import com.pocketforge.core.model.provider.ProviderError
import com.pocketforge.core.model.provider.ProviderErrorKind
import com.pocketforge.core.model.provider.UrlError

/**
 * Builds [ProviderError]s for model-list failures. Response bodies are never
 * copied into errors, so no provider echo can carry a credential forward.
 */
internal object ModelListErrors {
    fun fromHttp(statusCode: Int, retryAfterSeconds: Long?): ProviderError {
        val kind: ProviderErrorKind
        val message: String
        var retryable = false
        when {
            statusCode == 401 -> {
                kind = ProviderErrorKind.INVALID_API_KEY
                message = "Invalid or expired API key."
            }
            statusCode == 403 -> {
                kind = ProviderErrorKind.FORBIDDEN
                message = "This API key does not have permission to list models."
            }
            statusCode == 404 || statusCode == 405 || statusCode == 501 -> {
                kind = ProviderErrorKind.INVALID_REQUEST
                message = "This provider does not offer a model list at this address."
            }
            statusCode == 429 -> {
                kind = ProviderErrorKind.RATE_LIMITED
                message = "Rate limit reached. Try again shortly."
                retryable = true
            }
            statusCode == 402 -> {
                kind = ProviderErrorKind.PAYMENT_REQUIRED
                message = "This provider requires a paid plan or credits."
            }
            statusCode >= 500 -> {
                kind = ProviderErrorKind.SERVER_ERROR
                message = "The provider is temporarily unavailable."
                retryable = true
            }
            else -> {
                kind = ProviderErrorKind.INVALID_REQUEST
                message = "The provider rejected the model list request."
            }
        }
        return ProviderError(
            kind = kind,
            httpStatus = statusCode,
            providerErrorCode = null,
            userMessage = message,
            technicalDetail = "HTTP $statusCode",
            retryable = retryable,
            retryAfterSeconds = retryAfterSeconds,
            modelId = null,
            providerProfileId = null,
        )
    }

    fun invalidUrl(error: UrlError): ProviderError = ProviderError(
        kind = ProviderErrorKind.INVALID_REQUEST,
        httpStatus = null,
        providerErrorCode = null,
        userMessage = "The base URL is incorrect.",
        technicalDetail = "Invalid base URL: $error",
        retryable = false,
        retryAfterSeconds = null,
        modelId = null,
        providerProfileId = null,
    )

    fun unexpectedResponse(detail: String?): ProviderError = ProviderError(
        kind = ProviderErrorKind.INVALID_REQUEST,
        httpStatus = null,
        providerErrorCode = null,
        userMessage = "The provider returned an unexpected model list response.",
        technicalDetail = detail,
        retryable = false,
        retryAfterSeconds = null,
        modelId = null,
        providerProfileId = null,
    )

    fun timeout(detail: String?): ProviderError = ProviderError(
        kind = ProviderErrorKind.TIMEOUT,
        httpStatus = null,
        providerErrorCode = null,
        userMessage = "The provider did not respond in time.",
        technicalDetail = detail,
        retryable = true,
        retryAfterSeconds = null,
        modelId = null,
        providerProfileId = null,
    )

    fun network(detail: String?): ProviderError = ProviderError(
        kind = ProviderErrorKind.NETWORK_ERROR,
        httpStatus = null,
        providerErrorCode = null,
        userMessage = "Could not reach the provider.",
        technicalDetail = detail,
        retryable = true,
        retryAfterSeconds = null,
        modelId = null,
        providerProfileId = null,
    )
}
