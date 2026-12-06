package com.pocketforge.data.provider

import com.pocketforge.core.model.provider.ProviderProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

interface ProviderProfileRepository {
    val profiles: Flow<List<ProviderProfile>>

    suspend fun get(id: String): ProviderProfile?

    /**
     * Inserts or updates [profile]. If [newApiKey] is supplied it is encrypted and
     * replaces the stored key; otherwise the existing vault reference is kept.
     * [newApiKey] is wiped before this function returns.
     */
    suspend fun save(profile: ProviderProfile, newApiKey: CharArray? = null): ProviderProfile

    suspend fun duplicate(id: String, newDisplayName: String): ProviderProfile?

    suspend fun setEnabled(id: String, enabled: Boolean): Boolean

    suspend fun delete(id: String): Boolean
}

class DefaultProviderProfileRepository(
    private val dao: ProviderProfileDao,
    private val vault: ApiKeyVault,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ProviderProfileRepository {

    override val profiles: Flow<List<ProviderProfile>> = dao.observeAll().map { entities ->
        entities.map { entity ->
            val profile = entity.toDomain()
            profile.copy(apiKeyHint = profile.apiKeyRef?.let { reference -> vault.hint(reference) })
        }
    }

    override suspend fun get(id: String): ProviderProfile? {
        val entity = dao.getById(id) ?: return null
        val profile = entity.toDomain()
        return profile.copy(apiKeyHint = profile.apiKeyRef?.let { reference -> vault.hint(reference) })
    }

    override suspend fun save(profile: ProviderProfile, newApiKey: CharArray?): ProviderProfile {
        require(profile.id.isNotBlank()) { "Provider profile id is required" }

        val existing = dao.getById(profile.id)
        val hasNewKey = newApiKey != null && newApiKey.any { !it.isWhitespace() }
        var stored: StoredApiKey? = null

        try {
            if (hasNewKey) {
                stored = vault.store(profile.id, newApiKey!!)
            }

            val reference = stored?.reference ?: existing?.apiKeyRef ?: profile.apiKeyRef
            val hint = stored?.hint ?: reference?.let { vault.hint(it) }
            val saved = profile.copy(
                apiKeyRef = reference,
                apiKeyHint = hint,
                createdAtEpochMillis = existing?.createdAtEpochMillis ?: profile.createdAtEpochMillis,
                updatedAtEpochMillis = now(),
            )

            dao.upsert(saved.toEntity())

            val oldReference = existing?.apiKeyRef
            if (oldReference != null && oldReference != reference) {
                runCatching { vault.delete(oldReference) }
            }
            return saved
        } catch (error: Throwable) {
            stored?.reference?.let { reference -> runCatching { vault.delete(reference) } }
            throw error
        } finally {
            newApiKey?.fill('\u0000')
        }
    }

    override suspend fun duplicate(id: String, newDisplayName: String): ProviderProfile? {
        val existing = dao.getById(id)?.toDomain() ?: return null
        val copyId = newId()
        var copiedReference: String? = null

        val existingReference = existing.apiKeyRef
        if (existingReference != null) {
            val revealed = vault.reveal(existingReference)
            if (revealed != null) {
                try {
                    copiedReference = vault.store(copyId, revealed).reference
                } finally {
                    revealed.fill('\u0000')
                }
            }
        }

        val timestamp = now()
        val copy = existing.copy(
            id = copyId,
            displayName = newDisplayName.trim().ifEmpty { existing.displayName },
            apiKeyRef = copiedReference,
            apiKeyHint = null,
            createdAtEpochMillis = timestamp,
            updatedAtEpochMillis = timestamp,
        )

        return try {
            dao.upsert(copy.toEntity())
            copy.copy(apiKeyHint = copiedReference?.let { reference -> vault.hint(reference) })
        } catch (error: Throwable) {
            copiedReference?.let { reference -> runCatching { vault.delete(reference) } }
            throw error
        }
    }

    override suspend fun setEnabled(id: String, enabled: Boolean): Boolean =
        dao.setEnabled(id = id, enabled = enabled, updatedAt = now()) > 0

    override suspend fun delete(id: String): Boolean {
        val existing = dao.getById(id) ?: return false
        val deleted = dao.deleteById(id) > 0
        if (deleted) {
            existing.apiKeyRef?.let { reference -> runCatching { vault.delete(reference) } }
        }
        return deleted
    }
}
