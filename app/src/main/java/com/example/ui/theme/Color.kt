package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Velora — Obsidian Velvet & Aurora Luxury Palette
val ObsidianNight = Color(0xFF0A0612)
val DeepVelvet = Color(0xFF120B21)
val VelvetSurface = Color(0xFF1A1130)
val VelvetSurfaceHigh = Color(0xFF241840)
val VelvetSurfaceHighest = Color(0xFF2E2050)
val VelvetBorder = Color(0xFF392862)
val VelvetDivider = Color(0xFF271B45)

// Signature Accents
val AuroraPink = Color(0xFFFF4D8D)
val AuroraPinkSoft = Color(0xFFFF7BAC)
val ElectricViolet = Color(0xFF8B5CF6)
val RoyalViolet = Color(0xFF6D28D9)
val DeepPlum = Color(0xFF4C1D95)

// Semantic Status & Gold Currency
val ChampagneGold = Color(0xFFF6C453)
val ChampagneGoldDark = Color(0xFF3D2E0C)
val EmeraldLive = Color(0xFF22C55E)
val EmeraldLiveDark = Color(0xFF0D2E1B)
val AmberPending = Color(0xFFF59E0B)
val AmberPendingDark = Color(0xFF352408)
val CrimsonAlert = Color(0xFFEF4444)
val CrimsonAlertDark = Color(0xFF381014)
val SkyInfo = Color(0xFF38BDF8)

// Text Hierarchy (high contrast on obsidian)
val PearlWhite = Color(0xFFF9F6FF)
val MistLavender = Color(0xFFC4B5DD)
val MutedPlum = Color(0xFF8B7BA8)

// Reusable Brand Gradients
val VeloraPrimaryGradient = Brush.linearGradient(
    colors = listOf(AuroraPink, ElectricViolet)
)

val VeloraGoldGradient = Brush.linearGradient(
    colors = listOf(Color(0xFFFFDE8A), ChampagneGold, Color(0xFFD99A26))
)

val VeloraSurfaceGlowGradient = Brush.verticalGradient(
    colors = listOf(Color(0xFF1D1236), ObsidianNight)
)
