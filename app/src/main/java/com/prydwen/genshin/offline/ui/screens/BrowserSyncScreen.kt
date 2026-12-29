package com.prydwen.genshin.offline.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.prydwen.genshin.offline.data.model.StygianBoss
import com.prydwen.genshin.offline.ui.theme.PrydwenColors
import org.json.JSONTokener

/**
 * Visible, user-facing WebView screen used when Prydwen requests interactive browser verification
 * or JS rendering. In Stygian Onslaught mode, users can select a boss slot (or Auto) and save
 * each boss one by one without closing the WebView.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserSyncScreen(
    url: String,
    multiSaveBosses: List<StygianBoss> = emptyList(),
    initialBossKey: String = "",
    statusToast: String? = null,
    onClearToast: () -> Unit = {},
    onBack: () -> Unit,
    onSaveHtml: (html: String, bossKey: String) -> Unit
) {
    var progress by remember { mutableIntStateOf(0) }
    var currentTitle by remember { mutableStateOf("Prydwen Browser View") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var selectedBossKey by remember { mutableStateOf(initialBossKey) }
    val snackbarHostState = remember { SnackbarHostState() }
    val isMultiSave = multiSaveBosses.isNotEmpty()

    LaunchedEffect(statusToast) {
        statusToast?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearToast()
        }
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
                                tint = PrydwenColors.TextSecondary
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = currentTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = url,
                                fontSize = 10.sp,
                                color = PrydwenColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
                if (isMultiSave) {
                    Text(
                        text = "Select a boss on Prydwen, pick its slot below (or Auto), and tap Save Boss.",
                        fontSize = 11.sp,
                        color = PrydwenColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            BossSaveChip(
                                label = "Auto-detect",
                                selected = selectedBossKey.isBlank(),
                                onClick = { selectedBossKey = "" }
                            )
                        }
                        items(multiSaveBosses, key = { it.key }) { boss ->
                            val suffix = if (boss.entryCount > 0) " (${boss.entryCount})" else ""
                            BossSaveChip(
                                label = "${boss.name}$suffix",
                                selected = selectedBossKey == boss.key,
                                onClick = { selectedBossKey = boss.key }
                            )
                        }
                    }
                }
                HorizontalDivider(color = PrydwenColors.Border, thickness = 1.dp)
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    webViewRef?.evaluateJavascript(
                        "(function() { return document.documentElement.outerHTML; })();"
                    ) { result ->
                        val decoded = runCatching {
                            if (result != null && result != "null") {
                                JSONTokener(result).nextValue() as? String
                            } else {
                                null
                            }
                        }.getOrNull()
                        if (!decoded.isNullOrBlank()) {
                            onSaveHtml(decoded, selectedBossKey)
                        }
                    }
                },
                shape = RoundedCornerShape(6.dp),
                containerColor = PrydwenColors.Accent,
                contentColor = PrydwenColors.ObsidianBg,
                icon = { Icon(Icons.Rounded.DownloadDone, contentDescription = null) },
                text = {
                    Text(
                        text = if (isMultiSave) "Save Boss Offline" else "Save Page Offline",
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = PrydwenColors.Accent,
                    trackColor = PrydwenColors.SlateSurface
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {}
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) currentTitle = title
                                }
                            }
                            loadUrl(url)
                            webViewRef = this
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun BossSaveChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) PrydwenColors.AccentDim else PrydwenColors.ObsidianBg)
            .border(
                width = 1.dp,
                color = if (selected) PrydwenColors.Accent else PrydwenColors.Border,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) PrydwenColors.TextPrimary else PrydwenColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
