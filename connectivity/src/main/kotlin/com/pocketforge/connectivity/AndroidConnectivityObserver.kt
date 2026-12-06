package com.pocketforge.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.pocketforge.core.model.connectivity.ConnectionStatus
import com.pocketforge.core.model.connectivity.ConnectionStatusResolver
import com.pocketforge.core.model.connectivity.ConnectivityObserver
import com.pocketforge.core.model.connectivity.ConnectivityState
import com.pocketforge.core.model.connectivity.NetworkTransport
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Tracks the system default network through ConnectivityManager callbacks.
 * Internet is only treated as confirmed when the network reports both
 * NET_CAPABILITY_INTERNET and NET_CAPABILITY_VALIDATED; validation is never
 * requested by the app.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AndroidConnectivityObserver(
    context: Context,
    private val clock: () -> Instant = { Instant.now() },
) : ConnectivityObserver {

    private val manager =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override val state: Flow<ConnectivityState> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(current())
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(snapshot(capabilities))
            }

            override fun onLost(network: Network) {
                trySend(current())
            }
        }

        trySend(current())
        manager.registerDefaultNetworkCallback(callback)

        awaitClose { manager.unregisterNetworkCallback(callback) }
    }

    override suspend fun refresh(): ConnectivityState = current()

    private fun current(): ConnectivityState {
        val network = manager.activeNetwork
        val capabilities = network?.let { manager.getNetworkCapabilities(it) }
        if (network == null || capabilities == null) {
            return ConnectivityState(ConnectionStatus.OFFLINE, emptySet(), clock())
        }
        return snapshot(capabilities)
    }

    private fun snapshot(capabilities: NetworkCapabilities): ConnectivityState {
        val transport = buildSet {
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add(NetworkTransport.WIFI)
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add(NetworkTransport.CELLULAR)
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add(NetworkTransport.ETHERNET)
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add(NetworkTransport.VPN)
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) add(NetworkTransport.BLUETOOTH)
            if (isEmpty()) add(NetworkTransport.OTHER)
        }
        val status = ConnectionStatusResolver.resolve(
            hasActiveNetwork = true,
            hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
        )
        return ConnectivityState(status, transport, clock())
    }
}

val connectivityModule = module {
    single<ConnectivityObserver> { AndroidConnectivityObserver(androidContext()) }
}
