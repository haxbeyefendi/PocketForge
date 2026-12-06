package com.pocketforge.provider.models

import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.ProviderError
import com.pocketforge.core.model.provider.ProviderProtocol

data class ModelListRequest(
    val protocol: ProviderProtocol,
    val baseUrl: String,
    val authHeaderStyle: AuthHeaderStyle,
    val authHeaderName: String?,
    val apiKey: String?,
    val customHeaders: Map<String, String>,
    val timeoutMillis: Long,
)

data class DiscoveredModel(
    val id: String,
    val displayName: String?,
    val contextWindowTokens: Long?,
    val metadata: Map<String, String>,
)

sealed interface ModelListOutcome {
    data class Success(val models: List<DiscoveredModel>) : ModelListOutcome

    data class Failure(val error: ProviderError) : ModelListOutcome
}

interface ModelLister {
    suspend fun listModels(request: ModelListRequest): ModelListOutcome
}
