package com.pocketforge.data.provider

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class AndroidKeystoreKeyCipher(
    private val alias: String = DEFAULT_ALIAS,
) : KeyCipher {

    override fun encrypt(plaintext: ByteArray): ByteArray =
        AesGcmEnvelope.seal(getOrCreateKey(), plaintext)

    override fun decrypt(payload: ByteArray): ByteArray =
        AesGcmEnvelope.open(existingKey(), payload)

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        loadKeyStore().getKey(alias, null)?.let { return it as SecretKey }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEY_STORE,
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun existingKey(): SecretKey {
        val key = loadKeyStore().getKey(alias, null)
            ?: throw IllegalStateException("Provider key encryption key is missing")
        return key as SecretKey
    }

    private fun loadKeyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }

    companion object {
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val DEFAULT_ALIAS = "pocketforge_provider_key_v1"
    }
}
