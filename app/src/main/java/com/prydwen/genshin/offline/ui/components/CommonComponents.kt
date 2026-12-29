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

@Composable
fun CharacterPortraitCard(
    entry: TierEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val hasElement = PrydwenColors.isKnownElement(entry.element)
    val accent = if (hasElement) {
        PrydwenColors.elementColor(entry.element)
    } else if (entry.rarity >= 5) {
        PrydwenColors.Star5
    } else {
        PrydwenColors.Star4
    }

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

    val cornerRadius = if (compact) 8.dp else 12.dp
    val cardShape = RoundedCornerShape(cornerRadius)
    val badgePadding = if (compact) 3.dp else 5.dp
    val scrimHeight = if (compact) 38.dp else 54.dp
    val nameFontSize = if (compact) 9.sp else 11.sp
    val nameLineHeight = if (compact) 10.sp else 12.5.sp
    val tagFontSize = if (compact) 7.5.sp else 8.5.sp
    val conFontSize = if (compact) 7.5.sp else 9.sp
    val newFontSize = if (compact) 7.sp else 8.5.sp
    val dotSize = if (compact) 7.5.dp else 10.dp
    val stripeHeight = if (compact) 2.dp else 2.5.dp

    Column(
        modifier = modifier
            .clip(cardShape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (compact) 0.88f else 0.86f)
                .clip(cardShape)
                .background(rarityGradient)
                .border(
                    width = 1.dp,
                    color = accent.copy(alpha = 0.42f),
                    shape = cardShape
                )
        ) {
            // Character portrait or clean initials fallback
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
                        color = PrydwenColors.TextPrimary.copy(alpha = 0.9f),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (compact) 16.sp else 24.sp
                    )
                }
            }

            // Soft bottom scrim for razor-sharp character name readability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(scrimHeight)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xCC090C12),
                                Color(0xF5090C12)
                            )
                        )
                    )
            )

            // Top-left Constellation pill
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(badgePadding),
                color = Color(0xCC090C12),
                shape = RoundedCornerShape(if (compact) 3.5.dp else 5.dp),
                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Text(
                    text = entry.constellation,
                    color = if (entry.constellation == "C0") {
                        PrydwenColors.TextPrimary
                    } else {
                        PrydwenColors.Warning
                    },
                    fontSize = conFontSize,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(
                        horizontal = if (compact) 3.dp else 4.dp,
                        vertical = if (compact) 1.dp else 1.5.dp
                    )
                )
            }

            // Top-right NEW badge or subtle element dot
            if (entry.isNew) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(badgePadding),
                    color = PrydwenColors.NewBadge,
                    shape = RoundedCornerShape(if (compact) 3.5.dp else 5.dp)
                ) {
                    Text(
                        text = "NEW",
                        color = Color(0xFF041C14),
                        fontSize = newFontSize,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(
                            horizontal = if (compact) 2.5.dp else 4.dp,
                            vertical = if (compact) 1.dp else 1.5.dp
                        )
                    )
                }
            } else if (hasElement) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (compact) 4.dp else 6.dp)
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(accent)
                        .border(1.dp, Color(0xCC090C12), CircleShape)
                )
            }

            // Character name inside bottom scrim
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (compact) 3.dp else 5.dp,
                        vertical = if (compact) 4.dp else 6.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = entry.name,
                    color = Color.White,
                    fontSize = nameFontSize,
                    fontWeight = FontWeight.Bold,
                    lineHeight = nameLineHeight,
                    textAlign = TextAlign.Center,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                val firstTag = entry.tags.firstOrNull()
                if (!firstTag.isNullOrBlank() && !compact) {
                    Text(
                        text = firstTag,
                        color = PrydwenColors.TextSecondary.copy(alpha = 0.9f),
                        fontSize = tagFontSize,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Slim bottom elemental / rarity accent stripe
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(stripeHeight)
                    .background(accent)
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

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(rarityBg)
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(12.dp))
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
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .border(1.2.dp, PrydwenColors.ObsidianBg, CircleShape)
            )
        }
    }
}

@Composable
fun TierBadge(tier: String, modifier: Modifier = Modifier) {
    val color = PrydwenColors.tierColor(tier)
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.2f),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.7f))
    ) {
        Text(
            text = tier,
            color = color,
            fontWeight = FontWeight.Black,
            fontSize = 14.sp,
            letterSpacing = 0.4.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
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
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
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
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(PrydwenColors.ObsidianBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio.coerceIn(0.05f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = PrydwenColors.SlateSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PrydwenColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    color = PrydwenColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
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
        title = { Text("Browser verification required", fontWeight = FontWeight.Bold) },
        text = { Text(message, fontSize = 13.sp, lineHeight = 19.sp) },
        confirmButton = {
            Button(
                onClick = onOpenBrowser,
                colors = ButtonDefaults.buttonColors(containerColor = PrydwenColors.Accent)
            ) {
                Text("Open Browser View", color = Color(0xFF0A1020), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Use Offline Cache", color = PrydwenColors.TextSecondary)
            }
        }
    )
}
