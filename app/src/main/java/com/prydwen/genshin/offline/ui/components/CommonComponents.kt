package com.prydwen.genshin.offline.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.prydwen.genshin.offline.R
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.ui.theme.PrydwenColors

fun elementIconRes(element: String): Int? = when (element.lowercase()) {
    "pyro" -> R.drawable.ic_elem_pyro
    "hydro" -> R.drawable.ic_elem_hydro
    "anemo" -> R.drawable.ic_elem_anemo
    "electro" -> R.drawable.ic_elem_electro
    "dendro" -> R.drawable.ic_elem_dendro
    "cryo" -> R.drawable.ic_elem_cryo
    "geo" -> R.drawable.ic_elem_geo
    else -> null
}

@Composable
fun ElementIconBadge(
    element: String,
    size: Dp = 15.dp,
    withBackdrop: Boolean = true,
    modifier: Modifier = Modifier
) {
    val res = elementIconRes(element) ?: return
    val color = PrydwenColors.elementColor(element)
    if (withBackdrop) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Color(0xE00E1014))
                .border(0.75.dp, color.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = res),
                contentDescription = element,
                tint = color,
                modifier = Modifier.size(size * 0.78f)
            )
        }
    } else {
        Icon(
            painter = painterResource(id = res),
            contentDescription = element,
            tint = color,
            modifier = modifier.size(size)
        )
    }
}

/**
 * Editorial Prydwen-style portrait tile: crisp square portrait with an uncovered face,
 * real elemental emblem on the top-right corner, flat constellation tag, 2dp bottom stripe,
 * and optional solid dark nameplate below.
 */
@Composable
fun CharacterPortraitCard(
    entry: TierEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    cardWidthHint: Dp? = null,
    showConstellation: Boolean = true,
    showElementIcon: Boolean = true,
    showNameplate: Boolean = true,
    showNewBadge: Boolean = true
) {
    val hasElement = PrydwenColors.isKnownElement(entry.element)
    val rarityColor = if (entry.rarity >= 5) PrydwenColors.Star5 else PrydwenColors.Star4
    val stripeColor = if (hasElement) PrydwenColors.elementColor(entry.element) else rarityColor

    val rarityGradient = if (entry.rarity >= 5) {
        Brush.verticalGradient(listOf(PrydwenColors.Star5BgTop, PrydwenColors.Star5BgBottom))
    } else {
        Brush.verticalGradient(listOf(PrydwenColors.Star4BgTop, PrydwenColors.Star4BgBottom))
    }

    val initials = entry.name
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }

    val widthDp = cardWidthHint?.value
    val isTiny = compact && widthDp != null && widthDp < 46f
    val isDense = compact && widthDp != null && widthDp < 58f

    val cardShape = RoundedCornerShape(if (isDense) 3.dp else if (compact) 4.dp else 6.dp)
    val badgePadding = when {
        isTiny -> 1.5.dp
        isDense -> 2.dp
        compact -> 2.5.dp
        else -> 4.dp
    }
    val elemSize = when {
        isTiny -> 12.dp
        isDense -> 13.5.dp
        compact -> 15.dp
        else -> 19.dp
    }
    val nameFontSize = when {
        isTiny -> 7.sp
        isDense -> 7.8.sp
        compact -> 8.5.sp
        else -> 11.sp
    }
    val namePadV = when {
        isTiny -> 2.dp
        isDense -> 2.5.dp
        compact -> 3.dp
        else -> 5.dp
    }
    val conFontSize = when {
        isTiny -> 5.8.sp
        isDense -> 6.4.sp
        compact -> 7.sp
        else -> 8.5.sp
    }
    val newFontSize = when {
        isTiny -> 5.sp
        isDense -> 5.5.sp
        compact -> 6.sp
        else -> 7.sp
    }

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(PrydwenColors.SlateElevated)
            .border(1.dp, PrydwenColors.Border, cardShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(rarityGradient)
        ) {
            if (entry.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = entry.imageUrl,
                    contentDescription = entry.name,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        color = PrydwenColors.TextPrimary.copy(alpha = 0.85f),
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isTiny) 11.sp else if (compact) 14.sp else 22.sp
                    )
                }
            }

            // Top-left Constellation tag
            if (showConstellation) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(badgePadding)
                        .background(Color(0xDE0E1014), RoundedCornerShape(2.dp))
                        .padding(horizontal = if (isTiny) 1.5.dp else if (compact) 2.5.dp else 4.dp, vertical = 0.5.dp)
                ) {
                    Text(
                        text = entry.constellation,
                        color = if (entry.constellation == "C0") {
                            PrydwenColors.TextPrimary
                        } else {
                            PrydwenColors.Warning
                        },
                        fontSize = conFontSize,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (conFontSize.value + 1f).sp
                    )
                }
            }

            // Top-right real Element icon badge
            if (showElementIcon && hasElement) {
                ElementIconBadge(
                    element = entry.element,
                    size = elemSize,
                    withBackdrop = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(badgePadding)
                )
            }

            // Bottom-left NEW badge (never overlaps the element icon!)
            if (showNewBadge && entry.isNew) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(badgePadding)
                        .background(PrydwenColors.NewBadge, RoundedCornerShape(2.dp))
                        .padding(horizontal = if (isTiny) 1.5.dp else if (compact) 2.5.dp else 3.5.dp, vertical = 0.5.dp)
                ) {
                    Text(
                        text = "NEW",
                        color = Color.White,
                        fontSize = newFontSize,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = (newFontSize.value + 1f).sp
                    )
                }
            }
        }

        // Crisp 2dp elemental/rarity divider bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isTiny) 1.5.dp else 2.dp)
                .background(stripeColor)
        )

        if (showNameplate) {
            Text(
                text = entry.name,
                color = PrydwenColors.TextPrimary,
                fontSize = nameFontSize,
                fontWeight = FontWeight.SemiBold,
                lineHeight = (nameFontSize.value + 1.5f).sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PrydwenColors.SlateElevated)
                    .padding(horizontal = 2.dp, vertical = namePadV)
            )
        }
    }
}

/**
 * Prydwen Classic tier list tile matching the website screenshot:
 * square portrait, dark element square top-left, NEW/trend badge top-right,
 * constellation badge bottom-right, and compact uppercase tags underneath.
 */
@Composable
fun PrydwenClassicCard(
    entry: TierEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidthHint: Dp? = null,
    showConstellation: Boolean = true,
    showElementIcon: Boolean = true,
    showNewBadge: Boolean = true
) {
    val hasElement = PrydwenColors.isKnownElement(entry.element)
    val rarityGradient = if (entry.rarity >= 5) {
        Brush.verticalGradient(listOf(Color(0xFFCBB894), Color(0xFF8C7352)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF8F6FB8), Color(0xFF5A4278)))
    }
    val initials = entry.name
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }

    val widthDp = cardWidthHint?.value
    val isTiny = widthDp != null && widthDp < 46f
    val elemBoxSize = if (isTiny) 12.dp else 15.dp
    val conFont = if (isTiny) 6.5.sp else 8.sp
    val tagFont = if (isTiny) 6.5.sp else 7.5.sp

    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(rarityGradient)
        ) {
            if (entry.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = entry.imageUrl,
                    contentDescription = entry.name,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = initials,
                        color = Color(0xFF1A1D24),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isTiny) 12.sp else 15.sp
                    )
                }
            }

            // Top-left dark element icon square
            if (showElementIcon && hasElement) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(elemBoxSize)
                        .background(Color(0xDD12141A)),
                    contentAlignment = Alignment.Center
                ) {
                    ElementIconBadge(
                        element = entry.element,
                        size = elemBoxSize * 0.8f,
                        withBackdrop = false
                    )
                }
            }

            // Top-right NEW badge or trend arrow (up/down/watch)
            if (showNewBadge && entry.isNew) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(Color(0xFFE05252))
                        .padding(horizontal = if (isTiny) 2.5.dp else 3.5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "NEW",
                        color = Color.White,
                        fontSize = if (isTiny) 5.5.sp else 6.8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = if (isTiny) 6.5.sp else 7.8.sp
                    )
                }
            } else if (entry.trend.isNotBlank()) {
                val (bg, symbol) = when (entry.trend) {
                    "up" -> Color(0xFF4CA978) to "↑"
                    "down" -> Color(0xFFE05252) to "↓"
                    "watch" -> Color(0xFFE05252) to "◉"
                    else -> Color.Transparent to ""
                }
                if (symbol.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(elemBoxSize)
                            .background(bg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = symbol,
                            color = Color.White,
                            fontSize = if (isTiny) 7.5.sp else 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 9.sp
                        )
                    }
                }
            }

            // Bottom-right constellation tag (C0 / C1 / C2 / C6)
            if (showConstellation) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .background(Color(0xD8151820))
                        .padding(horizontal = if (isTiny) 2.dp else 3.dp, vertical = 0.5.dp)
                ) {
                    Text(
                        text = entry.constellation,
                        color = Color.White,
                        fontSize = conFont,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (conFont.value + 1f).sp
                    )
                }
            }
        }

        // Uppercase tag labels directly beneath portrait (matching Prydwen Classic)
        if (entry.tags.isNotEmpty()) {
            val tagText = entry.tags.joinToString(", ") { it.uppercase() }
            val tagColor = if (entry.tags.any { it.contains("expert", true) || it.contains("partner", true) }) {
                Color(0xFFE0A458)
            } else {
                Color(0xFF63C79A)
            }
            Text(
                text = tagText,
                color = tagColor,
                fontSize = tagFont,
                fontWeight = FontWeight.Bold,
                lineHeight = (tagFont.value + 1.5f).sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 1.dp)
            )
        }
    }
}

@Composable
fun CharacterAvatar(
    name: String,
    element: String,
    imageUrl: String,
    rarity: Int = 5,
    size: Dp = 44.dp
) {
    val hasElement = PrydwenColors.isKnownElement(element)
    val accent = if (hasElement) {
        PrydwenColors.elementColor(element)
    } else if (rarity >= 5) {
        PrydwenColors.Star5
    } else {
        PrydwenColors.Star4
    }
    val rarityBg = if (rarity >= 5) {
        Brush.verticalGradient(listOf(PrydwenColors.Star5BgTop, PrydwenColors.Star5BgBottom))
    } else {
        Brush.verticalGradient(listOf(PrydwenColors.Star4BgTop, PrydwenColors.Star4BgBottom))
    }
    val initials = name
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }

    val shape = RoundedCornerShape(6.dp)

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(rarityBg)
            .border(1.dp, PrydwenColors.Border, shape),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                color = PrydwenColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.34f).sp
            )
        }
        if (hasElement) {
            ElementIconBadge(
                element = element,
                size = (size.value * 0.34f).coerceIn(13f, 20f).dp,
                withBackdrop = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.5.dp)
                .background(accent)
        )
    }
}

@Composable
fun IconSlotBox(
    iconUrl: String,
    fallbackText: String,
    accent: Color = PrydwenColors.Accent,
    size: Dp = 40.dp
) {
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(PrydwenColors.ObsidianBg)
            .border(1.dp, accent.copy(alpha = 0.35f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (iconUrl.isNotBlank()) {
            AsyncImage(
                model = iconUrl,
                contentDescription = fallbackText,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
            )
        } else {
            Text(
                text = fallbackText.take(2).uppercase(),
                color = accent,
                fontSize = (size.value * 0.28f).sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

/**
 * Solid matte tier block (no neon glow or outline capsule).
 */
@Composable
fun TierBadge(tier: String, modifier: Modifier = Modifier) {
    val color = PrydwenColors.tierColor(tier)
    Box(
        modifier = modifier
            .background(color, RoundedCornerShape(3.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = tier,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.5.sp,
            letterSpacing = 0.3.sp
        )
    }
}

@Composable
fun SmallPill(
    text: String,
    backgroundColor: Color = PrydwenColors.SlateElevated,
    contentColor: Color = PrydwenColors.TextSecondary,
    borderColor: Color = PrydwenColors.Border
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun StatBarRow(
    label: String,
    value: String,
    ratio: Float,
    accent: Color = PrydwenColors.Accent
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = PrydwenColors.TextSecondary,
                fontSize = 12.sp
            )
            Text(
                text = value,
                color = PrydwenColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(PrydwenColors.ObsidianBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio.coerceIn(0.05f, 1f))
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    accent: Color = PrydwenColors.Accent,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(PrydwenColors.SlateSurface)
            .border(1.dp, PrydwenColors.Border, RoundedCornerShape(6.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(12.dp)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                color = PrydwenColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                letterSpacing = 0.6.sp
            )
        }
        HorizontalDivider(color = PrydwenColors.Hairline, thickness = 1.dp)
        Box(modifier = Modifier.padding(12.dp)) {
            content()
        }
    }
}

@Composable
fun VerificationRequiredDialog(
    message: String,
    onOpenBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(8.dp),
        containerColor = PrydwenColors.SlateSurface,
        titleContentColor = PrydwenColors.TextPrimary,
        textContentColor = PrydwenColors.TextSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Public,
                contentDescription = null,
                tint = PrydwenColors.Warning
            )
        },
        title = { Text("Browser verification required", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = { Text(message, fontSize = 13.sp, lineHeight = 19.sp) },
        confirmButton = {
            Button(
                onClick = onOpenBrowser,
                shape = RoundedCornerShape(5.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrydwenColors.Accent)
            ) {
                Text("Open Browser View", color = PrydwenColors.ObsidianBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Use Offline Cache", color = PrydwenColors.TextSecondary)
            }
        }
    )
}
