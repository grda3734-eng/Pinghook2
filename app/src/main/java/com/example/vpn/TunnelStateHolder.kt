package com.example.vpn

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.example.data.local.RelayProfileEntity
import com.example.data.model.DnsProtocol
import com.example.data.model.DnsServerProfile
import com.example.data.model.TunnelState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object TunnelStateHolder {
    private val _tunnelState = MutableStateFlow<TunnelState>(TunnelState.Idle)
    val tunnelState: StateFlow<TunnelState> = _tunnelState.asStateFlow()

    fun updateState(context: Context, state: TunnelState) {
        _tunnelState.value = state
        requestTileRefresh(context)
    }

    fun updateState(state: TunnelState) {
        _tunnelState.value = state
    }

    fun requestTileRefresh(context: Context) {
        try {
            TileService.requestListeningState(
                context.applicationContext,
                ComponentName(context.applicationContext, PingHookTileService::class.java)
            )
        } catch (_: Exception) {
        }
    }

    fun startVpnService(
        context: Context,
        packageName: String,
        appName: String,
        isolated: Boolean,
        splitDns: Boolean,
        lowLatencyWifi: Boolean,
        protocol: DnsProtocol,
        dnsProfile: DnsServerProfile,
        relay: RelayProfileEntity?,
        initialPingMs: Int
    ) {
        val intent = Intent(context, PingHookVpnService::class.java).apply {
            action = PingHookVpnService.ACTION_START
            putExtra(PingHookVpnService.EXTRA_PACKAGE_NAME, packageName)
            putExtra(PingHookVpnService.EXTRA_APP_NAME, appName)
            putExtra(PingHookVpnService.EXTRA_ISOLATED, isolated)
            putExtra(PingHookVpnService.EXTRA_SPLIT_DNS, splitDns)
            putExtra(PingHookVpnService.EXTRA_LOW_LATENCY_WIFI, lowLatencyWifi)
            putExtra(PingHookVpnService.EXTRA_PROTOCOL, protocol.storageKey)
            putExtra(PingHookVpnService.EXTRA_DNS_NAME, dnsProfile.name)
            putExtra(PingHookVpnService.EXTRA_DOH_URL, dnsProfile.dohUrl)
            putExtra(PingHookVpnService.EXTRA_DOT_HOST, dnsProfile.dotHostname)
            putExtra(PingHookVpnService.EXTRA_FALLBACK_IP, dnsProfile.primaryIp)
            putExtra(PingHookVpnService.EXTRA_SECONDARY_IP, dnsProfile.secondaryIp)
            putExtra(PingHookVpnService.EXTRA_INITIAL_PING, initialPingMs)
            if (relay != null) {
                putExtra(PingHookVpnService.EXTRA_RELAY_NAME, relay.name)
                putExtra(PingHookVpnService.EXTRA_RELAY_TYPE, relay.type)
                putExtra(PingHookVpnService.EXTRA_RELAY_HOST, relay.host)
                putExtra(PingHookVpnService.EXTRA_RELAY_PORT, relay.port)
                putExtra(PingHookVpnService.EXTRA_RELAY_USER, relay.username)
                putExtra(PingHookVpnService.EXTRA_RELAY_PASS, relay.password)
                putExtra(PingHookVpnService.EXTRA_RELAY_RAW_CONFIG, relay.rawConfig)
            }
        }
        try {
            ContextCompat.startForegroundService(context, intent)
            requestTileRefresh(context)
        } catch (_: Exception) {
            _tunnelState.value = TunnelState.Idle
        }
    }

    fun updateActiveRoute(
        context: Context,
        protocol: DnsProtocol,
        dnsProfile: DnsServerProfile,
        pingMs: Int,
        lowLatencyWifi: Boolean
    ) {
        val intent = Intent(context, PingHookVpnService::class.java).apply {
            action = PingHookVpnService.ACTION_UPDATE_ROUTE
            putExtra(PingHookVpnService.EXTRA_PROTOCOL, protocol.storageKey)
            putExtra(PingHookVpnService.EXTRA_DNS_NAME, dnsProfile.name)
            putExtra(PingHookVpnService.EXTRA_DOH_URL, dnsProfile.dohUrl)
            putExtra(PingHookVpnService.EXTRA_DOT_HOST, dnsProfile.dotHostname)
            putExtra(PingHookVpnService.EXTRA_FALLBACK_IP, dnsProfile.primaryIp)
            putExtra(PingHookVpnService.EXTRA_SECONDARY_IP, dnsProfile.secondaryIp)
            putExtra(PingHookVpnService.EXTRA_INITIAL_PING, pingMs)
            putExtra(PingHookVpnService.EXTRA_LOW_LATENCY_WIFI, lowLatencyWifi)
        }
        try {
            context.startService(intent)
        } catch (_: Exception) {
        }
    }

    fun stopVpnService(context: Context) {
        val intent = Intent(context, PingHookVpnService::class.java).apply {
            action = PingHookVpnService.ACTION_STOP
        }
        try {
            context.startService(intent)
        } catch (_: Exception) {
            try {
                context.stopService(intent)
            } catch (_: Exception) {
            }
        }
        _tunnelState.value = TunnelState.Idle
        requestTileRefresh(context)
    }
}
