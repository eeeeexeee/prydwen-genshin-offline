package com.prydwen.genshin.offline.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PrydwenColors {
    val ObsidianBg = Color(0xFF0B0E14)
    val SlateSurface = Color(0xFF131823)
    val SlateElevated = Color(0xFF1B2232)
    val SlateCardHover = Color(0xFF212A3D)
    val Border = Color(0xFF263044)
    val Accent = Color(0xFF7C9EFF)
    val AccentDim = Color(0xFF283A63)
    val TextPrimary = Color(0xFFEDF1F7)
    val TextSecondary = Color(0xFF9AA6BA)
    val TextMuted = Color(0xFF6B768B)
    val Positive = Color(0xFF56C987)
    val Negative = Color(0xFFF26C6C)
    val Warning = Color(0xFFF0B948)
    val Star5 = Color(0xFFE6B655)
    val Star4 = Color(0xFF9C7CE8)
    val NewBadge = Color(0xFF3FD1A5)

    // Elemental accents
    val Pyro = Color(0xFFF26C4F)
    val Hydro = Color(0xFF38A7FF)
    val Anemo = Color(0xFF52D1B2)
    val Electro = Color(0xFFB07CFF)
    val Dendro = Color(0xFF8BD450)
    val Cryo = Color(0xFF7AD7F0)
    val Geo = Color(0xFFF0B948)
    val Unknown = Color(0xFF8A94A8)

    fun elementColor(element: String): Color = when (element.lowercase()) {
        "pyro" -> Pyro
        "hydro" -> Hydro
        "anemo" -> Anemo
        "electro" -> Electro
        "dendro" -> Dendro
        "cryo" -> Cryo
        "geo" -> Geo
        else -> Unknown
    }

    fun tierColor(tier: String): Color = when (tier.uppercase()) {
        "T0" -> Color(0xFFFF5A5F)
        "T0.5" -> Color(0xFFFF8A4C)
        "T1" -> Color(0xFFF2B84B)
        "T1.5" -> Color(0xFFD4C34E)
        "T2" -> Color(0xFF62C370)
        "T3" -> Color(0xFF4FA3E3)
        "T4" -> Color(0xFF8B95A8)
        "T5" -> Color(0xFF616A7A)
        else -> Accent
    }

    fun tierSubtitle(tier: String): String = when (tier.uppercase()) {
        "T0", "T0.5" -> "Apex characters"
        "T1", "T1.5", "T2" -> "Meta characters"
        "T3", "T4" -> "Off-Meta characters"
        "T5" -> "The Forgotten Ones"
        else -> ""
    }
}

private val PrydwenDarkScheme = darkColorScheme(
    primary = PrydwenColors.Accent,
    onPrimary = Color(0xFF0A1020),
    primaryContainer = PrydwenColors.AccentDim,
    onPrimaryContainer = PrydwenColors.TextPrimary,
    secondary = PrydwenColors.Anemo,
    onSecondary = Color(0xFF061614),
    background = PrydwenColors.ObsidianBg,
    onBackground = PrydwenColors.TextPrimary,
    surface = PrydwenColors.SlateSurface,
    onSurface = PrydwenColors.TextPrimary,
    surfaceVariant = PrydwenColors.SlateElevated,
    onSurfaceVariant = PrydwenColors.TextSecondary,
    outline = PrydwenColors.Border,
    error = PrydwenColors.Negative,
    onError = Color(0xFF200A0A)
)

@Composable
fun PrydwenGenshinTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PrydwenDarkScheme,
        content = content
    )
}
