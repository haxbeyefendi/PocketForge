package com.pocketforge.provider.chat

import com.pocketforge.core.model.ModelInfo
import com.pocketforge.core.model.provider.ProviderError
import kotlinx.coroutines.flow.Flow

class ProviderRequestException(val error: ProviderError) : Exception(error.userMessage)

interface LlmProvider {
    val id: String

    suspend fun listModels(): List<ModelInfo>

    fun stream(request: ChatRequest): Flow<ChatEvent>

    suspend fun countTokensEstimate(request: ChatRequest): Long
}
