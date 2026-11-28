package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RelayProfileEntity
import com.example.data.model.RelayType
import com.example.ui.theme.LocalPingHookColors

@Composable
fun RelayManagerDialog(
    relayProfiles: List<RelayProfileEntity>,
    onAddSocks5Relay: (name: String, host: String, port: Int, user: String, pass: String) -> Unit,
    onImportWireGuardRelay: (name: String, rawConf: String) -> Boolean,
    onTestRelay: (RelayProfileEntity) -> Unit,
    onDeleteRelay: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPingHookColors.current
    var selectedTab by remember { mutableStateOf(RelayType.SOCKS5) }

    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf("1080") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var wgName by remember { mutableStateOf("") }
    var wgRawConf by remember { mutableStateOf("") }
    var wgError by remember { mutableStateOf(false) }

    PingHookDialogContainer(
        title = stringResource(R.string.relay_manager_title),
        subtitle = stringResource(R.string.relay_manager_subtitle),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedSegmentedSelector(
                options = listOf(
                    SegmentedOption(
                        value = RelayType.SOCKS5,
                        label = stringResource(R.string.relay_add_socks5),
                        testTag = "relay_tab_${RelayType.SOCKS5.storageKey}"
                    ),
                    SegmentedOption(
                        value = RelayType.WIREGUARD_CONF,
                        label = stringResource(R.string.relay_import_wg),
                        testTag = "relay_tab_${RelayType.WIREGUARD_CONF.storageKey}"
                    )
                ),
                selected = selectedTab,
                onSelect = { tab ->
                    selectedTab = tab
                    wgError = false
                },
                pillColor = colors.ctaGreen,
                modifier = Modifier.fillMaxWidth(),
                height = 36.dp,
                horizontalPadding = 8.dp,
                textStyle = MaterialTheme.typography.labelMedium
            )

            if (selectedTab == RelayType.SOCKS5) {
                PingHookFormField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.relay_name_label),
                    placeholder = stringResource(R.string.relay_name_hint),
                    inputTestTag = "relay_name_input",
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    PingHookFormField(
                        value = host,
                        onValueChange = { host = it },
                        label = stringResource(R.string.relay_host_label),
                        placeholder = stringResource(R.string.relay_host_hint),
                        inputTestTag = "relay_host_input",
                        modifier = Modifier.weight(2.2f)
                    )
                    PingHookFormField(
                        value = portText,
                        onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                        label = stringResource(R.string.relay_port_label),
                        placeholder = stringResource(R.string.relay_port_hint),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        inputTestTag = "relay_port_input",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    PingHookFormField(
                        value = username,
                        onValueChange = { username = it },
                        label = stringResource(R.string.relay_user_label),
                        placeholder = stringResource(R.string.relay_user_hint),
                        modifier = Modifier.weight(1f)
                    )
                    PingHookFormField(
                        value = password,
                        onValueChange = { password = it },
                        label = stringResource(R.string.relay_pass_label),
                        placeholder = stringResource(R.string.relay_pass_hint),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.weight(1f)
                    )
                }

                val portInt = portText.toIntOrNull() ?: 0
                val canSaveSocks5 = host.isNotBlank() && portInt in 1..65535
                Button(
                    onClick = {
                        if (canSaveSocks5) {
                            onAddSocks5Relay(
                                name.ifBlank { host.trim() },
                                host,
                                portInt,
                                username,
                                password
                            )
                            name = ""
                            host = ""
                            portText = "1080"
                            username = ""
                            password = ""
                        }
                    },
                    enabled = canSaveSocks5,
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
                        .testTag("save_socks5_relay_btn")
                ) {
                    Text(
                        text = stringResource(R.string.relay_add_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                PingHookFormField(
                    value = wgName,
                    onValueChange = { wgName = it },
                    label = stringResource(R.string.relay_name_label),
                    placeholder = stringResource(R.string.relay_name_hint),
                    inputTestTag = "wg_name_input",
                    modifier = Modifier.fillMaxWidth()
                )

                PingHookFormField(
                    value = wgRawConf,
                    onValueChange = {
                        wgRawConf = it
                        wgError = false
                    },
                    label = stringResource(R.string.relay_wg_label),
                    placeholder = stringResource(R.string.relay_wg_paste_hint),
                    singleLine = false,
                    minHeight = 96.dp,
                    maxHeight = 140.dp,
                    isError = wgError,
                    inputTestTag = "wg_conf_input",
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val ok = onImportWireGuardRelay(wgName, wgRawConf)
                        if (ok) {
                            wgName = ""
                            wgRawConf = ""
                            wgError = false
                        } else {
                            wgError = true
                        }
                    },
                    enabled = wgRawConf.isNotBlank(),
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
                        .testTag("save_wg_relay_btn")
                ) {
                    Text(
                        text = stringResource(R.string.relay_add_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(
                color = colors.border.copy(alpha = 0.65f),
                modifier = Modifier.padding(vertical = 2.dp)
            )

            if (relayProfiles.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_relays_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    relayProfiles.forEach { relay ->
                        val type = RelayType.fromKey(relay.type)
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
                                        text = relay.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val pingText = relay.lastPingMs?.let { " • $it ms" } ?: ""
                                    Text(
                                        text = "${type.label} • ${relay.host}:${relay.port}$pingText",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (relay.lastPingMs != null) colors.ctaGreen else colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { onTestRelay(relay) },
                                    border = BorderStroke(1.dp, colors.border),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.relay_test_btn),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.accent
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRelay(relay.id) },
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
