package com.prydwen.genshin.offline.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.prydwen.genshin.offline.data.model.CharacterDetail
import com.prydwen.genshin.offline.data.model.MaterialItem
import com.prydwen.genshin.offline.data.model.TeamComp
import com.prydwen.genshin.offline.data.model.TeamRankingGroup
import com.prydwen.genshin.offline.data.remote.PrydwenNetworkClient
import com.prydwen.genshin.offline.ui.components.CharacterAvatar
import com.prydwen.genshin.offline.ui.components.ElementIconBadge
import com.prydwen.genshin.offline.ui.components.IconSlotBox
import com.prydwen.genshin.offline.ui.components.SectionCard
import com.prydwen.genshin.offline.ui.components.SmallPill
import com.prydwen.genshin.offline.ui.components.StatBarRow
import com.prydwen.genshin.offline.ui.components.TierBadge
import com.prydwen.genshin.offline.ui.components.VerificationRequiredDialog
import com.prydwen.genshin.offline.ui.theme.PrydwenColors
import com.prydwen.genshin.offline.ui.viewmodel.CharacterDetailUiState
import kotlin.math.roundToInt

private val detailTabs = listOf("Profile", "Review", "Build", "Statistics", "Team & Synergies")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterDetailScreen(
    state: CharacterDetailUiState,
    onBack: () -> Unit,
    onSyncClick: () -> Unit,
    onDismissBanner: () -> Unit,
    onTeammateClick: (String) -> Unit,
    onOpenBrowserSync: (String) -> Unit,
    onDismissVerification: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val detail = state.detail
    val accent = PrydwenColors.elementColor(detail?.element ?: "Unknown")
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBanner) {
        state.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onDismissBanner()
        }
    }

    val spinTransition = rememberInfiniteTransition(label = "char_sync")
    val rotation by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "char_sync_rot"
    )

    state.verificationMessage?.let { message ->
        VerificationRequiredDialog(
            message = message,
            onOpenBrowser = {
                val url = state.verificationUrl ?: PrydwenNetworkClient.characterUrl(detail?.slug.orEmpty())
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
                    Column {
                        Text(
                            text = detail?.name ?: "Character",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = detail?.lastUpdatedText?.takeIf { it.isNotBlank() }
                                ?.let { "Updated $it" }
                                ?: "Not synced",
                            fontSize = 11.sp,
                            color = PrydwenColors.TextMuted,
                            maxLines = 1
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onSyncClick, enabled = !state.isSyncing) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync character",
                            tint = PrydwenColors.TextPrimary,
                            modifier = Modifier
                                .size(21.dp)
                                .then(if (state.isSyncing) Modifier.rotate(rotation) else Modifier)
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (detail == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Loading character…", color = PrydwenColors.TextSecondary)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Flat matte hero header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PrydwenColors.SlateSurface)
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CharacterAvatar(
                    name = detail.name,
                    element = detail.element,
                    imageUrl = detail.imageUrl,
                    rarity = detail.rarity,
                    size = 68.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    if (detail.title.isNotBlank()) {
                        Text(
                            text = detail.title,
                            color = if (PrydwenColors.isKnownElement(detail.element)) accent else PrydwenColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 5.dp)
                    ) {
                        if (PrydwenColors.isKnownElement(detail.element)) {
                            Row(
                                modifier = Modifier
                                    .background(PrydwenColors.SlateElevated, RoundedCornerShape(4.dp))
                                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ElementIconBadge(detail.element, size = 12.dp, withBackdrop = false)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(detail.element, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (detail.weapon != "Unknown" && detail.weapon.isNotBlank()) {
                            SmallPill(text = detail.weapon)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            repeat(detail.rarity.coerceIn(4, 5)) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (detail.rarity >= 5) PrydwenColors.Star5 else PrydwenColors.Star4,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    if (detail.constellationName.isNotBlank() || detail.organization.isNotBlank() || detail.releaseDate.isNotBlank()) {
                        Text(
                            text = listOfNotNull(
                                detail.constellationName.takeIf { it.isNotBlank() },
                                detail.organization.takeIf { it.isNotBlank() },
                                detail.releaseDate.takeIf { it.isNotBlank() }?.let { "Rel. $it" }
                            ).joinToString(" · "),
                            color = PrydwenColors.TextMuted,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = PrydwenColors.Hairline, thickness = 1.dp)

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = PrydwenColors.SlateSurface,
                contentColor = PrydwenColors.TextPrimary,
                edgePadding = 12.dp,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = if (PrydwenColors.isKnownElement(detail.element)) accent else PrydwenColors.TextPrimary,
                            height = 2.dp
                        )
                    }
                },
                divider = { HorizontalDivider(color = PrydwenColors.Border, thickness = 1.dp) }
            ) {
                detailTabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                fontSize = 12.5.sp,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTab == index) PrydwenColors.TextPrimary else PrydwenColors.TextMuted,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> item {
                        ProfileTab(detail, accent, onSyncClick) {
                            onOpenBrowserSync(PrydwenNetworkClient.characterUrl(detail.slug))
                        }
                    }
                    1 -> item { ReviewTab(detail, accent) }
                    2 -> item { BuildTab(detail, accent, onSyncClick) { onOpenBrowserSync(PrydwenNetworkClient.characterUrl(detail.slug)) } }
                    3 -> item { StatisticsTab(detail, accent) }
                    4 -> item { TeamsTab(detail, accent, onTeammateClick) }
                }
            }
        }
    }
}

@Composable
private fun ProfileTab(
    detail: CharacterDetail,
    accent: Color,
    onSyncClick: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    val profile = detail.profile
    var materialsExpanded by rememberSaveable { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Section Title like Prydwen: "■ ANASTASYA PROFILE"
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            Box(modifier = Modifier.size(6.dp).background(accent))
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = "${detail.name.uppercase()} PROFILE",
                color = PrydwenColors.TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                letterSpacing = 0.6.sp
            )
        }
        HorizontalDivider(color = accent.copy(alpha = 0.4f), thickness = 1.dp)

        // Level Stats interactive slider card (matches Prydwen reference)
        if (profile.levelStats.isNotEmpty() || profile.baseStats.isNotEmpty()) {
            val snapshots = profile.levelStats
            var selectedIdx by remember(snapshots) {
                mutableIntStateOf((snapshots.size - 1).coerceAtLeast(0))
            }
            val currentSnap = snapshots.getOrNull(selectedIdx)
            val displayLevel = currentSnap?.level ?: "90/90"
            val hpVal = currentSnap?.hp?.ifBlank { null }
                ?: profile.baseStats.firstOrNull { it.label.contains("HP", true) }?.value ?: "—"
            val atkVal = currentSnap?.atk?.ifBlank { null }
                ?: profile.baseStats.firstOrNull { it.label.contains("ATK", true) }?.value ?: "—"
            val defVal = currentSnap?.def?.ifBlank { null }
                ?: profile.baseStats.firstOrNull { it.label.contains("DEF", true) }?.value ?: "—"
            val ascStat = profile.baseStats.firstOrNull {
                !it.label.contains("Base HP", true) &&
                    !it.label.contains("Base ATK", true) &&
                    !it.label.contains("Base DEF", true)
            }
            val ascLabel = currentSnap?.ascensionStatLabel?.ifBlank { null } ?: ascStat?.label ?: "ASCENSION"
            val ascVal = currentSnap?.ascensionStatValue?.ifBlank { null } ?: ascStat?.value ?: "—"

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(PrydwenColors.SlateSurface)
                    .border(1.dp, PrydwenColors.Border, RoundedCornerShape(6.dp))
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(accent.copy(alpha = 0.85f)))
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "CHARACTER STATS",
                                color = accent,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = "Level Stats",
                                color = PrydwenColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(PrydwenColors.ObsidianBg, RoundedCornerShape(3.dp))
                                .border(1.dp, PrydwenColors.Border, RoundedCornerShape(3.dp))
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "LEVEL $displayLevel",
                                color = PrydwenColors.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        }
                    }

                    if (snapshots.size > 1) {
                        Slider(
                            value = selectedIdx.toFloat(),
                            onValueChange = { selectedIdx = it.roundToInt().coerceIn(0, snapshots.lastIndex) },
                            valueRange = 0f..snapshots.lastIndex.toFloat(),
                            steps = (snapshots.size - 2).coerceAtLeast(0),
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = PrydwenColors.Border
                            )
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(accent.copy(alpha = 0.55f), RoundedCornerShape(2.dp))
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LevelStatBox("BASE HP", hpVal, Modifier.weight(1f))
                        LevelStatBox("BASE ATK", atkVal, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LevelStatBox("BASE DEF", defVal, Modifier.weight(1f))
                        LevelStatBox(ascLabel.uppercase(), ascVal, Modifier.weight(1f))
                    }
                }
            }
        } else {
            SyncPromptCard(name = detail.name, onSyncClick = onSyncClick, onOpenBrowser = onOpenBrowser)
        }

        // Collapsible Ascension & Talent Materials section (matches Prydwen reference)
        if (profile.ascensionMaterials.isNotEmpty() || profile.talentMaterials.isNotEmpty()) {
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
                        .background(PrydwenColors.SlateElevated)
                        .clickable { materialsExpanded = !materialsExpanded }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ascension & Talent Materials",
                        color = PrydwenColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                    Icon(
                        imageVector = if (materialsExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(visible = materialsExpanded) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        val sideBySide = maxWidth >= 520.dp &&
                            profile.ascensionMaterials.isNotEmpty() &&
                            profile.talentMaterials.isNotEmpty()
                        if (sideBySide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MaterialListPanel(
                                    title = "Ascension Materials",
                                    subtitle = profile.ascensionStatSummary.ifBlank { "Full ascension requirements (Lv. 1 → 90)." },
                                    materials = profile.ascensionMaterials,
                                    accent = accent,
                                    modifier = Modifier.weight(1f)
                                )
                                MaterialListPanel(
                                    title = "Talent Materials",
                                    subtitle = profile.talentNote.ifBlank { "Upgrading one talent from level 1 to level 10." },
                                    materials = profile.talentMaterials,
                                    accent = accent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (profile.ascensionMaterials.isNotEmpty()) {
                                    MaterialListPanel(
                                        title = "Ascension Materials",
                                        subtitle = profile.ascensionStatSummary.ifBlank { "Full ascension requirements (Lv. 1 → 90)." },
                                        materials = profile.ascensionMaterials,
                                        accent = accent
                                    )
                                }
                                if (profile.talentMaterials.isNotEmpty()) {
                                    MaterialListPanel(
                                        title = "Talent Materials",
                                        subtitle = profile.talentNote.ifBlank { "Upgrading one talent from level 1 to level 10." },
                                        materials = profile.talentMaterials,
                                        accent = accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (profile.intro.isNotBlank()) {
            SectionCard(title = "Introduction", accent = accent) {
                Column {
                    Text(
                        text = profile.intro,
                        color = PrydwenColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    if (profile.loreQuote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "“${profile.loreQuote}”",
                            color = PrydwenColors.TextMuted,
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        if (profile.skills.isNotEmpty()) {
            SectionCard(title = "Skills & Multipliers", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    profile.skills.forEach { skill ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(PrydwenColors.SlateElevated)
                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                .padding(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconSlotBox(
                                    iconUrl = skill.iconUrl,
                                    fallbackText = skill.category.take(2),
                                    accent = accent,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(skill.category.uppercase(), color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
                                    Text(skill.name, color = PrydwenColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (skill.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(7.dp))
                                Text(skill.description, color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                            if (skill.multipliers.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = PrydwenColors.Border, thickness = 1.dp)
                                Spacer(modifier = Modifier.height(6.dp))
                                skill.multipliers.forEach { m ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(m.label, color = PrydwenColors.TextMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                        Text(m.value, color = PrydwenColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (profile.passives.isNotEmpty()) {
            SectionCard(title = "Passive Talents", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    profile.passives.forEach { passive ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(PrydwenColors.SlateElevated)
                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            IconSlotBox(
                                iconUrl = passive.iconUrl,
                                fallbackText = "P",
                                accent = accent,
                                size = 34.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(passive.name, color = PrydwenColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(passive.description, color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.5.sp)
                            }
                        }
                    }
                }
            }
        }

        if (profile.constellations.isNotEmpty()) {
            SectionCard(title = "Constellations", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    profile.constellations.forEach { con ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(PrydwenColors.SlateElevated)
                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            IconSlotBox(
                                iconUrl = con.iconUrl,
                                fallbackText = con.level,
                                accent = accent,
                                size = 36.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallPill(
                                        text = con.level,
                                        backgroundColor = PrydwenColors.ObsidianBg,
                                        contentColor = accent,
                                        borderColor = accent.copy(alpha = 0.5f)
                                    )
                                    Text(con.name, color = PrydwenColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(con.description, color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.5.sp)
                            }
                        }
                    }
                }
            }
        }

        if (profile.ascensionMaterials.isEmpty() && profile.skills.isEmpty() &&
            profile.constellations.isEmpty() && profile.baseStats.isNotEmpty()
        ) {
            SyncPromptCard(name = detail.name, onSyncClick = onSyncClick, onOpenBrowser = onOpenBrowser)
        }
    }
}

@Composable
private fun LevelStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(PrydwenColors.ObsidianBg)
            .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(4.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            color = PrydwenColors.TextMuted,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = PrydwenColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun MaterialListPanel(
    title: String,
    subtitle: String,
    materials: List<MaterialItem>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(PrydwenColors.ObsidianBg)
            .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
            Text(title, color = PrydwenColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, color = PrydwenColors.TextMuted, fontSize = 11.sp, lineHeight = 14.5.sp)
            }
        }
        HorizontalDivider(color = PrydwenColors.Border, thickness = 1.dp)
        materials.forEachIndexed { idx, mat ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconSlotBox(
                    iconUrl = mat.iconUrl,
                    fallbackText = mat.name.take(2),
                    accent = accent,
                    size = 32.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mat.name,
                        color = PrydwenColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (mat.note.isNotBlank()) {
                        Text(
                            text = mat.note,
                            color = PrydwenColors.TextMuted,
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 12.5.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = mat.amount,
                    color = PrydwenColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            if (idx < materials.lastIndex) {
                HorizontalDivider(color = PrydwenColors.Hairline, thickness = 1.dp)
            }
        }
    }
}

@Composable
private fun ReviewTab(detail: CharacterDetail, accent: Color) {
    val review = detail.review
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (review.pros.isNotEmpty() || review.cons.isNotEmpty()) {
            SectionCard(title = "Pros & Cons", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    review.pros.forEach { pro ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = PrydwenColors.Positive, modifier = Modifier.size(15.dp).padding(top = 1.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(pro, color = PrydwenColors.TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                    review.cons.forEach { con ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.RemoveCircle, null, tint = PrydwenColors.Negative, modifier = Modifier.size(15.dp).padding(top = 1.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(con, color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                }
            }
        }

        if (review.kitSummary.isNotBlank()) {
            SectionCard(title = "Kit Explanation", accent = accent) {
                Text(review.kitSummary, color = PrydwenColors.TextSecondary, fontSize = 12.5.sp, lineHeight = 18.5.sp)
            }
        }

        if (review.mechanicsNotes.isNotEmpty()) {
            SectionCard(title = "Mechanics & Notes", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    review.mechanicsNotes.forEach { note ->
                        Text("• $note", color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }

        if (review.gameplayLoop.isNotEmpty()) {
            SectionCard(title = "Gameplay Loop", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    review.gameplayLoop.forEachIndexed { idx, step ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text("${idx + 1}.", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(18.dp))
                            Text(step, color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                }
            }
        }

        if (review.combos.isNotEmpty()) {
            SectionCard(title = "Combos & Rotations", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    review.combos.forEach { combo ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(PrydwenColors.SlateElevated)
                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                .padding(10.dp)
                        ) {
                            Text(combo.title, color = PrydwenColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Spacer(modifier = Modifier.height(5.dp))
                            Surface(
                                color = PrydwenColors.ObsidianBg,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = combo.notation,
                                    color = accent,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (combo.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(combo.notes, color = PrydwenColors.TextSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
                            }
                        }
                    }
                }
            }
        }

        if (review.pros.isEmpty() && review.cons.isEmpty() && review.kitSummary.isBlank() && review.combos.isEmpty()) {
            SectionCard(title = "Review not cached yet", accent = accent) {
                Text(
                    "Sync this character from Prydwen to cache Pros/Cons, Kit Explanation, and Rotation Combos offline.",
                    color = PrydwenColors.TextSecondary,
                    fontSize = 12.5.sp
                )
            }
        }
    }
}

@Composable
private fun BuildTab(
    detail: CharacterDetail,
    accent: Color,
    onSyncClick: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    val build = detail.build
    val contexts = remember(build.weapons) {
        build.weapons.map { it.context }.filter { it.isNotBlank() }.distinct()
    }
    var selectedContext by remember(contexts) { mutableStateOf(contexts.firstOrNull().orEmpty()) }
    val shownWeapons = remember(build.weapons, selectedContext) {
        if (selectedContext.isBlank() || contexts.size <= 1) build.weapons
        else build.weapons.filter { it.context == selectedContext }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Section heading like Prydwen: "■ ANASTASYA BUILD"
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            Box(modifier = Modifier.size(6.dp).background(accent))
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = "${detail.name.uppercase()} BUILD",
                color = PrydwenColors.TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                letterSpacing = 0.6.sp
            )
        }
        HorizontalDivider(color = accent.copy(alpha = 0.4f), thickness = 1.dp)

        if (build.weaponSummary.isNotBlank()) {
            SectionCard(title = "Weapons", accent = accent) {
                Text(
                    text = build.weaponSummary,
                    color = PrydwenColors.TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp
                )
            }
        }

        if (build.weapons.isNotEmpty()) {
            // Prydwen stacked Weapon Ranking cards
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(PrydwenColors.SlateSurface)
                    .border(1.dp, PrydwenColors.Border, RoundedCornerShape(6.dp))
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(accent.copy(alpha = 0.85f)))
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = "WEAPONS",
                            color = accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            text = "${detail.name} Weapon Ranking",
                            color = PrydwenColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (contexts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "TEAM VIEW",
                                color = PrydwenColors.TextMuted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = selectedContext.ifBlank { contexts.first() },
                                color = PrydwenColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (contexts.size > 1) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(contexts) { ctx ->
                                        ContextChip(ctx, selectedContext == ctx, accent) { selectedContext = ctx }
                                    }
                                    item {
                                        ContextChip("All", selectedContext.isBlank(), accent) { selectedContext = "" }
                                    }
                                }
                            }
                        }
                    }

                    shownWeapons.forEachIndexed { idx, w ->
                        val rarityGrad = if (w.rarity >= 5) {
                            Brush.horizontalGradient(listOf(Color(0xFF6B5427), Color(0xFF171A21), Color(0xFF14171D)))
                        } else if (w.rarity == 4) {
                            Brush.horizontalGradient(listOf(Color(0xFF4F3870), Color(0xFF171A21), Color(0xFF14171D)))
                        } else {
                            Brush.horizontalGradient(listOf(Color(0xFF2E4961), Color(0xFF171A21), Color(0xFF14171D)))
                        }
                        val accentBar = when (w.rarity) {
                            5 -> PrydwenColors.Star5
                            4 -> PrydwenColors.Star4
                            else -> PrydwenColors.Accent
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFF12141A))
                                .border(1.dp, PrydwenColors.Border, RoundedCornerShape(5.dp))
                        ) {
                            // Rank number strip
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(PrydwenColors.SlateElevated)
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = PrydwenColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Rarity-tinted weapon header with image + Name R1
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rarityGrad)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(34.dp)
                                        .background(accentBar)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                IconSlotBox(
                                    iconUrl = w.iconUrl,
                                    fallbackText = detail.weapon.take(2),
                                    accent = accentBar,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "${w.name} ${w.refinement}",
                                    color = PrydwenColors.TextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Team % & Solo % centered blocks
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0E1014))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (w.teamPercent.isNotBlank()) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = w.teamPercent,
                                            color = PrydwenColors.TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = w.teamLabel.ifBlank {
                                                if (w.context.isNotBlank()) "${w.context.uppercase()} - TEAM" else "TEAM DPS"
                                            }.uppercase(),
                                            color = PrydwenColors.TextMuted,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.4.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                                if (w.soloPercent.isNotBlank() && w.soloPercent != w.teamPercent) {
                                    HorizontalDivider(color = PrydwenColors.Hairline, thickness = 1.dp)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = w.soloPercent,
                                            color = PrydwenColors.TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = w.soloLabel.ifBlank {
                                                if (w.context.isNotBlank()) "${w.context.uppercase()} - SOLO" else "SOLO DPS"
                                            }.uppercase(),
                                            color = PrydwenColors.TextMuted,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.4.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            if (w.notes.isNotBlank()) {
                                HorizontalDivider(color = PrydwenColors.Hairline, thickness = 1.dp)
                                Text(
                                    text = w.notes,
                                    color = PrydwenColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(PrydwenColors.SlateElevated)
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (build.artifacts.isNotEmpty()) {
            SectionCard(title = "Recommended Artifact Sets", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    build.artifacts.forEach { art ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(PrydwenColors.SlateElevated)
                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                .padding(9.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            IconSlotBox(
                                iconUrl = art.iconUrl,
                                fallbackText = art.pieces,
                                accent = accent,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallPill(
                                        text = art.pieces,
                                        backgroundColor = PrydwenColors.ObsidianBg,
                                        contentColor = accent,
                                        borderColor = accent.copy(alpha = 0.45f)
                                    )
                                    Text(art.name, color = PrydwenColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                }
                                if (art.notes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(art.notes, color = PrydwenColors.TextSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (build.mainStats.isNotEmpty() || build.substats.isNotEmpty() || build.talentPriority.isNotEmpty()) {
            SectionCard(title = "Main Stats, Substats & Talents", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    build.mainStats.forEach { stat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PrydwenColors.SlateElevated, RoundedCornerShape(4.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stat.label.uppercase(), color = PrydwenColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(stat.value, color = PrydwenColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (build.substats.isNotEmpty()) {
                        HorizontalDivider(color = PrydwenColors.Hairline)
                        Text("SUBSTAT PRIORITY", color = PrydwenColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        Text(build.substats.joinToString("  >  "), color = PrydwenColors.TextSecondary, fontSize = 12.sp)
                    }
                    if (build.talentPriority.isNotEmpty()) {
                        Text("TALENT PRIORITY", color = PrydwenColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, modifier = Modifier.padding(top = 4.dp))
                        Text(build.talentPriority.joinToString("  →  "), color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (build.buildNotes.isNotEmpty()) {
            SectionCard(title = "Build Notes", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    build.buildNotes.forEach { note ->
                        Text("• $note", color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }

        if (build.weapons.isEmpty() && build.artifacts.isEmpty() && build.mainStats.isEmpty()) {
            SyncPromptCard(name = detail.name, onSyncClick = onSyncClick, onOpenBrowser = onOpenBrowser)
        }
    }
}

@Composable
private fun ContextChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.2f) else PrydwenColors.ObsidianBg)
            .border(1.dp, if (selected) accent else PrydwenColors.Border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun StatisticsTab(detail: CharacterDetail, accent: Color) {
    val stats = detail.statistics
    val hasObserved = stats.topWeapons.isNotEmpty() || stats.topArtifacts.isNotEmpty() ||
        stats.mainStatUsage.isNotEmpty() || stats.constellationOwnership.isNotEmpty() ||
        stats.sampleSize.isNotBlank()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Section heading like Prydwen: "■ ANASTASYA STATISTICS"
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            Box(modifier = Modifier.size(6.dp).background(accent))
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = "${detail.name.uppercase()} STATISTICS",
                color = PrydwenColors.TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                letterSpacing = 0.6.sp
            )
        }
        HorizontalDivider(color = accent.copy(alpha = 0.4f), thickness = 1.dp)

        // Observed Enka profile data block (matches Prydwen screenshot)
        if (hasObserved) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(PrydwenColors.SlateSurface)
                    .border(1.dp, PrydwenColors.Border, RoundedCornerShape(6.dp))
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(accent.copy(alpha = 0.85f)))
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = "USAGE STATISTICS",
                            color = accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            text = "Observed ${detail.name} Profile Data",
                            color = PrydwenColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (stats.lastStatsUpdate.isNotBlank()) {
                            Text(
                                text = "Last statistics update: ${stats.lastStatsUpdate}",
                                color = PrydwenColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(PrydwenColors.ObsidianBg)
                            .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(4.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stats.dataSourceNote.ifBlank {
                                "Based on Enka-connected profiles matching this character. Usage rate reflects observed popularity."
                            },
                            color = PrydwenColors.TextSecondary,
                            fontSize = 10.5.sp,
                            lineHeight = 14.5.sp,
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        )
                        if (stats.sampleSize.isNotBlank()) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("SAMPLE", color = PrydwenColors.TextMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                Text(stats.sampleSize, color = PrydwenColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }

                    if (stats.topWeapons.isNotEmpty()) {
                        UsageListPanel(
                            eyebrow = "WEAPONS",
                            title = "Top Weapons",
                            items = stats.topWeapons,
                            accent = accent
                        )
                    }

                    if (stats.topArtifacts.isNotEmpty()) {
                        UsageListPanel(
                            eyebrow = "ARTIFACTS",
                            title = "Most Used Artifact Sets",
                            items = stats.topArtifacts,
                            accent = accent
                        )
                    }

                    if (stats.mainStatUsage.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            stats.mainStatUsage.forEach { group ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(PrydwenColors.ObsidianBg)
                                        .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(group.slot.uppercase(), color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                                    Text("Main Stat Usage", color = PrydwenColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    HorizontalDivider(color = PrydwenColors.Hairline)
                                    group.stats.forEach { st ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(st.label, color = PrydwenColors.TextSecondary, fontSize = 12.sp)
                                            Text(st.value, color = PrydwenColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (stats.constellationOwnership.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(PrydwenColors.ObsidianBg)
                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("CONSTELLATION OWNERSHIP", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                                Text("By Level", color = PrydwenColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                            stats.constellationOwnership.chunked(4).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    row.forEach { con ->
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(PrydwenColors.SlateElevated)
                                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(4.dp))
                                                .padding(vertical = 8.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            IconSlotBox(
                                                iconUrl = con.iconUrl,
                                                fallbackText = con.level,
                                                accent = accent,
                                                size = 30.dp
                                            )
                                            Text(con.level, color = PrydwenColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            Text(con.percent, color = PrydwenColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                    repeat((4 - row.size).coerceAtLeast(0)) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SectionCard(title = "Tier Placement Summary", accent = accent) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (stats.stygianBossTiers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PrydwenColors.SlateElevated, RoundedCornerShape(4.dp))
                            .border(1.dp, PrydwenColors.Border, RoundedCornerShape(4.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("OVERALL", color = PrydwenColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        TierBadge(tier = stats.overallTier)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stats.stygianBossTiers.forEach { boss ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(PrydwenColors.SlateElevated, RoundedCornerShape(4.dp))
                                    .border(1.dp, PrydwenColors.Border, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = boss.label.uppercase(),
                                    color = PrydwenColors.TextMuted,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                TierBadge(tier = boss.value)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(PrydwenColors.SlateElevated, RoundedCornerShape(4.dp))
                                .border(1.dp, PrydwenColors.Border, RoundedCornerShape(4.dp))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("OVERALL", color = PrydwenColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            TierBadge(tier = stats.overallTier)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(PrydwenColors.SlateElevated, RoundedCornerShape(4.dp))
                                .border(1.dp, PrydwenColors.Border, RoundedCornerShape(4.dp))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("STYGIAN ONSLAUGHT", color = PrydwenColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            TierBadge(tier = stats.stygianTier)
                        }
                    }
                }
                if (stats.roleSummary.isNotBlank()) {
                    Text(stats.roleSummary, color = PrydwenColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }

        if (stats.statBars.isNotEmpty()) {
            SectionCard(title = "Performance & Stat Breakdown", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    stats.statBars.forEach { bar ->
                        StatBarRow(bar.label, bar.value, bar.ratio, accent)
                    }
                }
            }
        }

        if (stats.benchmarkTargets.isNotEmpty()) {
            SectionCard(title = "Endgame Stat Benchmarks", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    stats.benchmarkTargets.forEach { target ->
                        StatBarRow(target.label, target.value, target.ratio, PrydwenColors.Accent)
                    }
                }
            }
        }

        stats.extraTables.forEach { table ->
            SectionCard(title = table.title, accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    table.rows.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PrydwenColors.SlateElevated, RoundedCornerShape(4.dp))
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(row.label, color = PrydwenColors.TextSecondary, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                            Text(row.value, color = PrydwenColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (stats.endgameNotes.isNotEmpty()) {
            SectionCard(title = "Endgame Notes", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    stats.endgameNotes.forEach { note ->
                        Text("• $note", color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageListPanel(
    eyebrow: String,
    title: String,
    items: List<com.prydwen.genshin.offline.data.model.UsageItem>,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(PrydwenColors.ObsidianBg)
            .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(eyebrow, color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            Text(title, color = PrydwenColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = PrydwenColors.Border, thickness = 1.dp)
        items.forEachIndexed { idx, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconSlotBox(
                    iconUrl = item.iconUrl,
                    fallbackText = item.name.take(2),
                    accent = accent,
                    size = 34.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = item.name,
                    color = PrydwenColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = item.percent,
                    color = PrydwenColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            if (idx < items.lastIndex) {
                HorizontalDivider(color = PrydwenColors.Hairline, thickness = 1.dp)
            }
        }
    }
}

/**
 * Teams tab displays ONLY Prydwen's ranked team groups (per user request):
 * each group contains clickable 4-member team cards with C0-C6 tags, ER requirements,
 * relative DPS %, comparison bar, and expandable Gear Information + Rotation footer.
 */
@Composable
private fun TeamsTab(
    detail: CharacterDetail,
    accent: Color,
    onTeammateClick: (String) -> Unit
) {
    val groups = remember(detail.teams) {
        if (detail.teams.rankingGroups.isNotEmpty()) {
            detail.teams.rankingGroups
        } else if (detail.teams.teams.isNotEmpty()) {
            listOf(
                TeamRankingGroup(
                    title = "${detail.name.uppercase()} TEAMS",
                    note = "TEAM DPS COMPARED SOLELY WITHIN THIS TEAM GROUP",
                    overview = detail.teams.overview,
                    teams = detail.teams.teams
                )
            )
        } else {
            emptyList()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (groups.isEmpty()) {
            SectionCard(title = "Team Rankings Not Cached Yet", accent = accent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Groups, null, tint = PrydwenColors.TextMuted)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Open this character in Browser View and tap Save Full Guide to cache all ranked team groups offline.",
                        color = PrydwenColors.TextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp
                    )
                }
            }
            return@Column
        }

        groups.forEach { group ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(PrydwenColors.SlateSurface)
                    .border(1.dp, PrydwenColors.Border, RoundedCornerShape(6.dp))
            ) {
                // Group header matching Prydwen screenshot
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PrydwenColors.SlateElevated)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (PrydwenColors.isKnownElement(detail.element)) {
                            ElementIconBadge(detail.element, size = 14.dp, withBackdrop = false)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = group.title.uppercase(),
                            color = accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                    }
                    if (group.note.isNotBlank()) {
                        Text(
                            text = group.note.uppercase(),
                            color = PrydwenColors.TextMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(accent.copy(alpha = 0.65f)))

                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (group.overview.isNotBlank()) {
                        Text(
                            text = group.overview,
                            color = PrydwenColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }

                    group.teams.forEach { comp ->
                        RankedTeamCard(
                            comp = comp,
                            selfSlug = detail.slug,
                            accent = accent,
                            onTeammateClick = onTeammateClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankedTeamCard(
    comp: TeamComp,
    selfSlug: String,
    accent: Color,
    onTeammateClick: (String) -> Unit
) {
    var expanded by rememberSaveable(comp.title) { mutableStateOf(false) }
    val dpsNumeric = Regex("""([0-9.]+)""").find(comp.relativeDpsPercent)?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
    val dpsRatio = (dpsNumeric / 100f).coerceIn(0.05f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF101319))
            .border(1.dp, PrydwenColors.Border, RoundedCornerShape(5.dp))
    ) {
        // 4 clickable character tiles across the top (matches Prydwen reference)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            comp.members.take(4).forEach { member ->
                val mAccent = PrydwenColors.elementColor(member.element)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(PrydwenColors.SlateElevated)
                        .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(4.dp))
                        .clickable(enabled = member.slug != selfSlug && member.slug.isNotBlank()) {
                            onTeammateClick(member.slug)
                        }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF282D38), RoundedCornerShape(2.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = member.constellation.ifBlank { "C0" },
                            color = PrydwenColors.TextPrimary,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(PrydwenColors.ObsidianBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (member.imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = member.imageUrl,
                                contentDescription = member.name,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = member.name.take(2).uppercase(),
                                color = mAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = member.name,
                        color = PrydwenColors.TextPrimary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (PrydwenColors.isKnownElement(member.element)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            ElementIconBadge(member.element, size = 9.dp, withBackdrop = false)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(member.element, color = mAccent, fontSize = 8.sp, maxLines = 1)
                        }
                    }
                    if (member.erRequirement.isNotBlank()) {
                        Text(
                            text = member.erRequirement,
                            color = PrydwenColors.TextMuted,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
            repeat((4 - comp.members.size).coerceAtLeast(0)) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        HorizontalDivider(color = PrydwenColors.Hairline)

        // Team title, tag pill, description, DPS bar + big bold percentage
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (comp.tagLabel.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .background(accent.copy(alpha = 0.16f), RoundedCornerShape(3.dp))
                            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = comp.tagLabel.uppercase(),
                            color = accent,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
                Text(
                    text = comp.title,
                    color = PrydwenColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                if (comp.description.isNotBlank()) {
                    Text(
                        text = comp.description,
                        color = PrydwenColors.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.5.sp
                    )
                }
                if (dpsNumeric > 0f) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF1F2430))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(dpsRatio)
                                .height(6.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent)
                        )
                    }
                }
            }
            if (comp.relativeDpsPercent.isNotBlank()) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = comp.relativeDpsPercent,
                    color = accent,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Expandable footer: Gear Information + Rotation
        if (comp.rotationDuration.isNotBlank() || comp.gearRotationDetails.isNotBlank()) {
            HorizontalDivider(color = PrydwenColors.Hairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PrydwenColors.SlateElevated)
                    .clickable(enabled = comp.gearRotationDetails.isNotBlank()) { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Gear Information + Rotation",
                    color = PrydwenColors.TextPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (comp.rotationDuration.isNotBlank()) {
                        Text(
                            text = comp.rotationDuration,
                            color = PrydwenColors.TextMuted,
                            fontSize = 10.sp
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.Remove else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = PrydwenColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            AnimatedVisibility(visible = expanded && comp.gearRotationDetails.isNotBlank()) {
                Text(
                    text = comp.gearRotationDetails,
                    color = PrydwenColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PrydwenColors.ObsidianBg)
                        .padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun SyncPromptCard(
    name: String,
    onSyncClick: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    SectionCard(title = "Sync Full Guide", accent = PrydwenColors.Warning) {
        Column {
            Text(
                text = "Sync $name from Prydwen to cache ascension/talent materials, skills, constellations, weapon icons, statistics, and all team compositions offline.",
                color = PrydwenColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onSyncClick,
                    shape = RoundedCornerShape(5.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrydwenColors.Accent)
                ) {
                    Text("Sync Now", color = PrydwenColors.ObsidianBg, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onOpenBrowser,
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(1.dp, PrydwenColors.Border)
                ) {
                    Icon(Icons.Rounded.Public, null, tint = PrydwenColors.TextPrimary, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Browser View", color = PrydwenColors.TextPrimary, fontSize = 12.sp)
                }
            }
        }
    }
}
