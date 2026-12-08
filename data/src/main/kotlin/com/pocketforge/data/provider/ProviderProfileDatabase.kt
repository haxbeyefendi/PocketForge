package com.pocketforge.data.provider

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pocketforge.data.models.CachedModelEntity
import com.pocketforge.data.models.ModelCacheStampEntity
import com.pocketforge.data.models.ModelCacheDao
import com.pocketforge.data.skills.SkillDao
import com.pocketforge.data.skills.SkillEntity

@Database(
    entities = [
        ProviderProfileEntity::class,
        CachedModelEntity::class,
        ModelCacheStampEntity::class,
        SkillEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class ProviderProfileDatabase : RoomDatabase() {
    abstract fun providerProfileDao(): ProviderProfileDao

    abstract fun modelCacheDao(): ModelCacheDao

    abstract fun skillDao(): SkillDao

    companion object {
        private const val DATABASE_NAME = "pocketforge.db"

        /**
         * Adds the model cache tables. The statements mirror the schema Room
         * generates for the v2 entities; Room validates them after migrating.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_models` (" +
                        "`providerProfileId` TEXT NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`modelId` TEXT NOT NULL, " +
                        "`displayName` TEXT, " +
                        "`contextWindowTokens` INTEGER, " +
                        "`metadata` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`createdAtEpochMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`providerProfileId`, `source`, `modelId`), " +
                        "FOREIGN KEY(`providerProfileId`) REFERENCES `provider_profiles`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_models_providerProfileId` " +
                        "ON `cached_models` (`providerProfileId`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `model_cache_stamps` (" +
                        "`providerProfileId` TEXT NOT NULL, " +
                        "`baseUrl` TEXT NOT NULL, " +
                        "`fetchedAtEpochMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`providerProfileId`), " +
                        "FOREIGN KEY(`providerProfileId`) REFERENCES `provider_profiles`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_model_cache_stamps_providerProfileId` " +
                        "ON `model_cache_stamps` (`providerProfileId`)",
                )
            }
        }

        /**
         * Adds the skills table. The statement mirrors the schema Room generates
         * for [SkillEntity]; Room validates it after migrating.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `skills` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`version` TEXT NOT NULL, " +
                        "`author` TEXT, " +
                        "`description` TEXT, " +
                        "`source` TEXT NOT NULL, " +
                        "`entrypoint` TEXT, " +
                        "`capabilities` TEXT NOT NULL, " +
                        "`permissions` TEXT NOT NULL, " +
                        "`trustLevel` TEXT NOT NULL, " +
                        "`files` TEXT NOT NULL, " +
                        "`checksum` TEXT, " +
                        "`isEnabled` INTEGER NOT NULL, " +
                        "`installedAtEpochMillis` INTEGER, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }

        fun build(context: Context): ProviderProfileDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ProviderProfileDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
