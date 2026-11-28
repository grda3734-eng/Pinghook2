package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.TunnelState
import com.example.ui.components.RocketLaunchAnimation
import com.example.ui.components.SuccessCheckmarkAnimation
import com.example.ui.theme.LocalPingHookColors
import kotlinx.coroutines.launch

@Composable
fun ConnectingScreen(
    packageName: String,
    tunnelState: TunnelState,
    onStartConnection: (String) -> Unit,
    onBackToHome: () -> Unit
) {
    val colors = LocalPingHookColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(packageName) {
        val alreadyConnected = (tunnelState as? TunnelState.Connected)?.packageName == packageName
        if (!alreadyConnected && tunnelState !is TunnelState.Connecting) {
            onStartConnection(packageName)
        }
    }

    BackHandler(enabled = tunnelState is TunnelState.Connected) {
        onBackToHome()
    }

    val isDone = (tunnelState as? TunnelState.Connected)?.packageName == packageName
    val cannotLaunchMsg = stringResource(
        R.string.cannot_launch_app,
        (tunnelState as? TunnelState.Connected)?.appName ?: packageName
    )

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = isDone,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "connecting_to_done"
            ) { connected ->
                if (!connected) {
                    val connecting = tunnelState as? TunnelState.Connecting
                    val progress = connecting?.progressPercent ?: 12
                    val protocolLabel = connecting?.protocol?.label ?: "DoH"
                    val stepText = when (connecting?.stepIndex ?: 0) {
                        0 -> stringResource(R.string.step_probing)
                        1 -> stringResource(R.string.step_initializing)
                        2 -> stringResource(R.string.step_encrypting, protocolLabel)
                        else -> stringResource(R.string.step_verifying)
                    }

                    Column(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxSize()
                            .padding(horizontal = 28.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        RocketLaunchAnimation(progressPercent = progress)

                        Spacer(modifier = Modifier.height(28.dp))

                        Text(
                            text = "$progress%",
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ctaGreen
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = stringResource(R.string.connecting_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = stepText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        LinearProgressIndicator(
                            progress = { (progress / 100f).coerceIn(0f, 1f) },
                            color = colors.ctaGreen,
                            trackColor = colors.border,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )

                        if (connecting != null) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Surface(
                                shape = CircleShape,
                                color = colors.cardSurface,
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                Text(
                                    text = "${connecting.appName} • ${connecting.dnsName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                } else {
                    val doneState = tunnelState as TunnelState.Connected
                    Column(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.weight(1f))

                        SuccessCheckmarkAnimation()

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = stringResource(R.string.connected_done_title),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = stringResource(
                                R.string.connected_done_subtitle,
                                doneState.protocol.label,
                                doneState.appName
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.cardSurface,
                            border = BorderStroke(1.dp, colors.ctaGreen.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = colors.ctaGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.final_ping_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "${doneState.pingMs} ${stringResource(R.string.ms_unit)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ctaGreen
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (doneState.ipv6Protected) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.badgeBg,
                                    border = BorderStroke(1.dp, colors.ctaGreen.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = stringResource(R.string.tunnel_ipv6_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.badgeText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            if (doneState.fullTrafficRouted && !doneState.relayName.isNullOrBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.surfaceElevated,
                                    border = BorderStroke(1.dp, colors.border.copy(alpha = 0.75f))
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.tunnel_full_relay_badge,
                                            doneState.relayName
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Button(
                            onClick = {
                                val launchIntent = context.packageManager
                                    .getLaunchIntentForPackage(doneState.packageName)
                                if (launchIntent != null) {
                                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(launchIntent)
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar(cannotLaunchMsg) }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.ctaGreen,
                                contentColor = colors.onAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("launch_game_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RocketLaunch,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.launch_game),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = onBackToHome,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.border.copy(alpha = 0.85f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("back_to_home_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.back_to_home),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
