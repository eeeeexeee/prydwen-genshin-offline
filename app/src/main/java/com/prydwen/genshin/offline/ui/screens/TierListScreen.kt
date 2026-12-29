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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.data.model.TierListMode
import com.prydwen.genshin.offline.data.remote.PrydwenNetworkClient
import com.prydwen.genshin.offline.ui.components.CharacterPortraitCard
import com.prydwen.genshin.offline.ui.components.SmallPill
import com.prydwen.genshin.offline.ui.components.TierBadge
import com.prydwen.genshin.offline.ui.components.VerificationRequiredDialog
import com.prydwen.genshin.offline.ui.theme.PrydwenColors
import com.prydwen.genshin.offline.ui.viewmodel.TierListUiState

private val tierOrder = listOf("T0", "T0.5", "T1", "T1.5", "T2", "T3", "T4", "T5")
private val roleOrder = listOf("On-Field DPS", "Damage Support", "Pure Support / Sustain")
private val elements = listOf("Pyro", "Hydro", "Anemo", "Electro", "Dendro", "Cryo", "Geo")

@OptIn(ExperimentalMaterial3Api::class)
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
            Column(modifier = Modifier.background(PrydwenColors.SlateSurface)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = PrydwenColors.SlateSurface,
                        titleContentColor = PrydwenColors.TextPrimary
                    ),
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Prydwen",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 19.sp,
                                    letterSpacing = (-0.3).sp,
                                    color = PrydwenColors.TextPrimary
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                SmallPill(
                                    text = "v${state.syncMeta?.patchVersion ?: "7.3"}",
                                    backgroundColor = PrydwenColors.AccentDim,
                                    contentColor = PrydwenColors.Accent,
                                    borderColor = PrydwenColors.Accent.copy(alpha = 0.45f)
                                )
                            }
                            Text(
                                text = "Updated ${state.syncMeta?.displayDate ?: "Not synced"}",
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
                                tint = if (showSearch) PrydwenColors.Accent else PrydwenColors.TextPrimary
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

                // Exactly TWO tier list tabs: Overall & Stygian Onslaught
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PrydwenColors.ObsidianBg)
                        .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    TierListMode.entries.forEach { mode ->
                        val selected = state.selectedMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) PrydwenColors.AccentDim else Color.Transparent
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) PrydwenColors.Accent.copy(alpha = 0.55f) else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectMode(mode) }
                                .padding(vertical = 8.dp),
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
                HorizontalDivider(color = PrydwenColors.Hairline, thickness = 1.dp)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (showSearch) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search character or tag…", fontSize = 13.sp) },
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
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Sleek compact horizontal filter strip
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(listOf(5, 4)) { stars ->
                    val selected = state.selectedRarity == stars
                    val starColor = if (stars == 5) PrydwenColors.Star5 else PrydwenColors.Star4
                    SlimFilterPill(
                        selected = selected,
                        accent = starColor,
                        onClick = { onToggleRarity(stars) }
                    ) {
                        Text(
                            text = "$stars",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = starColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                items(elements) { el ->
                    val selected = state.selectedElement == el
                    val elColor = PrydwenColors.elementColor(el)
                    SlimFilterPill(
                        selected = selected,
                        accent = elColor,
                        onClick = { onToggleElement(el) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(elColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = el,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary
                        )
                    }
                }

                if (state.selectedElement != null || state.selectedRarity != null || state.searchQuery.isNotBlank()) {
                    item {
                        TextButton(
                            onClick = onResetFilters,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Reset", color = PrydwenColors.Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Status banner after sync / error
            state.statusBanner?.let { banner ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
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
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(groupedByTier, key = { it.first }) { (tier, tierItems) ->
                        TierSection(
                            tier = tier,
                            items = tierItems,
                            onCharacterClick = onCharacterClick
                        )
                    }
                    item {
                        Text(
                            text = "Offline-first cache • Tap any character for Profile, Review, Build, Statistics & Teams.",
                            color = PrydwenColors.TextMuted,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlimFilterPill(
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = if (selected) accent.copy(alpha = 0.2f) else PrydwenColors.SlateSurface,
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) accent.copy(alpha = 0.75f) else PrydwenColors.Border
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
    }
}

@Composable
private fun TierSection(
    tier: String,
    items: List<TierEntry>,
    onCharacterClick: (String) -> Unit
) {
    val tierColor = PrydwenColors.tierColor(tier)
    val subtitle = PrydwenColors.tierSubtitle(tier)

    Column(modifier = Modifier.fillMaxWidth()) {
        // Sleek gradient tier header bar (no nested bulky card boxes)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            tierColor.copy(alpha = 0.22f),
                            PrydwenColors.SlateSurface
                        )
                    )
                )
                .border(1.dp, tierColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TierBadge(tier = tier)
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "$subtitle Characters",
                        color = PrydwenColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = "${items.size}",
                color = tierColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(PrydwenColors.SlateSurface)
                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(10.dp))
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            val isNarrow = maxWidth < 460.dp
            val cardsPerCol = when {
                maxWidth >= 840.dp -> 3
                maxWidth >= 500.dp -> 2
                else -> 1
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                // Header row aligned over the 3 side-by-side role columns
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    roleOrder.forEachIndexed { index, role ->
                        val roleAccent = PrydwenColors.roleColor(role)
                        val label = when {
                            role.contains("On-Field", ignoreCase = true) -> if (isNarrow) "DPS" else "ON-FIELD DPS"
                            role.contains("Damage Support", ignoreCase = true) -> if (isNarrow) "DMG SUP" else "DMG SUPPORT"
                            else -> if (isNarrow) "SUSTAIN" else "SUPPORT / SUSTAIN"
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 3.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(roleAccent)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = label,
                                color = PrydwenColors.TextSecondary,
                                fontSize = if (isNarrow) 8.5.sp else 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (index < roleOrder.lastIndex) {
                            Spacer(modifier = Modifier.width(9.dp))
                        }
                    }
                }

                HorizontalDivider(
                    color = PrydwenColors.Hairline,
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                // 3 side-by-side role columns separated by full-height hairline dividers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    roleOrder.forEachIndexed { index, role ->
                        val roleItems = items.filter { it.role.equals(role, ignoreCase = true) }
                        RoleColumn(
                            items = roleItems,
                            cardsPerRow = cardsPerCol,
                            onCharacterClick = onCharacterClick,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        if (index < roleOrder.lastIndex) {
                            VerticalDivider(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(horizontal = 4.dp),
                                thickness = 1.dp,
                                color = PrydwenColors.Hairline
                            )
                        }
                    }
                }

                // Fallback section if live Prydwen HTML contains an unexpected role name
                val extraRoles = items.map { it.role }.distinct()
                    .filter { r -> roleOrder.none { it.equals(r, ignoreCase = true) } }
                extraRoles.forEach { extraRole ->
                    val extraItems = items.filter { it.role.equals(extraRole, ignoreCase = true) }
                    HorizontalDivider(
                        color = PrydwenColors.Hairline,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                    Text(
                        text = extraRole.uppercase(),
                        color = PrydwenColors.TextSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    val extraCols = cardsPerCol * 3
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        extraItems.chunked(extraCols).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                rowItems.forEach { entry ->
                                    CharacterPortraitCard(
                                        entry = entry,
                                        onClick = { onCharacterClick(entry.slug) },
                                        compact = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(extraCols - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleColumn(
    items: List<TierEntry>,
    cardsPerRow: Int,
    onCharacterClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        Box(
            modifier = modifier.padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "—",
                color = PrydwenColors.TextMuted.copy(alpha = 0.5f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
        return
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        items.chunked(cardsPerRow).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                rowItems.forEach { entry ->
                    CharacterPortraitCard(
                        entry = entry,
                        onClick = { onCharacterClick(entry.slug) },
                        compact = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(cardsPerRow - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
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
