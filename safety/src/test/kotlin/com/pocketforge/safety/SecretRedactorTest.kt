package com.pocketforge.safety

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SecretRedactorTest {

    private val redactor = SecretRedactor()

    @Test
    fun redactsAuthorizationHeaderLines() {
        val output = redactor.redact("Authorization: Bearer sk-abcdef1234567890")!!
        assertTrue(output.contains("[REDACTED]"))
        assertFalse(output.contains("sk-abcdef"))
    }

    @Test
    fun redactsApiKeyHeaders() {
        val output = redactor.redact("x-api-key: 1234567890abcdef")
        assertEquals("x-api-key: [REDACTED]", output)
    }

    @Test
    fun redactsJsonCredentialFields() {
        val output = redactor.redact("""{"api_key":"sk-abcdef1234567890","model":"gpt"}""")!!
        assertTrue(output.contains(""""api_key":"[REDACTED]""""))
        assertFalse(output.contains("sk-abcdef"))
        assertTrue(output.contains("gpt"))
    }

    @Test
    fun redactsQuerySecrets() {
        val output = redactor.redact("https://example.com/v1?api_key=secret123&x=1")!!
        assertTrue(output.contains("[REDACTED]"))
        assertFalse(output.contains("secret123"))
    }

    @Test
    fun redactsUrlUserInfo() {
        val output = redactor.redact("https://user:password@example.com/v1")!!
        assertEquals("https://[REDACTED]@example.com/v1", output)
    }

    @Test
    fun redactsBareProviderKeyPrefixes() {
        val output = redactor.redact("failed with sk-abcdefgh12345678")!!
        assertFalse(output.contains("sk-abcdefgh"))
        assertTrue(output.contains("[REDACTED]"))
    }

    @Test
    fun redactsGoogleApiKeys() {
        val key = "AIza" + "a".repeat(26)
        val output = redactor.redact("key $key")!!
        assertFalse(output.contains(key))
        assertTrue(output.contains("[REDACTED]"))
    }

    @Test
    fun leavesOrdinaryTextAlone() {
        val text = "The provider returned HTTP 500. Try again later."
        assertEquals(text, redactor.redact(text))
    }

    @Test
    fun handlesNull() {
        assertNull(redactor.redact(null))
    }
}
