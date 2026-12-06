package com.pocketforge.provider.chat

import com.pocketforge.core.model.provider.ProviderProtocol
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

interface LlmProviderFactory {
    /** Returns null when the protocol has no chat adapter (custom HTTP). */
    fun create(config: ChatProviderConfig): LlmProvider?
}

class HttpLlmProviderFactory(
    private val client: OkHttpClient = defaultChatClient(),
) : LlmProviderFactory {

    override fun create(config: ChatProviderConfig): LlmProvider? = when (config.protocol) {
        ProviderProtocol.OPENAI_COMPATIBLE -> OpenAiCompatibleProvider(config, client)
        ProviderProtocol.ANTHROPIC_MESSAGES -> AnthropicMessagesProvider(config, client)
        ProviderProtocol.CUSTOM_HTTP -> null
    }
}

private fun defaultChatClient(): OkHttpClient = OkHttpClient.Builder()
    .followRedirects(false)
    .followSslRedirects(false)
    .retryOnConnectionFailure(false)
    .connectTimeout(15, TimeUnit.SECONDS)
    .build()
