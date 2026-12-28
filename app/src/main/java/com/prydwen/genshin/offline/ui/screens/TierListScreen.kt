package com.prydwen.genshin.offline.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.data.model.TierListMode
import com.prydwen.genshin.offline.data.remote.PrydwenNetworkClient
import com.prydwen.genshin.offline.ui.components.CharacterAvatar
import com.prydwen.genshin.offline.ui.components.SmallPill
import com.prydwen.genshin.offline.ui.components.TierBadge
import com.prydwen.genshin.offline.ui.components.VerificationRequiredDialog
import com.prydwen.genshin.offline.ui.theme.PrydwenColors
import com.prydwen.genshin.offline.ui.viewmodel.TierListUiState

private val tierOrder = listOf("T0", "T0.5", "T1", "T1.5", "T2", "T3", "T4", "T5")
private val roleOrder = listOf("On-Field DPS", "Damage Support", "Pure Support / Sustain")
private val elements = listOf("Pyro", "Hydro", "Anemo", "Electro", "Dendro", "Cryo", "Geo")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TierListScreen(
    state: TierListUiState,
    onSelectMode: (TierListMode) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleElement: (String) -> Unit,
    onToggleRarity: (Int) -> Unit,
    onResetFilters: () -> Unit,
    onSyncClick: () -> Unit,
    onDismissBanner: () -> Unit,
    onCharacterClick: (String) -> Unit,
    onOpenBrowserSync: (String) -> Unit,
    onDismissVerification: () -> Unit
) {
    var showSearch by remember { mutableStateOf(false) }

    val spinTransition = rememberInfiniteTransition(label = "sync_spin")
    val syncRotation by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sync_angle"
    )

    state.verificationPromptMessage?.let { message ->
        VerificationRequiredDialog(
            message = message,
            onOpenBrowser = {
                val url = state.verificationPromptUrl ?: PrydwenNetworkClient.TIER_LIST_URL
                onDismissVerification()
                onOpenBrowserSync(url)
            },
            onDismiss = onDismissVerification
        )
    }

    Scaffold(
        containerColor = PrydwenColors.ObsidianBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PrydwenColors.SlateSurface,
                    titleContentColor = PrydwenColors.TextPrimary
                ),
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Prydwen",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = PrydwenColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            SmallPill(
                                text = "GENSHIN ${state.syncMeta?.patchVersion ?: "7.3"}",
                                backgroundColor = PrydwenColors.AccentDim,
                                contentColor = PrydwenColors.Accent,
                                borderColor = PrydwenColors.Accent.copy(alpha = 0.45f)
                            )
                        }
                        Text(
                            text = "Last updated: ${state.syncMeta?.displayDate ?: "Not synced"}",
                            fontSize = 11.sp,
                            color = PrydwenColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(
                            imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search characters",
                            tint = PrydwenColors.TextPrimary
                        )
                    }
                    IconButton(onClick = onSyncClick, enabled = !state.isSyncing) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync tier list",
                            tint = PrydwenColors.Accent,
                            modifier = if (state.isSyncing) Modifier.rotate(syncRotation) else Modifier
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Exactly TWO tier list tabs: Overall & Stygian Onslaught
            Surface(
                color = PrydwenColors.SlateSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PrydwenColors.ObsidianBg)
                        .border(1.dp, PrydwenColors.Border, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TierListMode.entries.forEach { mode ->
                        val selected = state.selectedMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (selected) PrydwenColors.AccentDim else Color.Transparent
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) PrydwenColors.Accent.copy(alpha = 0.6f) else Color.Transparent,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable { onSelectMode(mode) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (showSearch) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Filter by character name or tag…", fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrydwenColors.Accent,
                        unfocusedBorderColor = PrydwenColors.Border,
                        focusedTextColor = PrydwenColors.TextPrimary,
                        unfocusedTextColor = PrydwenColors.TextPrimary,
                        focusedContainerColor = PrydwenColors.SlateSurface,
                        unfocusedContainerColor = PrydwenColors.SlateSurface
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            // Compact elemental + rarity filters
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(5, 4).forEach { stars ->
                    val selected = state.selectedRarity == stars
                    val starColor = if (stars == 5) PrydwenColors.Star5 else PrydwenColors.Star4
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleRarity(stars) },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("$stars", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = starColor,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = PrydwenColors.SlateSurface,
                            selectedContainerColor = starColor.copy(alpha = 0.2f),
                            labelColor = PrydwenColors.TextSecondary,
                            selectedLabelColor = PrydwenColors.TextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = PrydwenColors.Border,
                            selectedBorderColor = starColor.copy(alpha = 0.7f)
                        )
                    )
                }

                elements.forEach { el ->
                    val selected = state.selectedElement == el
                    val elColor = PrydwenColors.elementColor(el)
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleElement(el) },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(elColor)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(el, fontSize = 12.sp)
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = PrydwenColors.SlateSurface,
                            selectedContainerColor = elColor.copy(alpha = 0.22f),
                            labelColor = PrydwenColors.TextSecondary,
                            selectedLabelColor = PrydwenColors.TextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = PrydwenColors.Border,
                            selectedBorderColor = elColor.copy(alpha = 0.7f)
                        )
                    )
                }

                if (state.selectedElement != null || state.selectedRarity != null || state.searchQuery.isNotBlank()) {
                    TextButton(onClick = onResetFilters) {
                        Text("Reset", color = PrydwenColors.Accent, fontSize = 12.sp)
                    }
                }
            }

            // Status banner after sync / error
            state.statusBanner?.let { banner ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    color = PrydwenColors.SlateElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PrydwenColors.Border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = banner,
                            color = PrydwenColors.TextPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner, modifier = Modifier.size(24.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = PrydwenColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (state.filteredEntries.isEmpty()) {
                EmptyTierListState(
                    mode = state.selectedMode,
                    hasAnyData = state.entries.isNotEmpty(),
                    onResetFilters = onResetFilters,
                    onSyncClick = onSyncClick,
                    onOpenBrowserSync = { onOpenBrowserSync(PrydwenNetworkClient.TIER_LIST_URL) }
                )
            } else {
                val groupedByTier = remember(state.filteredEntries) {
                    tierOrder.mapNotNull { tier ->
                        val tierItems = state.filteredEntries.filter { it.tier.equals(tier, ignoreCase = true) }
                        if (tierItems.isEmpty()) null else tier to tierItems
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(groupedByTier, key = { it.first }) { (tier, tierItems) ->
                        TierGroupCard(
                            tier = tier,
                            items = tierItems,
                            onCharacterClick = onCharacterClick
                        )
                    }
                    item {
                        Text(
                            text = "Offline-first cache • Tap any character for Profile, Review, Build, Statistics & Teams. No ads, no logins, no telemetry.",
                            color = PrydwenColors.TextMuted,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TierGroupCard(
    tier: String,
    items: List<TierEntry>,
    onCharacterClick: (String) -> Unit
) {
    val tierColor = PrydwenColors.tierColor(tier)
    val subtitle = PrydwenColors.tierSubtitle(tier)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = PrydwenColors.SlateSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PrydwenColors.Border)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TierBadge(tier = tier)
                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = subtitle,
                            color = PrydwenColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Text(
                    text = "${items.size} chars",
                    color = tierColor.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val roles = roleOrder.filter { role -> items.any { it.role.equals(role, ignoreCase = true) } } +
                items.map { it.role }.distinct().filter { r -> roleOrder.none { it.equals(r, ignoreCase = true) } }

            roles.forEach { role ->
                val roleItems = items.filter { it.role.equals(role, ignoreCase = true) }
                if (roleItems.isNotEmpty()) {
                    Text(
                        text = role.uppercase(),
                        color = PrydwenColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        roleItems.forEach { entry ->
                            CharacterTierCard(
                                entry = entry,
                                onClick = { onCharacterClick(entry.slug) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterTierCard(
    entry: TierEntry,
    onClick: () -> Unit
) {
    val accent = PrydwenColors.elementColor(entry.element)
    Surface(
        modifier = Modifier
            .width(160.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        color = PrydwenColors.SlateElevated,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CharacterAvatar(
                name = entry.name,
                element = entry.element,
                imageUrl = entry.imageUrl,
                rarity = entry.rarity,
                size = 42.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    color = PrydwenColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallPill(
                        text = entry.constellation,
                        backgroundColor = accent.copy(alpha = 0.16f),
                        contentColor = accent,
                        borderColor = accent.copy(alpha = 0.45f)
                    )
                    if (entry.isNew) {
                        SmallPill(
                            text = "NEW",
                            backgroundColor = PrydwenColors.NewBadge.copy(alpha = 0.18f),
                            contentColor = PrydwenColors.NewBadge,
                            borderColor = PrydwenColors.NewBadge.copy(alpha = 0.5f)
                        )
                    }
                }
                val firstTag = entry.tags.firstOrNull()
                if (!firstTag.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = firstTag,
                        color = PrydwenColors.TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyTierListState(
    mode: TierListMode,
    hasAnyData: Boolean,
    onResetFilters: () -> Unit,
    onSyncClick: () -> Unit,
    onOpenBrowserSync: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (hasAnyData) Icons.Rounded.Search else Icons.Rounded.Sync,
            contentDescription = null,
            tint = PrydwenColors.Accent,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (hasAnyData) "No characters match filters" else "${mode.label} not synced yet",
            color = PrydwenColors.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (hasAnyData) {
                "Try clearing your search or element filter."
            } else {
                "Sync directly from Prydwen using native HTTP. If Prydwen requires browser verification, open Browser View, switch to ${mode.label}, and save the page offline."
            },
            color = PrydwenColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        Spacer(modifier = Modifier.height(20.dp))
        if (hasAnyData) {
            Button(
                onClick = onResetFilters,
                colors = ButtonDefaults.buttonColors(containerColor = PrydwenColors.Accent)
            ) {
                Text("Reset Filters", color = Color(0xFF0A1020), fontWeight = FontWeight.Bold)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSyncClick,
                    colors = ButtonDefaults.buttonColors(containerColor = PrydwenColors.Accent)
                ) {
                    Text("Sync Now", color = Color(0xFF0A1020), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpenBrowserSync,
                    border = BorderStroke(1.dp, PrydwenColors.Border)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = PrydwenColors.TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Browser View", color = PrydwenColors.TextPrimary)
                }
            }
        }
    }
}
