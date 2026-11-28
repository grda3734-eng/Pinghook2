package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.GameEntity
import com.example.data.model.DnsProtocol
import com.example.data.model.NetworkTransportType
import com.example.data.model.TunnelState
import com.example.ui.components.AppIconImage
import com.example.ui.components.EmptyGamepadHero
import com.example.ui.components.PingHookBrandHeader
import com.example.ui.components.SearchFieldBar
import com.example.ui.theme.LocalPingHookColors
import com.example.ui.viewmodel.GameSortMode

@Composable
fun HomeScreen(
    games: List<GameEntity>,
    hasAnySavedGames: Boolean,
    searchQuery: String,
    sortMode: GameSortMode,
    tunnelState: TunnelState,
    transportType: NetworkTransportType = NetworkTransportType.WIFI,
    lowLatencyWifiEnabled: Boolean = true,
    onSearchQueryChange: (String) -> Unit,
    onSortModeChange: (GameSortMode) -> Unit,
    onAddGamesClick: () -> Unit,
    onGameClick: (String) -> Unit,
    onStopTunnelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPingHookColors.current
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                PingHookBrandHeader()
                Spacer(modifier = Modifier.height(10.dp))
                NetworkTransportPill(
                    transportType = transportType,
                    lowLatencyWifiEnabled = lowLatencyWifiEnabled
                )
                Spacer(modifier = Modifier.height(12.dp))

                Box {
                    SearchFieldBar(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = stringResource(R.string.search_added_games),
                        testTag = "home_search_input",
                        showFilterButton = true,
                        onFilterClick = { sortMenuExpanded = true }
                    )
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        containerColor = colors.cardSurface
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.sort_by_name),
                                    color = if (sortMode == GameSortMode.NAME) colors.ctaGreen else colors.textPrimary
                                )
                            },
                            onClick = {
                                onSortModeChange(GameSortMode.NAME)
                                sortMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.sort_by_ping),
                                    color = if (sortMode == GameSortMode.LOWEST_PING) colors.ctaGreen else colors.textPrimary
                                )
                            },
                            onClick = {
                                onSortModeChange(GameSortMode.LOWEST_PING)
                                sortMenuExpanded = false
                            }
                        )
                    }
                }

                AnimatedVisibility(visible = tunnelState is TunnelState.Connected) {
                    val connected = tunnelState as? TunnelState.Connected
                    if (connected != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        ActiveTunnelBanner(
                            connected = connected,
                            onStopClick = onStopTunnelClick,
                            onOpenGameDetail = { onGameClick(connected.packageName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (!hasAnySavedGames) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyGamepadHero()
                    }
                } else if (games.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.no_matching_games),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(games, key = { it.packageName }) { game ->
                            val isActiveGame = (tunnelState as? TunnelState.Connected)?.packageName == game.packageName
                            val activePing = if (isActiveGame) {
                                (tunnelState as TunnelState.Connected).pingMs
                            } else {
                                game.lastPingMs
                            }
                            GameListCard(
                                game = game,
                                displayPingMs = activePing,
                                isActiveTunnel = isActiveGame,
                                onClick = { onGameClick(game.packageName) }
                            )
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = onAddGamesClick,
                shape = CircleShape,
                containerColor = colors.ctaGreen,
                contentColor = colors.onAccent,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 20.dp)
                    .size(56.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = CircleShape,
                        ambientColor = colors.ctaGreen,
                        spotColor = colors.ctaGreen
                    )
                    .testTag("add_game_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.add_game_cd),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun ActiveTunnelBanner(
    connected: TunnelState.Connected,
    onStopClick: () -> Unit,
    onOpenGameDetail: () -> Unit
) {
    val colors = LocalPingHookColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenGameDetail),
        shape = RoundedCornerShape(16.dp),
        color = colors.badgeBg,
        border = BorderStroke(1.dp, colors.ctaGreen.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = colors.ctaGreen,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${stringResource(R.string.tunnel_active_banner)} • ${connected.appName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.badgeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val routeSummary = when {
                    connected.fullTrafficRouted && connected.relayName != null ->
                        "${connected.relayName} • IPv4/IPv6"
                    connected.ipv6Protected ->
                        "${connected.protocol.label} (${connected.dnsName}) • IPv6"
                    else ->
                        "${connected.protocol.label} (${connected.dnsName})"
                }
                Text(
                    text = "${connected.pingMs} ${stringResource(R.string.ms_unit)} • $routeSummary",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onStopClick,
                modifier = Modifier.testTag("stop_tunnel_banner_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.stop_tunnel),
                    tint = colors.error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.stop_tunnel),
                    color = colors.error,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun GameListCard(
    game: GameEntity,
    displayPingMs: Int?,
    isActiveTunnel: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalPingHookColors.current
    val protocol = DnsProtocol.fromKey(game.protocol)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("game_card_${game.packageName}"),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActiveTunnel) colors.ctaGreen.copy(alpha = 0.6f) else colors.border.copy(alpha = 0.85f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(
                packageName = game.packageName,
                appName = game.appName,
                size = 46.dp,
                cornerRadius = 12.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = game.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = CircleShape,
                    color = colors.badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isActiveTunnel) colors.ctaGreen else colors.badgeText)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val pingText = if (displayPingMs != null) {
                            "$displayPingMs ${stringResource(R.string.ms_unit)}"
                        } else {
                            stringResource(R.string.ping_not_tested)
                        }
                        val statusText = if (isActiveTunnel) {
                            stringResource(R.string.protocol_active, protocol.label)
                        } else {
                            stringResource(R.string.protocol_ready, protocol.label)
                        }
                        Text(
                            text = "$pingText • $statusText",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.badgeText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textSecondary
            )
        }
    }
}

@Composable
private fun NetworkTransportPill(
    transportType: NetworkTransportType,
    lowLatencyWifiEnabled: Boolean
) {
    val colors = LocalPingHookColors.current
    val icon = when (transportType) {
        NetworkTransportType.WIFI, NetworkTransportType.ETHERNET -> Icons.Rounded.Wifi
        NetworkTransportType.CELLULAR -> Icons.Rounded.SignalCellularAlt
        NetworkTransportType.OFFLINE -> Icons.Rounded.WifiOff
    }
    val label = when (transportType) {
        NetworkTransportType.WIFI -> {
            if (lowLatencyWifiEnabled) {
                "${stringResource(R.string.network_wifi)} • ${stringResource(R.string.low_latency_badge)}"
            } else {
                stringResource(R.string.network_wifi)
            }
        }
        NetworkTransportType.ETHERNET -> stringResource(R.string.network_wifi)
        NetworkTransportType.CELLULAR -> stringResource(R.string.network_cellular)
        NetworkTransportType.OFFLINE -> stringResource(R.string.network_offline)
    }
    val tintColor = when {
        transportType == NetworkTransportType.OFFLINE -> colors.error
        transportType == NetworkTransportType.WIFI && lowLatencyWifiEnabled -> colors.ctaGreen
        else -> colors.accent
    }

    Surface(
        shape = CircleShape,
        color = colors.cardSurface,
        border = BorderStroke(1.dp, tintColor.copy(alpha = if (colors.isDark) 0.35f else 0.5f)),
        modifier = Modifier.testTag("network_transport_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tintColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = if (colors.isDark) colors.textSecondary else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
