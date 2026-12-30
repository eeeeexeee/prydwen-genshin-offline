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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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
    captureAllTabs: Boolean = false,
    statusToast: String? = null,
    onClearToast: () -> Unit = {},
    onBack: () -> Unit,
    onSaveHtml: (html: String, bossKey: String) -> Unit
) {
    var progress by remember { mutableIntStateOf(0) }
    var currentTitle by remember { mutableStateOf("Prydwen Browser View") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var selectedBossKey by remember { mutableStateOf(initialBossKey) }
    var isCapturing by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val isMultiSave = multiSaveBosses.isNotEmpty()
    val scope = rememberCoroutineScope()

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
                } else if (captureAllTabs) {
                    Text(
                        text = "Wait for the character page to finish loading, then tap Save Full Guide to capture all 5 tabs offline.",
                        fontSize = 11.sp,
                        color = PrydwenColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                HorizontalDivider(color = PrydwenColors.Border, thickness = 1.dp)
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    val wv = webViewRef ?: return@ExtendedFloatingActionButton
                    if (isCapturing) return@ExtendedFloatingActionButton
                    isCapturing = true
                    if (captureAllTabs) {
                        captureCharacterBundle(wv) { bundle ->
                            isCapturing = false
                            if (!bundle.isNullOrBlank()) {
                                onSaveHtml(bundle, selectedBossKey)
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Page wasn't ready yet. Wait for it to load and retry.")
                                }
                            }
                        }
                    } else {
                        capturePageHtmlChunked(wv) { html ->
                            isCapturing = false
                            if (!html.isNullOrBlank()) {
                                onSaveHtml(html, selectedBossKey)
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Couldn't read page HTML. Retry after it finishes loading.")
                                }
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(6.dp),
                containerColor = PrydwenColors.Accent,
                contentColor = PrydwenColors.ObsidianBg,
                icon = { Icon(Icons.Rounded.DownloadDone, contentDescription = null) },
                text = {
                    Text(
                        text = when {
                            isCapturing && captureAllTabs -> "Capturing 5 Tabs…"
                            isCapturing -> "Saving…"
                            isMultiSave -> "Save Boss Offline"
                            captureAllTabs -> "Save Full Guide"
                            else -> "Save Page Offline"
                        },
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
            if (isCapturing) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = PrydwenColors.Accent,
                    trackColor = PrydwenColors.SlateSurface
                )
            } else if (progress in 1..99) {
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
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.userAgentString =
                                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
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

private fun decodeJsString(result: String?): String? = runCatching {
    if (result != null && result != "null") {
        JSONTokener(result).nextValue() as? String
    } else {
        null
    }
}.getOrNull()

private fun readWindowPayloadInChunks(
    webView: WebView,
    varName: String,
    onDone: (String?) -> Unit
) {
    webView.evaluateJavascript("(function(){ return (window.$varName || '').length; })();") { lenRaw ->
        val totalLen = lenRaw?.trim()?.toIntOrNull() ?: 0
        if (totalLen <= 0) {
            onDone(null)
            return@evaluateJavascript
        }
        val chunkSize = 200_000
        val builder = StringBuilder(totalLen)
        fun fetchChunk(offset: Int) {
            if (offset >= totalLen) {
                webView.evaluateJavascript("delete window.$varName;", null)
                onDone(builder.toString())
                return
            }
            val end = (offset + chunkSize).coerceAtMost(totalLen)
            webView.evaluateJavascript(
                "(function(){ return (window.$varName || '').slice($offset, $end); })();"
            ) { rawChunk ->
                val part = decodeJsString(rawChunk)
                if (part == null) {
                    onDone(if (builder.isNotEmpty()) builder.toString() else null)
                    return@evaluateJavascript
                }
                builder.append(part)
                fetchChunk(end)
            }
        }
        fetchChunk(0)
    }
}

private fun capturePageHtmlChunked(webView: WebView, onDone: (String?) -> Unit) {
    webView.evaluateJavascript(
        "(function(){ window.__prydwenHtml = document.documentElement.outerHTML; return window.__prydwenHtml.length; })();"
    ) {
        readWindowPayloadInChunks(webView, "__prydwenHtml", onDone)
    }
}

private fun captureCharacterBundle(webView: WebView, onDone: (String?) -> Unit) {
    val js = """
        (function() {
          window.__prydwenBundleReady = 'pending';
          window.__prydwenBundle = '';
          (async function() {
            const wait = (ms) => new Promise(r => setTimeout(r, ms));
            let pageDataJson = '';
            try {
              const p = location.pathname.replace(/\/?$/, '/');
              const candidates = ['/page-data' + p + 'page-data.json'];
              for (const u of candidates) {
                const resp = await fetch(u, { credentials: 'same-origin' });
                if (resp.ok) {
                  pageDataJson = await resp.text();
                  break;
                }
              }
            } catch (e) {}

            const tabKeys = [
              { key: 'profile', match: /^profile$/i },
              { key: 'review', match: /^review$/i },
              { key: 'build', match: /^build$/i },
              { key: 'statistics', match: /^statistics$/i },
              { key: 'teams', match: /teams/i }
            ];
            const tabs = {};
            const buttons = Array.from(document.querySelectorAll('button, [role="tab"], a'));
            const mainRoot = () => document.querySelector('main') || document.querySelector('#___gatsby') || document.body;

            let initialBtn = buttons.find(b =>
              b.getAttribute('aria-selected') === 'true' ||
              b.classList.contains('active') ||
              b.getAttribute('data-state') === 'active'
            );

            for (const tk of tabKeys) {
              const btn = buttons.find(b => {
                const txt = (b.innerText || b.textContent || '').trim().replace(/\s+/g, ' ');
                return txt.length <= 28 && tk.match.test(txt);
              });
              if (btn) {
                try {
                  btn.click();
                  await wait(280);
                  tabs[tk.key] = mainRoot().innerHTML || '';
                } catch (e) {}
              }
            }
            if (initialBtn) {
              try { initialBtn.click(); } catch (e) {}
            }

            // Expand collapsed Material accordions if still closed so we capture full rows too
            const payload = {
              __prydwenBundle: true,
              url: location.href,
              pageDataJson: pageDataJson,
              tabs: tabs,
              html: document.documentElement.outerHTML
            };
            window.__prydwenBundle = JSON.stringify(payload);
            window.__prydwenBundleReady = 'done';
          })().catch(() => {
            try {
              window.__prydwenBundle = JSON.stringify({
                __prydwenBundle: true,
                url: location.href,
                pageDataJson: '',
                tabs: {},
                html: document.documentElement.outerHTML
              });
            } catch (e) {}
            window.__prydwenBundleReady = 'done';
          });
          return 'started';
        })();
    """.trimIndent()

    webView.evaluateJavascript(js) {
        fun poll(attempts: Int) {
            if (attempts > 40) {
                capturePageHtmlChunked(webView, onDone)
                return
            }
            webView.evaluateJavascript("(function(){ return window.__prydwenBundleReady || ''; })();") { statusRaw ->
                val status = decodeJsString(statusRaw).orEmpty()
                if (status == "done") {
                    readWindowPayloadInChunks(webView, "__prydwenBundle") { jsonStr ->
                        webView.evaluateJavascript("delete window.__prydwenBundleReady;", null)
                        onDone(jsonStr)
                    }
                } else {
                    webView.postDelayed({ poll(attempts + 1) }, 250L)
                }
            }
        }
        webView.postDelayed({ poll(0) }, 350L)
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
