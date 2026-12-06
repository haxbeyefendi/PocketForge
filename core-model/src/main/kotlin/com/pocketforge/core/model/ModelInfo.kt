package com.pocketforge.core.model

import com.pocketforge.core.model.provider.ProviderError
import com.pocketforge.core.model.provider.ProviderErrorKind
import java.time.Instant

data class ModelInfo(
    val id: String,
    val displayName: String?,
    val source: ModelSource,
    val status: ModelStatus,
    val contextWindowTokens: Long?,
    val providerMetadata: Map<String, String>,
    val lastError: ProviderError?,
    val lastCheckedAt: Instant?,
)

enum class ModelSource {
    DISCOVERED,
    MANUAL,
    PRESET,
}

enum class ModelStatus {
    AVAILABLE,
    UNKNOWN,
    RESTRICTED,
}

data class ModelSelection(
    val providerProfileId: String,
    val modelId: String,
)

object ModelStatusPolicy {
    private val restrictingKinds = setOf(
        ProviderErrorKind.MODEL_ACCESS_DENIED,
        ProviderErrorKind.FORBIDDEN,
        ProviderErrorKind.ORGANIZATION_RESTRICTED,
    )

    fun statusFor(source: ModelSource, lastError: ProviderError?): ModelStatus {
        if (lastError != null && lastError.kind in restrictingKinds) return ModelStatus.RESTRICTED
        return when (source) {
            ModelSource.DISCOVERED, ModelSource.PRESET -> ModelStatus.AVAILABLE
            ModelSource.MANUAL -> ModelStatus.UNKNOWN
        }
    }
}
