package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.LanguageOption
import com.example.data.model.ThemeMode
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AddGamesScreen
import com.example.ui.screens.ConnectingScreen
import com.example.ui.screens.GameDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalPingHookColors
import com.example.ui.theme.PingHookTheme
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.util.Locale

object PingHookRoutes {
    const val MAIN_TABS = "main_tabs"
    const val ADD_GAMES = "add_games"
    const val GAME_DETAIL = "game_detail/{packageName}"
    const val CONNECTING = "connecting/{packageName}"
    const val ABOUT = "about"

    fun gameDetail(packageName: String): String =
        "game_detail/${Uri.encode(packageName)}"

    fun connecting(packageName: String): String =
        "connecting/${Uri.encode(packageName)}"
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
    override fun getAssets(): AssetManager = localizedResources.assets
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            val activity = this
            val systemLocale = remember {
                ConfigurationCompat.getLocales(activity.resources.configuration)[0]
                    ?: Locale.getDefault()
            }
            val targetLocale = remember(settings.languageOption, systemLocale) {
                if (settings.languageOption == LanguageOption.AUTO) {
                    systemLocale
                } else {
                    Locale.forLanguageTag(settings.languageOption.code)
                }
            }

            val localizedPair = remember(targetLocale) {
                createLocalizedContextAndConfig(activity, targetLocale)
            }

            val layoutDirection = remember(settings.languageOption, targetLocale) {
                val isRtl = if (settings.languageOption == LanguageOption.AUTO) {
                    TextUtils.getLayoutDirectionFromLocale(targetLocale) == View.LAYOUT_DIRECTION_RTL
                } else {
                    settings.languageOption.isRtl
                }
                if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            }

            val isDarkTheme = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !isDarkTheme
                    controller.isAppearanceLightNavigationBars = !isDarkTheme
                }
            }

            CompositionLocalProvider(
                LocalContext provides localizedPair.first,
                LocalConfiguration provides localizedPair.second,
                LocalLayoutDirection provides layoutDirection,
                LocalActivityResultRegistryOwner provides activity,
                LocalOnBackPressedDispatcherOwner provides activity,
                LocalLifecycleOwner provides activity
            ) {
                PingHookTheme(
                    themeMode = settings.themeMode,
                    accentOption = settings.accentOption
                ) {
                    PingHookRootNavigation(viewModel = viewModel)
                }
            }
        }
    }
}

private fun createLocalizedContextAndConfig(
    base: Context,
    locale: Locale
): Pair<Context, Configuration> {
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    val localizedContext = base.createConfigurationContext(config)
    return LocalizedContextWrapper(base, localizedContext.resources) to config
}

@Composable
fun PingHookRootNavigation(
    viewModel: MainViewModel
) {
    val navController = rememberNavController()
    var savedTabPage by rememberSaveable { mutableIntStateOf(0) }

    val colors = LocalPingHookColors.current
    val context = LocalContext.current

    NavHost(
        navController = navController,
        startDestination = PingHookRoutes.MAIN_TABS,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        composable(PingHookRoutes.MAIN_TABS) {
            MainTabsScreen(
                viewModel = viewModel,
                initialPage = savedTabPage,
                onPageSettled = { savedTabPage = it },
                onAddGamesClick = {
                    navController.navigate(PingHookRoutes.ADD_GAMES)
                },
                onGameClick = { pkg ->
                    navController.navigate(PingHookRoutes.gameDetail(pkg))
                },
                onStopTunnelClick = {
                    viewModel.stopTunnel(context)
                },
                onAboutClick = {
                    navController.navigate(PingHookRoutes.ABOUT)
                }
            )
        }

        composable(PingHookRoutes.ADD_GAMES) {
            val addGamesState by viewModel.addGamesState.collectAsStateWithLifecycle()
            AddGamesScreen(
                uiState = addGamesState,
                onLoadApps = viewModel::loadInstalledApps,
                onSearchChange = viewModel::updateAddGamesSearch,
                onFilterChange = viewModel::setGamesOnlyFilter,
                onToggleApp = viewModel::toggleAppSelection,
                onSaveSelected = {
                    viewModel.saveSelectedGames {
                        navController.popBackStack()
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = PingHookRoutes.GAME_DETAIL,
            arguments = listOf(navArgument("packageName") { type = NavType.StringType })
        ) { entry ->
            val pkg = entry.arguments?.getString("packageName").orEmpty()
            val game by viewModel.observeGame(pkg).collectAsStateWithLifecycle(initialValue = null)
            val metricsByPackage by viewModel.metricsByPackage.collectAsStateWithLifecycle()
            val customDnsProfiles by viewModel.customDnsProfiles.collectAsStateWithLifecycle()
            val regionPingsByPackage by viewModel.regionPingsByPackage.collectAsStateWithLifecycle()
            val isScanningRegions by viewModel.isScanningRegions.collectAsStateWithLifecycle()
            val dnsRaceResults by viewModel.dnsRaceResults.collectAsStateWithLifecycle()
            val isRacingDns by viewModel.isRacingDns.collectAsStateWithLifecycle()
            val relayProfiles by viewModel.relayProfiles.collectAsStateWithLifecycle()
            val tunnelState by viewModel.tunnelState.collectAsStateWithLifecycle()

            val liveMetrics = metricsByPackage[pkg]
            val regionPings = regionPingsByPackage[pkg].orEmpty()

            GameDetailScreen(
                game = game,
                liveMetrics = liveMetrics,
                customDnsProfiles = customDnsProfiles,
                regionPings = regionPings,
                isScanningRegions = isScanningRegions,
                dnsRaceResults = dnsRaceResults,
                isRacingDns = isRacingDns,
                relayProfiles = relayProfiles,
                tunnelState = tunnelState,
                onTestPing = viewModel::runPingTest,
                onScanRegions = viewModel::scanRegions,
                onRaceDns = viewModel::raceAllDns,
                onSelectDns = viewModel::updateGameDnsPreset,
                onSelectProtocol = viewModel::updateGameProtocol,
                onToggleIsolated = viewModel::updateGameIsolatedTunnel,
                onToggleSplitDns = viewModel::updateGameSplitDns,
                onSelectRelay = viewModel::updateGameRelay,
                onDeleteGame = { deletedPkg ->
                    viewModel.removeGame(deletedPkg) {
                        navController.popBackStack()
                    }
                },
                onStartTunnelConfirmed = { targetPkg ->
                    viewModel.startConnectingAndLaunchTunnel(context, targetPkg)
                    navController.navigate(PingHookRoutes.connecting(targetPkg))
                },
                onStopTunnel = { viewModel.stopTunnel(context) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = PingHookRoutes.CONNECTING,
            arguments = listOf(navArgument("packageName") { type = NavType.StringType })
        ) { entry ->
            val pkg = entry.arguments?.getString("packageName").orEmpty()
            val tunnelState by viewModel.tunnelState.collectAsStateWithLifecycle()
            ConnectingScreen(
                packageName = pkg,
                tunnelState = tunnelState,
                onStartConnection = { targetPkg ->
                    viewModel.startConnectingAndLaunchTunnel(context, targetPkg)
                },
                onBackToHome = {
                    savedTabPage = 0
                    navController.popBackStack(PingHookRoutes.MAIN_TABS, inclusive = false)
                }
            )
        }

        composable(PingHookRoutes.ABOUT) {
            AboutScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun MainTabsScreen(
    viewModel: MainViewModel,
    initialPage: Int,
    onPageSettled: (Int) -> Unit,
    onAddGamesClick: () -> Unit,
    onGameClick: (String) -> Unit,
    onStopTunnelClick: () -> Unit,
    onAboutClick: () -> Unit
) {
    val colors = LocalPingHookColors.current
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, 1), pageCount = { 2 })

    LaunchedEffect(pagerState.settledPage) {
        onPageSettled(pagerState.settledPage)
    }

    val selectTab: (Int) -> Unit = { targetPage ->
        coroutineScope.launch {
            pagerState.animateScrollToPage(
                page = targetPage,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    BackHandler(enabled = pagerState.currentPage != 0) {
        selectTab(0)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Use NavigationRail only on Expanded (>= 840dp) or wide landscape (>= 600dp && landscape),
        // keeping the familiar BottomBar on portrait phones and portrait tablets.
        val useRail = maxWidth >= 840.dp || (maxWidth >= 600.dp && maxWidth > maxHeight)

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                PingHookNavigationRail(
                    currentPage = pagerState.currentPage,
                    onSelectPage = selectTab
                )
                VerticalDivider(color = colors.border.copy(alpha = 0.85f))
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = colors.background,
                contentWindowInsets = if (useRail) {
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.End
                    )
                } else {
                    WindowInsets(0, 0, 0, 0)
                },
                bottomBar = {
                    if (!useRail) {
                        PingHookBottomBar(
                            currentPage = pagerState.currentPage,
                            currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                            onSelectPage = selectTab
                        )
                    }
                }
            ) { innerPadding ->
                val contentSafeModifier = Modifier
                    .statusBarsPadding()
                    .let { base ->
                        if (useRail) {
                            base
                        } else {
                            base.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                            )
                        }
                    }

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .testTag("main_tabs_pager")
                ) { page ->
                    when (page) {
                        0 -> {
                            val games by viewModel.games.collectAsStateWithLifecycle()
                            val allSavedGames by viewModel.allSavedGames.collectAsStateWithLifecycle()
                            val homeSearchQuery by viewModel.homeSearchQuery.collectAsStateWithLifecycle()
                            val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()
                            val tunnelState by viewModel.tunnelState.collectAsStateWithLifecycle()
                            val transportType by viewModel.transportType.collectAsStateWithLifecycle()
                            val settings by viewModel.settings.collectAsStateWithLifecycle()

                            HomeScreen(
                                games = games,
                                hasAnySavedGames = allSavedGames.isNotEmpty(),
                                searchQuery = homeSearchQuery,
                                sortMode = sortMode,
                                tunnelState = tunnelState,
                                transportType = transportType,
                                lowLatencyWifiEnabled = settings.lowLatencyWifiEnabled,
                                onSearchQueryChange = viewModel::setHomeSearchQuery,
                                onSortModeChange = viewModel::setSortMode,
                                onAddGamesClick = onAddGamesClick,
                                onGameClick = onGameClick,
                                onStopTunnelClick = onStopTunnelClick,
                                modifier = contentSafeModifier
                            )
                        }

                        else -> {
                            val settings by viewModel.settings.collectAsStateWithLifecycle()
                            val customDnsProfiles by viewModel.customDnsProfiles.collectAsStateWithLifecycle()
                            val relayProfiles by viewModel.relayProfiles.collectAsStateWithLifecycle()

                            SettingsScreen(
                                settings = settings,
                                customDnsProfiles = customDnsProfiles,
                                relayProfiles = relayProfiles,
                                onThemeModeChange = viewModel::setThemeMode,
                                onAccentOptionChange = viewModel::setAccentOption,
                                onLanguageOptionChange = viewModel::setLanguageOption,
                                onDefaultProtocolChange = viewModel::setDefaultProtocol,
                                onToggleLowLatencyWifi = viewModel::setLowLatencyWifiEnabled,
                                onToggleAutoNetworkSwitch = viewModel::setAutoNetworkSwitchEnabled,
                                onAddCustomDns = viewModel::addCustomDns,
                                onDeleteCustomDns = viewModel::deleteCustomDns,
                                onAddSocks5Relay = viewModel::addSocks5Relay,
                                onImportWireGuardRelay = viewModel::importWireGuardRelay,
                                onTestRelay = viewModel::testRelay,
                                onDeleteRelay = viewModel::deleteRelay,
                                onAboutClick = onAboutClick,
                                modifier = contentSafeModifier
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PingHookBottomBar(
    currentPage: Int,
    currentPageOffsetFraction: Float,
    onSelectPage: (Int) -> Unit
) {
    val colors = LocalPingHookColors.current
    Surface(
        color = colors.bottomBar,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                    )
                )
        ) {
            HorizontalDivider(color = colors.border)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .height(64.dp)
                ) {
                    val tabWidth = maxWidth / 2
                    val indicatorWidth = 48.dp
                    val progress = (currentPage + currentPageOffsetFraction).coerceIn(0f, 1f)
                    val indicatorOffset = (tabWidth - indicatorWidth) / 2 + (tabWidth * progress)

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BottomNavTabItem(
                            label = stringResource(R.string.nav_home),
                            selected = currentPage == 0,
                            selectedIcon = Icons.Rounded.Home,
                            unselectedIcon = Icons.Outlined.Home,
                            onClick = { onSelectPage(0) },
                            testTag = "nav_home_tab",
                            modifier = Modifier.weight(1f)
                        )
                        BottomNavTabItem(
                            label = stringResource(R.string.nav_settings),
                            selected = currentPage == 1,
                            selectedIcon = Icons.Rounded.Settings,
                            unselectedIcon = Icons.Outlined.Settings,
                            onClick = { onSelectPage(1) },
                            testTag = "nav_settings_tab",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = indicatorOffset)
                            .width(indicatorWidth)
                            .height(3.dp)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(colors.accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalPingHookColors.current
    val tint by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.textSecondary,
        animationSpec = tween(durationMillis = 180),
        label = "bottom_nav_tint"
    )
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = tint
            )
        }
    }
}

@Composable
private fun PingHookNavigationRail(
    currentPage: Int,
    onSelectPage: (Int) -> Unit
) {
    val colors = LocalPingHookColors.current
    NavigationRail(
        containerColor = colors.bottomBar,
        windowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Vertical + WindowInsetsSides.Start
        )
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        NavigationRailItem(
            selected = currentPage == 0,
            onClick = { onSelectPage(0) },
            modifier = Modifier.testTag("nav_home_tab"),
            icon = {
                Icon(
                    imageVector = if (currentPage == 0) {
                        Icons.Rounded.Home
                    } else {
                        Icons.Outlined.Home
                    },
                    contentDescription = stringResource(R.string.nav_home)
                )
            },
            label = { Text(stringResource(R.string.nav_home)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = colors.accent,
                selectedTextColor = colors.accent,
                unselectedIconColor = colors.textSecondary,
                unselectedTextColor = colors.textSecondary,
                indicatorColor = colors.accent.copy(alpha = 0.14f)
            )
        )
        NavigationRailItem(
            selected = currentPage == 1,
            onClick = { onSelectPage(1) },
            modifier = Modifier.testTag("nav_settings_tab"),
            icon = {
                Icon(
                    imageVector = if (currentPage == 1) {
                        Icons.Rounded.Settings
                    } else {
                        Icons.Outlined.Settings
                    },
                    contentDescription = stringResource(R.string.nav_settings)
                )
            },
            label = { Text(stringResource(R.string.nav_settings)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = colors.accent,
                selectedTextColor = colors.accent,
                unselectedIconColor = colors.textSecondary,
                unselectedTextColor = colors.textSecondary,
                indicatorColor = colors.accent.copy(alpha = 0.14f)
            )
        )
    }
}
