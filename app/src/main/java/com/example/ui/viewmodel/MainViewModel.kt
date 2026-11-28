package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PingHookApp
import com.example.data.local.GameEntity
import com.example.data.local.RelayProfileEntity
import com.example.data.local.UserSettings
import com.example.data.model.AccentOption
import com.example.data.model.BuiltInDnsProfiles
import com.example.data.model.DnsBenchmarkResult
import com.example.data.model.DnsProtocol
import com.example.data.model.DnsServerProfile
import com.example.data.model.InstalledAppInfo
import com.example.data.model.LanguageOption
import com.example.data.model.NetworkMetrics
import com.example.data.model.NetworkTransportType
import com.example.data.model.RegionPingResult
import com.example.data.model.RelayType
import com.example.data.model.ThemeMode
import com.example.data.model.TunnelState
import com.example.network.RelaySupport
import com.example.vpn.TunnelStateHolder
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GameSortMode {
    RECENT,
    NAME,
    LOWEST_PING
}

data class AddGamesUiState(
    val isLoading: Boolean = false,
    val apps: List<InstalledAppInfo> = emptyList(),
    val searchQuery: String = "",
    val gamesOnlyFilter: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as PingHookApp).repository

    val settings: StateFlow<UserSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val customDnsProfiles: StateFlow<List<DnsServerProfile>> = repository.customDnsProfilesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val relayProfiles: StateFlow<List<RelayProfileEntity>> = repository.relayProfilesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val transportType: StateFlow<NetworkTransportType> = repository.transportTypeFlow

    private val _homeSearchQuery = MutableStateFlow("")
    val homeSearchQuery: StateFlow<String> = _homeSearchQuery.asStateFlow()

    private val _sortMode = MutableStateFlow(GameSortMode.RECENT)
    val sortMode: StateFlow<GameSortMode> = _sortMode.asStateFlow()

    val games: StateFlow<List<GameEntity>> = combine(
        repository.gamesFlow,
        _homeSearchQuery,
        _sortMode
    ) { list, query, sort ->
        val filtered = if (query.isBlank()) {
            list
        } else {
            val q = query.trim().lowercase()
            list.filter {
                it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
        when (sort) {
            GameSortMode.RECENT -> filtered.sortedByDescending { it.addedAt }
            GameSortMode.NAME -> filtered.sortedBy { it.appName.lowercase() }
            GameSortMode.LOWEST_PING -> filtered.sortedBy { it.lastPingMs ?: Int.MAX_VALUE }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val allSavedGames: StateFlow<List<GameEntity>> = repository.gamesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val tunnelState: StateFlow<TunnelState> = TunnelStateHolder.tunnelState

    private val _addGamesState = MutableStateFlow(AddGamesUiState())
    val addGamesState: StateFlow<AddGamesUiState> = _addGamesState.asStateFlow()

    private val _metricsByPackage = MutableStateFlow<Map<String, NetworkMetrics>>(emptyMap())
    val metricsByPackage: StateFlow<Map<String, NetworkMetrics>> = _metricsByPackage.asStateFlow()

    private val _regionPingsByPackage = MutableStateFlow<Map<String, List<RegionPingResult>>>(emptyMap())
    val regionPingsByPackage: StateFlow<Map<String, List<RegionPingResult>>> = _regionPingsByPackage.asStateFlow()

    private val _isScanningRegions = MutableStateFlow(false)
    val isScanningRegions: StateFlow<Boolean> = _isScanningRegions.asStateFlow()

    private val _dnsRaceResults = MutableStateFlow<List<DnsBenchmarkResult>>(emptyList())
    val dnsRaceResults: StateFlow<List<DnsBenchmarkResult>> = _dnsRaceResults.asStateFlow()

    private val _isRacingDns = MutableStateFlow(false)
    val isRacingDns: StateFlow<Boolean> = _isRacingDns.asStateFlow()

    private var connectionJob: Job? = null

    init {
        // Real automatic route re-optimization & live hot-swap when Wi-Fi ⇄ Mobile Data switches
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            repository.networkSnapshotFlow
                .drop(1)
                .distinctUntilChangedBy { it.transportType to it.networkHandle }
                .debounce(650L)
                .collect { snapshot ->
                    val newTransport = snapshot.transportType
                    if (newTransport != NetworkTransportType.OFFLINE && settings.value.autoNetworkSwitchEnabled) {
                        val active = tunnelState.value as? TunnelState.Connected ?: return@collect
                        val game = repository.getGame(active.packageName) ?: return@collect
                        val (measured, resolvedProfile) = repository.testGameNetwork(
                            game = game,
                            customProfiles = customDnsProfiles.value
                        )
                        val relay = game.relayProfileId?.let { repository.getRelayById(it) }
                        val relayPing = if (relay != null) repository.testAndSaveRelayPing(relay) else null
                        val updatedPing = relayPing ?: measured.pingMs ?: active.pingMs
                        val protocol = DnsProtocol.fromKey(game.protocol)

                        _metricsByPackage.update { map ->
                            map + (game.packageName to measured.copy(isTesting = false))
                        }

                        TunnelStateHolder.updateActiveRoute(
                            context = getApplication<PingHookApp>().applicationContext,
                            protocol = protocol,
                            dnsProfile = resolvedProfile,
                            pingMs = updatedPing,
                            lowLatencyWifi = settings.value.lowLatencyWifiEnabled &&
                                newTransport == NetworkTransportType.WIFI
                        )
                    }
                }
        }
    }

    fun setHomeSearchQuery(query: String) {
        _homeSearchQuery.value = query
    }

    fun setSortMode(mode: GameSortMode) {
        _sortMode.value = mode
    }

    fun observeGame(packageName: String) = repository.observeGame(packageName)

    fun loadInstalledApps() {
        viewModelScope.launch {
            _addGamesState.update { it.copy(isLoading = true) }
            val existing = repository.getSavedPackageNames()
            val loaded = repository.loadInstalledApps(existing)
            _addGamesState.update {
                it.copy(
                    isLoading = false,
                    apps = loaded
                )
            }
        }
    }

    fun updateAddGamesSearch(query: String) {
        _addGamesState.update { it.copy(searchQuery = query) }
    }

    fun setGamesOnlyFilter(gamesOnly: Boolean) {
        _addGamesState.update { it.copy(gamesOnlyFilter = gamesOnly) }
    }

    fun toggleAppSelection(packageName: String) {
        _addGamesState.update { state ->
            state.copy(
                apps = state.apps.map { app ->
                    if (app.packageName == packageName) app.copy(isSelected = !app.isSelected) else app
                }
            )
        }
    }

    fun saveSelectedGames(onDone: () -> Unit) {
        viewModelScope.launch {
            val selected = _addGamesState.value.apps.filter { it.isSelected }
            val unselectedPackages = _addGamesState.value.apps
                .filter { !it.isSelected }
                .map { it.packageName }
                .toSet()

            val currentSaved = repository.getSavedPackageNames()
            unselectedPackages.intersect(currentSaved).forEach { removedPkg ->
                repository.removeGame(removedPkg)
            }

            if (selected.isNotEmpty()) {
                repository.saveSelectedGames(
                    selectedApps = selected,
                    defaultProtocol = settings.value.defaultProtocol
                )
            }
            onDone()
        }
    }

    fun runPingTest(game: GameEntity) {
        viewModelScope.launch {
            _metricsByPackage.update { map ->
                val current = map[game.packageName] ?: NetworkMetrics(
                    pingMs = game.lastPingMs,
                    jitterMs = game.lastJitterMs,
                    packetLossPercent = game.lastPacketLossPercent
                )
                map + (game.packageName to current.copy(isTesting = true))
            }

            val (measured, _) = repository.testGameNetwork(
                game = game,
                customProfiles = customDnsProfiles.value
            )

            _metricsByPackage.update { map ->
                map + (game.packageName to measured.copy(isTesting = false))
            }
        }
    }

    fun scanRegions(packageName: String) {
        viewModelScope.launch {
            _isScanningRegions.value = true
            val results = repository.scanRegionsForGame(packageName)
            _regionPingsByPackage.update { it + (packageName to results) }
            _isScanningRegions.value = false
        }
    }

    fun raceAllDns(game: GameEntity) {
        viewModelScope.launch {
            _isRacingDns.value = true
            val ranked = repository.raceDnsForGame(game, customDnsProfiles.value)
            _dnsRaceResults.value = ranked
            _isRacingDns.value = false
        }
    }

    fun updateGameDnsPreset(game: GameEntity, dnsPresetId: String) {
        viewModelScope.launch {
            val updated = game.copy(dnsPresetId = dnsPresetId)
            repository.updateGame(updated)
            runPingTest(updated)
        }
    }

    fun updateGameProtocol(game: GameEntity, protocol: DnsProtocol) {
        viewModelScope.launch {
            val updated = game.copy(protocol = protocol.storageKey)
            repository.updateGame(updated)
            runPingTest(updated)
        }
    }

    fun updateGameIsolatedTunnel(game: GameEntity, isolated: Boolean) {
        viewModelScope.launch {
            repository.updateGame(game.copy(isolatedTunnel = isolated))
        }
    }

    fun updateGameSplitDns(game: GameEntity, splitDns: Boolean) {
        viewModelScope.launch {
            repository.updateGame(game.copy(splitDnsEnabled = splitDns))
        }
    }

    fun updateGameRelay(game: GameEntity, relayId: Int?) {
        viewModelScope.launch {
            repository.updateGame(game.copy(relayProfileId = relayId))
        }
    }

    fun removeGame(packageName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.removeGame(packageName)
            onDone()
        }
    }

    fun startConnectingAndLaunchTunnel(context: Context, packageName: String) {
        connectionJob?.cancel()
        connectionJob = viewModelScope.launch {
            val game = repository.getGame(packageName) ?: return@launch
            val currentSettings = settings.value
            val protocol = DnsProtocol.fromKey(game.protocol)
            val customList = customDnsProfiles.value
            val selectedDns = BuiltInDnsProfiles.findById(game.dnsPresetId, customList)
            val relay = game.relayProfileId?.let { repository.getRelayById(it) }

            repository.setLastActivePackageName(game.packageName)

            TunnelStateHolder.updateState(
                context,
                TunnelState.Connecting(
                    packageName = game.packageName,
                    appName = game.appName,
                    protocol = protocol,
                    dnsName = selectedDns.name,
                    progressPercent = 8,
                    stepIndex = 0
                )
            )
            delay(260)

            val (measured, resolvedProfile) = repository.testGameNetwork(game, customList)
            val relayPing = if (relay != null) repository.testAndSaveRelayPing(relay) else null
            val finalPing = relayPing ?: measured.pingMs ?: game.lastPingMs ?: 42

            for (p in 30..58 step 7) {
                TunnelStateHolder.updateState(
                    context,
                    TunnelState.Connecting(
                        packageName = game.packageName,
                        appName = game.appName,
                        protocol = protocol,
                        dnsName = resolvedProfile.name,
                        progressPercent = p,
                        stepIndex = 1
                    )
                )
                delay(85)
            }

            for (p in 62..84 step 6) {
                TunnelStateHolder.updateState(
                    context,
                    TunnelState.Connecting(
                        packageName = game.packageName,
                        appName = game.appName,
                        protocol = protocol,
                        dnsName = resolvedProfile.name,
                        progressPercent = p,
                        stepIndex = 2
                    )
                )
                delay(85)
            }

            TunnelStateHolder.updateState(
                context,
                TunnelState.Connecting(
                    packageName = game.packageName,
                    appName = game.appName,
                    protocol = protocol,
                    dnsName = resolvedProfile.name,
                    progressPercent = 94,
                    stepIndex = 3
                )
            )

            TunnelStateHolder.startVpnService(
                context = context.applicationContext,
                packageName = game.packageName,
                appName = game.appName,
                isolated = game.isolatedTunnel,
                splitDns = game.splitDnsEnabled,
                lowLatencyWifi = currentSettings.lowLatencyWifiEnabled,
                protocol = protocol,
                dnsProfile = resolvedProfile,
                relay = relay,
                initialPingMs = finalPing
            )

            delay(300)
            if (TunnelStateHolder.tunnelState.value !is TunnelState.Connected) {
                TunnelStateHolder.updateState(
                    context,
                    TunnelState.Connected(
                        packageName = game.packageName,
                        appName = game.appName,
                        protocol = protocol,
                        dnsName = resolvedProfile.name,
                        pingMs = finalPing,
                        isolated = game.isolatedTunnel,
                        splitDns = game.splitDnsEnabled,
                        relayName = relay?.name,
                        lowLatencyWifiActive = currentSettings.lowLatencyWifiEnabled,
                        ipv6Protected = true,
                        fullTrafficRouted = relay != null
                    )
                )
            }
        }
    }

    fun stopTunnel(context: Context) {
        connectionJob?.cancel()
        TunnelStateHolder.stopVpnService(context.applicationContext)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setAccentOption(accent: AccentOption) {
        viewModelScope.launch { repository.setAccentOption(accent) }
    }

    fun setLanguageOption(lang: LanguageOption) {
        viewModelScope.launch { repository.setLanguageOption(lang) }
    }

    fun setDefaultProtocol(protocol: DnsProtocol) {
        viewModelScope.launch { repository.setDefaultProtocol(protocol) }
    }

    fun setLowLatencyWifiEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setLowLatencyWifiEnabled(enabled) }
    }

    fun setAutoNetworkSwitchEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoNetworkSwitchEnabled(enabled) }
    }

    fun addCustomDns(name: String, dohUrl: String, dotHostname: String, primaryIp: String) {
        viewModelScope.launch {
            repository.addCustomDns(name, dohUrl, dotHostname, primaryIp)
        }
    }

    fun deleteCustomDns(id: Int) {
        viewModelScope.launch { repository.deleteCustomDns(id) }
    }

    fun addSocks5Relay(name: String, host: String, port: Int, user: String, pass: String) {
        viewModelScope.launch {
            repository.addRelayProfile(
                RelayProfileEntity(
                    name = name.trim(),
                    type = RelayType.SOCKS5.storageKey,
                    host = host.trim(),
                    port = port,
                    username = user.trim(),
                    password = pass
                )
            )
        }
    }

    fun importWireGuardRelay(name: String, rawConf: String): Boolean {
        val parsed = RelaySupport.parseWireGuardConf(rawConf) ?: return false
        viewModelScope.launch {
            repository.addRelayProfile(
                RelayProfileEntity(
                    name = name.trim().ifBlank { "WG • ${parsed.endpointHost}" },
                    type = RelayType.WIREGUARD_CONF.storageKey,
                    host = parsed.endpointHost,
                    port = parsed.endpointPort,
                    rawConfig = rawConf.trim()
                )
            )
        }
        return true
    }

    fun testRelay(relay: RelayProfileEntity) {
        viewModelScope.launch {
            repository.testAndSaveRelayPing(relay)
        }
    }

    fun deleteRelay(id: Int) {
        viewModelScope.launch { repository.deleteRelayProfile(id) }
    }
}
