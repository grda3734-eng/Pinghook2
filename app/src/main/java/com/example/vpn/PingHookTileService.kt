package com.example.vpn

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.PingHookApp
import com.example.R
import com.example.data.model.BuiltInDnsProfiles
import com.example.data.model.DnsProtocol
import com.example.data.model.TunnelState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PingHookTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        val currentState = TunnelStateHolder.tunnelState.value
        if (currentState is TunnelState.Connected || currentState is TunnelState.Connecting) {
            TunnelStateHolder.stopVpnService(applicationContext)
            syncTileUi()
            return
        }

        // Check if VPN permission is already granted
        val prepareIntent = try {
            VpnService.prepare(applicationContext)
        } catch (_: Exception) {
            null
        }
        if (prepareIntent != null) {
            openMainActivity()
            return
        }

        tileScope.launch {
            val app = applicationContext as? PingHookApp
            val repo = app?.repository
            if (repo == null) {
                openMainActivity()
                return@launch
            }

            val settings = repo.getCurrentSettings()
            val allGames = repo.gamesFlow.first()
            val targetGame = allGames.firstOrNull { it.packageName == settings.lastActivePackageName }
                ?: allGames.firstOrNull()

            if (targetGame == null) {
                openMainActivity()
                return@launch
            }

            val customDns = repo.customDnsProfilesFlow.first()
            val dnsProfile = BuiltInDnsProfiles.findById(targetGame.dnsPresetId, customDns)
            val relay = targetGame.relayProfileId?.let { repo.getRelayById(it) }
            val protocol = DnsProtocol.fromKey(targetGame.protocol)

            TunnelStateHolder.startVpnService(
                context = applicationContext,
                packageName = targetGame.packageName,
                appName = targetGame.appName,
                isolated = targetGame.isolatedTunnel,
                splitDns = targetGame.splitDnsEnabled,
                lowLatencyWifi = settings.lowLatencyWifiEnabled,
                protocol = protocol,
                dnsProfile = dnsProfile,
                relay = relay,
                initialPingMs = targetGame.lastPingMs ?: 42
            )
            syncTileUi()
        }
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        when (val state = TunnelStateHolder.tunnelState.value) {
            is TunnelState.Connected -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "${state.appName} • ${state.pingMs}ms"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "${state.protocol.label} Active"
                }
            }
            is TunnelState.Connecting -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = getString(R.string.app_name)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "${state.progressPercent}%"
                }
            }
            TunnelState.Idle -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = getString(R.string.app_name)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.tunnel_active_banner).let { "Tap to Hook" }
                }
            }
        }
        tile.contentDescription = tile.label
        tile.updateTile()
    }

    private fun openMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                42,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }
}
