package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import com.example.data.model.NetworkTransportType
import java.net.Inet6Address
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NetworkSnapshot(
    val transportType: NetworkTransportType,
    val networkHandle: Long,
    val hasIpv6: Boolean
)

class NetworkStateMonitor(context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _networkSnapshot = MutableStateFlow(detectCurrentSnapshot())
    val networkSnapshot: StateFlow<NetworkSnapshot> = _networkSnapshot.asStateFlow()

    private val _transportType = MutableStateFlow(_networkSnapshot.value.transportType)
    val transportType: StateFlow<NetworkTransportType> = _transportType.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            publishSnapshot(detectCurrentSnapshot())
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            val active = connectivityManager?.activeNetwork
            val targetNet = if (active == network || active == null) network else active
            val lp = connectivityManager?.getLinkProperties(targetNet)
            val caps = if (targetNet == network) networkCapabilities else connectivityManager?.getNetworkCapabilities(targetNet)
            if (caps != null) {
                publishSnapshot(
                    NetworkSnapshot(
                        transportType = mapCapabilities(caps),
                        networkHandle = targetNet.networkHandle,
                        hasIpv6 = detectIpv6(lp)
                    )
                )
            } else {
                publishSnapshot(detectCurrentSnapshot())
            }
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
            val active = connectivityManager?.activeNetwork
            if (active == null || active == network) {
                val caps = connectivityManager?.getNetworkCapabilities(network)
                if (caps != null) {
                    publishSnapshot(
                        NetworkSnapshot(
                            transportType = mapCapabilities(caps),
                            networkHandle = network.networkHandle,
                            hasIpv6 = detectIpv6(linkProperties)
                        )
                    )
                }
            }
        }

        override fun onLost(network: Network) {
            publishSnapshot(detectCurrentSnapshot())
        }
    }

    init {
        try {
            connectivityManager?.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }

    private fun publishSnapshot(snapshot: NetworkSnapshot) {
        _networkSnapshot.value = snapshot
        _transportType.value = snapshot.transportType
    }

    fun detectCurrentTransport(): NetworkTransportType = detectCurrentSnapshot().transportType

    fun detectCurrentSnapshot(): NetworkSnapshot {
        val cm = connectivityManager ?: return NetworkSnapshot(NetworkTransportType.OFFLINE, 0L, false)
        val active = cm.activeNetwork ?: return NetworkSnapshot(NetworkTransportType.OFFLINE, 0L, false)
        val caps = cm.getNetworkCapabilities(active) ?: return NetworkSnapshot(NetworkTransportType.OFFLINE, 0L, false)
        val lp = cm.getLinkProperties(active)
        return NetworkSnapshot(
            transportType = mapCapabilities(caps),
            networkHandle = active.networkHandle,
            hasIpv6 = detectIpv6(lp)
        )
    }

    private fun detectIpv6(linkProperties: LinkProperties?): Boolean {
        if (linkProperties == null) return false
        return linkProperties.linkAddresses.any { it.address is Inet6Address && !it.address.isLinkLocalAddress } ||
            linkProperties.dnsServers.any { it is Inet6Address }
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
