package com.snapmedia.app.ui.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.content.Intent
import android.webkit.CookieManager
import androidx.activity.compose.BackHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapmedia.app.R
import com.snapmedia.app.core.model.AppSettings
import com.snapmedia.app.core.util.UrlUtils
import com.snapmedia.app.ui.components.FormatPickerSheet
import java.io.ByteArrayInputStream

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    settings: AppSettings,
    initialUrl: String?,
    onConsumeInitialUrl: () -> Unit,
    onGoToDownloads: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showSniffedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            viewModel.navigateTo(initialUrl)
            webViewRef?.loadUrl(UrlUtils.normalizeBrowserInput(initialUrl))
            onConsumeInitialUrl()
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    val mobileUa = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    val desktopUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    BackHandler(enabled = webViewRef?.canGoBack() == true) { webViewRef?.goBack() }

    // Full screen video: the page hands over a view that is laid over the whole window.
    var fullscreen by remember {
        mutableStateOf<Pair<android.view.View, WebChromeClient.CustomViewCallback>?>(null)
    }
    BackHandler(enabled = fullscreen != null) { fullscreen?.second?.onCustomViewHidden() }
    val activityContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(fullscreen) {
        val current = fullscreen
        val activity = generateSequence(activityContext) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<android.app.Activity>().firstOrNull()
        val decor = activity?.window?.decorView as? android.view.ViewGroup
        val orientation = activity?.requestedOrientation
        if (current != null && decor != null) {
            current.first.setBackgroundColor(android.graphics.Color.BLACK)
            current.first.keepScreenOn = true
            decor.addView(current.first, android.view.ViewGroup.LayoutParams(-1, -1))
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }
        onDispose {
            if (current != null && decor != null) {
                decor.removeView(current.first)
                activity?.requestedOrientation =
                    orientation ?: android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (state.detectedMediaUrls.isNotEmpty() && !UrlUtils.isVideoPageCandidate(state.currentUrl)) {
                        showSniffedDialog = true
                    } else {
                        viewModel.extractUrl(state.currentUrl)
                    }
                },
                icon = {
                    if (state.isExtracting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        BadgedBox(
                            badge = {
                                if (state.detectedMediaUrls.isNotEmpty()) {
                                    Badge { Text("${state.detectedMediaUrls.size}") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Download")
                        }
                    }
                },
                text = { Text(stringResource(R.string.download_now)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Address bar + actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.addressInput,
                    onValueChange = viewModel::onAddressChanged,
                    placeholder = { Text(stringResource(R.string.browser_url_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val normalized = UrlUtils.normalizeBrowserInput(state.addressInput)
                            viewModel.navigateTo(normalized)
                            webViewRef?.loadUrl(normalized)
                        }
                    ),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showBookmarks = true }) {
                    Icon(Icons.Default.Bookmarks, contentDescription = stringResource(R.string.bookmarks))
                }
            }

            // Browser controls bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { webViewRef?.goBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                IconButton(onClick = { webViewRef?.goForward() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
                IconButton(onClick = {
                    viewModel.toggleDesktopMode()
                    webViewRef?.let { wv ->
                        wv.settings.userAgentString = if (viewModel.uiState.value.desktopMode) desktopUa else mobileUa
                        wv.reload()
                    }
                }) {
                    Icon(
                        Icons.Default.DesktopWindows,
                        contentDescription = stringResource(R.string.desktop_mode),
                        tint = if (state.desktopMode) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.saveCurrentBookmark() }) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Save Bookmark")
                }
            }

            if (state.pageProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { state.pageProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                AndroidView(
                    onRelease = { view ->
                        (view as? WebView)?.let {
                            it.saveState(viewModel.webState)
                            webViewRef = null
                            it.destroy()
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            this.settings.javaScriptEnabled = true
                            this.settings.domStorageEnabled = true
                            this.settings.mediaPlaybackRequiresUserGesture = false
                            this.settings.useWideViewPort = true
                            this.settings.loadWithOverviewMode = true
                            this.settings.userAgentString = mobileUa
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webChromeClient = object : WebChromeClient() {
                                override fun onShowCustomView(view: android.view.View?, callback: CustomViewCallback?) {
                                    if (view != null && callback != null) fullscreen = view to callback
                                }

                                override fun onHideCustomView() {
                                    fullscreen = null
                                }

                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    viewModel.onProgress(newProgress)
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) viewModel.onPageTitle(title)
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (!url.isNullOrBlank()) viewModel.onPageStarted(url)
                                }

                                // Facebook pushes fb:// and intent:// links that WebView cannot load.
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    if (uri.scheme == "http" || uri.scheme == "https") return false
                                    if (uri.scheme == "intent") {
                                        runCatching {
                                            Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                                                .getStringExtra("browser_fallback_url")
                                        }.getOrNull()
                                            ?.takeIf { it.startsWith("https://") }
                                            ?.let { view?.loadUrl(it) }
                                    }
                                    return true
                                }

                                // Single-page sites change the URL without a page load.
                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    if (!url.isNullOrBlank() && url != viewModel.uiState.value.currentUrl) {
                                        viewModel.onUrlChanged(url)
                                    }
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val reqUrl = request?.url?.toString() ?: return null
                                    if (settings.browserAdBlocker && UrlUtils.isBlockedAdHost(reqUrl)) {
                                        return WebResourceResponse(
                                            "text/plain",
                                            "UTF-8",
                                            ByteArrayInputStream(ByteArray(0))
                                        )
                                    }
                                    if (UrlUtils.isDirectMediaUrl(reqUrl)) {
                                        viewModel.onMediaSniffed(reqUrl)
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }
                            }

                            this.settings.loadWithOverviewMode = true
                            this.settings.useWideViewPort = true
                            val restored = initialUrl.isNullOrBlank() && !viewModel.webState.isEmpty &&
                                restoreState(viewModel.webState) != null
                            if (!restored) loadUrl(viewModel.uiState.value.currentUrl)
                            webViewRef = this
                        }
                    }
                )
            }
        }
    }

    // Format Picker sheet when extracted
    state.activeMediaInfo?.let { info ->
        FormatPickerSheet(
            mediaInfo = info,
            defaultVideoQuality = settings.defaultVideoQuality,
            defaultAudioFormat = settings.defaultAudioFormat,
            onDismiss = { viewModel.dismissMediaInfo() },
            onDownloadSingle = { spec ->
                viewModel.enqueueSingle(spec)
                onGoToDownloads()
            },
            onDownloadBatch = { specs ->
                viewModel.enqueueBatch(specs)
                onGoToDownloads()
            }
        )
    }

    // Sniffed direct streams dialog
    if (showSniffedDialog) {
        AlertDialog(
            onDismissRequest = { showSniffedDialog = false },
            title = { Text(stringResource(R.string.detected_streams, state.detectedMediaUrls.size)) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        TextButton(onClick = {
                            showSniffedDialog = false
                            viewModel.extractUrl(state.currentUrl)
                        }) {
                            Text("Analyze Current Page URL")
                        }
                    }
                    items(state.detectedMediaUrls) { streamUrl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSniffedDialog = false
                                    viewModel.extractUrl(streamUrl)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = streamUrl,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSniffedDialog = false }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }

    // Bookmarks dialog
    if (showBookmarks) {
        AlertDialog(
            onDismissRequest = { showBookmarks = false },
            title = { Text(stringResource(R.string.bookmarks)) },
            text = {
                if (bookmarks.isEmpty()) {
                    Text("No bookmarks saved yet.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(bookmarks, key = { it.url }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBookmarks = false
                                        viewModel.navigateTo(bm.url)
                                        webViewRef?.loadUrl(bm.url)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        bm.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { viewModel.removeBookmark(bm.url) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBookmarks = false }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}
