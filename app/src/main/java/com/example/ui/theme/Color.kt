package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Deep Dark Palette (default Black theme)
val VoidBlack = Color(0xFF070A11)
val DeepObsidian = Color(0xFF0D121F)
val DarkNavySurface = Color(0xFF131B2E)
val CardSurfaceDark = Color(0xFF1A233A)
val CardBorderSubtle = Color(0xFF2E3B59)

// Ambient Aurora & Neon Accents
val CyanGlow = Color(0xFF22D3EE)
val ElectricBlue = Color(0xFF38BDF8)
val IndigoAura = Color(0xFF818CF8)
val VioletNebula = Color(0xFFA78BFA)
val PinkNova = Color(0xFFF472B6)

// Subject Colors
val PhysicsCyan = Color(0xFF00E5FF)
val AlgebraViolet = Color(0xFFB388FF)
val GeometryEmerald = Color(0xFF00E676)
val StatisticsOrange = Color(0xFFFF7A45)

fun subjectAccentColor(subject: String): Color {
    return when (subject) {
        "Физика" -> PhysicsCyan
        "Алгебра" -> AlgebraViolet
        "Геометрия" -> GeometryEmerald
        "Статистика" -> StatisticsOrange
        else -> CyanGlow
    }
}

// Coins & Premium Amber Gold
val GoldCoin = Color(0xFFFFC107)
val GoldCoinGlow = Color(0xFFFFD54F)
val AmberBronze = Color(0xFFFF8F00)

// Text Colors
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextTertiary = Color(0xFF64748B)

// Glassmorphism Liquid Highlights
val GlassWhite10 = Color(0x1AFFFFFF)
val GlassWhite20 = Color(0x33FFFFFF)
val GlassBorder = Color(0x40FFFFFF)
val GlassShine = Color(0x2567E8F9)
