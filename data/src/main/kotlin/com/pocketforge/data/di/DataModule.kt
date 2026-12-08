package com.pocketforge.data.di

import android.content.Context
import androidx.room.withTransaction
import com.pocketforge.data.models.DefaultModelRepository
import com.pocketforge.data.models.ModelCacheDao
import com.pocketforge.data.models.ModelCacheTransactor
import com.pocketforge.data.models.ModelRepository
import com.pocketforge.data.provider.AndroidKeystoreKeyCipher
import com.pocketforge.data.provider.ApiKeyVault
import com.pocketforge.data.provider.ApiKeyVaultImpl
import com.pocketforge.data.provider.DefaultProviderProfileRepository
import com.pocketforge.data.provider.KeyBlobStore
import com.pocketforge.data.provider.KeyCipher
import com.pocketforge.data.provider.ProviderProfileDao
import com.pocketforge.data.provider.ProviderProfileDatabase
import com.pocketforge.data.provider.ProviderProfileRepository
import com.pocketforge.data.provider.SharedPreferencesKeyBlobStore
import com.pocketforge.data.safety.SharedPreferencesSafetyPolicyStorage
import com.pocketforge.data.skills.AndroidSkillImporter
import com.pocketforge.data.skills.DefaultSkillRepository
import com.pocketforge.data.skills.SkillDao
import com.pocketforge.data.skills.SkillImporter
import com.pocketforge.safety.policy.SafetyPolicyStorage
import com.pocketforge.skills.repository.SkillRepository
import java.io.File
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val dataModule = module {
    single { ProviderProfileDatabase.build(androidContext()) }
    single<ProviderProfileDao> { get<ProviderProfileDatabase>().providerProfileDao() }
    single<ModelCacheDao> { get<ProviderProfileDatabase>().modelCacheDao() }
    single<SkillDao> { get<ProviderProfileDatabase>().skillDao() }
    single<ModelCacheTransactor> {
        val database = get<ProviderProfileDatabase>()
        object : ModelCacheTransactor {
            override suspend fun <T> inTransaction(block: suspend () -> T): T =
                database.withTransaction { block() }
        }
    }

    single<KeyBlobStore> {
        SharedPreferencesKeyBlobStore(
            androidContext().getSharedPreferences(
                SharedPreferencesKeyBlobStore.PREFERENCES_NAME,
                Context.MODE_PRIVATE,
            ),
        )
    }
    single<KeyCipher> { AndroidKeystoreKeyCipher() }
    single<ApiKeyVault> { ApiKeyVaultImpl(blobStore = get(), cipher = get()) }
    single<ProviderProfileRepository> {
        DefaultProviderProfileRepository(dao = get(), vault = get())
    }
    single<ModelRepository> {
        DefaultModelRepository(dao = get(), vault = get(), lister = get(), transactor = get())
    }

    single<SafetyPolicyStorage> {
        SharedPreferencesSafetyPolicyStorage(
            preferences = androidContext().getSharedPreferences(
                SharedPreferencesSafetyPolicyStorage.PREFERENCES_NAME,
                Context.MODE_PRIVATE,
            ),
        )
    }

    single<SkillImporter> { AndroidSkillImporter(context = androidContext()) }
    single<SkillRepository> {
        DefaultSkillRepository(
            dao = get(),
            skillsDirectory = File(androidContext().filesDir, "skills"),
        )
    }
}
