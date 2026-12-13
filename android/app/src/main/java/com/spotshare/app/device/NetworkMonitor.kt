package com.spotshare.app.device

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NetworkStatus(val isOnline: Boolean, val isMetered: Boolean)

class NetworkMonitor(context: Context) {

    private val manager = context.getSystemService(ConnectivityManager::class.java)

    private val _status = MutableStateFlow(currentStatus())
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    init {
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                _status.value = caps.toStatus()
            }

            override fun onLost(network: Network) {
                _status.value = NetworkStatus(isOnline = false, isMetered = false)
            }
        })
    }

    private fun currentStatus(): NetworkStatus {
        val caps = manager.getNetworkCapabilities(manager.activeNetwork)
            ?: return NetworkStatus(isOnline = false, isMetered = false)
        return caps.toStatus()
    }

    private fun NetworkCapabilities.toStatus() = NetworkStatus(
        isOnline = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
        isMetered = !hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
    )
}
