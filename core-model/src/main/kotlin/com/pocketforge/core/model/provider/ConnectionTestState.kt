package com.pocketforge.core.model.provider

/**
 * UI-facing connection-test state. Every [detail] is already redacted by the
 * caller before it reaches this type.
 */
sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object InProgress : ConnectionTestState
    data class Success(val latencyMillis: Long) : ConnectionTestState
    data class InvalidUrl(val detail: String? = null) : ConnectionTestState
    data class AuthenticationFailure(val detail: String? = null) : ConnectionTestState
    data class Timeout(val detail: String? = null) : ConnectionTestState
    data class NetworkUnavailable(val detail: String? = null) : ConnectionTestState
    data class ProviderError(val statusCode: Int? = null, val detail: String? = null) : ConnectionTestState
}
