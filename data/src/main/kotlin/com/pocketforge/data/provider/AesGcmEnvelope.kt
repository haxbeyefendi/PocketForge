package com.pocketforge.data.provider

import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Versioned AES-GCM envelope: [version][iv length][iv][ciphertext+tag].
 * The ciphertext is produced by an Android Keystore key in production.
 */
object AesGcmEnvelope {
    private const val version: Byte = 1
    private const val tagLengthBits = 128
    private const val maxIvLength = 16

    fun seal(key: SecretKey, plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv.size in 1..maxIvLength) { "Unexpected GCM IV length" }

        val ciphertext = cipher.doFinal(plaintext)
        return ByteArray(2 + iv.size + ciphertext.size).also { output ->
            output[0] = version
            output[1] = iv.size.toByte()
            iv.copyInto(output, destinationOffset = 2)
            ciphertext.copyInto(output, destinationOffset = 2 + iv.size)
        }
    }

    fun open(key: SecretKey, payload: ByteArray): ByteArray {
        require(payload.size > 2) { "Encrypted payload is too short" }
        require(payload[0] == version) { "Unsupported encrypted payload version" }

        val ivLength = payload[1].toInt() and 0xFF
        require(ivLength in 1..maxIvLength) { "Invalid GCM IV length" }
        require(payload.size > 2 + ivLength) { "Encrypted payload is truncated" }

        val iv = payload.copyOfRange(2, 2 + ivLength)
        val ciphertext = payload.copyOfRange(2 + ivLength, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            key,
            GCMParameterSpec(tagLengthBits, iv),
        )
        return cipher.doFinal(ciphertext)
    }
}
