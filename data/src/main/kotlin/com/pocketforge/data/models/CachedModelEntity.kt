package com.pocketforge.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import com.pocketforge.data.provider.ProviderProfileEntity

/** Row source markers stored in [CachedModelEntity.source]. */
object CachedModelSources {
    const val DISCOVERED = "discovered"
    const val MANUAL = "manual"
}

/**
 * One cached model for one provider profile. Discovered rows are replaced on
 * every refresh; manual rows survive refreshes and failures. Both versions of
 * the same id can coexist, so the source is part of the key.
 */
@Entity(
    tableName = "cached_models",
    primaryKeys = ["providerProfileId", "source", "modelId"],
    foreignKeys = [
        ForeignKey(
            entity = ProviderProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["providerProfileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("providerProfileId")],
)
data class CachedModelEntity(
    val providerProfileId: String,
    val source: String,
    val modelId: String,
    val displayName: String?,
    val contextWindowTokens: Long?,
    val metadata: String,
    val position: Int,
    val createdAtEpochMillis: Long,
)

/** Fetch stamp per profile. A base URL change invalidates the discovered rows. */
@Entity(
    tableName = "model_cache_stamps",
    primaryKeys = ["providerProfileId"],
    foreignKeys = [
        ForeignKey(
            entity = ProviderProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["providerProfileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("providerProfileId")],
)
data class ModelCacheStampEntity(
    val providerProfileId: String,
    val baseUrl: String,
    val fetchedAtEpochMillis: Long,
)
