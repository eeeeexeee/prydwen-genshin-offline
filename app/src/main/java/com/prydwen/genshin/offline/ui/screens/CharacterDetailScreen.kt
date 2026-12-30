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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prydwen.genshin.offline.data.model.CharacterDetail
import com.prydwen.genshin.offline.data.model.MaterialItem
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (detail.profile.intro.isNotBlank()) {
            SectionCard(title = "Introduction", accent = accent) {
                Column {
                    Text(
                        text = detail.profile.intro,
                        color = PrydwenColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    if (detail.profile.loreQuote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "“${detail.profile.loreQuote}”",
                            color = PrydwenColors.TextMuted,
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        if (detail.profile.baseStats.isNotEmpty()) {
            SectionCard(title = "Level 90/90 Base Stats", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    detail.profile.baseStats.forEach { stat ->
                        StatBarRow(
                            label = stat.label,
                            value = stat.value,
                            ratio = stat.ratio,
                            accent = accent
                        )
                    }
                }
            }
        } else {
            SyncPromptCard(name = detail.name, onSyncClick = onSyncClick, onOpenBrowser = onOpenBrowser)
        }

        if (detail.profile.ascensionMaterials.isNotEmpty()) {
            SectionCard(title = "Ascension Materials", accent = accent) {
                MaterialsGrid(detail.profile.ascensionMaterials, accent)
            }
        }

        if (detail.profile.talentMaterials.isNotEmpty()) {
            SectionCard(title = "Talent Materials (Lv. 1 → 10)", accent = accent) {
                MaterialsGrid(detail.profile.talentMaterials, accent)
            }
        }

        if (detail.profile.skills.isNotEmpty()) {
            SectionCard(title = "Skills & Multipliers", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    detail.profile.skills.forEach { skill ->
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

        if (detail.profile.passives.isNotEmpty()) {
            SectionCard(title = "Passive Talents", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    detail.profile.passives.forEach { passive ->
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

        if (detail.profile.constellations.isNotEmpty()) {
            SectionCard(title = "Constellations", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    detail.profile.constellations.forEach { con ->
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

        if (detail.profile.ascensionMaterials.isEmpty() && detail.profile.skills.isEmpty() &&
            detail.profile.constellations.isEmpty() && detail.profile.baseStats.isNotEmpty()
        ) {
            SyncPromptCard(name = detail.name, onSyncClick = onSyncClick, onOpenBrowser = onOpenBrowser)
        }
    }
}

@Composable
private fun MaterialsGrid(materials: List<MaterialItem>, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        materials.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                pair.forEach { mat ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(5.dp))
                            .background(PrydwenColors.SlateElevated)
                            .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                            .padding(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconSlotBox(
                            iconUrl = mat.iconUrl,
                            fallbackText = mat.name.take(2),
                            accent = accent,
                            size = 34.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mat.name,
                                color = PrydwenColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 12.5.sp
                            )
                            Text(
                                text = "×${mat.amount}" + if (mat.note.isNotBlank()) " · ${mat.note}" else "",
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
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
    var selectedContext by remember(contexts) { mutableStateOf("") }
    val shownWeapons = remember(build.weapons, selectedContext) {
        if (selectedContext.isBlank()) build.weapons else build.weapons.filter { it.context == selectedContext }
    }
    val maxPct = remember(shownWeapons) {
        shownWeapons.mapNotNull { Regex("""([0-9.]+)""").find(it.teamPercent)?.groupValues?.getOrNull(1)?.toFloatOrNull() }
            .maxOrNull()?.coerceAtLeast(100f) ?: 125f
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (build.weapons.isNotEmpty() || build.weaponSummary.isNotBlank()) {
            SectionCard(title = "Weapon Ranking", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (build.weaponSummary.isNotBlank()) {
                        Text(build.weaponSummary, color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    if (contexts.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                ContextChip("All", selectedContext.isBlank(), accent) { selectedContext = "" }
                            }
                            items(contexts) { ctx ->
                                ContextChip(ctx, selectedContext == ctx, accent) { selectedContext = ctx }
                            }
                        }
                    }
                    shownWeapons.forEachIndexed { idx, w ->
                        val numericPct = Regex("""([0-9.]+)""").find(w.teamPercent)?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
                        val ratio = (numericPct / maxPct).coerceIn(0.08f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(PrydwenColors.SlateElevated)
                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                .padding(9.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${idx + 1}",
                                    color = PrydwenColors.TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(16.dp)
                                )
                                IconSlotBox(
                                    iconUrl = w.iconUrl,
                                    fallbackText = detail.weapon.take(2),
                                    accent = accent,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(
                                            text = w.name,
                                            color = PrydwenColors.TextPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        SmallPill(text = w.refinement)
                                        if (w.context.isNotBlank() && selectedContext.isBlank() && contexts.size > 1) {
                                            SmallPill(text = w.context, contentColor = accent)
                                        }
                                    }
                                    if (w.notes.isNotBlank()) {
                                        Text(w.notes, color = PrydwenColors.TextMuted, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    if (w.teamPercent.isNotBlank()) {
                                        Text(w.teamPercent, color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                    if (w.soloPercent.isNotBlank() && w.soloPercent != w.teamPercent) {
                                        Text("Solo ${w.soloPercent}", color = PrydwenColors.TextMuted, fontSize = 9.5.sp)
                                    }
                                }
                            }
                            if (numericPct > 0f) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .background(PrydwenColors.ObsidianBg, RoundedCornerShape(2.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio)
                                            .height(3.dp)
                                            .background(accent, RoundedCornerShape(2.dp))
                                    )
                                }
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
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun StatisticsTab(detail: CharacterDetail, accent: Color) {
    val stats = detail.statistics
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
private fun TeamsTab(
    detail: CharacterDetail,
    accent: Color,
    onTeammateClick: (String) -> Unit
) {
    val teamsData = detail.teams
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (teamsData.overview.isNotBlank()) {
            SectionCard(title = "Team Building Overview", accent = accent) {
                Text(teamsData.overview, color = PrydwenColors.TextSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
            }
        }

        teamsData.teams.forEach { comp ->
            SectionCard(title = comp.title, accent = accent) {
                Column {
                    if (comp.archetype.isNotBlank() || comp.description.isNotBlank()) {
                        if (comp.archetype.isNotBlank()) {
                            SmallPill(
                                text = comp.archetype,
                                backgroundColor = PrydwenColors.ObsidianBg,
                                contentColor = accent,
                                borderColor = accent.copy(alpha = 0.45f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        if (comp.description.isNotBlank()) {
                            Text(comp.description, color = PrydwenColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.5.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        comp.members.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pair.forEach { member ->
                                    val memberAccent = PrydwenColors.elementColor(member.element)
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(PrydwenColors.SlateElevated)
                                            .border(1.dp, PrydwenColors.Border, RoundedCornerShape(5.dp))
                                            .clickable(enabled = member.slug != detail.slug) {
                                                onTeammateClick(member.slug)
                                            }
                                            .padding(7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CharacterAvatar(
                                            name = member.name,
                                            element = member.element,
                                            imageUrl = member.imageUrl,
                                            rarity = 5,
                                            size = 42.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = member.name,
                                                color = PrydwenColors.TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (member.role.isNotBlank()) {
                                                Text(
                                                    text = member.role,
                                                    color = if (PrydwenColors.isKnownElement(member.element)) memberAccent else PrydwenColors.TextMuted,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (teamsData.synergies.isNotEmpty()) {
            SectionCard(title = "Key Synergies", accent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    teamsData.synergies.forEach { syn ->
                        val synAccent = PrydwenColors.elementColor(syn.element)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(5.dp))
                                .background(PrydwenColors.SlateElevated)
                                .border(1.dp, PrydwenColors.Hairline, RoundedCornerShape(5.dp))
                                .clickable { onTeammateClick(syn.slug) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CharacterAvatar(
                                name = syn.name,
                                element = syn.element,
                                imageUrl = syn.imageUrl,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = syn.name,
                                        color = PrydwenColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )
                                    if (PrydwenColors.isKnownElement(syn.element)) {
                                        ElementIconBadge(syn.element, size = 13.dp, withBackdrop = false)
                                        Text(syn.element, color = synAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                if (syn.note.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = syn.note,
                                        color = PrydwenColors.TextSecondary,
                                        fontSize = 11.5.sp,
                                        lineHeight = 15.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (teamsData.teams.isEmpty() && teamsData.synergies.isEmpty()) {
            SectionCard(title = "Teams not cached yet", accent = accent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Groups, null, tint = PrydwenColors.TextMuted)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Sync this character from Prydwen to cache clickable team compositions and synergy notes offline.",
                        color = PrydwenColors.TextSecondary,
                        fontSize = 12.5.sp
                    )
                }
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
