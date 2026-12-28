package com.prydwen.genshin.offline.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PrydwenColors {
    val ObsidianBg = Color(0xFF090C12)
    val SlateSurface = Color(0xFF101520)
    val SlateElevated = Color(0xFF171E2E)
    val SlateCardHover = Color(0xFF1F283D)
    val Border = Color(0xFF232C40)
    val Hairline = Color(0xFF1C2435)
    val Accent = Color(0xFF7FA3FF)
    val AccentDim = Color(0xFF1E2D52)
    val TextPrimary = Color(0xFFF1F5FB)
    val TextSecondary = Color(0xFF9AA7BD)
    val TextMuted = Color(0xFF66738B)
    val Positive = Color(0xFF4CD48B)
    val Negative = Color(0xFFFF6B6B)
    val Warning = Color(0xFFF2BC4E)
    val Star5 = Color(0xFFE9B957)
    val Star5BgTop = Color(0xFF6B4C1F)
    val Star5BgBottom = Color(0xFF2A2116)
    val Star4 = Color(0xFFA686F0)
    val Star4BgTop = Color(0xFF473672)
    val Star4BgBottom = Color(0xFF1E1A2E)
    val NewBadge = Color(0xFF2AE3A6)

    // Elemental accents
    val Pyro = Color(0xFFF47152)
    val Hydro = Color(0xFF3DAEFF)
    val Anemo = Color(0xFF4FD6B5)
    val Electro = Color(0xFFB582FF)
    val Dendro = Color(0xFF8FD952)
    val Cryo = Color(0xFF7BDDF5)
    val Geo = Color(0xFFF4BE4D)
    val Unknown = Color(0xFF7A879E)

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

    fun isKnownElement(element: String): Boolean =
        element.lowercase() in setOf("pyro", "hydro", "anemo", "electro", "dendro", "cryo", "geo")

    fun tierColor(tier: String): Color = when (tier.uppercase()) {
        "T0" -> Color(0xFFFF5964)
        "T0.5" -> Color(0xFFFF8E4D)
        "T1" -> Color(0xFFF4BD4F)
        "T1.5" -> Color(0xFFD9C64E)
        "T2" -> Color(0xFF5DC977)
        "T3" -> Color(0xFF4CA8EB)
        "T4" -> Color(0xFF8A96AB)
        "T5" -> Color(0xFF5F6A7E)
        else -> Accent
    }

    fun tierSubtitle(tier: String): String = when (tier.uppercase()) {
        "T0", "T0.5" -> "Apex"
        "T1", "T1.5", "T2" -> "Meta"
        "T3", "T4" -> "Off-Meta"
        "T5" -> "Forgotten"
        else -> ""
    }

    fun roleColor(role: String): Color = when {
        role.contains("On-Field", ignoreCase = true) -> Color(0xFFFF7A66)
        role.contains("Damage Support", ignoreCase = true) -> Color(0xFFFFBD59)
        role.contains("Pure Support", ignoreCase = true) || role.contains("Sustain", ignoreCase = true) -> Color(0xFF58D4A8)
        else -> Accent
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
