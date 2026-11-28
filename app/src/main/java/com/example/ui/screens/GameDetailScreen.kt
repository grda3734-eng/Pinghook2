package com.example.ui.screens

import android.Manifest
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.GameEntity
import com.example.data.local.RelayProfileEntity
import com.example.data.model.BuiltInDnsProfiles
import com.example.data.model.DnsBenchmarkResult
import com.example.data.model.DnsProtocol
import com.example.data.model.DnsServerProfile
import com.example.data.model.GameRegionCode
import com.example.data.model.NetworkMetrics
import com.example.data.model.RegionPingResult
import com.example.data.model.RelayType
import com.example.data.model.TunnelState
import com.example.permissions.PermissionHelper
import com.example.ui.components.AnimatedSegmentedSelector
import com.example.ui.components.AppIconImage
import com.example.ui.components.PermissionRationaleDialog
import com.example.ui.components.PingHookDialogContainer
import com.example.ui.components.SegmentedOption
import com.example.ui.components.SignalBarsIndicator
import com.example.ui.components.pingHookSwitchColors
import com.example.ui.theme.LocalPingHookColors
import kotlinx.coroutines.launch

private enum class PendingPermissionStep {
    NONE,
    NOTIFICATION,
    BATTERY,
    VPN
}

private enum class DnsDialogFilter {
    ALL,
    ANTI_SANCTION,
    GLOBAL
}

@Composable
fun GameDetailScreen(
    game: GameEntity?,
    liveMetrics: NetworkMetrics?,
    customDnsProfiles: List<DnsServerProfile>,
    regionPings: List<RegionPingResult> = emptyList(),
    isScanningRegions: Boolean = false,
    dnsRaceResults: List<DnsBenchmarkResult> = emptyList(),
    isRacingDns: Boolean = false,
    relayProfiles: List<RelayProfileEntity> = emptyList(),
    tunnelState: TunnelState,
    onTestPing: (GameEntity) -> Unit,
    onScanRegions: (String) -> Unit = {},
    onRaceDns: (GameEntity) -> Unit = {},
    onSelectDns: (GameEntity, String) -> Unit,
    onSelectProtocol: (GameEntity, DnsProtocol) -> Unit,
    onToggleIsolated: (GameEntity, Boolean) -> Unit,
    onToggleSplitDns: (GameEntity, Boolean) -> Unit = { _, _ -> },
    onSelectRelay: (GameEntity, Int?) -> Unit = { _, _ -> },
    onDeleteGame: (String) -> Unit,
    onStartTunnelConfirmed: (String) -> Unit,
    onStopTunnel: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalPingHookColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler(onBack = onBack)

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDnsSelectorDialog by remember { mutableStateOf(false) }
    var showRelaySelectorDialog by remember { mutableStateOf(false) }
    var pendingStep by remember { mutableStateOf(PendingPermissionStep.NONE) }

    val vpnDeniedMsg = stringResource(R.string.vpn_denied_message)

    fun proceedPermissionFlow() {
        val currentGame = game ?: return
        when {
            PermissionHelper.needsNotificationPermission(context) -> {
                pendingStep = PendingPermissionStep.NOTIFICATION
            }
            !PermissionHelper.isIgnoringBatteryOptimizations(context) -> {
                pendingStep = PendingPermissionStep.BATTERY
            }
            PermissionHelper.prepareVpnIntent(context) != null -> {
                pendingStep = PendingPermissionStep.VPN
            }
            else -> {
                pendingStep = PendingPermissionStep.NONE
                onStartTunnelConfirmed(currentGame.packageName)
            }
        }
    }

    val vpnLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            game?.let { onStartTunnelConfirmed(it.packageName) }
        } else {
            scope.launch { snackbarHostState.showSnackbar(vpnDeniedMsg) }
        }
    }

    val batteryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val vpnIntent = PermissionHelper.prepareVpnIntent(context)
        if (vpnIntent != null) {
            pendingStep = PendingPermissionStep.VPN
        } else {
            game?.let { onStartTunnelConfirmed(it.packageName) }
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        if (!PermissionHelper.isIgnoringBatteryOptimizations(context)) {
            pendingStep = PendingPermissionStep.BATTERY
        } else if (PermissionHelper.prepareVpnIntent(context) != null) {
            pendingStep = PendingPermissionStep.VPN
        } else {
            game?.let { onStartTunnelConfirmed(it.packageName) }
        }
    }

    LaunchedEffect(game?.packageName) {
        if (game != null && game.lastPingMs == null) {
            onTestPing(game)
        }
    }

    if (game == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = colors.ctaGreen)
        }
        return
    }

    val protocol = DnsProtocol.fromKey(game.protocol)
    val allDnsProfiles = remember(customDnsProfiles) {
        BuiltInDnsProfiles.presets + customDnsProfiles
    }
    val selectedDns = remember(game.dnsPresetId, allDnsProfiles) {
        BuiltInDnsProfiles.findById(game.dnsPresetId, customDnsProfiles)
    }

    val effectivePing = liveMetrics?.pingMs ?: game.lastPingMs
    val effectiveJitter = liveMetrics?.jitterMs ?: game.lastJitterMs
    val effectiveLoss = liveMetrics?.packetLossPercent ?: game.lastPacketLossPercent
    val isTesting = liveMetrics?.isTesting == true
    val signalBars = liveMetrics?.signalBars ?: when (effectivePing) {
        null -> 0
        in 0..55 -> 4
        in 56..95 -> 3
        in 96..150 -> 2
        else -> 1
    }

    val isActiveForThisGame = (tunnelState as? TunnelState.Connected)?.packageName == game.packageName

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Surface(
                color = colors.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isActiveForThisGame) {
                            OutlinedButton(
                                onClick = onStopTunnel,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, colors.error.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("disconnect_tunnel_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.tunnel_running_stop),
                                    color = colors.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Button(
                            onClick = { proceedPermissionFlow() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.ctaGreen,
                                contentColor = colors.onAccent
                            ),
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("start_tunnel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.start_tunnel_and_launch),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                    )
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = colors.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    AppIconImage(
                        packageName = game.packageName,
                        appName = game.appName,
                        size = 44.dp,
                        cornerRadius = 10.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = game.appName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = game.packageName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_game_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_cd),
                            tint = colors.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Card 1: Network Performance
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.border.copy(alpha = 0.85f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.section_network_performance),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.network_performance_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isTesting) { onTestPing(game) }
                                    .testTag("test_ping_button"),
                                shape = CircleShape,
                                color = colors.surfaceElevated,
                                border = BorderStroke(1.dp, colors.border.copy(alpha = 0.85f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isTesting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.accent
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isTesting) {
                                            stringResource(R.string.testing_ping)
                                        } else {
                                            stringResource(R.string.test_ping)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accent
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = colors.border.copy(alpha = 0.65f))
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Ping Column
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(R.string.metric_ping),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.height(32.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Text(
                                        text = effectivePing?.toString() ?: "--",
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (effectivePing != null && effectivePing <= 90) {
                                            colors.ctaGreen
                                        } else if (effectivePing != null) {
                                            colors.warning
                                        } else {
                                            colors.textSecondary
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(R.string.ms_unit),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.ctaGreen,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                SignalBarsIndicator(bars = signalBars)
                            }

                            VerticalDivider(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .height(52.dp),
                                color = colors.border.copy(alpha = 0.65f)
                            )

                            // Jitter Column
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(R.string.metric_jitter),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.height(32.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Text(
                                        text = effectiveJitter?.toString() ?: "--",
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(R.string.ms_unit),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(22.dp))
                            }

                            VerticalDivider(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .height(52.dp),
                                color = colors.border.copy(alpha = 0.65f)
                            )

                            // Loss Column
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(R.string.metric_loss),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier.height(32.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Text(
                                        text = effectiveLoss?.let { "$it%" } ?: "--%",
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if ((effectiveLoss ?: 0) > 10) colors.error else colors.textPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(22.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = colors.border.copy(alpha = 0.65f))
                        Spacer(modifier = Modifier.height(14.dp))

                        // Region Ping Radar Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.region_radar_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isScanningRegions) {
                                        onScanRegions(game.packageName)
                                    }
                                    .testTag("scan_regions_button"),
                                shape = CircleShape,
                                color = colors.surfaceElevated,
                                border = BorderStroke(1.dp, colors.border.copy(alpha = 0.85f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isScanningRegions) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.ctaGreen
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = if (isScanningRegions) {
                                            stringResource(R.string.region_radar_scanning)
                                        } else {
                                            stringResource(R.string.region_radar_scan)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.ctaGreen
                                    )
                                }
                            }
                        }

                        if (regionPings.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                regionPings.forEach { entry ->
                                    RegionPingRow(result = entry)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Card 2: DNS & Encryption Profile
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.border.copy(alpha = 0.85f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.section_dns_profile),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // DNS Server Selector Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showDnsSelectorDialog = true }
                                .padding(vertical = 8.dp)
                                .testTag("dns_selector_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Dns,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.dns_server),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = selectedDns.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.textSecondary
                            )
                        }

                        HorizontalDivider(
                            color = colors.border.copy(alpha = 0.65f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        // Protocol Toggle (DoH / DoT)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.protocol_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            AnimatedSegmentedSelector(
                                options = DnsProtocol.entries.map { option ->
                                    SegmentedOption(
                                        value = option,
                                        label = option.label,
                                        testTag = "protocol_${option.label}"
                                    )
                                },
                                selected = protocol,
                                onSelect = { onSelectProtocol(game, it) },
                                modifier = Modifier.width(136.dp),
                                height = 34.dp,
                                textStyle = MaterialTheme.typography.labelMedium
                            )
                        }

                        HorizontalDivider(
                            color = colors.border.copy(alpha = 0.65f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        // Isolated App Tunnel Switch
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.isolated_app_tunnel),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (game.isolatedTunnel) {
                                            stringResource(R.string.isolated_app_tunnel_desc, game.appName)
                                        } else {
                                            stringResource(R.string.global_app_tunnel_desc)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = game.isolatedTunnel,
                                onCheckedChange = { onToggleIsolated(game, it) },
                                modifier = Modifier.testTag("isolated_tunnel_switch"),
                                colors = pingHookSwitchColors()
                            )
                        }

                        HorizontalDivider(
                            color = colors.border.copy(alpha = 0.65f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        // Smart Split-DNS Switch
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.AltRoute,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.smart_split_dns),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.smart_split_dns_desc),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = game.splitDnsEnabled,
                                onCheckedChange = { onToggleSplitDns(game, it) },
                                modifier = Modifier.testTag("split_dns_switch"),
                                colors = pingHookSwitchColors()
                            )
                        }

                        HorizontalDivider(
                            color = colors.border.copy(alpha = 0.65f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        // Gaming Relay (SOCKS5 / WG) Selector Row
                        val activeRelay = remember(game.relayProfileId, relayProfiles) {
                            relayProfiles.firstOrNull { it.id == game.relayProfileId }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showRelaySelectorDialog = true }
                                .padding(vertical = 8.dp)
                                .testTag("relay_selector_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Router,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.game_relay_label),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = activeRelay?.let {
                                            val pingInfo = it.lastPingMs?.let { ms -> " • $ms ms" } ?: ""
                                            stringResource(R.string.relay_engine_active_desc, "${it.name}$pingInfo")
                                        } ?: stringResource(R.string.relay_direct_only),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (activeRelay != null) colors.ctaGreen else colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = stringResource(R.string.remove_game_title),
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.remove_game_message, game.appName),
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteGame(game.packageName)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.error,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    )
                ) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel), color = colors.textSecondary)
                }
            }
        )
    }

    if (showDnsSelectorDialog) {
        var dnsFilter by remember { mutableStateOf(DnsDialogFilter.ALL) }
        val benchmarkById = remember(dnsRaceResults) {
            dnsRaceResults.associateBy { it.profile.id }
        }
        val filteredProfiles = remember(allDnsProfiles, dnsFilter) {
            when (dnsFilter) {
                DnsDialogFilter.ALL -> allDnsProfiles
                DnsDialogFilter.ANTI_SANCTION -> allDnsProfiles.filter {
                    it.isAntiSanction || it.isCustom
                }
                DnsDialogFilter.GLOBAL -> allDnsProfiles.filter {
                    !it.isAntiSanction || it.isCustom
                }
            }
        }
        val sortedProfiles = remember(filteredProfiles, benchmarkById) {
            if (benchmarkById.isEmpty()) {
                filteredProfiles
            } else {
                filteredProfiles.sortedWith(
                    compareBy<DnsServerProfile>(
                        { it.id != BuiltInDnsProfiles.AUTO_FASTEST_ID },
                        { !(benchmarkById[it.id]?.unblocked ?: false) },
                        { benchmarkById[it.id]?.latencyMs ?: Int.MAX_VALUE }
                    )
                )
            }
        }

        val verifiedCount = remember(allDnsProfiles) {
            allDnsProfiles.count { it.id != BuiltInDnsProfiles.AUTO_FASTEST_ID }
        }

        PingHookDialogContainer(
            title = stringResource(R.string.select_dns_title),
            subtitle = stringResource(R.string.dns_count_subtitle, verifiedCount),
            onDismiss = { showDnsSelectorDialog = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onRaceDns(game) },
                    enabled = !isRacingDns,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.ctaGreen.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("race_dns_button")
                ) {
                    if (isRacingDns) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.ctaGreen
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.racing_dns),
                            color = colors.ctaGreen,
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = colors.ctaGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.race_dns_button),
                            color = colors.ctaGreen,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                AnimatedSegmentedSelector(
                    options = listOf(
                        SegmentedOption(
                            value = DnsDialogFilter.ALL,
                            label = stringResource(R.string.dns_filter_all),
                            testTag = "dns_filter_all"
                        ),
                        SegmentedOption(
                            value = DnsDialogFilter.ANTI_SANCTION,
                            label = stringResource(R.string.dns_filter_anti_sanction),
                            testTag = "dns_filter_anti_sanction"
                        ),
                        SegmentedOption(
                            value = DnsDialogFilter.GLOBAL,
                            label = stringResource(R.string.dns_filter_global),
                            testTag = "dns_filter_global"
                        )
                    ),
                    selected = dnsFilter,
                    onSelect = { dnsFilter = it },
                    modifier = Modifier.fillMaxWidth(),
                    pillColor = colors.ctaGreen,
                    height = 32.dp
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 360.dp)
                ) {
                    items(sortedProfiles, key = { it.id }) { profile ->
                        val isSelected = profile.id == game.dnsPresetId
                        val bench = benchmarkById[profile.id]
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectDns(game, profile.id)
                                    showDnsSelectorDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) colors.badgeBg else colors.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) colors.ctaGreen else colors.border.copy(alpha = 0.75f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = profile.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (profile.isAntiSanction && profile.id != BuiltInDnsProfiles.AUTO_FASTEST_ID) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = colors.ctaGreen.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.anti_sanction_tag),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.ctaGreen,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (profile.isCustom) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = colors.accent.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.custom_dns_tag),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.accent,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = profile.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (bench != null) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (bench.unblocked) {
                                                    colors.ctaGreen.copy(alpha = 0.16f)
                                                } else {
                                                    colors.warning.copy(alpha = 0.16f)
                                                }
                                            ) {
                                                Text(
                                                    text = if (bench.unblocked) {
                                                        stringResource(R.string.dns_unblocked)
                                                    } else {
                                                        stringResource(R.string.dns_blocked)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (bench.unblocked) colors.ctaGreen else colors.warning,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (bench.latencyMs != null) {
                                                Text(
                                                    text = "${bench.latencyMs} ${stringResource(R.string.ms_unit)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.ctaGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRelaySelectorDialog) {
        PingHookDialogContainer(
            title = stringResource(R.string.game_relay_label),
            onDismiss = { showRelaySelectorDialog = false }
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 300.dp)
            ) {
                item(key = "direct") {
                    val isDirect = game.relayProfileId == null
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectRelay(game, null)
                                showRelaySelectorDialog = false
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDirect) colors.badgeBg else colors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isDirect) colors.ctaGreen else colors.border.copy(alpha = 0.75f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.relay_direct_only),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (isDirect) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.ctaGreen
                                )
                            }
                        }
                    }
                }
                items(relayProfiles, key = { it.id }) { relay ->
                    val isSelected = game.relayProfileId == relay.id
                    val relayType = RelayType.fromKey(relay.type)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectRelay(game, relay.id)
                                showRelaySelectorDialog = false
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) colors.badgeBg else colors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.ctaGreen else colors.border.copy(alpha = 0.75f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = relay.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val latencyTxt = relay.lastPingMs?.let { " • $it ms" } ?: ""
                                Text(
                                    text = "${relayType.label} • ${relay.host}:${relay.port}$latencyTxt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.ctaGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (pendingStep) {
        PendingPermissionStep.NOTIFICATION -> {
            PermissionRationaleDialog(
                title = stringResource(R.string.perm_notif_title),
                description = stringResource(R.string.perm_notif_desc),
                skipLabel = stringResource(R.string.skip_for_now),
                onAllow = {
                    pendingStep = PendingPermissionStep.NONE
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                onDismiss = {
                    pendingStep = PendingPermissionStep.NONE
                    if (!PermissionHelper.isIgnoringBatteryOptimizations(context)) {
                        pendingStep = PendingPermissionStep.BATTERY
                    } else if (PermissionHelper.prepareVpnIntent(context) != null) {
                        pendingStep = PendingPermissionStep.VPN
                    } else {
                        onStartTunnelConfirmed(game.packageName)
                    }
                }
            )
        }
        PendingPermissionStep.BATTERY -> {
            PermissionRationaleDialog(
                title = stringResource(R.string.perm_battery_title),
                description = stringResource(R.string.perm_battery_desc),
                skipLabel = stringResource(R.string.skip_for_now),
                onAllow = {
                    pendingStep = PendingPermissionStep.NONE
                    try {
                        batteryLauncher.launch(PermissionHelper.buildBatteryOptimizationIntent(context))
                    } catch (_: Exception) {
                        if (PermissionHelper.prepareVpnIntent(context) != null) {
                            pendingStep = PendingPermissionStep.VPN
                        } else {
                            onStartTunnelConfirmed(game.packageName)
                        }
                    }
                },
                onDismiss = {
                    pendingStep = PendingPermissionStep.NONE
                    if (PermissionHelper.prepareVpnIntent(context) != null) {
                        pendingStep = PendingPermissionStep.VPN
                    } else {
                        onStartTunnelConfirmed(game.packageName)
                    }
                }
            )
        }
        PendingPermissionStep.VPN -> {
            PermissionRationaleDialog(
                title = stringResource(R.string.perm_vpn_title),
                description = stringResource(R.string.perm_vpn_desc),
                onAllow = {
                    pendingStep = PendingPermissionStep.NONE
                    val intent = PermissionHelper.prepareVpnIntent(context)
                    if (intent != null) {
                        try {
                            vpnLauncher.launch(intent)
                        } catch (_: Exception) {
                            scope.launch { snackbarHostState.showSnackbar(vpnDeniedMsg) }
                        }
                    } else {
                        onStartTunnelConfirmed(game.packageName)
                    }
                },
                onDismiss = {
                    pendingStep = PendingPermissionStep.NONE
                }
            )
        }
        PendingPermissionStep.NONE -> Unit
    }
}

@Composable
private fun RegionPingRow(result: RegionPingResult) {
    val colors = LocalPingHookColors.current
    val regionName = when (result.region) {
        GameRegionCode.ME_DUBAI -> stringResource(R.string.region_me_dubai)
        GameRegionCode.ME_BAHRAIN -> stringResource(R.string.region_me_bahrain)
        GameRegionCode.TR_ISTANBUL -> stringResource(R.string.region_tr_istanbul)
        GameRegionCode.EU_FRANKFURT -> stringResource(R.string.region_eu_frankfurt)
        GameRegionCode.ASIA_SINGAPORE -> stringResource(R.string.region_asia_singapore)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (result.isBest) colors.badgeBg else colors.surfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (result.isBest) colors.ctaGreen.copy(alpha = 0.55f) else colors.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("region_row_${result.region.name}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = regionName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (result.isBest) FontWeight.SemiBold else FontWeight.Normal,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (result.isBest) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = colors.ctaGreen.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = stringResource(R.string.region_best_tag),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.ctaGreen,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (result.pingMs != null) {
                    val jitter = result.jitterMs?.let { " (±$it)" } ?: ""
                    "${result.pingMs} ${stringResource(R.string.ms_unit)}$jitter"
                } else {
                    "-- ${stringResource(R.string.ms_unit)}"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = when {
                    result.pingMs == null -> colors.textSecondary
                    result.pingMs <= 90 -> colors.ctaGreen
                    else -> colors.warning
                }
            )
        }
    }
}
