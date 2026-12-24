package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalLiquidGlassEnabled = staticCompositionLocalOf { true }

private val BlackColorScheme = darkColorScheme(
    primary = CyanGlow,
    onPrimary = VoidBlack,
    primaryContainer = CardSurfaceDark,
    onPrimaryContainer = CyanGlow,
    secondary = IndigoAura,
    onSecondary = VoidBlack,
    secondaryContainer = CardSurfaceDark,
    onSecondaryContainer = IndigoAura,
    tertiary = VioletNebula,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = DeepObsidian,
    onSurface = TextPrimary,
    surfaceVariant = CardSurfaceDark,
    onSurfaceVariant = TextSecondary,
    outline = CardBorderSubtle,
    outlineVariant = GlassWhite10
)

fun resolveAvatarAccentColor(key: String): Color {
    return when (key.lowercase()) {
        "indigo" -> IndigoAura
        "emerald" -> GeometryEmerald
        "gold" -> GoldCoin
        "violet" -> VioletNebula
        "pink" -> PinkNova
        else -> CyanGlow
    }
}

@Composable
fun MyApplicationTheme(
    liquidGlassEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalLiquidGlassEnabled provides liquidGlassEnabled
    ) {
        MaterialTheme(
            colorScheme = BlackColorScheme,
            typography = Typography,
            content = content
        )
    }
}
