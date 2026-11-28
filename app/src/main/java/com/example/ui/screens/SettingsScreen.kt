package com.example.ui.screens

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.RelayProfileEntity
import com.example.data.local.UserSettings
import com.example.data.model.AccentOption
import com.example.data.model.DnsProtocol
import com.example.data.model.DnsServerProfile
import com.example.data.model.LanguageOption
import com.example.data.model.ThemeMode
import com.example.permissions.PermissionHelper
import com.example.ui.components.AnimatedSegmentedSelector
import com.example.ui.components.PermissionRationaleDialog
import com.example.ui.components.PingHookDialogContainer
import com.example.ui.components.PingHookFormField
import com.example.ui.components.RelayManagerDialog
import com.example.ui.components.SegmentedOption
import com.example.ui.components.pingHookSwitchColors
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleLight
import com.example.ui.theme.LocalPingHookColors
import com.example.ui.theme.NeonMintGreen
import com.example.ui.theme.NeonMintGreenLight
import com.example.ui.theme.NeonTealCyan
import com.example.ui.theme.NeonTealCyanLight
import com.example.vpn.PingHookTileService
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: UserSettings,
    customDnsProfiles: List<DnsServerProfile>,
    relayProfiles: List<RelayProfileEntity> = emptyList(),
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentOptionChange: (AccentOption) -> Unit,
    onLanguageOptionChange: (LanguageOption) -> Unit,
    onDefaultProtocolChange: (DnsProtocol) -> Unit,
    onToggleLowLatencyWifi: (Boolean) -> Unit = {},
    onToggleAutoNetworkSwitch: (Boolean) -> Unit = {},
    onAddCustomDns: (name: String, dohUrl: String, dotHost: String, ip: String) -> Unit,
    onDeleteCustomDns: (Int) -> Unit,
    onAddSocks5Relay: (name: String, host: String, port: Int, user: String, pass: String) -> Unit = { _, _, _, _, _ -> },
    onImportWireGuardRelay: (name: String, rawConf: String) -> Boolean = { _, _ -> false },
    onTestRelay: (RelayProfileEntity) -> Unit = {},
    onDeleteRelay: (Int) -> Unit = {},
    onAboutClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalPingHookColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var isBatteryUnrestricted by remember {
        mutableStateOf(PermissionHelper.isIgnoringBatteryOptimizations(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isBatteryUnrestricted = PermissionHelper.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val batteryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isBatteryUnrestricted = PermissionHelper.isIgnoringBatteryOptimizations(context)
    }

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showCustomDnsDialog by remember { mutableStateOf(false) }
    var showRelayDialog by remember { mutableStateOf(false) }
    var showBatteryDialog by remember { mutableStateOf(false) }
    var showQuickTileManualDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val tileAddedMsg = stringResource(R.string.quick_tile_added)
    val tileAlreadyMsg = stringResource(R.string.quick_tile_already)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = colors.ctaGreen,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Section 1: Appearance & Language
            SettingsGroupCard(title = stringResource(R.string.section_appearance_language)) {
                val themeOptions = listOf(
                    SegmentedOption(
                        value = ThemeMode.DARK,
                        label = stringResource(R.string.theme_dark),
                        testTag = "theme_${ThemeMode.DARK.storageKey}"
                    ),
                    SegmentedOption(
                        value = ThemeMode.LIGHT,
                        label = stringResource(R.string.theme_light),
                        testTag = "theme_${ThemeMode.LIGHT.storageKey}"
                    ),
                    SegmentedOption(
                        value = ThemeMode.SYSTEM,
                        label = stringResource(R.string.theme_system),
                        testTag = "theme_${ThemeMode.SYSTEM.storageKey}"
                    )
                )

                // App Theme with animated sliding pill (adapts cleanly on compact screens)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .padding(vertical = 6.dp)
                ) {
                    val stackVertically = maxWidth < 285.dp
                    if (stackVertically) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.app_theme),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                            }
                            AnimatedSegmentedSelector(
                                options = themeOptions,
                                selected = settings.themeMode,
                                onSelect = onThemeModeChange,
                                modifier = Modifier.fillMaxWidth(),
                                height = 34.dp,
                                horizontalPadding = 6.dp
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.app_theme),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            AnimatedSegmentedSelector(
                                options = themeOptions,
                                selected = settings.themeMode,
                                onSelect = onThemeModeChange,
                                modifier = Modifier.width(176.dp),
                                height = 34.dp,
                                horizontalPadding = 4.dp
                            )
                        }
                    }
                }

                SettingsRowDivider()

                // Accent Color
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ColorLens,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.accent_color),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentSwatch(
                            swatchColor = if (colors.isDark) NeonTealCyan else NeonTealCyanLight,
                            selected = settings.accentOption == AccentOption.TEAL_CYAN,
                            onClick = { onAccentOptionChange(AccentOption.TEAL_CYAN) },
                            testTag = "accent_cyan"
                        )
                        AccentSwatch(
                            swatchColor = if (colors.isDark) NeonMintGreen else NeonMintGreenLight,
                            selected = settings.accentOption == AccentOption.NEON_GREEN,
                            onClick = { onAccentOptionChange(AccentOption.NEON_GREEN) },
                            testTag = "accent_green"
                        )
                        AccentSwatch(
                            swatchColor = if (colors.isDark) ElectricPurple else ElectricPurpleLight,
                            selected = settings.accentOption == AccentOption.ELECTRIC_PURPLE,
                            onClick = { onAccentOptionChange(AccentOption.ELECTRIC_PURPLE) },
                            testTag = "accent_purple"
                        )
                    }
                }

                SettingsRowDivider()

                // Language
                SettingsClickableRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.language_label),
                    trailingValue = if (settings.languageOption == LanguageOption.AUTO) {
                        stringResource(R.string.language_auto)
                    } else {
                        settings.languageOption.nativeLabel
                    },
                    onClick = { showLanguageDialog = true },
                    testTag = "settings_language_row"
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Section 2: Tunnel & Network
            SettingsGroupCard(title = stringResource(R.string.section_tunnel_network)) {
                // Default Encryption
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val next = if (settings.defaultProtocol == DnsProtocol.DOH) {
                                DnsProtocol.DOT
                            } else {
                                DnsProtocol.DOH
                            }
                            onDefaultProtocolChange(next)
                        }
                        .padding(vertical = 8.dp)
                        .testTag("settings_default_protocol_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.default_encryption),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = colors.badgeBg
                    ) {
                        Text(
                            text = if (settings.defaultProtocol == DnsProtocol.DOH) {
                                stringResource(R.string.doh_encrypted)
                            } else {
                                stringResource(R.string.dot_encrypted)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.badgeText,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }

                SettingsRowDivider()

                // Custom DNS Manager
                SettingsClickableRow(
                    icon = Icons.Rounded.Dns,
                    title = stringResource(R.string.custom_dns_manager),
                    trailingValue = if (customDnsProfiles.isEmpty()) {
                        stringResource(R.string.add_custom_dns)
                    } else {
                        stringResource(R.string.custom_dns_count, customDnsProfiles.size)
                    },
                    onClick = { showCustomDnsDialog = true },
                    testTag = "settings_custom_dns_row"
                )

                SettingsRowDivider()

                // Battery Optimization
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showBatteryDialog = true }
                        .padding(vertical = 8.dp)
                        .testTag("settings_battery_row"),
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
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.battery_optimization),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = if (isBatteryUnrestricted) colors.badgeBg else colors.warning.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (isBatteryUnrestricted) {
                                    stringResource(R.string.battery_unrestricted)
                                } else {
                                    stringResource(R.string.battery_optimized)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isBatteryUnrestricted) colors.badgeText else colors.warning,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.textSecondary
                        )
                    }
                }

                SettingsRowDivider()

                // Gaming Relay Manager
                SettingsClickableRow(
                    icon = Icons.Rounded.Router,
                    title = stringResource(R.string.relay_manager_title),
                    trailingValue = if (relayProfiles.isEmpty()) {
                        stringResource(R.string.relay_manager_subtitle)
                    } else {
                        stringResource(R.string.relay_count, relayProfiles.size)
                    },
                    onClick = { showRelayDialog = true },
                    testTag = "settings_relay_manager_row"
                )

                SettingsRowDivider()

                // Wi-Fi Low-Latency Lock
                SettingsSwitchRow(
                    icon = Icons.Rounded.Wifi,
                    title = stringResource(R.string.wifi_low_latency_title),
                    subtitle = stringResource(R.string.wifi_low_latency_desc),
                    checked = settings.lowLatencyWifiEnabled,
                    onCheckedChange = onToggleLowLatencyWifi,
                    testTag = "settings_low_latency_wifi_switch"
                )

                SettingsRowDivider()

                // Auto-Switch on Network Change
                SettingsSwitchRow(
                    icon = Icons.Rounded.SwapHoriz,
                    title = stringResource(R.string.auto_network_switch_title),
                    subtitle = stringResource(R.string.auto_network_switch_desc),
                    checked = settings.autoNetworkSwitchEnabled,
                    onCheckedChange = onToggleAutoNetworkSwitch,
                    testTag = "settings_auto_network_switch"
                )

                SettingsRowDivider()

                // Quick Settings Tile
                SettingsClickableRow(
                    icon = Icons.Rounded.DashboardCustomize,
                    title = stringResource(R.string.quick_tile_title),
                    trailingValue = stringResource(R.string.quick_tile_action),
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            try {
                                val statusBar = context.getSystemService(StatusBarManager::class.java)
                                if (statusBar != null) {
                                    statusBar.requestAddTileService(
                                        ComponentName(context, PingHookTileService::class.java),
                                        context.getString(R.string.app_name),
                                        AndroidIcon.createWithResource(context, R.drawable.ic_stat_pinghook),
                                        context.mainExecutor
                                    ) { result ->
                                        scope.launch {
                                            when (result) {
                                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                                                    snackbarHostState.showSnackbar(tileAddedMsg)
                                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                                                    snackbarHostState.showSnackbar(tileAlreadyMsg)
                                                else -> showQuickTileManualDialog = true
                                            }
                                        }
                                    }
                                } else {
                                    showQuickTileManualDialog = true
                                }
                            } catch (_: Exception) {
                                showQuickTileManualDialog = true
                            }
                        } else {
                            showQuickTileManualDialog = true
                        }
                    },
                    testTag = "settings_quick_tile_row"
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Section 3: About PingHook
            SettingsGroupCard(title = stringResource(R.string.section_about)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.version_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = stringResource(R.string.version_value),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                SettingsRowDivider()

                SettingsClickableRow(
                    icon = Icons.Rounded.PrivacyTip,
                    title = stringResource(R.string.privacy_policy),
                    trailingValue = "",
                    onClick = { showPrivacyDialog = true },
                    testTag = "settings_privacy_row"
                )

                SettingsRowDivider()

                SettingsClickableRow(
                    icon = Icons.Rounded.FavoriteBorder,
                    title = stringResource(R.string.about_us),
                    trailingValue = "",
                    onClick = onAboutClick,
                    testTag = "settings_about_row"
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }

    if (showLanguageDialog) {
        PingHookDialogContainer(
            title = stringResource(R.string.select_language_title),
            onDismiss = { showLanguageDialog = false }
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 340.dp)
            ) {
                items(LanguageOption.entries) { option ->
                    val isSelected = settings.languageOption == option
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onLanguageOptionChange(option)
                                showLanguageDialog = false
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) colors.badgeBg else colors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.ctaGreen else colors.border.copy(alpha = 0.75f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (option == LanguageOption.AUTO) {
                                    stringResource(R.string.language_auto)
                                } else {
                                    option.nativeLabel
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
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

    if (showCustomDnsDialog) {
        CustomDnsManagerDialog(
            customDnsProfiles = customDnsProfiles,
            onAdd = onAddCustomDns,
            onDelete = onDeleteCustomDns,
            onDismiss = { showCustomDnsDialog = false }
        )
    }

    if (showRelayDialog) {
        RelayManagerDialog(
            relayProfiles = relayProfiles,
            onAddSocks5Relay = onAddSocks5Relay,
            onImportWireGuardRelay = onImportWireGuardRelay,
            onTestRelay = onTestRelay,
            onDeleteRelay = onDeleteRelay,
            onDismiss = { showRelayDialog = false }
        )
    }

    if (showQuickTileManualDialog) {
        AlertDialog(
            onDismissRequest = { showQuickTileManualDialog = false },
            containerColor = colors.cardSurface,
            title = { Text(stringResource(R.string.quick_tile_title), color = colors.textPrimary) },
            text = { Text(stringResource(R.string.quick_tile_manual_hint), color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { showQuickTileManualDialog = false }) {
                    Text(stringResource(R.string.close), color = colors.ctaGreen)
                }
            }
        )
    }

    if (showBatteryDialog) {
        PermissionRationaleDialog(
            title = stringResource(R.string.perm_battery_title),
            description = stringResource(R.string.perm_battery_desc),
            onAllow = {
                showBatteryDialog = false
                try {
                    batteryLauncher.launch(PermissionHelper.buildBatteryOptimizationIntent(context))
                } catch (_: Exception) {
                }
            },
            onDismiss = { showBatteryDialog = false }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = colors.cardSurface,
            title = { Text(stringResource(R.string.privacy_policy), color = colors.textPrimary) },
            text = { Text(stringResource(R.string.privacy_policy_body), color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(stringResource(R.string.close), color = colors.ctaGreen)
                }
            }
        )
    }
}

@Composable
private fun SettingsRowDivider() {
    val colors = LocalPingHookColors.current
    HorizontalDivider(
        color = colors.border.copy(alpha = 0.65f),
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalPingHookColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.85f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun SettingsClickableRow(
    icon: ImageVector,
    title: String,
    trailingValue: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = LocalPingHookColors.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val trailingMaxWidth = if (maxWidth >= 420.dp) 230.dp else 148.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 46.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 8.dp)
                .testTag(testTag),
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
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (trailingValue.isNotBlank()) {
                    Text(
                        text = trailingValue,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = trailingMaxWidth)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = LocalPingHookColors.current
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
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = pingHookSwitchColors()
        )
    }
}

@Composable
private fun AccentSwatch(
    swatchColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = LocalPingHookColors.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(swatchColor)
            .border(
                width = if (selected) 2.5.dp else 0.dp,
                color = if (selected) colors.textPrimary else Color.Transparent,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = if (colors.isDark && swatchColor != ElectricPurple) Color(0xFF071A13) else Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun CustomDnsManagerDialog(
    customDnsProfiles: List<DnsServerProfile>,
    onAdd: (name: String, dohUrl: String, dotHost: String, ip: String) -> Unit,
    onDelete: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPingHookColors.current
    var name by remember { mutableStateOf("") }
    var dohUrl by remember { mutableStateOf("") }
    var dotHost by remember { mutableStateOf("") }
    var primaryIp by remember { mutableStateOf("") }

    PingHookDialogContainer(
        title = stringResource(R.string.custom_dns_dialog_title),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PingHookFormField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.dns_name_label),
                placeholder = stringResource(R.string.dns_name_hint),
                modifier = Modifier.fillMaxWidth()
            )
            PingHookFormField(
                value = dohUrl,
                onValueChange = { dohUrl = it },
                label = stringResource(R.string.dns_doh_label),
                placeholder = stringResource(R.string.dns_doh_hint),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                PingHookFormField(
                    value = dotHost,
                    onValueChange = { dotHost = it },
                    label = stringResource(R.string.dns_dot_label),
                    placeholder = stringResource(R.string.dns_dot_hint),
                    modifier = Modifier.weight(1.3f)
                )
                PingHookFormField(
                    value = primaryIp,
                    onValueChange = { primaryIp = it },
                    label = stringResource(R.string.dns_ip_label),
                    placeholder = stringResource(R.string.dns_ip_hint),
                    modifier = Modifier.weight(1f)
                )
            }

            val canAddDns = name.isNotBlank() &&
                (dohUrl.isNotBlank() || dotHost.isNotBlank() || primaryIp.isNotBlank())
            Button(
                onClick = {
                    if (canAddDns) {
                        onAdd(name, dohUrl, dotHost, primaryIp)
                        name = ""
                        dohUrl = ""
                        dotHost = ""
                        primaryIp = ""
                    }
                },
                enabled = canAddDns,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.ctaGreen,
                    contentColor = colors.onAccent,
                    disabledContainerColor = colors.surfaceElevated,
                    disabledContentColor = colors.textSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text(
                    text = stringResource(R.string.add_dns_button),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            HorizontalDivider(
                color = colors.border.copy(alpha = 0.65f),
                modifier = Modifier.padding(vertical = 2.dp)
            )

            if (customDnsProfiles.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_custom_dns),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    customDnsProfiles.forEach { profile ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.border.copy(alpha = 0.75f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = profile.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { profile.customEntityId?.let(onDelete) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.delete_cd),
                                        tint = colors.error,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
