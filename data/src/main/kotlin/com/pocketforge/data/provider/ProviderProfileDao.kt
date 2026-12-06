package com.pocketforge.data.provider

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProviderProfileDao {
    @Query("SELECT * FROM provider_profiles ORDER BY updatedAtEpochMillis DESC")
    fun observeAll(): Flow<List<ProviderProfileEntity>>

    @Query("SELECT * FROM provider_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProviderProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProviderProfileEntity)

    @Query(
        "UPDATE provider_profiles SET isEnabled = :enabled, updatedAtEpochMillis = :updatedAt WHERE id = :id",
    )
    suspend fun setEnabled(id: String, enabled: Boolean, updatedAt: Long): Int

    @Query("DELETE FROM provider_profiles WHERE id = :id")
    suspend fun deleteById(id: String): Int
}
