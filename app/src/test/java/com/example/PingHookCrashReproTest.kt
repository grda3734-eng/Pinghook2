package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.example.data.local.GameEntity
import com.example.data.local.PingHookDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PingHookCrashReproTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun navigateToSettingsAndInteractDoesNotCrash() {
        composeRule.waitForIdle()
        // Swipe pager like ViewPager2 from Home (0) -> Settings (1) and back
        composeRule.onNodeWithTag("main_tabs_pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_LIGHT").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_SYSTEM").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_DARK").performClick()
        composeRule.waitForIdle()

        // Swipe back to Home and tap Settings tab to test animated tab jump
        composeRule.onNodeWithTag("main_tabs_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_settings_tab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("accent_cyan").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_default_protocol_row").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Toggle Low-Latency Wi-Fi & Auto Network Switch
        composeRule.onNodeWithTag("settings_low_latency_wifi_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_auto_network_switch").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Open Relay Manager Dialog and save a SOCKS5 relay + WireGuard relay
        composeRule.onNodeWithTag("settings_relay_manager_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("relay_name_input").performTextInput("Dubai Test")
        composeRule.onNodeWithTag("relay_host_input").performTextInput("185.10.20.30")
        composeRule.onNodeWithTag("save_socks5_relay_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("relay_tab_WIREGUARD_CONF").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wg_conf_input").performTextInput("[Peer]\nEndpoint = 185.10.20.40:51820")
        composeRule.onNodeWithTag("save_wg_relay_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        // Tap Quick Settings Tile row
        composeRule.onNodeWithTag("settings_quick_tile_row").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Open full About Us screen and verify creator attribution
        composeRule.onNodeWithTag("settings_about_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("about_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("about_creator_card").assertIsDisplayed()
        composeRule.onNodeWithText("Reza Zendehdel").assertIsDisplayed()
        composeRule.onNodeWithTag("about_back_btn").performClick()
        composeRule.waitForIdle()

        // Switch language to Persian RTL
        composeRule.onNodeWithTag("settings_language_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("فارسی (Persian)").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun navigateToAddGamesAndAddedGameDetailDoesNotCrash() {
        composeRule.waitForIdle()
        val db = PingHookDatabase.getInstance(composeRule.activity.applicationContext)
        runBlocking {
            db.gameDao().insertGamesIgnore(
                listOf(
                    GameEntity(
                        packageName = "com.tencent.ig",
                        appName = "PUBG Mobile",
                        lastPingMs = 48,
                        lastJitterMs = 3,
                        lastPacketLossPercent = 0
                    )
                )
            )
        }
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("game_card_com.tencent.ig").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("network_transport_pill").assertIsDisplayed()

        // Open Add Games screen and return
        composeRule.onNodeWithTag("add_game_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_games_back_btn").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("game_card_com.tencent.ig").fetchSemanticsNodes().isNotEmpty()
        }

        // Tap added game card -> GameDetailScreen
        composeRule.onNodeWithTag("game_card_com.tencent.ig").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("test_ping_button").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("test_ping_button").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_regions_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("protocol_DoT").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("isolated_tunnel_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("split_dns_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("relay_selector_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dns_selector_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("race_dns_button").assertIsDisplayed()
    }
}
