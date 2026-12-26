package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val ObsidianVoid = Color(0xFF060810)
val ObsidianSurface = Color(0xFF0B0E1A)
val ElevatedSlate = Color(0xFF141929)
val ElevatedSlateHigh = Color(0xFF1E253B)

val TextPrimary = Color(0xFFF5F7FF)
val TextSecondary = Color(0x99F5F7FF) // 60% opacity per design spec
val TextTertiary = Color(0x66F5F7FF)

val GlassWhiteLow = Color(0x12FFFFFF)
val GlassWhiteMid = Color(0x1CFFFFFF)
val GlassWhiteHigh = Color(0x28FFFFFF)
val GlassRimBright = Color(0x66FFFFFF)
val GlassRimSoft = Color(0x1AFFFFFF)

val StatusSuccess = Color(0xFF34D399)
val StatusWarning = Color(0xFFFBBF24)
val StatusError = Color(0xFFF87171)

data class AccentPreset(
    val name: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color
)

val AccentPresets = listOf(
    AccentPreset("Glacier Cyan", Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF2DD4BF)),
    AccentPreset("Prism Violet", Color(0xFFA78BFA), Color(0xFF38BDF8), Color(0xFFF472B6)),
    AccentPreset("Solar Amber", Color(0xFFFBBF24), Color(0xFFFB7185), Color(0xFF38BDF8)),
    AccentPreset("Emerald Aura", Color(0xFF34D399), Color(0xFF22D3EE), Color(0xFF818CF8)),
    AccentPreset("Crimson Neon", Color(0xFFFB7185), Color(0xFFA78BFA), Color(0xFFFBBF24))
)
