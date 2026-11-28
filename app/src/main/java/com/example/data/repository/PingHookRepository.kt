package com.example.data.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.local.CustomDnsDao
import com.example.data.local.CustomDnsEntity
import com.example.data.local.GameDao
import com.example.data.local.GameEntity
import com.example.data.local.RelayProfileDao
import com.example.data.local.RelayProfileEntity
import com.example.data.local.SettingsDataStore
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
import com.example.data.model.ThemeMode
import com.example.network.NetworkDiagnostics
import com.example.network.NetworkSnapshot
import com.example.network.NetworkStateMonitor
import com.example.network.RelaySupport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class PingHookRepository(
    private val context: Context,
    private val gameDao: GameDao,
    private val customDnsDao: CustomDnsDao,
    private val relayProfileDao: RelayProfileDao,
    private val settingsDataStore: SettingsDataStore,
    private val diagnostics: NetworkDiagnostics,
    networkStateMonitor: NetworkStateMonitor
) {
    val gamesFlow: Flow<List<GameEntity>> = gameDao.observeAllGames()
    val settingsFlow: Flow<UserSettings> = settingsDataStore.settingsFlow
    val relayProfilesFlow: Flow<List<RelayProfileEntity>> = relayProfileDao.observeRelays()
    val transportTypeFlow: StateFlow<NetworkTransportType> = networkStateMonitor.transportType
    val networkSnapshotFlow: StateFlow<NetworkSnapshot> = networkStateMonitor.networkSnapshot

    val customDnsProfilesFlow: Flow<List<DnsServerProfile>> =
        customDnsDao.observeCustomDns().map { entities ->
            entities.map { entity ->
                DnsServerProfile(
                    id = "custom_${entity.id}",
                    name = entity.name,
                    subtitle = entity.dohUrl.ifBlank { entity.dotHostname.ifBlank { entity.primaryIp } },
                    dohUrl = entity.dohUrl,
                    dotHostname = entity.dotHostname,
                    primaryIp = entity.primaryIp,
                    secondaryIp = entity.secondaryIp,
                    isAntiSanction = false,
                    isCustom = true,
                    customEntityId = entity.id
                )
            }
        }

    fun observeGame(packageName: String): Flow<GameEntity?> = gameDao.observeGame(packageName)

    suspend fun getGame(packageName: String): GameEntity? = gameDao.getGame(packageName)

    suspend fun getSavedPackageNames(): Set<String> = gameDao.getAllPackageNames().toSet()

    suspend fun getCurrentSettings(): UserSettings = settingsDataStore.getCurrentSettings()

    suspend fun getRelayById(id: Int): RelayProfileEntity? = relayProfileDao.getRelayById(id)

    suspend fun saveSelectedGames(
        selectedApps: List<InstalledAppInfo>,
        defaultProtocol: DnsProtocol
    ) {
        val entities = selectedApps.map { app ->
            GameEntity(
                packageName = app.packageName,
                appName = app.appName,
                dnsPresetId = BuiltInDnsProfiles.AUTO_FASTEST_ID,
                protocol = defaultProtocol.storageKey,
                isolatedTunnel = true,
                splitDnsEnabled = true
            )
        }
        gameDao.insertGamesIgnore(entities)
    }

    suspend fun updateGame(game: GameEntity) = gameDao.updateGame(game)

    suspend fun removeGame(packageName: String) = gameDao.deleteByPackageName(packageName)

    suspend fun testGameNetwork(
        game: GameEntity,
        customProfiles: List<DnsServerProfile>
    ): Pair<NetworkMetrics, DnsServerProfile> {
        val selectedProfile = BuiltInDnsProfiles.findById(game.dnsPresetId, customProfiles)
        val protocol = DnsProtocol.fromKey(game.protocol)
        val resolvedProfile = if (selectedProfile.id == BuiltInDnsProfiles.AUTO_FASTEST_ID) {
            diagnostics.pickFastestProfile(
                candidates = BuiltInDnsProfiles.presets + customProfiles,
                preferDotPort = protocol == DnsProtocol.DOT,
                gamePackageName = game.packageName
            )
        } else {
            selectedProfile
        }

        val metrics = diagnostics.measureEndpoint(
            profile = resolvedProfile,
            preferDotPort = protocol == DnsProtocol.DOT
        )

        if (metrics.pingMs != null) {
            gameDao.updateMetrics(
                packageName = game.packageName,
                pingMs = metrics.pingMs,
                jitterMs = metrics.jitterMs ?: 0,
                lossPercent = metrics.packetLossPercent ?: 0
            )
        }
        return metrics to resolvedProfile
    }

    suspend fun raceDnsForGame(
        game: GameEntity,
        customProfiles: List<DnsServerProfile>
    ): List<DnsBenchmarkResult> {
        return diagnostics.raceDnsProfiles(
            profiles = BuiltInDnsProfiles.presets + customProfiles,
            protocol = DnsProtocol.fromKey(game.protocol),
            gamePackageName = game.packageName
        )
    }

    suspend fun scanRegionsForGame(packageName: String): List<RegionPingResult> {
        return diagnostics.scanRegions(packageName)
    }

    suspend fun addCustomDns(
        name: String,
        dohUrl: String,
        dotHostname: String,
        primaryIp: String
    ) {
        customDnsDao.insertCustomDns(
            CustomDnsEntity(
                name = name.trim(),
                dohUrl = dohUrl.trim(),
                dotHostname = dotHostname.trim(),
                primaryIp = primaryIp.trim()
            )
        )
    }

    suspend fun deleteCustomDns(id: Int) = customDnsDao.deleteById(id)

    suspend fun addRelayProfile(relay: RelayProfileEntity) {
        relayProfileDao.insertRelay(relay)
    }

    suspend fun testAndSaveRelayPing(relay: RelayProfileEntity): Int? {
        val ping = RelaySupport.testRelayLatencyMs(relay)
        relayProfileDao.updateRelayPing(relay.id, ping)
        return ping
    }

    suspend fun deleteRelayProfile(id: Int) = relayProfileDao.deleteById(id)

    suspend fun setThemeMode(mode: ThemeMode) = settingsDataStore.setThemeMode(mode)
    suspend fun setAccentOption(accent: AccentOption) = settingsDataStore.setAccentOption(accent)
    suspend fun setLanguageOption(lang: LanguageOption) = settingsDataStore.setLanguageOption(lang)
    suspend fun setDefaultProtocol(protocol: DnsProtocol) = settingsDataStore.setDefaultProtocol(protocol)
    suspend fun setLowLatencyWifiEnabled(enabled: Boolean) = settingsDataStore.setLowLatencyWifiEnabled(enabled)
    suspend fun setAutoNetworkSwitchEnabled(enabled: Boolean) = settingsDataStore.setAutoNetworkSwitchEnabled(enabled)
    suspend fun setLastActivePackageName(packageName: String) = settingsDataStore.setLastActivePackageName(packageName)

    suspend fun loadInstalledApps(existingPackageNames: Set<String>): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }

            val selfPackage = context.packageName

            packages.asSequence()
                .filter { appInfo ->
                    appInfo.packageName != selfPackage &&
                        pm.getLaunchIntentForPackage(appInfo.packageName) != null
                }
                .map { appInfo ->
                    val label = pm.getApplicationLabel(appInfo)?.toString()?.trim()
                        .takeUnless { it.isNullOrBlank() } ?: appInfo.packageName
                    val isGame = isGameApplication(appInfo)
                    InstalledAppInfo(
                        packageName = appInfo.packageName,
                        appName = label,
                        isGame = isGame,
                        isSelected = existingPackageNames.contains(appInfo.packageName)
                    )
                }
                .sortedWith(
                    compareByDescending<InstalledAppInfo> { it.isSelected }
                        .thenByDescending { it.isGame }
                        .thenBy { it.appName.lowercase() }
                )
                .toList()
        }

    @Suppress("DEPRECATION")
    private fun isGameApplication(appInfo: ApplicationInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            appInfo.category == ApplicationInfo.CATEGORY_GAME
        ) {
            return true
        }
        if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
            return true
        }
        val pkg = appInfo.packageName.lowercase()
        val gameHints = listOf(
            "tencent.ig", "pubg", "callofduty", "freefire", "riotgames", "valorant",
            "supercell", "clash", "brawlstars", "mobile.legends", "garena", "roblox",
            "minecraft", "ea.gp", "activision", "gameloft", "konami", "efootball",
            "dls", "genshin", "hoyoverse", "epicgames", "fortnite", "stumble",
            "asphalt", "dreamleague", "pes", "fifa", "codm", "apex", "wildrift"
        )
        return gameHints.any { pkg.contains(it) }
    }
}
