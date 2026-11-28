package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.data.model.NetworkTransportType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NetworkStateMonitor(context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _transportType = MutableStateFlow(detectCurrentTransport())
    val transportType: StateFlow<NetworkTransportType> = _transportType.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _transportType.value = detectCurrentTransport()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            _transportType.value = mapCapabilities(networkCapabilities)
        }

        override fun onLost(network: Network) {
            _transportType.value = detectCurrentTransport()
        }
    }

    init {
        try {
            connectivityManager?.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }

    fun detectCurrentTransport(): NetworkTransportType {
        val cm = connectivityManager ?: return NetworkTransportType.OFFLINE
        val active = cm.activeNetwork ?: return NetworkTransportType.OFFLINE
        val caps = cm.getNetworkCapabilities(active) ?: return NetworkTransportType.OFFLINE
        return mapCapabilities(caps)
    }

    private fun mapCapabilities(caps: NetworkCapabilities): NetworkTransportType {
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransportType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransportType.ETHERNET
            else -> NetworkTransportType.OFFLINE
        }
    }
}
