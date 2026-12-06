package com.pocketforge.core.model.provider

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

enum class UrlError {
    EMPTY,
    MALFORMED,
    UNSUPPORTED_SCHEME,
    MISSING_HOST,
    USER_INFO_NOT_ALLOWED,
    QUERY_NOT_ALLOWED,
    FRAGMENT_NOT_ALLOWED,
    INVALID_PORT,
    INSECURE_HTTP,
    INVALID_PATH,
}

sealed interface BaseUrlResult {
    data class Valid(val url: String) : BaseUrlResult
    data class Invalid(val error: UrlError) : BaseUrlResult
}

/**
 * Normalizes a provider base URL and enforces the transport policy: HTTPS for
 * remote hosts, HTTP only for loopback. Query strings, fragments and embedded
 * credentials are rejected because they would make auth handling ambiguous.
 */
object BaseUrlNormalizer {
    private val ipv4Pattern = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

    fun normalize(raw: String): BaseUrlResult {
        val value = raw.trim()
        if (value.isEmpty()) return BaseUrlResult.Invalid(UrlError.EMPTY)
        if (value.any { it.isWhitespace() || it.isISOControl() } || value.contains('\\')) {
            return BaseUrlResult.Invalid(UrlError.MALFORMED)
        }

        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            return BaseUrlResult.Invalid(UrlError.MALFORMED)
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
            ?: return BaseUrlResult.Invalid(UrlError.MALFORMED)
        if (scheme != "http" && scheme != "https") {
            return BaseUrlResult.Invalid(UrlError.UNSUPPORTED_SCHEME)
        }
        if (uri.rawUserInfo != null) return BaseUrlResult.Invalid(UrlError.USER_INFO_NOT_ALLOWED)
        if (uri.rawQuery != null) return BaseUrlResult.Invalid(UrlError.QUERY_NOT_ALLOWED)
        if (uri.rawFragment != null) return BaseUrlResult.Invalid(UrlError.FRAGMENT_NOT_ALLOWED)

        val rawHost = uri.host ?: return BaseUrlResult.Invalid(UrlError.MISSING_HOST)
        val host = rawHost.removePrefix("[").removeSuffix("]").lowercase(Locale.ROOT)
        if (host.isBlank()) return BaseUrlResult.Invalid(UrlError.MISSING_HOST)

        val port = uri.port
        if (port == 0 || port > 65535) return BaseUrlResult.Invalid(UrlError.INVALID_PORT)
        if (scheme == "http" && !isLoopbackHost(host)) {
            return BaseUrlResult.Invalid(UrlError.INSECURE_HTTP)
        }

        val rawPath = uri.rawPath.orEmpty()
        if (rawPath.any { it == '\\' || it.isWhitespace() || it.isISOControl() }) {
            return BaseUrlResult.Invalid(UrlError.INVALID_PATH)
        }
        if (rawPath.isNotEmpty() && !rawPath.startsWith('/')) {
            return BaseUrlResult.Invalid(UrlError.INVALID_PATH)
        }

        val path = if (rawPath == "/") "" else rawPath.trimEnd('/')
        val effectivePort = when {
            port == -1 -> -1
            scheme == "https" && port == 443 -> -1
            scheme == "http" && port == 80 -> -1
            else -> port
        }
        val hostPart = if (host.contains(':')) "[$host]" else host
        val portPart = if (effectivePort == -1) "" else ":$effectivePort"

        return BaseUrlResult.Valid("$scheme://$hostPart$portPart$path")
    }

    fun isLoopbackHost(host: String): Boolean {
        val normalized = host.removePrefix("[").removeSuffix("]").lowercase(Locale.ROOT)
        if (normalized == "localhost" || normalized == "::1") return true
        if (normalized == "0:0:0:0:0:0:0:1") return true

        val match = ipv4Pattern.matchEntire(normalized) ?: return false
        val octets = match.groupValues.drop(1).map { it.toIntOrNull() ?: return false }
        return octets.all { it in 0..255 } && octets.first() == 127
    }
}

object ProviderEndpoints {
    /**
     * Endpoint probed by "Test connection". This is a reachability/auth probe,
     * not model discovery.
     */
    fun testEndpoint(protocol: ProviderProtocol, normalizedBaseUrl: String): String {
        if (protocol == ProviderProtocol.CUSTOM_HTTP) return normalizedBaseUrl
        if (normalizedBaseUrl.endsWith("/models")) return normalizedBaseUrl

        if (protocol == ProviderProtocol.ANTHROPIC_MESSAGES) {
            val path = runCatching { URI(normalizedBaseUrl).rawPath }.getOrNull().orEmpty()
            return if (path.endsWith("/v1")) {
                "$normalizedBaseUrl/models"
            } else {
                "$normalizedBaseUrl/v1/models"
            }
        }

        return "$normalizedBaseUrl/models"
    }

    /** Chat completion endpoint for the given protocol. */
    fun chatEndpoint(protocol: ProviderProtocol, normalizedBaseUrl: String): String {
        if (protocol == ProviderProtocol.ANTHROPIC_MESSAGES) {
            val path = runCatching { URI(normalizedBaseUrl).rawPath }.getOrNull().orEmpty()
            return if (path.endsWith("/v1")) {
                "$normalizedBaseUrl/messages"
            } else {
                "$normalizedBaseUrl/v1/messages"
            }
        }

        if (normalizedBaseUrl.endsWith("/chat/completions")) return normalizedBaseUrl
        return "$normalizedBaseUrl/chat/completions"
    }

    /**
     * Endpoint used for model discovery. Custom HTTP providers get the
     * OpenAI-style path; callers fall back to manual entry when it fails.
     */
    fun modelsEndpoint(protocol: ProviderProtocol, normalizedBaseUrl: String): String {
        if (normalizedBaseUrl.endsWith("/models")) return normalizedBaseUrl

        if (protocol == ProviderProtocol.ANTHROPIC_MESSAGES) {
            val path = runCatching { URI(normalizedBaseUrl).rawPath }.getOrNull().orEmpty()
            return if (path.endsWith("/v1")) {
                "$normalizedBaseUrl/models"
            } else {
                "$normalizedBaseUrl/v1/models"
            }
        }

        return "$normalizedBaseUrl/models"
    }
}
