package com.pocketforge.data.models

import com.pocketforge.core.model.ModelCachePolicy
import com.pocketforge.core.model.ModelCacheState
import com.pocketforge.core.model.ModelInfo
import com.pocketforge.core.model.ModelSource
import com.pocketforge.core.model.ModelStatusPolicy
import com.pocketforge.core.model.provider.ProviderError
import com.pocketforge.core.model.provider.ProviderProfile
import com.pocketforge.data.provider.ApiKeyVault
import com.pocketforge.provider.models.DiscoveredModel
import com.pocketforge.provider.models.ModelListOutcome
import com.pocketforge.provider.models.ModelListRequest
import com.pocketforge.provider.models.ModelLister
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

sealed interface ModelRefreshResult {
    data class Success(val discoveredCount: Int) : ModelRefreshResult
    data class Failure(val error: ProviderError) : ModelRefreshResult
}

interface ModelRepository {
    /** Discovered models first, then manual models that discovery did not return. */
    fun observeModels(profile: ProviderProfile): Flow<List<ModelInfo>>

    fun observeCacheState(profile: ProviderProfile): Flow<ModelCacheState>

    suspend fun refresh(profile: ProviderProfile): ModelRefreshResult

    /** Returns false for a blank id or when the identical manual model already exists. */
    suspend fun addManualModel(profile: ProviderProfile, modelId: String): Boolean

    suspend fun removeManualModel(profile: ProviderProfile, modelId: String): Boolean
}

class DefaultModelRepository(
    private val dao: ModelCacheDao,
    private val vault: ApiKeyVault,
    private val lister: ModelLister,
    private val transactor: ModelCacheTransactor,
    private val now: () -> Instant = { Instant.now() },
) : ModelRepository {

    override fun observeModels(profile: ProviderProfile): Flow<List<ModelInfo>> =
        combine(dao.observeModels(profile.id), dao.observeStamp(profile.id)) { rows, stamp ->
            toModelInfos(rows, stamp, profile)
        }

    override fun observeCacheState(profile: ProviderProfile): Flow<ModelCacheState> =
        dao.observeStamp(profile.id)
            .map { stamp -> toCacheState(stamp, profile, now()) }
            .distinctUntilChanged()

    override suspend fun refresh(profile: ProviderProfile): ModelRefreshResult {
        val apiKey = profile.apiKeyRef?.let { revealKey(it) }
        val outcome = lister.listModels(
            ModelListRequest(
                protocol = profile.protocol,
                baseUrl = profile.baseUrl,
                authHeaderStyle = profile.authHeaderStyle,
                authHeaderName = profile.authHeaderName,
                apiKey = apiKey,
                customHeaders = profile.customHeaders,
                timeoutMillis = profile.timeoutSeconds * 1_000L,
            ),
        )

        return when (outcome) {
            is ModelListOutcome.Success -> {
                storeDiscovered(profile, outcome.models)
                ModelRefreshResult.Success(outcome.models.size)
            }
            is ModelListOutcome.Failure -> ModelRefreshResult.Failure(outcome.error)
        }
    }

    private suspend fun storeDiscovered(profile: ProviderProfile, models: List<DiscoveredModel>) {
        val fetchedAt = now()
        val rows = models.mapIndexed { index, model ->
            CachedModelEntity(
                providerProfileId = profile.id,
                source = CachedModelSources.DISCOVERED,
                modelId = model.id,
                displayName = model.displayName,
                contextWindowTokens = model.contextWindowTokens,
                metadata = ModelMetadataCodec.encode(model.metadata),
                position = index,
                createdAtEpochMillis = fetchedAt.toEpochMilli(),
            )
        }
        val stamp = ModelCacheStampEntity(
            providerProfileId = profile.id,
            baseUrl = profile.baseUrl,
            fetchedAtEpochMillis = fetchedAt.toEpochMilli(),
        )
        transactor.inTransaction {
            dao.deleteBySource(profile.id, CachedModelSources.DISCOVERED)
            dao.insertModels(rows)
            dao.upsertStamp(stamp)
        }
    }

    override suspend fun addManualModel(profile: ProviderProfile, modelId: String): Boolean {
        val trimmed = modelId.trim()
        if (trimmed.isEmpty()) return false
        val rowId = dao.insertManual(
            CachedModelEntity(
                providerProfileId = profile.id,
                source = CachedModelSources.MANUAL,
                modelId = trimmed,
                displayName = null,
                contextWindowTokens = null,
                metadata = "",
                position = Int.MAX_VALUE,
                createdAtEpochMillis = now().toEpochMilli(),
            ),
        )
        return rowId != -1L
    }

    override suspend fun removeManualModel(profile: ProviderProfile, modelId: String): Boolean =
        dao.deleteModel(profile.id, CachedModelSources.MANUAL, modelId) > 0

    private suspend fun revealKey(reference: String): String? {
        val key = vault.reveal(reference) ?: return null
        return try {
            key.concatToString()
        } finally {
            key.fill('\u0000')
        }
    }

    private fun toCacheState(
        stamp: ModelCacheStampEntity?,
        profile: ProviderProfile,
        currentTime: Instant,
    ): ModelCacheState {
        val fetchedAt = stamp?.let { Instant.ofEpochMilli(it.fetchedAtEpochMillis) }
        return ModelCachePolicy.stateFor(
            fetchedAt = fetchedAt,
            baseUrlMatches = stamp == null || stamp.baseUrl == profile.baseUrl,
            now = currentTime,
        )
    }

    private fun toModelInfos(
        rows: List<CachedModelEntity>,
        stamp: ModelCacheStampEntity?,
        profile: ProviderProfile,
    ): List<ModelInfo> {
        val discovered = if (stamp != null && stamp.baseUrl == profile.baseUrl) {
            val fetchedAt = Instant.ofEpochMilli(stamp.fetchedAtEpochMillis)
            rows.filter { it.source == CachedModelSources.DISCOVERED }.map { row ->
                ModelInfo(
                    id = row.modelId,
                    displayName = row.displayName,
                    source = ModelSource.DISCOVERED,
                    status = ModelStatusPolicy.statusFor(ModelSource.DISCOVERED, lastError = null),
                    contextWindowTokens = row.contextWindowTokens,
                    providerMetadata = ModelMetadataCodec.decode(row.metadata),
                    lastError = null,
                    lastCheckedAt = fetchedAt,
                )
            }
        } else {
            emptyList()
        }

        val discoveredIds = discovered.mapTo(HashSet()) { it.id }
        val manual = rows
            .filter { it.source == CachedModelSources.MANUAL && it.modelId !in discoveredIds }
            .map { row ->
                ModelInfo(
                    id = row.modelId,
                    displayName = null,
                    source = ModelSource.MANUAL,
                    status = ModelStatusPolicy.statusFor(ModelSource.MANUAL, lastError = null),
                    contextWindowTokens = null,
                    providerMetadata = emptyMap(),
                    lastError = null,
                    lastCheckedAt = null,
                )
            }
        return discovered + manual
    }
}
