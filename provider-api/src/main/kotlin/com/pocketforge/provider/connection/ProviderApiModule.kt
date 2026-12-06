package com.pocketforge.provider.connection

import com.pocketforge.provider.chat.HttpLlmProviderFactory
import com.pocketforge.provider.chat.LlmProviderFactory
import com.pocketforge.provider.models.HttpModelLister
import com.pocketforge.provider.models.ModelLister
import org.koin.dsl.module

val providerApiModule = module {
    single<ProviderConnectionTester> { HttpProviderConnectionTester() }
    single<ModelLister> { HttpModelLister() }
    single<LlmProviderFactory> { HttpLlmProviderFactory() }
}
