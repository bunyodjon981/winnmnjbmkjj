package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ShieldColors(
    val active: Color,
    val activeGlow: Color,
    val blocked: Color,
    val blockedContainer: Color,
    val waiting: Color,
    val waitingContainer: Color,
    val cardBorder: Color,
    val heroOverlayStart: Color,
    val heroOverlayEnd: Color
)

private val DarkShieldColors = ShieldColors(
    active = EmeraldBright,
    activeGlow = EmeraldPrimary,
    blocked = CoralAlert,
    blockedContainer = CoralContainerDark,
    waiting = AmberWaiting,
    waitingContainer = AmberContainerDark,
    cardBorder = SlateBorder,
    heroOverlayStart = Color(0xE6090D16),
    heroOverlayEnd = Color(0x99090D16)
)

private val LightShieldColors = ShieldColors(
    active = EmeraldPrimaryLight,
    activeGlow = EmeraldPrimary,
    blocked = CoralAlertLight,
    blockedContainer = CoralContainerLight,
    waiting = AmberWaiting,
    waitingContainer = Color(0xFFFEF3C7),
    cardBorder = LightBorder,
    heroOverlayStart = Color(0xEB0B1324),
    heroOverlayEnd = Color(0xAA0B1324)
)

val LocalShieldColors = staticCompositionLocalOf { DarkShieldColors }

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF022C22),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = CyanSecondary,
    onSecondary = Color(0xFF082F49),
    secondaryContainer = CyanContainerDark,
    onSecondaryContainer = OnCyanContainerDark,
    tertiary = CoralAlert,
    onTertiary = Color.White,
    tertiaryContainer = CoralContainerDark,
    onTertiaryContainer = OnCoralContainerDark,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = SlateBorder
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = CyanSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = OnCyanContainerLight,
    tertiary = CoralAlertLight,
    onTertiary = Color.White,
    tertiaryContainer = CoralContainerLight,
    onTertiaryContainer = OnCoralContainerLight,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightBorder
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ReklamasizTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val shieldColors = if (darkTheme) DarkShieldColors else LightShieldColors

    CompositionLocalProvider(LocalShieldColors provides shieldColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
