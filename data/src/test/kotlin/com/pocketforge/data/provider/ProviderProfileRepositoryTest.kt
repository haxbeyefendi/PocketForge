package com.pocketforge.data.provider

import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.ProviderKind
import com.pocketforge.core.model.provider.ProviderProfile
import com.pocketforge.core.model.provider.ProviderProtocol
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProviderProfileRepositoryTest {

    @Test
    fun saveStoresOnlyReferenceAndEncryptedBlob() = runTest {
        val fixture = Fixture(testScheduler)
        val key = "sk-1234567890abcdef".toCharArray()

        val saved = fixture.repository.save(profile(), key)

        assertNotNull(saved.apiKeyRef)
        assertTrue(saved.apiKeyRef!!.startsWith("ref-p1-"))
        assertEquals("cdef", saved.apiKeyHint)
        assertTrue(key.all { it == '\u0000' })

        val entity = fixture.dao.getById("p1")
            ?: throw AssertionError("Expected saved entity")
        assertEquals(saved.apiKeyRef, entity.apiKeyRef)
        assertFalse(entity.apiKeyRef!!.contains("sk-1234567890abcdef"))
        assertFalse(fixture.blobStore.values.any { it.contains("sk-1234567890abcdef") })
        assertEquals("sk-1234567890abcdef", fixture.vault.reveal(saved.apiKeyRef)?.concatToString())
    }

    @Test
    fun saveWithoutNewKeyKeepsReferenceAndCreationTime() = runTest {
        val fixture = Fixture(testScheduler)
        val first = fixture.repository.save(profile(), "sk-1234567890abcdef".toCharArray())

        val second = fixture.repository.save(first.copy(displayName = "Updated"), null)

        assertEquals(first.apiKeyRef, second.apiKeyRef)
        assertEquals("Updated", second.displayName)
        assertEquals(first.createdAtEpochMillis, second.createdAtEpochMillis)
        assertTrue(second.updatedAtEpochMillis > first.updatedAtEpochMillis)
        assertEquals("cdef", second.apiKeyHint)
    }

    @Test
    fun replacingKeyDeletesOldReference() = runTest {
        val fixture = Fixture(testScheduler)
        val first = fixture.repository.save(profile(), "sk-1234567890abcdef".toCharArray())
        val oldReference = first.apiKeyRef!!

        val second = fixture.repository.save(first, "sk-fedcba0987654321".toCharArray())

        assertNotEquals(oldReference, second.apiKeyRef)
        assertNull(fixture.vault.reveal(oldReference))
        assertEquals("sk-fedcba0987654321", fixture.vault.reveal(second.apiKeyRef!!)?.concatToString())
    }

    @Test
    fun duplicateCopiesProfileAndKey() = runTest {
        val fixture = Fixture(testScheduler)
        val original = fixture.repository.save(profile(), "sk-1234567890abcdef".toCharArray())

        val copy = fixture.repository.duplicate("p1", "Provider copy")
            ?: throw AssertionError("Expected duplicate")

        assertEquals("copy-1", copy.id)
        assertEquals("Provider copy", copy.displayName)
        assertNotEquals(original.apiKeyRef, copy.apiKeyRef)
        assertEquals("sk-1234567890abcdef", fixture.vault.reveal(copy.apiKeyRef!!)?.concatToString())
        assertNotNull(fixture.dao.getById("p1"))
    }

    @Test
    fun deleteRemovesProfileAndKey() = runTest {
        val fixture = Fixture(testScheduler)
        val saved = fixture.repository.save(profile(), "sk-1234567890abcdef".toCharArray())
        val reference = saved.apiKeyRef!!

        assertTrue(fixture.repository.delete("p1"))
        assertNull(fixture.dao.getById("p1"))
        assertNull(fixture.vault.reveal(reference))
        assertFalse(fixture.repository.delete("p1"))
    }

    @Test
    fun setEnabledUpdatesTimestamp() = runTest {
        val fixture = Fixture(testScheduler)
        fixture.repository.save(profile(), null)

        assertTrue(fixture.repository.setEnabled("p1", false))

        val entity = fixture.dao.getById("p1")
            ?: throw AssertionError("Expected entity")
        assertFalse(entity.isEnabled)
        assertTrue(entity.updatedAtEpochMillis > entity.createdAtEpochMillis)
    }

    @Test
    fun profilesFlowIncludesMaskedHint() = runTest {
        val fixture = Fixture(testScheduler)
        fixture.repository.save(profile(), "sk-1234567890abcdef".toCharArray())

        val profiles = fixture.repository.profiles.first()

        assertEquals(1, profiles.size)
        assertEquals("cdef", profiles.single().apiKeyHint)
    }

    @Test
    fun customHeadersRoundTripThroughRoomEntity() = runTest {
        val fixture = Fixture(testScheduler)
        val headers = linkedMapOf("X-Trace" to "abc", "X-Environment" to "staging")

        fixture.repository.save(profile(kind = ProviderKind.CUSTOM, customHeaders = headers), null)

        val loaded = fixture.repository.get("p1")
            ?: throw AssertionError("Expected loaded profile")
        assertEquals(headers, loaded.customHeaders)
    }

    @Test
    fun failedInsertDeletesNewlyStoredKey() = runTest {
        val fixture = Fixture(testScheduler)
        fixture.dao.failUpsert = true
        val key = "sk-1234567890abcdef".toCharArray()

        try {
            fixture.repository.save(profile(), key)
            throw AssertionError("Expected save failure")
        } catch (_: IllegalStateException) {
            // expected
        }

        assertTrue(fixture.blobStore.values.isEmpty())
        assertTrue(key.all { it == '\u0000' })
    }

    private fun profile(
        id: String = "p1",
        kind: ProviderKind = ProviderKind.PRESET_OPENAI,
        customHeaders: Map<String, String> = emptyMap(),
    ) = ProviderProfile(
        id = id,
        displayName = "Provider",
        kind = kind,
        protocol = ProviderProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.openai.com/v1",
        apiKeyRef = null,
        apiKeyHint = null,
        authHeaderStyle = AuthHeaderStyle.BEARER,
        authHeaderName = null,
        customHeaders = customHeaders,
        defaultModelId = "gpt-4.1",
        logoUrl = null,
        timeoutSeconds = 60,
        contextWindowTokens = null,
        isEnabled = true,
        createdAtEpochMillis = 100L,
        updatedAtEpochMillis = 100L,
    )

    private class Fixture(testScheduler: TestScheduler) {
        val blobStore = MapBlobStore()
        private val key: SecretKey =
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        private var referenceCounter = 0
        val vault = ApiKeyVaultImpl(
            blobStore = blobStore,
            cipher = AesCipher(key),
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            referenceFactory = { profileId -> "ref-$profileId-${++referenceCounter}" },
        )
        val dao = FakeDao()
        private var clock = 1_000L
        private var copyCounter = 0

        val repository = DefaultProviderProfileRepository(
            dao = dao,
            vault = vault,
            now = { clock++ },
            newId = { "copy-${++copyCounter}" },
        )
    }

    private class AesCipher(private val key: SecretKey) : KeyCipher {
        override fun encrypt(plaintext: ByteArray): ByteArray = AesGcmEnvelope.seal(key, plaintext)

        override fun decrypt(payload: ByteArray): ByteArray = AesGcmEnvelope.open(key, payload)
    }

    private class MapBlobStore : KeyBlobStore {
        val values = mutableMapOf<String, String>()

        override fun get(key: String): String? = values[key]

        override fun put(key: String, value: String) {
            values[key] = value
        }

        override fun remove(key: String) {
            values.remove(key)
        }

        override fun contains(key: String): Boolean = values.containsKey(key)
    }

    private class FakeDao : ProviderProfileDao {
        private val entities = MutableStateFlow<Map<String, ProviderProfileEntity>>(emptyMap())
        var failUpsert: Boolean = false

        override fun observeAll(): Flow<List<ProviderProfileEntity>> = entities.map { current ->
            current.values.sortedByDescending { it.updatedAtEpochMillis }
        }

        override suspend fun getById(id: String): ProviderProfileEntity? = entities.value[id]

        override suspend fun upsert(entity: ProviderProfileEntity) {
            if (failUpsert) throw IllegalStateException("insert failed")
            entities.update { it + (entity.id to entity) }
        }

        override suspend fun setEnabled(id: String, enabled: Boolean, updatedAt: Long): Int {
            val existing = entities.value[id] ?: return 0
            entities.update {
                it + (id to existing.copy(isEnabled = enabled, updatedAtEpochMillis = updatedAt))
            }
            return 1
        }

        override suspend fun deleteById(id: String): Int {
            if (id !in entities.value) return 0
            entities.update { it - id }
            return 1
        }
    }
}
