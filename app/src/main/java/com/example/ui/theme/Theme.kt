package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val AppleSquircleShapes = Shapes(
    // iOS-like generous corner radii (widgets 22, sheets 28-38).
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(38.dp)
)

private val CoralDarkScheme = darkColorScheme(
    primary = AccentCoral,
    onPrimary = Color(0xFF180406),
    primaryContainer = Color(0xFF3A1A1C),
    onPrimaryContainer = Color(0xFFFFB4AE),
    secondary = AccentSky,
    onSecondary = Color(0xFF001F29),
    secondaryContainer = Color(0xFF15303D),
    onSecondaryContainer = Color(0xFFB8ECFF),
    tertiary = AccentGold,
    onTertiary = Color(0xFF241A00),
    background = DockObsidian,
    onBackground = TacticalWhite,
    surface = DockSlate,
    onSurface = TacticalWhite,
    surfaceVariant = DockCard,
    onSurfaceVariant = TextSecondary,
    outline = DividerSlate
)

private val SkyDarkScheme = CoralDarkScheme.copy(
    primary = AccentSky,
    onPrimary = Color(0xFF001E28),
    primaryContainer = Color(0xFF0C3144),
    onPrimaryContainer = Color(0xFFC2F0FF),
    secondary = AppleSkyBlue
)

private val GoldDarkScheme = CoralDarkScheme.copy(
    primary = AccentGold,
    onPrimary = Color(0xFF221800),
    primaryContainer = Color(0xFF3B2C06),
    onPrimaryContainer = Color(0xFFFFE58F),
    secondary = AccentSky
)

private val VioletDarkScheme = CoralDarkScheme.copy(
    primary = AccentViolet,
    onPrimary = Color(0xFF1F092E),
    primaryContainer = Color(0xFF35154C),
    onPrimaryContainer = Color(0xFFE9C7FF),
    secondary = AccentSky
)

// Daylight Frosted Glass Light Color Schemes (Sunrise to Sunset)
private val CoralLightScheme = lightColorScheme(
    primary = Color(0xFFE12D39),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3E5),
    onPrimaryContainer = Color(0xFF68050F),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = AppleDaylightBg,
    onBackground = AppleDaylightInkPrimary,
    surface = AppleDaylightSurface,
    onSurface = AppleDaylightInkPrimary,
    surfaceVariant = AppleDaylightCard,
    onSurfaceVariant = AppleDaylightInkSecondary,
    outline = AppleDaylightBorder
)

private val SkyLightScheme = CoralLightScheme.copy(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF082F49),
    secondary = Color(0xFF0369A1)
)

private val GoldLightScheme = CoralLightScheme.copy(
    primary = Color(0xFFD97706),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF78350F),
    secondary = Color(0xFF0284C7)
)

private val VioletLightScheme = CoralLightScheme.copy(
    primary = Color(0xFF9333EA),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3E8FF),
    onPrimaryContainer = Color(0xFF4C1D95),
    secondary = Color(0xFF0284C7)
)

private val NightRedDarkScheme = CoralDarkScheme.copy(
    primary = NightRed,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF2B080A),
    onPrimaryContainer = Color(0xFFFF8A84),
    secondary = Color(0xFFFF6961),
    tertiary = Color(0xFFFF453A),
    onBackground = Color(0xFFFF6961),
    onSurface = Color(0xFFFF6961),
    onSurfaceVariant = Color(0xFFB8423E)
)

@Composable
fun MyApplicationTheme(
    isLightTheme: Boolean = false,
    nightRedMode: Boolean = false,
    agentTheme: String = "CORAL",
    content: @Composable () -> Unit
) {
    // Always keep the dark StandBy theme active at all times
    val effectiveLight = false
    val colorScheme = when {
        nightRedMode -> NightRedDarkScheme
        else -> when (com.example.data.preferences.AccentTheme.fromKey(agentTheme)) {
            com.example.data.preferences.AccentTheme.SKY -> SkyDarkScheme
            com.example.data.preferences.AccentTheme.GOLD -> GoldDarkScheme
            com.example.data.preferences.AccentTheme.VIOLET -> VioletDarkScheme
            com.example.data.preferences.AccentTheme.CORAL -> CoralDarkScheme
        }
    }

    CompositionLocalProvider(LocalIsLightTheme provides effectiveLight) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppleSquircleShapes
        ) {
            // Replace the Material ripple with iOS-style press-to-shrink feedback.
            CompositionLocalProvider(
                androidx.compose.foundation.LocalIndication provides IosPressIndication,
                content = content
            )
        }
    }
}

