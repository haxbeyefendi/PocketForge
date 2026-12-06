package com.pocketforge.provider.connection

import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.ProviderProtocol

data class ConnectionTestRequest(
    val protocol: ProviderProtocol,
    val baseUrl: String,
    val authHeaderStyle: AuthHeaderStyle,
    val authHeaderName: String?,
    val apiKey: String?,
    val customHeaders: Map<String, String>,
    val timeoutMillis: Long,
)

sealed interface ConnectionTestOutcome {
    data class Success(val latencyMillis: Long) : ConnectionTestOutcome
    data object InvalidUrl : ConnectionTestOutcome
    data class HttpError(val statusCode: Int, val detail: String?) : ConnectionTestOutcome
    data class Timeout(val detail: String?) : ConnectionTestOutcome
    data class NetworkUnavailable(val detail: String?) : ConnectionTestOutcome
    data class Unexpected(val detail: String?) : ConnectionTestOutcome
}

interface ProviderConnectionTester {
    suspend fun test(request: ConnectionTestRequest): ConnectionTestOutcome
}
