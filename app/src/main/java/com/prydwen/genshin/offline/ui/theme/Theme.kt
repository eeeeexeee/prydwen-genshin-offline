package com.prydwen.genshin.offline.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PrydwenColors {
    // Matte neutral charcoal/obsidian palette (no blue-neon AI glow)
    val ObsidianBg = Color(0xFF0E1014)
    val SlateSurface = Color(0xFF14171D)
    val SlateElevated = Color(0xFF1B1F27)
    val SlateCardHover = Color(0xFF222732)
    val Border = Color(0xFF2A303C)
    val Hairline = Color(0xFF222732)

    // Restrained neutral-steel brand accent
    val Accent = Color(0xFF8EA8D8)
    val AccentDim = Color(0xFF252D3D)

    val TextPrimary = Color(0xFFECEFF4)
    val TextSecondary = Color(0xFF969EAC)
    val TextMuted = Color(0xFF666F7E)

    val Positive = Color(0xFF4CA978)
    val Negative = Color(0xFFD95B5B)
    val Warning = Color(0xFFD6A445)

    // Muted Genshin rarity accents
    val Star5 = Color(0xFFC89B3C)
    val Star5BgTop = Color(0xFF5A431F)
    val Star5BgBottom = Color(0xFF2A2115)
    val Star4 = Color(0xFF8A6EC9)
    val Star4BgTop = Color(0xFF3E305E)
    val Star4BgBottom = Color(0xFF1F1A2C)
    val NewBadge = Color(0xFF249672)

    // Refined matte elemental colors
    val Pyro = Color(0xFFD9644A)
    val Hydro = Color(0xFF3A94D6)
    val Anemo = Color(0xFF46B59A)
    val Electro = Color(0xFF9A6FD6)
    val Dendro = Color(0xFF77B848)
    val Cryo = Color(0xFF67BFD4)
    val Geo = Color(0xFFD6A640)
    val Unknown = Color(0xFF6E7787)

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

    // Solid matte tier block colors matching editorial tier tables
    fun tierColor(tier: String): Color = when (tier.uppercase()) {
        "T0" -> Color(0xFFC43B43)
        "T0.5" -> Color(0xFFCC6830)
        "T1" -> Color(0xFFBF922E)
        "T1.5" -> Color(0xFF9B9130)
        "T2" -> Color(0xFF3D8F56)
        "T3" -> Color(0xFF3A75AD)
        "T4" -> Color(0xFF5A6373)
        "T5" -> Color(0xFF424956)
        else -> Color(0xFF4A5363)
    }

    fun tierSubtitle(tier: String): String = when (tier.uppercase()) {
        "T0", "T0.5" -> "Apex"
        "T1", "T1.5", "T2" -> "Meta"
        "T3", "T4" -> "Off-Meta"
        "T5" -> "Niche"
        else -> ""
    }

    fun roleColor(role: String): Color = when {
        role.contains("On-Field", ignoreCase = true) -> Color(0xFFD9644A)
        role.contains("Damage Support", ignoreCase = true) -> Color(0xFFD6A445)
        role.contains("Pure Support", ignoreCase = true) || role.contains("Sustain", ignoreCase = true) -> Color(0xFF46B59A)
        else -> TextSecondary
    }

    // Subtle column background tints so DPS / Damage Support / Sustain look clearly separated
    fun roleColumnTint(role: String): Color = when {
        role.contains("On-Field", ignoreCase = true) -> Color(0xFF1F191C)
        role.contains("Damage Support", ignoreCase = true) -> Color(0xFF1B1E26)
        role.contains("Pure Support", ignoreCase = true) || role.contains("Sustain", ignoreCase = true) -> Color(0xFF182124)
        else -> SlateSurface
    }

    fun roleHeaderTint(role: String): Color = when {
        role.contains("On-Field", ignoreCase = true) -> Color(0xFF281D21)
        role.contains("Damage Support", ignoreCase = true) -> Color(0xFF21242E)
        role.contains("Pure Support", ignoreCase = true) || role.contains("Sustain", ignoreCase = true) -> Color(0xFF1C272B)
        else -> Color(0xFF111419)
    }

    // Vibrant coral/amber/emerald colors matching Prydwen's vertical tier sidebar
    fun classicTierColor(tier: String): Color = when (tier.uppercase()) {
        "T0" -> Color(0xFFE05252)
        "T0.5" -> Color(0xFFE86F5C)
        "T1" -> Color(0xFFE3A140)
        "T1.5" -> Color(0xFFC9B03C)
        "T2" -> Color(0xFF54A86B)
        "T3" -> Color(0xFF4A8AC4)
        "T4" -> Color(0xFF6B7485)
        "T5" -> Color(0xFF4E5563)
        else -> Color(0xFF525A68)
    }
}

private val PrydwenDarkScheme = darkColorScheme(
    primary = PrydwenColors.Accent,
    onPrimary = Color(0xFF0E1014),
    primaryContainer = PrydwenColors.AccentDim,
    onPrimaryContainer = PrydwenColors.TextPrimary,
    secondary = PrydwenColors.Anemo,
    onSecondary = Color(0xFF0E1014),
    background = PrydwenColors.ObsidianBg,
    onBackground = PrydwenColors.TextPrimary,
    surface = PrydwenColors.SlateSurface,
    onSurface = PrydwenColors.TextPrimary,
    surfaceVariant = PrydwenColors.SlateElevated,
    onSurfaceVariant = PrydwenColors.TextSecondary,
    outline = PrydwenColors.Border,
    error = PrydwenColors.Negative,
    onError = Color(0xFF0E1014)
)

@Composable
fun PrydwenGenshinTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PrydwenDarkScheme,
        content = content
    )
}
