package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalPingHookColors
import kotlin.math.sin

@Composable
fun RocketLaunchAnimation(
    progressPercent: Int,
    modifier: Modifier = Modifier
) {
    val colors = LocalPingHookColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "rocket_launch")

    val flamePulse by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(220, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flame_pulse"
    )

    val starOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "star_streak"
    )

    val hoverPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hover"
    )

    val sweepProgress by animateFloatAsState(
        targetValue = (progressPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(250, easing = FastOutSlowInEasing),
        label = "sweep"
    )

    Canvas(modifier = modifier.size(210.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val ringRadius = size.minDimension * 0.44f

        // Outer ambient glow ring
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors.ctaGreen.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = ringRadius * 1.15f
            ),
            radius = ringRadius * 1.15f,
            center = Offset(cx, cy)
        )

        // Track ring
        drawArc(
            color = colors.border,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(cx - ringRadius, cy - ringRadius),
            size = Size(ringRadius * 2, ringRadius * 2),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )

        // Progress arc
        drawArc(
            brush = Brush.sweepGradient(
                listOf(colors.ctaGreen, colors.accent, colors.ctaGreen)
            ),
            startAngle = -90f,
            sweepAngle = 360f * sweepProgress,
            useCenter = false,
            topLeft = Offset(cx - ringRadius, cy - ringRadius),
            size = Size(ringRadius * 2, ringRadius * 2),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )

        // Speed star streaks moving downward
        val streakOffsets = listOf(-0.55f, -0.28f, 0.28f, 0.55f)
        val starAlphaBase = if (colors.isDark) 0.45f else 0.72f
        streakOffsets.forEachIndexed { idx, xFactor ->
            val phase = (starOffset + idx * 0.25f) % 1f
            val sx = cx + xFactor * (ringRadius * 0.72f)
            val sy = cy - ringRadius * 0.55f + phase * (ringRadius * 1.1f)
            drawLine(
                color = colors.accent.copy(alpha = starAlphaBase * (1f - phase)),
                start = Offset(sx, sy),
                end = Offset(sx, sy + 14.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Rocket vertical bobbing + ascent
        val bobY = sin(hoverPhase) * 3.dp.toPx()
        val ascentOffset = (1f - sweepProgress) * 6.dp.toPx()
        val ry = cy - 4.dp.toPx() + bobY + ascentOffset

        // Exhaust flame
        val flameLen = 28.dp.toPx() * flamePulse
        val outerFlame = Path().apply {
            moveTo(cx - 10.dp.toPx(), ry + 24.dp.toPx())
            quadraticTo(
                cx,
                ry + 24.dp.toPx() + flameLen,
                cx + 10.dp.toPx(),
                ry + 24.dp.toPx()
            )
            close()
        }
        drawPath(
            path = outerFlame,
            brush = Brush.verticalGradient(
                colors = listOf(colors.ctaGreen, colors.accent.copy(alpha = if (colors.isDark) 0.2f else 0.45f))
            )
        )

        val innerFlame = Path().apply {
            moveTo(cx - 5.dp.toPx(), ry + 24.dp.toPx())
            quadraticTo(
                cx,
                ry + 24.dp.toPx() + flameLen * 0.65f,
                cx + 5.dp.toPx(),
                ry + 24.dp.toPx()
            )
            close()
        }
        drawPath(
            path = innerFlame,
            color = if (colors.isDark) Color.White.copy(alpha = 0.85f) else Color(0xFFFDE047)
        )

        // Left & right rocket fins
        val leftFin = Path().apply {
            moveTo(cx - 14.dp.toPx(), ry + 8.dp.toPx())
            lineTo(cx - 26.dp.toPx(), ry + 26.dp.toPx())
            lineTo(cx - 12.dp.toPx(), ry + 22.dp.toPx())
            close()
        }
        drawPath(leftFin, color = colors.accent)

        val rightFin = Path().apply {
            moveTo(cx + 14.dp.toPx(), ry + 8.dp.toPx())
            lineTo(cx + 26.dp.toPx(), ry + 26.dp.toPx())
            lineTo(cx + 12.dp.toPx(), ry + 22.dp.toPx())
            close()
        }
        drawPath(rightFin, color = colors.accent)

        // Rocket fuselage
        val bodyPath = Path().apply {
            moveTo(cx, ry - 42.dp.toPx())
            quadraticTo(cx + 18.dp.toPx(), ry - 14.dp.toPx(), cx + 14.dp.toPx(), ry + 24.dp.toPx())
            lineTo(cx - 14.dp.toPx(), ry + 24.dp.toPx())
            quadraticTo(cx - 18.dp.toPx(), ry - 14.dp.toPx(), cx, ry - 42.dp.toPx())
            close()
        }
        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(
                colors = if (colors.isDark) {
                    listOf(Color(0xFFF3F6FA), Color(0xFFC5D0E0))
                } else {
                    listOf(Color(0xFFCBD5E1), Color(0xFF64748B))
                }
            )
        )
        drawPath(
            path = bodyPath,
            color = if (colors.isDark) Color(0xFF94A3B8).copy(alpha = 0.4f) else Color(0xFF1E293B),
            style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
        )

        // Nose cone highlight
        val nosePath = Path().apply {
            moveTo(cx, ry - 42.dp.toPx())
            quadraticTo(cx + 11.dp.toPx(), ry - 26.dp.toPx(), cx + 12.dp.toPx(), ry - 20.dp.toPx())
            lineTo(cx - 12.dp.toPx(), ry - 20.dp.toPx())
            quadraticTo(cx - 11.dp.toPx(), ry - 26.dp.toPx(), cx, ry - 42.dp.toPx())
            close()
        }
        drawPath(nosePath, color = colors.ctaGreen)

        // Rocket window
        drawCircle(
            color = if (colors.isDark) colors.background else Color(0xFF0F172A),
            radius = 7.dp.toPx(),
            center = Offset(cx, ry - 4.dp.toPx())
        )
        drawCircle(
            color = colors.accent,
            radius = 5.dp.toPx(),
            center = Offset(cx, ry - 4.dp.toPx())
        )

        // Nozzle
        drawRoundRect(
            color = if (colors.isDark) Color(0xFF394252) else Color(0xFF1E293B),
            topLeft = Offset(cx - 9.dp.toPx(), ry + 22.dp.toPx()),
            size = Size(18.dp.toPx(), 5.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
    }
}

@Composable
fun SuccessCheckmarkAnimation(
    modifier: Modifier = Modifier
) {
    val colors = LocalPingHookColors.current
    var played by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        played = true
    }

    val scale by animateFloatAsState(
        targetValue = if (played) 1f else 0.3f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 260f),
        label = "check_scale"
    )

    val checkProgress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(durationMillis = 480, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "check_stroke"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse_ring")
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Canvas(modifier = modifier.size(168.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = (size.minDimension * 0.34f) * scale

        // Radiating halo
        drawCircle(
            color = colors.ctaGreen.copy(alpha = 0.14f),
            radius = baseRadius * 1.42f * pulseRadius,
            center = Offset(cx, cy)
        )

        // Solid vibrant circle
        drawCircle(
            brush = Brush.linearGradient(
                listOf(colors.ctaGreen, colors.accent)
            ),
            radius = baseRadius,
            center = Offset(cx, cy)
        )

        // Checkmark segments animated sequentially
        val p1 = Offset(cx - baseRadius * 0.38f, cy + baseRadius * 0.02f)
        val p2 = Offset(cx - baseRadius * 0.08f, cy + baseRadius * 0.32f)
        val p3 = Offset(cx + baseRadius * 0.42f, cy - baseRadius * 0.28f)

        val checkPath = Path().apply {
            moveTo(p1.x, p1.y)
            val firstHalf = (checkProgress * 2f).coerceIn(0f, 1f)
            val midX = p1.x + (p2.x - p1.x) * firstHalf
            val midY = p1.y + (p2.y - p1.y) * firstHalf
            lineTo(midX, midY)

            if (checkProgress > 0.5f) {
                val secondHalf = ((checkProgress - 0.5f) * 2f).coerceIn(0f, 1f)
                val endX = p2.x + (p3.x - p2.x) * secondHalf
                val endY = p2.y + (p3.y - p2.y) * secondHalf
                lineTo(endX, endY)
            }
        }

        drawPath(
            path = checkPath,
            color = colors.onAccent,
            style = Stroke(
                width = 6.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
