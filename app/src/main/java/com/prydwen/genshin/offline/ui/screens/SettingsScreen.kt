package com.prydwen.genshin.offline.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prydwen.genshin.offline.data.local.AppSettings
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.data.model.TierListMode
import com.prydwen.genshin.offline.ui.components.CharacterPortraitCard
import com.prydwen.genshin.offline.ui.components.SectionCard
import com.prydwen.genshin.offline.ui.theme.PrydwenColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    tierEntryCount: Int,
    characterGuideCount: Int,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onResetSettings: () -> Unit,
    onClearCharacterCache: () -> Unit,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showClearDialog by remember { mutableStateOf(false) }

    val previewEntry = remember {
        TierEntry(
            mode = TierListMode.OVERALL.id,
            tier = "T0.5",
            role = "On-Field DPS",
            slug = "mavuika",
            name = "Mavuika",
            element = "Pyro",
            rarity = 5,
            weapon = "Claymore",
            constellation = "C0",
            isNew = true
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            shape = RoundedCornerShape(8.dp),
            containerColor = PrydwenColors.SlateSurface,
            titleContentColor = PrydwenColors.TextPrimary,
            textContentColor = PrydwenColors.TextSecondary,
            title = { Text("Clear synced character guides?", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    "This removes downloaded character detail pages to free space. Your tier lists and bundled snapshot remain intact.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearCharacterCache()
                        scope.launch { snackbarHostState.showSnackbar("Cleared synced character guides.") }
                    },
                    shape = RoundedCornerShape(5.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrydwenColors.Negative)
                ) {
                    Text("Clear", color = PrydwenColors.TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = PrydwenColors.TextSecondary)
                }
            }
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
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = PrydwenColors.TextSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "Settings",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    }
                )
                HorizontalDivider(color = PrydwenColors.Border, thickness = 1.dp)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionCard(title = "Card Size & Live Preview") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(PrydwenColors.ObsidianBg)
                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (settings.tierListLayout == com.prydwen.genshin.offline.data.model.TierListLayout.PRYDWEN_CLASSIC) {
                                com.prydwen.genshin.offline.ui.components.PrydwenClassicCard(
                                    entry = previewEntry.copy(tags = listOf("COMFORT")),
                                    onClick = {},
                                    cardWidthHint = settings.cardWidthDp.dp,
                                    showConstellation = settings.showConstellationBadge,
                                    showElementIcon = settings.showElementIcon,
                                    showNewBadge = settings.showNewBadge,
                                    modifier = Modifier.width(settings.cardWidthDp.dp)
                                )
                            } else {
                                CharacterPortraitCard(
                                    entry = previewEntry,
                                    onClick = {},
                                    compact = true,
                                    cardWidthHint = settings.cardWidthDp.dp,
                                    showConstellation = settings.showConstellationBadge,
                                    showElementIcon = settings.showElementIcon,
                                    showNameplate = settings.showNameplate,
                                    showNewBadge = settings.showNewBadge,
                                    modifier = Modifier.width(settings.cardWidthDp.dp)
                                )
                            }
                        }

                        Text(
                            text = "Tier list layout",
                            color = PrydwenColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            com.prydwen.genshin.offline.data.model.TierListLayout.entries.forEach { layout ->
                                val selected = settings.tierListLayout == layout
                                val shape = RoundedCornerShape(4.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .background(if (selected) PrydwenColors.AccentDim else PrydwenColors.SlateElevated)
                                        .border(
                                            1.dp,
                                            if (selected) PrydwenColors.Accent else PrydwenColors.Border,
                                            shape
                                        )
                                        .clickable { onUpdateSettings { it.copy(tierListLayout = layout) } }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = layout.label,
                                        color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Max card width",
                                color = PrydwenColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${settings.cardWidthDp.roundToInt()} dp",
                                color = PrydwenColors.Accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Slider(
                            value = settings.cardWidthDp,
                            onValueChange = { value ->
                                onUpdateSettings { it.copy(cardWidthDp = value.roundToInt().toFloat()) }
                            },
                            valueRange = AppSettings.MIN_CARD_WIDTH_DP..AppSettings.MAX_CARD_WIDTH_DP,
                            colors = SliderDefaults.colors(
                                thumbColor = PrydwenColors.Accent,
                                activeTrackColor = PrydwenColors.Accent,
                                inactiveTrackColor = PrydwenColors.Border
                            )
                        )

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Cards per role column",
                            color = PrydwenColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0 to "Auto", 1 to "1", 2 to "2", 3 to "3").forEach { (value, label) ->
                                val selected = settings.cardsPerRoleColumn == value
                                val shape = RoundedCornerShape(4.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .background(if (selected) PrydwenColors.AccentDim else PrydwenColors.SlateElevated)
                                        .border(
                                            1.dp,
                                            if (selected) PrydwenColors.Accent else PrydwenColors.Border,
                                            shape
                                        )
                                        .clickable { onUpdateSettings { it.copy(cardsPerRoleColumn = value) } }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Auto packs as many cards as fit inside each DPS / Support / Sustain column while capping card growth on large tablets. Pick 2 or 3 to force tighter columns.",
                            color = PrydwenColors.TextMuted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            item {
                SectionCard(title = "Card Display") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SettingsToggleRow(
                            title = "Tint Role Columns",
                            subtitle = "Add mild distinct tints to DPS, Damage Support, and Sustain columns",
                            checked = settings.tintRoleColumns,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(tintRoleColumns = v) } }
                        )
                        HorizontalDivider(color = PrydwenColors.Hairline)
                        SettingsToggleRow(
                            title = "Show Element Icon",
                            subtitle = "Display elemental emblem on each card",
                            checked = settings.showElementIcon,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showElementIcon = v) } }
                        )
                        HorizontalDivider(color = PrydwenColors.Hairline)
                        SettingsToggleRow(
                            title = "Show Constellation Badge",
                            subtitle = "Display C0–C6 benchmark rating on top-left",
                            checked = settings.showConstellationBadge,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showConstellationBadge = v) } }
                        )
                        HorizontalDivider(color = PrydwenColors.Hairline)
                        SettingsToggleRow(
                            title = "Show Character Nameplate",
                            subtitle = "Hide names for ultra-dense icon-only view",
                            checked = settings.showNameplate,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showNameplate = v) } }
                        )
                        HorizontalDivider(color = PrydwenColors.Hairline)
                        SettingsToggleRow(
                            title = "Show NEW Badge",
                            subtitle = "Highlight newly added characters",
                            checked = settings.showNewBadge,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showNewBadge = v) } }
                        )
                        HorizontalDivider(color = PrydwenColors.Hairline)
                        SettingsToggleRow(
                            title = "Compact Role Headers",
                            subtitle = "Always show short labels (DPS / DMG SUP / SUP)",
                            checked = settings.compactRoleHeaders,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(compactRoleHeaders = v) } }
                        )
                    }
                }
            }

            item {
                SectionCard(title = "Startup") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Default Tier List Tab",
                            color = PrydwenColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TierListMode.entries.forEach { mode ->
                                val selected = settings.defaultTab == mode
                                val shape = RoundedCornerShape(4.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .background(if (selected) PrydwenColors.AccentDim else PrydwenColors.SlateElevated)
                                        .border(
                                            1.dp,
                                            if (selected) PrydwenColors.Accent else PrydwenColors.Border,
                                            shape
                                        )
                                        .clickable { onUpdateSettings { it.copy(defaultTab = mode) } }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Offline Cache & Storage") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Cached tier list entries", color = PrydwenColors.TextSecondary, fontSize = 12.5.sp)
                            Text("$tierEntryCount", color = PrydwenColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Cached character guides", color = PrydwenColors.TextSecondary, fontSize = 12.5.sp)
                            Text("$characterGuideCount", color = PrydwenColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showClearDialog = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(1.dp, PrydwenColors.Border)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = PrydwenColors.Negative, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Clear Guides", color = PrydwenColors.TextPrimary, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    onResetSettings()
                                    scope.launch { snackbarHostState.showSnackbar("Settings reset to defaults.") }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(1.dp, PrydwenColors.Border)
                            ) {
                                Icon(Icons.Rounded.RestartAlt, null, tint = PrydwenColors.Accent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset UI", color = PrydwenColors.TextPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Prydwen Genshin v1.7.0 · Offline-first · No ads, logins, or telemetry.",
                    color = PrydwenColors.TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = PrydwenColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = PrydwenColors.TextMuted, fontSize = 11.sp, lineHeight = 14.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PrydwenColors.ObsidianBg,
                checkedTrackColor = PrydwenColors.Accent,
                uncheckedThumbColor = PrydwenColors.TextSecondary,
                uncheckedTrackColor = PrydwenColors.ObsidianBg,
                uncheckedBorderColor = PrydwenColors.Border
            )
        )
    }
}
