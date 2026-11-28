package com.example.data.model

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isGame: Boolean,
    val isSelected: Boolean = false
)

data class NetworkMetrics(
    val pingMs: Int? = null,
    val jitterMs: Int? = null,
    val packetLossPercent: Int? = null,
    val isTesting: Boolean = false,
    val testedEndpoint: String = ""
) {
    val signalBars: Int
        get() = when (val ping = pingMs) {
            null -> 0
            in 0..55 -> 4
            in 56..95 -> 3
            in 96..150 -> 2
            else -> 1
        }
}

enum class GameRegionCode(val hostHint: String) {
    ME_DUBAI("me-dubai"),
    ME_BAHRAIN("me-bahrain"),
    TR_ISTANBUL("tr-istanbul"),
    EU_FRANKFURT("eu-frankfurt"),
    ASIA_SINGAPORE("asia-singapore")
}

data class RegionPingResult(
    val region: GameRegionCode,
    val endpointHost: String,
    val pingMs: Int?,
    val jitterMs: Int?,
    val isBest: Boolean = false
)

enum class NetworkTransportType {
    WIFI,
    CELLULAR,
    ETHERNET,
    OFFLINE
}

enum class RelayType(val storageKey: String, val label: String) {
    SOCKS5("SOCKS5", "SOCKS5"),
    WIREGUARD_CONF("WIREGUARD_CONF", "WireGuard");

    companion object {
        fun fromKey(key: String?): RelayType =
            entries.firstOrNull { it.storageKey == key } ?: SOCKS5
    }
}

sealed class TunnelState {
    data object Idle : TunnelState()

    data class Connecting(
        val packageName: String,
        val appName: String,
        val protocol: DnsProtocol,
        val dnsName: String,
        val progressPercent: Int,
        val stepIndex: Int
    ) : TunnelState()

    data class Connected(
        val packageName: String,
        val appName: String,
        val protocol: DnsProtocol,
        val dnsName: String,
        val pingMs: Int,
        val isolated: Boolean,
        val splitDns: Boolean = true,
        val relayName: String? = null,
        val lowLatencyWifiActive: Boolean = false,
        val ipv6Protected: Boolean = true,
        val fullTrafficRouted: Boolean = false
    ) : TunnelState()
}
