package com.prydwen.genshin.offline.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.prydwen.genshin.offline.ui.theme.PrydwenColors
import org.json.JSONTokener

/**
 * Visible, user-facing WebView screen used when Prydwen requests interactive browser verification
 * or JS rendering. Never runs hidden or automated challenge bypasses — the user interacts with
 * the page directly and explicitly taps "Save Page Offline" once the content is visible.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserSyncScreen(
    url: String,
    onBack: () -> Unit,
    onSaveHtml: (String) -> Unit
) {
    var progress by remember { mutableIntStateOf(0) }
    var currentTitle by remember { mutableStateOf("Prydwen Browser View") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Scaffold(
        containerColor = PrydwenColors.ObsidianBg,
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
                            tint = PrydwenColors.TextPrimary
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
                            color = PrydwenColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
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
                            onSaveHtml(decoded)
                        }
                    }
                },
                containerColor = PrydwenColors.Accent,
                contentColor = Color(0xFF0A1020),
                icon = { Icon(Icons.Rounded.DownloadDone, contentDescription = null) },
                text = { Text("Save Page Offline", fontWeight = FontWeight.Bold) }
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
