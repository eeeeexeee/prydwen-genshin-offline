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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prydwen.genshin.offline.data.local.AppSettings
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.data.model.TierListLayout
import com.prydwen.genshin.offline.data.model.TierListMode
import com.prydwen.genshin.offline.data.remote.PrydwenNetworkClient
import com.prydwen.genshin.offline.ui.components.CharacterPortraitCard
import com.prydwen.genshin.offline.ui.components.ElementIconBadge
import com.prydwen.genshin.offline.ui.components.PrydwenClassicCard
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
    settings: AppSettings,
    onSelectMode: (TierListMode) -> Unit,
    onSelectBoss: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleElement: (String) -> Unit,
    onToggleRarity: (Int) -> Unit,
    onResetFilters: () -> Unit,
    onSyncClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onDismissBanner: () -> Unit,
    onCharacterClick: (String) -> Unit,
    onOpenBrowserSync: (String) -> Unit,
    onDismissVerification: () -> Unit
) {
    var showSearch by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBanner) {
        state.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onDismissBanner()
        }
    }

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
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = PrydwenColors.SlateElevated,
                    contentColor = PrydwenColors.TextPrimary,
                    shape = RoundedCornerShape(6.dp)
                )
            }
        },
        topBar = {
            Column(modifier = Modifier.background(PrydwenColors.SlateSurface)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = PrydwenColors.SlateSurface,
                        titleContentColor = PrydwenColors.TextPrimary
                    ),
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Prydwen · Genshin",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                letterSpacing = (-0.2).sp,
                                color = PrydwenColors.TextPrimary
                            )
                            Text(
                                text = "Patch ${state.syncMeta?.patchVersion ?: "7.3"}  ·  Updated ${state.syncMeta?.displayDate ?: "Not synced"}",
                                fontSize = 11.sp,
                                color = PrydwenColors.TextMuted,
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
                                tint = if (showSearch) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onSyncClick, enabled = !state.isSyncing) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Sync tier list",
                                tint = PrydwenColors.TextPrimary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .then(if (state.isSyncing) Modifier.rotate(syncRotation) else Modifier)
                            )
                        }
                        IconButton(onClick = onSettingsClick) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = PrydwenColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                )

                // Clean editorial underline tab bar — exactly TWO tabs: Overall & Stygian Onslaught
                Row(modifier = Modifier.fillMaxWidth()) {
                    TierListMode.entries.forEach { mode ->
                        val selected = state.selectedMode == mode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectMode(mode) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 11.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(if (selected) PrydwenColors.TextPrimary else Color.Transparent)
                            )
                        }
                    }
                }
                HorizontalDivider(color = PrydwenColors.Border, thickness = 1.dp)

                // When Stygian Onslaught is active, show the 3-boss selector strip
                if (state.selectedMode == TierListMode.STYGIAN_ONSLAUGHT && state.stygianBosses.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF101318))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.stygianBosses.forEachIndexed { idx, boss ->
                            val isBossSelected = boss.key == state.selectedBossKey
                            val bossShape = RoundedCornerShape(4.dp)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(bossShape)
                                    .background(if (isBossSelected) PrydwenColors.AccentDim else PrydwenColors.SlateSurface)
                                    .border(
                                        width = 1.dp,
                                        color = if (isBossSelected) PrydwenColors.Accent.copy(alpha = 0.7f) else PrydwenColors.Border,
                                        shape = bossShape
                                    )
                                    .clickable { onSelectBoss(boss.key) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "0${idx + 1} · ${if (boss.entryCount > 0) "${boss.entryCount}" else "—"}",
                                    color = if (isBossSelected) PrydwenColors.Accent else PrydwenColors.TextMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = boss.name,
                                    color = if (isBossSelected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isBossSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = PrydwenColors.Border, thickness = 1.dp)
                }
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
                    placeholder = { Text("Search character or tag", fontSize = 13.sp, color = PrydwenColors.TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrydwenColors.Accent,
                        unfocusedBorderColor = PrydwenColors.Border,
                        focusedTextColor = PrydwenColors.TextPrimary,
                        unfocusedTextColor = PrydwenColors.TextPrimary,
                        focusedContainerColor = PrydwenColors.SlateSurface,
                        unfocusedContainerColor = PrydwenColors.SlateSurface
                    ),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            // Quiet flat rectangular filter strip with real elemental vector icons
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(listOf(5, 4)) { stars ->
                    val selected = state.selectedRarity == stars
                    val starColor = if (stars == 5) PrydwenColors.Star5 else PrydwenColors.Star4
                    FlatFilterChip(
                        selected = selected,
                        onClick = { onToggleRarity(stars) }
                    ) {
                        Text(
                            text = "$stars",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = starColor,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                items(elements) { el ->
                    val selected = state.selectedElement == el
                    FlatFilterChip(
                        selected = selected,
                        onClick = { onToggleElement(el) }
                    ) {
                        ElementIconBadge(
                            element = el,
                            size = 14.dp,
                            withBackdrop = false
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = el,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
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
                            Text("Reset", color = PrydwenColors.TextSecondary, fontSize = 11.5.sp)
                        }
                    }
                }
            }

            if (state.filteredEntries.isEmpty()) {
                val activeBossName = if (state.selectedMode == TierListMode.STYGIAN_ONSLAUGHT) {
                    state.stygianBosses.firstOrNull { it.key == state.selectedBossKey }?.name
                } else {
                    null
                }
                EmptyTierListState(
                    mode = state.selectedMode,
                    bossName = activeBossName,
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
                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(
                        if (settings.tierListLayout == TierListLayout.PRYDWEN_CLASSIC) 6.dp else 12.dp
                    )
                ) {
                    if (settings.tierListLayout == TierListLayout.PRYDWEN_CLASSIC) {
                        item(key = "classic_role_header") {
                            ClassicRoleHeaderRow(settings = settings)
                        }
                    }
                    items(groupedByTier, key = { it.first }) { (tier, tierItems) ->
                        if (settings.tierListLayout == TierListLayout.PRYDWEN_CLASSIC) {
                            PrydwenClassicTierBlock(
                                tier = tier,
                                items = tierItems,
                                settings = settings,
                                onCharacterClick = onCharacterClick
                            )
                        } else {
                            TierMatrixBlock(
                                tier = tier,
                                items = tierItems,
                                settings = settings,
                                onCharacterClick = onCharacterClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlatFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(4.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) PrydwenColors.AccentDim else PrydwenColors.SlateSurface)
            .border(
                width = 1.dp,
                color = if (selected) PrydwenColors.Accent.copy(alpha = 0.65f) else PrydwenColors.Border,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

/**
 * Seamless bordered editorial tier table with integrated tier header strip,
 * 3-column role headers, continuous hairline dividers, and capped responsive icon cards.
 */
@Composable
private fun TierMatrixBlock(
    tier: String,
    items: List<TierEntry>,
    settings: AppSettings,
    onCharacterClick: (String) -> Unit
) {
    val tierColor = PrydwenColors.tierColor(tier)
    val subtitle = PrydwenColors.tierSubtitle(tier)
    val blockShape = RoundedCornerShape(6.dp)
    val maxCardWidth = settings.cardWidthDp.dp
    val cellGap = 3.dp
    val colPadding = 3.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(blockShape)
            .background(PrydwenColors.SlateSurface)
            .border(1.dp, PrydwenColors.Border, blockShape)
    ) {
        val isNarrow = settings.compactRoleHeaders || maxWidth < 460.dp
        // Account for 1dp outer border on left+right (2dp) plus two 1dp VerticalDividers (2dp)
        val colInnerWidth = ((maxWidth - 4.dp) / 3f) - (colPadding * 2)
        val autoCardsPerCol = ((colInnerWidth + cellGap + 0.5.dp) / (maxCardWidth + cellGap))
            .toInt()
            .coerceAtLeast(1)
        val cardsPerCol = if (settings.cardsPerRoleColumn > 0) {
            settings.cardsPerRoleColumn
        } else {
            autoCardsPerCol
        }
        val slotWidth = ((colInnerWidth - (cellGap * (cardsPerCol - 1))) / cardsPerCol)
            .coerceAtLeast(24.dp)
        val computedCardWidth = slotWidth.coerceAtMost(maxCardWidth)

        Column(modifier = Modifier.fillMaxWidth()) {
            // Flat integrated tier header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PrydwenColors.SlateElevated)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TierBadge(tier = tier)
                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = subtitle,
                            color = PrydwenColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = "${items.size}",
                    color = PrydwenColors.TextMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Thin solid tier color rule along bottom of header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(tierColor.copy(alpha = 0.7f))
            )

            // 3-column role header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(Color(0xFF111419))
            ) {
                roleOrder.forEachIndexed { index, role ->
                    val label = when {
                        role.contains("On-Field", ignoreCase = true) -> if (isNarrow) "DPS" else "ON-FIELD DPS"
                        role.contains("Damage Support", ignoreCase = true) -> if (isNarrow) "DMG SUP" else "DAMAGE SUPPORT"
                        else -> if (isNarrow) "SUP" else "SUPPORT / SUSTAIN"
                    }
                    val headerBg = if (settings.tintRoleColumns) {
                        PrydwenColors.roleHeaderTint(role)
                    } else {
                        Color(0xFF111419)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(headerBg)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (settings.tintRoleColumns) {
                                PrydwenColors.roleColor(role).copy(alpha = 0.9f)
                            } else {
                                PrydwenColors.TextMuted
                            },
                            fontSize = if (isNarrow) 8.5.sp else 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (index < roleOrder.lastIndex) {
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            thickness = 1.dp,
                            color = PrydwenColors.Hairline
                        )
                    }
                }
            }

            HorizontalDivider(color = PrydwenColors.Hairline, thickness = 1.dp)

            // 3 side-by-side role columns separated by continuous hairline dividers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                roleOrder.forEachIndexed { index, role ->
                    val roleItems = items.filter { it.role.equals(role, ignoreCase = true) }
                    val colBg = if (settings.tintRoleColumns) {
                        PrydwenColors.roleColumnTint(role)
                    } else {
                        PrydwenColors.SlateSurface
                    }
                    RoleColumn(
                        items = roleItems,
                        cardsPerRow = cardsPerCol,
                        cardWidth = computedCardWidth,
                        cellGap = cellGap,
                        settings = settings,
                        useClassicCard = false,
                        onCharacterClick = onCharacterClick,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(colBg)
                            .padding(colPadding)
                    )
                    if (index < roleOrder.lastIndex) {
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            thickness = 1.dp,
                            color = PrydwenColors.Hairline
                        )
                    }
                }
            }

            // Extra section if Prydwen adds an unexpected role label
            val extraRoles = items.map { it.role }.distinct()
                .filter { r -> roleOrder.none { it.equals(r, ignoreCase = true) } }
            extraRoles.forEach { extraRole ->
                val extraItems = items.filter { it.role.equals(extraRole, ignoreCase = true) }
                HorizontalDivider(color = PrydwenColors.Hairline, thickness = 1.dp)
                Text(
                    text = extraRole.uppercase(),
                    color = PrydwenColors.TextMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
                val extraCols = (cardsPerCol * 3).coerceAtLeast(3)
                Column(
                    modifier = Modifier.padding(colPadding),
                    verticalArrangement = Arrangement.spacedBy(cellGap)
                ) {
                    extraItems.chunked(extraCols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(cellGap, Alignment.Start)
                        ) {
                            rowItems.forEach { entry ->
                                CharacterPortraitCard(
                                    entry = entry,
                                    onClick = { onCharacterClick(entry.slug) },
                                    compact = true,
                                    cardWidthHint = computedCardWidth,
                                    showConstellation = settings.showConstellationBadge,
                                    showElementIcon = settings.showElementIcon,
                                    showNameplate = settings.showNameplate,
                                    showNewBadge = settings.showNewBadge,
                                    modifier = Modifier.width(computedCardWidth)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassicRoleHeaderRow(settings: AppSettings) {
    val tierRailWidth = 34.dp
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(PrydwenColors.SlateSurface)
            .border(1.dp, PrydwenColors.Border, RoundedCornerShape(4.dp))
    ) {
        val isNarrow = settings.compactRoleHeaders || maxWidth < 460.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(tierRailWidth)
                    .background(PrydwenColors.SlateElevated)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("TIER", color = PrydwenColors.TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
            roleOrder.forEachIndexed { idx, role ->
                val label = when {
                    role.contains("On-Field", ignoreCase = true) -> if (isNarrow) "DPS" else "ON-FIELD DPS"
                    role.contains("Damage Support", ignoreCase = true) -> if (isNarrow) "DMG SUP" else "DAMAGE SUPPORT"
                    else -> if (isNarrow) "SUP" else "SUPPORT / SUSTAIN"
                }
                val bg = if (settings.tintRoleColumns) PrydwenColors.roleHeaderTint(role) else PrydwenColors.SlateElevated
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(bg)
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (settings.tintRoleColumns) PrydwenColors.roleColor(role) else PrydwenColors.TextSecondary,
                        fontSize = if (isNarrow) 8.5.sp else 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (idx < roleOrder.lastIndex) {
                    VerticalDivider(modifier = Modifier.fillMaxHeight(), thickness = 1.dp, color = PrydwenColors.Hairline)
                }
            }
        }
    }
}

/**
 * Prydwen Classic layout matching the attached screenshot:
 * full-height solid colored vertical tier sidebar + 3 left-aligned role columns
 * with optional mild tints and square cards + uppercase tags underneath.
 */
@Composable
private fun PrydwenClassicTierBlock(
    tier: String,
    items: List<TierEntry>,
    settings: AppSettings,
    onCharacterClick: (String) -> Unit
) {
    val tierRailWidth = 34.dp
    val railColor = PrydwenColors.classicTierColor(tier)
    val maxCardWidth = settings.cardWidthDp.dp
    val cellGap = 3.dp
    val colPadding = 3.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(PrydwenColors.SlateSurface)
            .border(1.dp, PrydwenColors.Border, RoundedCornerShape(4.dp))
    ) {
        val boardWidth = maxWidth - tierRailWidth - 4.dp
        val colInnerWidth = (boardWidth / 3f) - (colPadding * 2)
        val autoCardsPerCol = ((colInnerWidth + cellGap + 0.5.dp) / (maxCardWidth + cellGap))
            .toInt()
            .coerceAtLeast(1)
        val cardsPerCol = if (settings.cardsPerRoleColumn > 0) {
            settings.cardsPerRoleColumn
        } else {
            autoCardsPerCol
        }
        val slotWidth = ((colInnerWidth - (cellGap * (cardsPerCol - 1))) / cardsPerCol)
            .coerceAtLeast(24.dp)
        val computedCardWidth = slotWidth.coerceAtMost(maxCardWidth)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(tierRailWidth)
                    .fillMaxHeight()
                    .background(railColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tier,
                    color = Color(0xFF141518),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (tier.length > 2) 10.5.sp else 13.sp,
                    maxLines = 1
                )
            }

            roleOrder.forEachIndexed { index, role ->
                val roleItems = items.filter { it.role.equals(role, ignoreCase = true) }
                val colBg = if (settings.tintRoleColumns) {
                    PrydwenColors.roleColumnTint(role)
                } else {
                    PrydwenColors.SlateSurface
                }
                RoleColumn(
                    items = roleItems,
                    cardsPerRow = cardsPerCol,
                    cardWidth = computedCardWidth,
                    cellGap = cellGap,
                    settings = settings,
                    useClassicCard = true,
                    onCharacterClick = onCharacterClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(colBg)
                        .padding(colPadding)
                )
                if (index < roleOrder.lastIndex) {
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = PrydwenColors.ObsidianBg
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleColumn(
    items: List<TierEntry>,
    cardsPerRow: Int,
    cardWidth: Dp,
    cellGap: Dp,
    settings: AppSettings,
    useClassicCard: Boolean = false,
    onCharacterClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        Box(
            modifier = modifier.padding(vertical = 12.dp),
            contentAlignment = Alignment.TopStart
        ) {
            Text(
                text = "—",
                color = PrydwenColors.TextMuted.copy(alpha = 0.45f),
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        return
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (useClassicCard) 5.dp else cellGap),
        horizontalAlignment = Alignment.Start
    ) {
        items.chunked(cardsPerRow).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(cellGap, Alignment.Start)
            ) {
                rowItems.forEach { entry ->
                    if (useClassicCard) {
                        PrydwenClassicCard(
                            entry = entry,
                            onClick = { onCharacterClick(entry.slug) },
                            cardWidthHint = cardWidth,
                            showConstellation = settings.showConstellationBadge,
                            showElementIcon = settings.showElementIcon,
                            showNewBadge = settings.showNewBadge,
                            modifier = Modifier.width(cardWidth)
                        )
                    } else {
                        CharacterPortraitCard(
                            entry = entry,
                            onClick = { onCharacterClick(entry.slug) },
                            compact = true,
                            cardWidthHint = cardWidth,
                            showConstellation = settings.showConstellationBadge,
                            showElementIcon = settings.showElementIcon,
                            showNameplate = settings.showNameplate,
                            showNewBadge = settings.showNewBadge,
                            modifier = Modifier.width(cardWidth)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTierListState(
    mode: TierListMode,
    bossName: String?,
    hasAnyData: Boolean,
    onResetFilters: () -> Unit,
    onSyncClick: () -> Unit,
    onOpenBrowserSync: () -> Unit
) {
    val label = bossName?.takeIf { it.isNotBlank() } ?: mode.label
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
            tint = PrydwenColors.TextMuted,
            modifier = Modifier.size(36.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (hasAnyData) "No matching characters" else "$label not synced yet",
            color = PrydwenColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasAnyData) {
                "Clear your filters or search query."
            } else if (mode == TierListMode.STYGIAN_ONSLAUGHT) {
                "Sync from Prydwen or open Browser View to select each of the 3 bosses and save them offline one by one."
            } else {
                "Sync from Prydwen to cache $label offline, or open Browser View if verification is requested."
            },
            color = PrydwenColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        Spacer(modifier = Modifier.height(18.dp))
        if (hasAnyData) {
            Button(
                onClick = onResetFilters,
                shape = RoundedCornerShape(5.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrydwenColors.Accent)
            ) {
                Text("Reset Filters", color = PrydwenColors.ObsidianBg, fontWeight = FontWeight.Bold)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onSyncClick,
                    shape = RoundedCornerShape(5.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrydwenColors.Accent)
                ) {
                    Text("Sync Now", color = PrydwenColors.ObsidianBg, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpenBrowserSync,
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(1.dp, PrydwenColors.Border)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = PrydwenColors.TextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Browser View", color = PrydwenColors.TextPrimary)
                }
            }
        }
    }
}
