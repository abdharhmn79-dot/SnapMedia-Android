package com.snapmedia.app.ui.browser

import kotlinx.coroutines.launch
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.roundToInt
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
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    settings: AppSettings,
    initialUrl: String?,
    onConsumeInitialUrl: () -> Unit,
    onGoToDownloads: () -> Unit,
    onFullPageChange: (Boolean) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showSniffedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    // A standard Chrome identity: the "; wv" marker makes Google sign-in refuse the page.
    val mobileUa = "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    val desktopUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun uaFor(url: String): String {
        val host = android.net.Uri.parse(url).host.orEmpty()
        val facebook = host == "facebook.com" || host.endsWith(".facebook.com")
        return if (facebook || viewModel.uiState.value.desktopMode) desktopUa else mobileUa
    }
    fun WebView.open(url: String) {
        val target = url.replace("://m.facebook.com", "://www.facebook.com")
        this.settings.userAgentString = uaFor(target)
        loadUrl(target)
    }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            viewModel.navigateTo(initialUrl)
            webViewRef?.open(UrlUtils.normalizeBrowserInput(initialUrl))
            onConsumeInitialUrl()
        }
    }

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

    var fullPage by remember { mutableStateOf(false) }
    val window = generateSequence(androidx.compose.ui.platform.LocalContext.current) {
        (it as? android.content.ContextWrapper)?.baseContext
    }.filterIsInstance<android.app.Activity>().firstOrNull()?.window
    androidx.compose.runtime.DisposableEffect(fullPage) {
        val bars = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
        val types = androidx.core.view.WindowInsetsCompat.Type.systemBars()
        bars?.systemBarsBehavior =
            androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (fullPage) bars?.hide(types)
        onFullPageChange(fullPage)
        onDispose {
            if (fullPage) {
                bars?.show(types)
                onFullPageChange(false)
            }
        }
    }
    var popup by remember { mutableStateOf<WebView?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var showSessions by remember { mutableStateOf(false) }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val historyScope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { CookieManager.getInstance().flush() }
    }
    var loadFailed by remember { mutableStateOf(false) }
    var addressFocused by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var fabY by remember { mutableFloatStateOf(0f) }
    val fabLimit = with(androidx.compose.ui.platform.LocalDensity.current) { 240.dp.toPx() }
    val fabDrag = rememberDraggableState { fabY = (fabY + it).coerceIn(-fabLimit, 0f) }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                modifier = Modifier
                    .offset { IntOffset(0, fabY.roundToInt()) }
                    .draggable(fabDrag, Orientation.Vertical),
                onClick = {
                    if (state.detectedMediaUrls.isNotEmpty() && !UrlUtils.isVideoPageCandidate(state.currentUrl)) {
                        showSniffedDialog = true
                    } else {
                        viewModel.extractUrl(state.currentUrl)
                    }
                },
                content = {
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
                            Icon(Icons.Default.Download, contentDescription = stringResource(R.string.download_now))
                        }
                    }
                },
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
            val load: (String) -> Unit = { input ->
                val url = UrlUtils.normalizeBrowserInput(input)
                viewModel.navigateTo(url)
                focusManager.clearFocus()
                webViewRef?.open(url)
            }
            var menuOpen by remember { mutableStateOf(false) }
            if (!fullPage) Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { webViewRef?.goBack() }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.br_back))
                }
                OutlinedTextField(
                    value = if (addressFocused) state.addressInput
                        else android.net.Uri.parse(state.addressInput).host ?: state.addressInput,
                    onValueChange = viewModel::onAddressChanged,
                    placeholder = { Text(stringResource(R.string.browser_url_hint), maxLines = 1) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { load(state.addressInput) }),
                    trailingIcon = {
                        if (addressFocused && state.addressInput.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onAddressChanged("") }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.br_clear))
                            }
                        }
                    },
                    modifier = Modifier.weight(1f).onFocusChanged { addressFocused = it.isFocused }
                )
                IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.br_refresh))
                }
                IconButton(onClick = { load("https://m.youtube.com") }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Home, contentDescription = stringResource(R.string.br_home))
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.br_more))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        @Composable
                        fun entry(label: Int, action: () -> Unit) = DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = { menuOpen = false; action() }
                        )
                        entry(R.string.br_full_page) { fullPage = true }
                        entry(R.string.br_forward) { webViewRef?.goForward() }
                        entry(R.string.desktop_mode) {
                            viewModel.toggleDesktopMode()
                    webViewRef?.let { wv ->
                        wv.settings.userAgentString = uaFor(wv.url.orEmpty())
                        wv.reload()
                        }
                        }
                        entry(R.string.br_save_bookmark) { viewModel.saveCurrentBookmark() }
                        entry(R.string.bookmarks) { showBookmarks = true }
                        entry(R.string.history_title) { showHistory = true }
                        entry(R.string.sessions_title) { showSessions = true }
                    }
                }
            }

            if (state.pageProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { state.pageProgress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp)
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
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
                            // Without MATCH_PARENT many video sites render black or zero height.
                            layoutParams = android.view.ViewGroup.LayoutParams(-1, -1)
                            this.settings.builtInZoomControls = true
                            this.settings.displayZoomControls = false
                            this.settings.javaScriptEnabled = true
                            this.settings.domStorageEnabled = true
                            this.settings.databaseEnabled = true
                            this.settings.setSupportMultipleWindows(true)
                            this.settings.javaScriptCanOpenWindowsAutomatically = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            this.settings.mediaPlaybackRequiresUserGesture = false
                            this.settings.useWideViewPort = true
                            this.settings.loadWithOverviewMode = true
                            this.settings.userAgentString = mobileUa
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webChromeClient = object : WebChromeClient() {
                                override fun onCreateWindow(
                                    view: WebView, isDialog: Boolean, isUserGesture: Boolean,
                                    resultMsg: android.os.Message
                                ): Boolean {
                                    val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                                    if (!isUserGesture) return false // blocks ad pop-ups
                                    val child = WebView(view.context)
                                    child.layoutParams = android.view.ViewGroup.LayoutParams(-1, -1)
                                    child.settings.javaScriptEnabled = true
                                    child.settings.domStorageEnabled = true
                                    child.settings.databaseEnabled = true
                                    child.settings.userAgentString = mobileUa
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(child, true)
                                    child.webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?) =
                                            request?.url?.scheme !in listOf("http", "https")
                                        override fun onPageFinished(v: WebView?, url: String?) {
                                            CookieManager.getInstance().flush()
                                        }
                                    }
                                    child.webChromeClient = object : WebChromeClient() {
                                        override fun onCloseWindow(window: WebView?) {
                                            CookieManager.getInstance().flush()
                                            popup = null
                                        }
                                    }
                                    popup = child
                                    transport.webView = child
                                    resultMsg.sendToTarget()
                                    return true
                                }

                                override fun onShowCustomView(view: android.view.View?, callback: CustomViewCallback?) {
                                    if (view != null && callback != null) fullscreen = view to callback
                                }

                                override fun onHideCustomView() {
                                    fullscreen = null
                                }

                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    // Fewer state updates means fewer recompositions while loading.
                                    val shown = viewModel.uiState.value.pageProgress
                                    if (newProgress == 100 || kotlin.math.abs(newProgress - shown) >= 5) {
                                        viewModel.onProgress(newProgress)
                                    }
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) viewModel.onPageTitle(title)
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    loadFailed = false
                                    if (!url.isNullOrBlank()) viewModel.onPageStarted(url)
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: android.webkit.WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) loadFailed = true
                                }

                                // Facebook pushes fb:// and intent:// links that WebView cannot load.
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    if (uri.scheme == "http" || uri.scheme == "https") {
                                        val url = uri.toString()
                                        if (view == null || request?.isForMainFrame != true ||
                                            view.settings.userAgentString == uaFor(url)) return false
                                        view.open(url)
                                        return true
                                    }
                                    if (uri.scheme == "intent") {
                                        runCatching {
                                            Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                                                .getStringExtra("browser_fallback_url")
                                        }.getOrNull()
                                            ?.takeIf { it.startsWith("https://") }
                                            ?.let { view?.open(it) }
                                    }
                                    return true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    CookieManager.getInstance().flush()
                                    if (url != null) historyScope.launch { recordVisit(appContext, view?.title, url) }
                                }

                                // Single-page sites change the URL without a page load.
                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    if (!url.isNullOrBlank() && url != viewModel.uiState.value.currentUrl) {
                                        viewModel.onUrlChanged(url)
                                        historyScope.launch { recordVisit(appContext, null, url) }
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
                            if (restored) this.settings.userAgentString = uaFor(viewModel.uiState.value.currentUrl)
                            else open(viewModel.uiState.value.currentUrl)
                            webViewRef = this
                        }
                    }
                )
                if (fullPage) {
                    // Back still navigates the page; this button leaves full-page mode.
                    androidx.compose.material3.SmallFloatingActionButton(
                        onClick = { fullPage = false },
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.br_exit_full_page))
                    }
                }
                if (loadFailed) {
                    androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(stringResource(R.string.br_load_error))
                            TextButton(onClick = { loadFailed = false; webViewRef?.reload() }) {
                                Text(stringResource(R.string.br_retry))
                            }
                        }
                    }
                } else if (state.pageProgress in 1..30) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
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

    // Sniffed direct streams sheet
    if (showSniffedDialog) {
        ModalBottomSheet(onDismissRequest = { showSniffedDialog = false }) {
            Text(
                stringResource(R.string.detected_streams, state.detectedMediaUrls.size),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            TextButton(
                onClick = { showSniffedDialog = false; viewModel.extractUrl(state.currentUrl) },
                modifier = Modifier.padding(horizontal = 8.dp)
            ) { Text(stringResource(R.string.br_analyze)) }
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                items(state.detectedMediaUrls, key = { it }) { streamUrl ->
                    ListItem(
                        headlineContent = {
                            Text(
                                streamUrl.substringBefore('?').substringAfterLast('/'),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = { Text(streamUrl, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { Icon(Icons.Default.Download, contentDescription = null) },
                        modifier = Modifier.clickable {
                            showSniffedDialog = false
                            viewModel.extractUrl(streamUrl)
                        }
                    )
                }
            }
        }
    }

    if (showHistory) {
        HistorySheet(
            onOpen = { viewModel.navigateTo(it); webViewRef?.open(it) },
            onDismiss = { showHistory = false }
        )
    }
    if (showSessions) {
        SessionsDialog(onChanged = { webViewRef?.reload() }, onDismiss = { showSessions = false })
    }
    popup?.let { child ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { popup = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize()) {
                Column {
                    Row {
                        // For flows that never call window.close().
                        TextButton(onClick = { popup = null; webViewRef?.reload() }) {
                            Text(stringResource(R.string.br_exit_close))
                        }
                        TextButton(onClick = { child.url?.let { webViewRef?.open(it) }; popup = null }) {
                            Text(stringResource(R.string.popup_open_here))
                        }
                    }
                    androidx.compose.runtime.key(child) {
                        AndroidView(
                            factory = { child },
                            onRelease = { it.destroy() },
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    // Bookmarks dialog
    if (showBookmarks) {
        AlertDialog(
            onDismissRequest = { showBookmarks = false },
            title = { Text(stringResource(R.string.bookmarks)) },
            text = {
                if (bookmarks.isEmpty()) {
                    Text(stringResource(R.string.br_no_bookmarks))
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(bookmarks, key = { it.url }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBookmarks = false
                                        viewModel.navigateTo(bm.url)
                                        webViewRef?.open(bm.url)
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
