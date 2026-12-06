package com.pocketforge.data.provider

data class StoredApiKey(
    val reference: String,
    val hint: String?,
)

interface ApiKeyVault {
    /**
     * Encrypts [apiKey], stores it, and wipes [apiKey]. The returned reference is
     * the only value allowed in Room or configuration storage.
     */
    suspend fun store(profileId: String, apiKey: CharArray): StoredApiKey

    suspend fun reveal(reference: String): CharArray?

    suspend fun hint(reference: String): String?

    suspend fun delete(reference: String)

    suspend fun exists(reference: String): Boolean
}

interface KeyBlobStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
    fun contains(key: String): Boolean
}

interface KeyCipher {
    fun encrypt(plaintext: ByteArray): ByteArray
    fun decrypt(payload: ByteArray): ByteArray
}
