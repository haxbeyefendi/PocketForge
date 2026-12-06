package com.pocketforge.data.provider

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.CustomHeadersParser
import com.pocketforge.core.model.provider.CustomHeadersResult
import com.pocketforge.core.model.provider.ProviderKind
import com.pocketforge.core.model.provider.ProviderProfile
import com.pocketforge.core.model.provider.ProviderProtocol

/**
 * Room stores only the vault reference for the API key. The hint lives in the
 * encrypted vault blob, not in this table.
 */
@Entity(tableName = "provider_profiles")
data class ProviderProfileEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val kind: String,
    val protocol: String,
    val baseUrl: String,
    val apiKeyRef: String?,
    val authHeaderStyle: String,
    val authHeaderName: String?,
    val customHeaders: String,
    val defaultModelId: String,
    val logoUrl: String?,
    val timeoutSeconds: Int,
    val contextWindowTokens: Long?,
    val isEnabled: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

fun ProviderProfileEntity.toDomain(): ProviderProfile {
    val parsedHeaders = when (val result = CustomHeadersParser.parse(customHeaders)) {
        is CustomHeadersResult.Valid -> result.headers
        is CustomHeadersResult.Invalid -> emptyMap()
    }
    return ProviderProfile(
        id = id,
        displayName = displayName,
        kind = ProviderKind.fromWire(kind) ?: ProviderKind.CUSTOM,
        protocol = ProviderProtocol.fromWire(protocol) ?: ProviderProtocol.OPENAI_COMPATIBLE,
        baseUrl = baseUrl,
        apiKeyRef = apiKeyRef,
        apiKeyHint = null,
        authHeaderStyle = AuthHeaderStyle.fromWire(authHeaderStyle) ?: AuthHeaderStyle.BEARER,
        authHeaderName = authHeaderName,
        customHeaders = parsedHeaders,
        defaultModelId = defaultModelId,
        logoUrl = logoUrl,
        timeoutSeconds = timeoutSeconds,
        contextWindowTokens = contextWindowTokens,
        isEnabled = isEnabled,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
    )
}

fun ProviderProfile.toEntity(): ProviderProfileEntity = ProviderProfileEntity(
    id = id,
    displayName = displayName,
    kind = kind.wireValue,
    protocol = protocol.wireValue,
    baseUrl = baseUrl,
    apiKeyRef = apiKeyRef,
    authHeaderStyle = authHeaderStyle.wireValue,
    authHeaderName = authHeaderName,
    customHeaders = CustomHeadersParser.serialize(customHeaders),
    defaultModelId = defaultModelId,
    logoUrl = logoUrl,
    timeoutSeconds = timeoutSeconds,
    contextWindowTokens = contextWindowTokens,
    isEnabled = isEnabled,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)
