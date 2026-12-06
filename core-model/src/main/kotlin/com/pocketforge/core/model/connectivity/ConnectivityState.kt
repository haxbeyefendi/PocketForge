package com.pocketforge.core.model.connectivity

import java.time.Instant
import kotlinx.coroutines.flow.Flow

enum class ConnectionStatus {
    ONLINE,
    OFFLINE,
    UNVALIDATED,
    METERED,
    UNKNOWN,
}

enum class NetworkTransport {
    WIFI,
    CELLULAR,
    ETHERNET,
    VPN,
    BLUETOOTH,
    OTHER,
}

data class ConnectivityState(
    val status: ConnectionStatus,
    val transport: Set<NetworkTransport>,
    val lastCheckedAt: Instant?,
)

interface ConnectivityObserver {
    val state: Flow<ConnectivityState>

    suspend fun refresh(): ConnectivityState
}

object ConnectionStatusResolver {
    fun resolve(
        hasActiveNetwork: Boolean,
        hasInternet: Boolean,
        isValidated: Boolean,
        isMetered: Boolean,
    ): ConnectionStatus = when {
        !hasActiveNetwork -> ConnectionStatus.OFFLINE
        !hasInternet -> ConnectionStatus.OFFLINE
        !isValidated -> ConnectionStatus.UNVALIDATED
        isMetered -> ConnectionStatus.METERED
        else -> ConnectionStatus.ONLINE
    }
}

val ConnectivityState.isConfirmedOnline: Boolean
    get() = status == ConnectionStatus.ONLINE || status == ConnectionStatus.METERED
