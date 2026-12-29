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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.ui.theme.PrydwenColors

/**
 * Editorial Prydwen-style portrait tile: crisp square portrait with an uncovered face,
 * flat corner tags, subtle rarity backdrop, 2dp bottom stripe, and solid dark nameplate below.
 */
@Composable
fun CharacterPortraitCard(
    entry: TierEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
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

    val cardShape = RoundedCornerShape(if (compact) 4.dp else 6.dp)
    val badgePadding = if (compact) 3.dp else 4.dp
    val nameFontSize = if (compact) 9.sp else 11.sp
    val namePadV = if (compact) 3.5.dp else 5.dp
    val conFontSize = if (compact) 7.5.sp else 8.5.sp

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
                        fontSize = if (compact) 15.sp else 22.sp
                    )
                }
            }

            // Flat top-left constellation tag
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(badgePadding)
                    .background(Color(0xDE0E1014), RoundedCornerShape(2.dp))
                    .padding(horizontal = if (compact) 3.dp else 4.dp, vertical = 1.dp)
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

            // Flat top-right NEW flag or element square
            if (entry.isNew) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(badgePadding)
                        .background(PrydwenColors.NewBadge, RoundedCornerShape(2.dp))
                        .padding(horizontal = if (compact) 2.5.dp else 3.5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "NEW",
                        color = Color.White,
                        fontSize = if (compact) 6.5.sp else 7.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = if (compact) 7.5.sp else 8.5.sp
                    )
                }
            } else if (hasElement) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (compact) 3.5.dp else 4.5.dp)
                        .size(if (compact) 6.5.dp else 8.dp)
                        .background(stripeColor, RoundedCornerShape(1.5.dp))
                        .border(0.75.dp, Color(0xCC0E1014), RoundedCornerShape(1.5.dp))
                )
            }
        }

        // Crisp 2dp elemental/rarity divider bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(stripeColor)
        )

        // Solid dark nameplate (never covers character face)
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
                .padding(horizontal = 3.dp, vertical = namePadV)
        )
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
        // Subtle 2.5dp bottom rarity/element edge bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.5.dp)
                .background(accent)
        )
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
