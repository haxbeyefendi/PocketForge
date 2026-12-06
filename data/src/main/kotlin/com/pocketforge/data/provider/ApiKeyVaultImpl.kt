package com.pocketforge.data.provider

import com.pocketforge.core.model.provider.ApiKeyMasker
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.util.Base64
import java.util.UUID

class ApiKeyVaultImpl(
    private val blobStore: KeyBlobStore,
    private val cipher: KeyCipher,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val referenceFactory: (String) -> String = { profileId ->
        "pfkey://provider/$profileId/${UUID.randomUUID()}"
    },
) : ApiKeyVault {

    override suspend fun store(profileId: String, apiKey: CharArray): StoredApiKey = withContext(ioDispatcher) {
        require(profileId.isNotBlank()) { "Provider profile id is required" }

        val keyText = apiKey.concatToString().trim()
        apiKey.fill('\u0000')
        require(keyText.isNotEmpty()) { "API key is required" }
        require(keyText.none { it.isWhitespace() || it.isISOControl() }) {
            "API key contains invalid whitespace"
        }

        val normalizedKey = keyText.toCharArray()
        val hint = ApiKeyMasker.hintOf(normalizedKey)
        val plaintext = normalizedKey.concatToString().toByteArray(Charsets.UTF_8)
        normalizedKey.fill('\u0000')

        try {
            val encrypted = cipher.encrypt(plaintext)
            val reference = referenceFactory(profileId)
            val encoded = Base64.getEncoder().encodeToString(encrypted)
            blobStore.put(reference, "${hint.orEmpty()}\n$encoded")
            StoredApiKey(reference = reference, hint = hint)
        } finally {
            plaintext.fill(0)
        }
    }

    override suspend fun reveal(reference: String): CharArray? = withContext(ioDispatcher) {
        val blob = blobStore.get(reference) ?: return@withContext null
        val separator = blob.indexOf('\n')
        if (separator < 0) return@withContext null

        val encoded = blob.substring(separator + 1)
        val payload = runCatching { Base64.getDecoder().decode(encoded) }.getOrNull()
            ?: return@withContext null
        try {
            cipher.decrypt(payload).toString(Charsets.UTF_8).toCharArray()
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } finally {
            payload.fill(0)
        }
    }

    override suspend fun hint(reference: String): String? = withContext(ioDispatcher) {
        val blob = blobStore.get(reference) ?: return@withContext null
        val separator = blob.indexOf('\n')
        if (separator < 0) return@withContext null
        blob.substring(0, separator).takeIf { it.isNotBlank() }
    }

    override suspend fun delete(reference: String) = withContext(ioDispatcher) {
        blobStore.remove(reference)
    }

    override suspend fun exists(reference: String): Boolean = withContext(ioDispatcher) {
        blobStore.contains(reference)
    }
}
