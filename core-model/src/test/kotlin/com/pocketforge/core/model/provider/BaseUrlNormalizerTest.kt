package com.pocketforge.core.model.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BaseUrlNormalizerTest {

    @Test
    fun normalizesRemoteHttpsAndDefaultPort() {
        val result = BaseUrlNormalizer.normalize("https://API.Example.com:443/v1/")
        assertEquals(BaseUrlResult.Valid("https://api.example.com/v1"), result)
    }

    @Test
    fun keepsExplicitNonDefaultPort() {
        val result = BaseUrlNormalizer.normalize("https://api.example.com:8443/v1")
        assertEquals(BaseUrlResult.Valid("https://api.example.com:8443/v1"), result)
    }

    @Test
    fun acceptsLoopbackHttp() {
        assertEquals(
            BaseUrlResult.Valid("http://localhost:8080/v1"),
            BaseUrlNormalizer.normalize("http://localhost:8080/v1/"),
        )
        assertEquals(
            BaseUrlResult.Valid("http://127.0.0.1"),
            BaseUrlNormalizer.normalize("http://127.0.0.1:80"),
        )
    }

    @Test
    fun rejectsRemoteHttp() {
        assertEquals(UrlError.INSECURE_HTTP, errorOf("http://api.example.com/v1"))
        assertEquals(UrlError.INSECURE_HTTP, errorOf("http://192.168.1.20:8080"))
    }

    @Test
    fun rejectsCredentialsQueryAndFragment() {
        assertEquals(UrlError.USER_INFO_NOT_ALLOWED, errorOf("https://user:pass@example.com"))
        assertEquals(UrlError.QUERY_NOT_ALLOWED, errorOf("https://example.com/v1?key=value"))
        assertEquals(UrlError.FRAGMENT_NOT_ALLOWED, errorOf("https://example.com/v1#section"))
    }

    @Test
    fun rejectsUnsupportedSchemeAndMalformedValues() {
        assertEquals(UrlError.UNSUPPORTED_SCHEME, errorOf("ftp://example.com"))
        assertEquals(UrlError.MALFORMED, errorOf("not a url"))
        assertEquals(UrlError.MISSING_HOST, errorOf("https://"))
        assertEquals(UrlError.INVALID_PORT, errorOf("https://example.com:99999"))
    }

    @Test
    fun testEndpointUsesProtocolSpecificPath() {
        assertEquals(
            "https://api.anthropic.com/v1/models",
            ProviderEndpoints.testEndpoint(
                ProviderProtocol.ANTHROPIC_MESSAGES,
                "https://api.anthropic.com",
            ),
        )
        assertEquals(
            "https://api.anthropic.com/v1/models",
            ProviderEndpoints.testEndpoint(
                ProviderProtocol.ANTHROPIC_MESSAGES,
                "https://api.anthropic.com/v1",
            ),
        )
        assertEquals(
            "https://api.openai.com/v1/models",
            ProviderEndpoints.testEndpoint(
                ProviderProtocol.OPENAI_COMPATIBLE,
                "https://api.openai.com/v1",
            ),
        )
        assertEquals(
            "https://example.com/probe",
            ProviderEndpoints.testEndpoint(
                ProviderProtocol.CUSTOM_HTTP,
                "https://example.com/probe",
            ),
        )
    }

    @Test
    fun testEndpointDoesNotDuplicateModelsPath() {
        assertEquals(
            "https://api.example.com/v1/models",
            ProviderEndpoints.testEndpoint(
                ProviderProtocol.OPENAI_COMPATIBLE,
                "https://api.example.com/v1/models",
            ),
        )
    }

    private fun errorOf(raw: String): UrlError {
        val result = BaseUrlNormalizer.normalize(raw)
        assertTrue(result is BaseUrlResult.Invalid, "Expected $raw to be invalid")
        return (result as BaseUrlResult.Invalid).error
    }
}
