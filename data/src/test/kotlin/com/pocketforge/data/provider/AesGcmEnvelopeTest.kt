package com.pocketforge.data.provider

import java.security.GeneralSecurityException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class AesGcmEnvelopeTest {

    private fun newKey(): SecretKey =
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun roundTripRestoresPlaintext() {
        val key = newKey()
        val plaintext = "sk-test-secret-value".toByteArray()

        val sealed = AesGcmEnvelope.seal(key, plaintext)

        assertFalse(sealed.contentEquals(plaintext))
        assertContentEquals(plaintext, AesGcmEnvelope.open(key, sealed))
    }

    @Test
    fun differentKeyCannotOpenPayload() {
        val plaintext = "sk-test-secret-value".toByteArray()
        val sealed = AesGcmEnvelope.seal(newKey(), plaintext)

        assertFailsWith<GeneralSecurityException> {
            AesGcmEnvelope.open(newKey(), sealed)
        }
    }

    @Test
    fun tamperedPayloadIsRejected() {
        val key = newKey()
        val sealed = AesGcmEnvelope.seal(key, "payload".toByteArray())
        sealed[sealed.lastIndex] = (sealed.last().toInt() xor 0x01).toByte()

        assertFailsWith<GeneralSecurityException> {
            AesGcmEnvelope.open(key, sealed)
        }
    }

    @Test
    fun emptyPayloadRoundTrips() {
        val key = newKey()
        val sealed = AesGcmEnvelope.seal(key, ByteArray(0))
        assertEquals(0, AesGcmEnvelope.open(key, sealed).size)
    }
}
