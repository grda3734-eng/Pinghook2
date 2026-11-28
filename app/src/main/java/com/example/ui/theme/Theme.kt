package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.AccentOption
import com.example.data.model.ThemeMode

@Immutable
data class PingHookColors(
    val isDark: Boolean,
    val background: Color,
    val cardSurface: Color,
    val surfaceElevated: Color,
    val bottomBar: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val ctaGreen: Color,
    val onAccent: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val warning: Color,
    val error: Color
)

val LocalPingHookColors = staticCompositionLocalOf {
    PingHookColors(
        isDark = true,
        background = CharcoalBackground,
        cardSurface = CharcoalSurface,
        surfaceElevated = CharcoalSurfaceElevated,
        bottomBar = CharcoalBottomBar,
        border = CharcoalBorder,
        textPrimary = CharcoalTextPrimary,
        textSecondary = CharcoalTextSecondary,
        accent = NeonMintGreen,
        ctaGreen = NeonMintGreen,
        onAccent = Color(0xFF061B14),
        badgeBg = BadgeGreenBgDark,
        badgeText = BadgeGreenTextDark,
        warning = AmberWarning,
        error = CoralError
    )
}

@Composable
fun PingHookTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentOption: AccentOption = AccentOption.NEON_GREEN,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val accentColor = when (accentOption) {
        AccentOption.TEAL_CYAN -> if (isDark) NeonTealCyan else NeonTealCyanLight
        AccentOption.NEON_GREEN -> if (isDark) NeonMintGreen else NeonMintGreenLight
        AccentOption.ELECTRIC_PURPLE -> if (isDark) ElectricPurple else ElectricPurpleLight
    }

    val onAccent = if (!isDark || accentOption == AccentOption.ELECTRIC_PURPLE) {
        Color.White
    } else {
        Color(0xFF061B14)
    }

    val pingHookColors = if (isDark) {
        PingHookColors(
            isDark = true,
            background = CharcoalBackground,
            cardSurface = CharcoalSurface,
            surfaceElevated = CharcoalSurfaceElevated,
            bottomBar = CharcoalBottomBar,
            border = CharcoalBorder,
            textPrimary = CharcoalTextPrimary,
            textSecondary = CharcoalTextSecondary,
            accent = accentColor,
            ctaGreen = if (accentOption == AccentOption.ELECTRIC_PURPLE) accentColor else NeonMintGreen,
            onAccent = onAccent,
            badgeBg = BadgeGreenBgDark,
            badgeText = BadgeGreenTextDark,
            warning = AmberWarning,
            error = CoralError
        )
    } else {
        PingHookColors(
            isDark = false,
            background = LightBackground,
            cardSurface = LightSurface,
            surfaceElevated = LightSurfaceElevated,
            bottomBar = LightBottomBar,
            border = LightBorder,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            accent = accentColor,
            ctaGreen = if (accentOption == AccentOption.ELECTRIC_PURPLE) accentColor else NeonMintGreenLight,
            onAccent = Color.White,
            badgeBg = BadgeGreenBgLight,
            badgeText = BadgeGreenTextLight,
            warning = AmberWarningLight,
            error = CoralErrorLight
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accentColor,
            onPrimary = onAccent,
            secondary = NeonTealCyan,
            onSecondary = Color(0xFF04191D),
            background = CharcoalBackground,
            onBackground = CharcoalTextPrimary,
            surface = CharcoalSurface,
            onSurface = CharcoalTextPrimary,
            surfaceVariant = CharcoalSurfaceElevated,
            onSurfaceVariant = CharcoalTextSecondary,
            outline = CharcoalBorder,
            error = CoralError
        )
    } else {
        lightColorScheme(
            primary = accentColor,
            onPrimary = Color.White,
            secondary = NeonTealCyanLight,
            onSecondary = Color.White,
            background = LightBackground,
            onBackground = LightTextPrimary,
            surface = LightSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = LightSurfaceElevated,
            onSurfaceVariant = LightTextSecondary,
            outline = LightBorder,
            error = CoralErrorLight
        )
    }

    CompositionLocalProvider(LocalPingHookColors provides pingHookColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
