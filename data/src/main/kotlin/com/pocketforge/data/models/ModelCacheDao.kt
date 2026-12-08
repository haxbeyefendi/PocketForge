package com.pocketforge.data.models

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ModelCacheDao {

    @Query(
        "SELECT * FROM cached_models WHERE providerProfileId = :profileId " +
            "ORDER BY position ASC, createdAtEpochMillis ASC, modelId ASC",
    )
    fun observeModels(profileId: String): Flow<List<CachedModelEntity>>

    @Query("SELECT * FROM model_cache_stamps WHERE providerProfileId = :profileId")
    fun observeStamp(profileId: String): Flow<ModelCacheStampEntity?>

    @Query("DELETE FROM cached_models WHERE providerProfileId = :profileId AND source = :source")
    suspend fun deleteBySource(profileId: String, source: String)

    @Query(
        "DELETE FROM cached_models WHERE providerProfileId = :profileId " +
            "AND source = :source AND modelId = :modelId",
    )
    suspend fun deleteModel(profileId: String, source: String, modelId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModels(models: List<CachedModelEntity>)

    /** Returns -1 when an identical row already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertManual(model: CachedModelEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStamp(stamp: ModelCacheStampEntity)
}
