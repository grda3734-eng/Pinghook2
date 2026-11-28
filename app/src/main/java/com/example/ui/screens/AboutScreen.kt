package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalPingHookColors
import kotlinx.coroutines.delay

private data class AboutFeatureItem(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val accentTint: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPingHookColors.current

    BackHandler(onBack = onBack)

    var visibleStep by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        visibleStep = 1
        delay(80)
        visibleStep = 2
        delay(80)
        visibleStep = 3
    }

    val infiniteTransition = rememberInfiniteTransition(label = "about_radar")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_sweep"
    )
    val pulseFraction by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crest_pulse"
    )

    val features = listOf(
        AboutFeatureItem(
            icon = Icons.Rounded.Speed,
            title = stringResource(R.string.about_feat_ping_title),
            description = stringResource(R.string.about_feat_ping_desc),
            accentTint = colors.ctaGreen
        ),
        AboutFeatureItem(
            icon = Icons.Rounded.SportsEsports,
            title = stringResource(R.string.about_feat_game_title),
            description = stringResource(R.string.about_feat_game_desc),
            accentTint = colors.accent
        ),
        AboutFeatureItem(
            icon = Icons.Rounded.Public,
            title = stringResource(R.string.about_feat_radar_title),
            description = stringResource(R.string.about_feat_radar_desc),
            accentTint = colors.ctaGreen
        ),
        AboutFeatureItem(
            icon = Icons.Rounded.VerifiedUser,
            title = stringResource(R.string.about_feat_privacy_title),
            description = stringResource(R.string.about_feat_privacy_desc),
            accentTint = colors.accent
        )
    )

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("about_screen"),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing),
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

                // Top Navigation Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("about_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back_cd),
                                tint = colors.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.about_us),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.85f))
                    ) {
                        Text(
                            text = "v2.5",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.ctaGreen,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Hero Radar Showcase
                AnimatedVisibility(
                    visible = visibleStep >= 1,
                    enter = fadeIn(tween(260)) + slideInVertically(
                        initialOffsetY = { 24 },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.85f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                        ) {
                            // Atmospheric custom radar Canvas behind hero crest
                            Canvas(
                                modifier = Modifier
                                    .matchParentSize()
                            ) {
                                val center = Offset(size.width / 2f, size.height * 0.36f)
                                val baseRadius = size.minDimension * 0.28f

                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            colors.ctaGreen.copy(alpha = if (colors.isDark) 0.16f else 0.12f),
                                            colors.accent.copy(alpha = if (colors.isDark) 0.06f else 0.04f),
                                            Color.Transparent
                                        ),
                                        center = center,
                                        radius = baseRadius * 2.1f
                                    ),
                                    center = center,
                                    radius = baseRadius * 2.1f
                                )

                                // Concentric radar rings
                                val ringFactors = listOf(0.85f, 1.3f, 1.75f)
                                ringFactors.forEachIndexed { idx, factor ->
                                    drawCircle(
                                        color = colors.border.copy(alpha = if (idx == 0) 0.55f else 0.32f),
                                        radius = baseRadius * factor,
                                        center = center,
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                }

                                // Orbital radar arc
                                val arcRadius = baseRadius * 1.3f * pulseFraction
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        0.0f to Color.Transparent,
                                        0.55f to colors.ctaGreen.copy(alpha = 0.55f),
                                        0.85f to colors.accent.copy(alpha = 0.8f),
                                        1.0f to Color.Transparent
                                    ),
                                    startAngle = sweepAngle,
                                    sweepAngle = 88f,
                                    useCenter = false,
                                    topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                                    size = Size(arcRadius * 2f, arcRadius * 2f),
                                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Glowing Crest Emblem
                                Box(
                                    modifier = Modifier
                                        .size(74.dp)
                                        .clip(CircleShape)
                                        .background(colors.surfaceElevated)
                                        .border(
                                            width = 2.dp,
                                            brush = Brush.linearGradient(
                                                listOf(colors.ctaGreen, colors.accent)
                                            ),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = stringResource(R.string.app_name),
                                        tint = colors.ctaGreen,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        brush = Brush.horizontalGradient(
                                            listOf(colors.ctaGreen, colors.accent)
                                        )
                                    )
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = stringResource(R.string.about_tagline),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.widthIn(max = 360.dp)
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // 3 Product Promise Pills
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AboutPromisePill(
                                        label = stringResource(R.string.about_pill_no_ads),
                                        tint = colors.ctaGreen
                                    )
                                    AboutPromisePill(
                                        label = stringResource(R.string.about_pill_no_account),
                                        tint = colors.accent
                                    )
                                    AboutPromisePill(
                                        label = stringResource(R.string.about_pill_instant),
                                        tint = colors.ctaGreen
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Creator Spotlight Card (Reza Zendehdel)
                AnimatedVisibility(
                    visible = visibleStep >= 2,
                    enter = fadeIn(tween(260)) + slideInVertically(
                        initialOffsetY = { 28 },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("about_creator_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.ctaGreen.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            // Subtle vertical gradient accent bar
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(colors.ctaGreen, colors.accent)
                                        )
                                    )
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(colors.badgeBg)
                                            .border(
                                                1.dp,
                                                colors.ctaGreen.copy(alpha = 0.5f),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = colors.ctaGreen,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = colors.ctaGreen,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.about_creator_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.ctaGreen,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = stringResource(R.string.about_creator_name),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = stringResource(R.string.about_creator_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Key Highlights Section
                AnimatedVisibility(
                    visible = visibleStep >= 3,
                    enter = fadeIn(tween(280)) + slideInVertically(
                        initialOffsetY = { 28 },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("about_features_grid")
                    ) {
                        Text(
                            text = stringResource(R.string.about_highlights_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val useTwoColumns = maxWidth >= 320.dp
                            if (useTwoColumns) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    features.chunked(2).forEach { rowItems ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(IntrinsicSize.Max),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            rowItems.forEach { item ->
                                                AboutFeatureCard(
                                                    item = item,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                )
                                            }
                                            if (rowItems.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    features.forEach { item ->
                                        AboutFeatureCard(
                                            item = item,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = stringResource(R.string.about_footer_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun AboutPromisePill(
    label: String,
    tint: Color
) {
    val colors = LocalPingHookColors.current
    Surface(
        shape = CircleShape,
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AboutFeatureCard(
    item: AboutFeatureItem,
    modifier: Modifier = Modifier
) {
    val colors = LocalPingHookColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.border.copy(alpha = 0.85f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(item.accentTint.copy(alpha = if (colors.isDark) 0.16f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = item.accentTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}
