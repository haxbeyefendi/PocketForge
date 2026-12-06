package com.pocketforge.data.provider

import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ApiKeyVaultImplTest {

    private fun newCipher(): KeyCipher {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        return AesCipher(key)
    }

    @Test
    fun storeEncryptsKeyAndReturnsReferenceAndHint() = runTest {
        val blobStore = MapBlobStore()
        val vault = ApiKeyVaultImpl(
            blobStore = blobStore,
            cipher = newCipher(),
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            referenceFactory = { profileId -> "pfkey://provider/$profileId/test" },
        )
        val key = "sk-1234567890abcdef".toCharArray()
        val plaintext = key.concatToString()

        val stored = vault.store("p1", key)

        assertTrue(key.all { it == '\u0000' })
        assertEquals("pfkey://provider/p1/test", stored.reference)
        assertEquals("cdef", stored.hint)

        val blob = blobStore.get(stored.reference)
            ?: throw AssertionError("Expected stored blob")
        assertFalse(blob.contains(plaintext))
        assertTrue(blob.startsWith("cdef\n"))

        val revealed = vault.reveal(stored.reference)
        assertEquals(plaintext, revealed?.concatToString())
    }

    @Test
    fun shortKeysHaveNoHint() = runTest {
        val vault = newVault(MapBlobStore())
        val stored = vault.store("p1", "short".toCharArray())
        assertNull(stored.hint)
    }

    @Test
    fun deleteRemovesTheBlob() = runTest {
        val blobStore = MapBlobStore()
        val vault = newVault(blobStore)
        val stored = vault.store("p1", "sk-1234567890abcdef".toCharArray())

        assertTrue(vault.exists(stored.reference))
        vault.delete(stored.reference)

        assertFalse(vault.exists(stored.reference))
        assertNull(vault.reveal(stored.reference))
        assertNull(blobStore.get(stored.reference))
    }

    @Test
    fun corruptBlobRevealsNull() = runTest {
        val blobStore = MapBlobStore()
        val vault = newVault(blobStore)
        blobStore.put("ref-p1", "hint\nnot-valid-base64!!!")

        assertNull(vault.reveal("ref-p1"))
    }

    @Test
    fun rejectsBlankAndWhitespaceKeysAndWipesInput() = runTest {
        val vault = newVault(MapBlobStore())

        val blank = CharArray(0)
        try {
            vault.store("p1", blank)
            throw AssertionError("Expected blank key rejection")
        } catch (_: IllegalArgumentException) {
            // expected
        }

        val whitespace = "sk-abc def".toCharArray()
        try {
            vault.store("p1", whitespace)
            throw AssertionError("Expected whitespace key rejection")
        } catch (_: IllegalArgumentException) {
            // expected
        }
        assertTrue(whitespace.all { it == '\u0000' })
    }

    private fun newVault(blobStore: MapBlobStore): ApiKeyVaultImpl = ApiKeyVaultImpl(
        blobStore = blobStore,
        cipher = newCipher(),
        ioDispatcher = UnconfinedTestDispatcher(),
        referenceFactory = { profileId -> "ref-$profileId" },
    )

    private class AesCipher(private val key: SecretKey) : KeyCipher {
        override fun encrypt(plaintext: ByteArray): ByteArray = AesGcmEnvelope.seal(key, plaintext)

        override fun decrypt(payload: ByteArray): ByteArray = AesGcmEnvelope.open(key, payload)
    }

    private class MapBlobStore : KeyBlobStore {
        private val values = mutableMapOf<String, String>()

        override fun put(reference: String, blob: String) {
            values[reference] = blob
        }

        override fun get(reference: String): String? = values[reference]

        override fun remove(reference: String) {
            values.remove(reference)
        }

        override fun contains(reference: String): Boolean = values.containsKey(reference)
    }
}
