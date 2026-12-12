package com.example.editor.runner

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.webkit.ConsoleMessage
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.editor.settings.LocalAppStrings
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed class JsDialogState {
    data class Alert(val message: String, val result: JsResult) : JsDialogState()
    data class Confirm(val message: String, val result: JsResult) : JsDialogState()
    data class Prompt(val message: String, val defaultValue: String, val result: JsPromptResult) : JsDialogState()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebRunnerDialog(
    state: WebRunnerUiState,
    onDismiss: () -> Unit,
    onActiveTabChanged: (WebRunnerTab) -> Unit,
    onViewportModeChanged: (ViewportMode) -> Unit,
    onLogFilterChanged: (LogLevel?) -> Unit,
    onLogSearchChanged: (String) -> Unit,
    onClearLogs: () -> Unit,
    onAddLogMessage: (WebConsoleMessage) -> Unit,
    onPageTitleChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var activeJsDialog by remember { mutableStateOf<JsDialogState?>(null) }
    var jsEvalCode by remember { mutableStateOf("") }
    var promptInputText by remember { mutableStateOf("") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isCurrentlyLoading by remember { mutableStateOf(false) }
    var pageLoadDurationMs by remember { mutableStateOf<Double?>(null) }

    val executeEval: (String) -> Unit = { rawCode ->
        val trimmed = rawCode.trim()
        val wv = webViewInstance
        if (trimmed.isNotEmpty() && wv != null) {
            onAddLogMessage(
                WebConsoleMessage(
                    level = LogLevel.DEBUG,
                    message = "> $trimmed",
                    timestamp = System.currentTimeMillis()
                )
            )
            val wrappedJs = buildReplEvalScript(trimmed)
            wv.evaluateJavascript(wrappedJs) { rawJson ->
                val msg = parseReplEvalResult(rawJson)
                onAddLogMessage(msg)
            }
            jsEvalCode = ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("web_runner_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                WebRunnerTopBar(
                    payload = state.payload,
                    pageTitle = state.pageTitle,
                    activeTab = state.activeTab,
                    viewportMode = state.viewportMode,
                    errorCount = state.errorCount,
                    warningCount = state.warningCount,
                    canGoBack = canGoBack,
                    loadDurationMs = pageLoadDurationMs,
                    onGoBack = {
                        if (webViewInstance?.canGoBack() == true) {
                            webViewInstance?.goBack()
                        }
                    },
                    onActiveTabChanged = onActiveTabChanged,
                    onViewportModeChanged = onViewportModeChanged,
                    onReload = {
                        onClearLogs()
                        reloadTrigger++
                    },
                    onOpenInBrowser = {
                        state.payload?.let { payload ->
                            openInExternalBrowser(context, payload)
                        }
                    },
                    onDismiss = onDismiss
                )

                if (isCurrentlyLoading && loadProgress < 100) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                } else {
                    Spacer(modifier = Modifier.height(3.dp))
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val isWideScreen = maxWidth >= 600.dp
                    val isPreviewVisible = state.activeTab == WebRunnerTab.PREVIEW
                    val isConsoleVisible = state.activeTab == WebRunnerTab.CONSOLE
                    val isSplitVisible = state.activeTab == WebRunnerTab.SPLIT

                    val previewModifier = when {
                        isPreviewVisible -> Modifier.fillMaxSize()
                        isSplitVisible && isWideScreen -> Modifier
                            .fillMaxWidth(0.55f)
                            .fillMaxHeight()
                        isSplitVisible -> Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.52f)
                        else -> Modifier
                            .size(1.dp)
                            .alpha(0f)
                    }

                    Box(modifier = previewModifier) {
                        WebPreviewContainer(
                            viewportMode = if (isSplitVisible) ViewportMode.RESPONSIVE else state.viewportMode,
                            state = state,
                            reloadTrigger = reloadTrigger,
                            onWebViewCreated = { webViewInstance = it },
                            onProgress = { progress, loading, durationMs, backAvailable ->
                                loadProgress = progress
                                isCurrentlyLoading = loading
                                canGoBack = backAvailable
                                if (durationMs != null) {
                                    pageLoadDurationMs = durationMs
                                }
                            },
                            onJsDialog = { dialog ->
                                if (dialog is JsDialogState.Prompt) {
                                    promptInputText = dialog.defaultValue
                                }
                                activeJsDialog = dialog
                            },
                            onAddLogMessage = onAddLogMessage,
                            onClearLogs = onClearLogs,
                            onPageTitleChanged = onPageTitleChanged,
                            onActiveTabChanged = onActiveTabChanged
                        )
                    }

                    if (isConsoleVisible) {
                        WebConsoleView(
                            logs = state.filteredLogs,
                            totalLogsCount = state.logs.size,
                            activeFilter = state.logFilter,
                            searchQuery = state.logSearchQuery,
                            evalCode = jsEvalCode,
                            onEvalCodeChange = { jsEvalCode = it },
                            onExecuteEval = executeEval,
                            onFilterChanged = onLogFilterChanged,
                            onSearchChanged = onLogSearchChanged,
                            onClearLogs = onClearLogs
                        )
                    } else if (isSplitVisible) {
                        if (isWideScreen) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Spacer(modifier = Modifier.weight(0.55f))
                                VerticalDivider()
                                Box(
                                    modifier = Modifier
                                        .weight(0.45f)
                                        .fillMaxHeight()
                                ) {
                                    WebConsoleView(
                                        logs = state.filteredLogs,
                                        totalLogsCount = state.logs.size,
                                        activeFilter = state.logFilter,
                                        searchQuery = state.logSearchQuery,
                                        evalCode = jsEvalCode,
                                        onEvalCodeChange = { jsEvalCode = it },
                                        onExecuteEval = executeEval,
                                        onFilterChanged = onLogFilterChanged,
                                        onSearchChanged = onLogSearchChanged,
                                        onClearLogs = onClearLogs
                                    )
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Spacer(modifier = Modifier.weight(0.52f))
                                HorizontalDivider()
                                Box(
                                    modifier = Modifier
                                        .weight(0.48f)
                                        .fillMaxWidth()
                                ) {
                                    WebConsoleView(
                                        logs = state.filteredLogs,
                                        totalLogsCount = state.logs.size,
                                        activeFilter = state.logFilter,
                                        searchQuery = state.logSearchQuery,
                                        evalCode = jsEvalCode,
                                        onEvalCodeChange = { jsEvalCode = it },
                                        onExecuteEval = executeEval,
                                        onFilterChanged = onLogFilterChanged,
                                        onSearchChanged = onLogSearchChanged,
                                        onClearLogs = onClearLogs
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (val dialog = activeJsDialog) {
                is JsDialogState.Alert -> {
                    AlertDialog(
                        onDismissRequest = {
                            dialog.result.confirm()
                            activeJsDialog = null
                        },
                        title = { Text(strings.jsAlertTitle) },
                        text = { Text(dialog.message) },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    dialog.result.confirm()
                                    activeJsDialog = null
                                }
                            ) {
                                Text(strings.ok)
                            }
                        }
                    )
                }

                is JsDialogState.Confirm -> {
                    AlertDialog(
                        onDismissRequest = {
                            dialog.result.cancel()
                            activeJsDialog = null
                        },
                        title = { Text(strings.jsConfirmTitle) },
                        text = { Text(dialog.message) },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    dialog.result.confirm()
                                    activeJsDialog = null
                                }
                            ) {
                                Text(strings.ok)
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    dialog.result.cancel()
                                    activeJsDialog = null
                                }
                            ) {
                                Text(strings.cancel)
                            }
                        }
                    )
                }

                is JsDialogState.Prompt -> {
                    AlertDialog(
                        onDismissRequest = {
                            dialog.result.cancel()
                            activeJsDialog = null
                        },
                        title = { Text(strings.jsPromptTitle) },
                        text = {
                            Column {
                                Text(dialog.message)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = promptInputText,
                                    onValueChange = { promptInputText = it },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    dialog.result.confirm(promptInputText)
                                    promptInputText = ""
                                    activeJsDialog = null
                                }
                            ) {
                                Text(strings.ok)
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    dialog.result.cancel()
                                    promptInputText = ""
                                    activeJsDialog = null
                                }
                            ) {
                                Text(strings.cancel)
                            }
                        }
                    )
                }

                null -> {}
            }
        }
    }
}

@Composable
private fun WebRunnerTopBar(
    payload: WebRunnerPayload?,
    pageTitle: String,
    activeTab: WebRunnerTab,
    viewportMode: ViewportMode,
    errorCount: Int,
    warningCount: Int,
    canGoBack: Boolean,
    loadDurationMs: Double?,
    onGoBack: () -> Unit,
    onActiveTabChanged: (WebRunnerTab) -> Unit,
    onViewportModeChanged: (ViewportMode) -> Unit,
    onReload: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (canGoBack) {
                        IconButton(onClick = onGoBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.upToParent
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (errorCount > 0) MaterialTheme.colorScheme.error else Color(0xFF3FB950))
                    )
                    Spacer(modifier = Modifier.width(8.dp))

                    Column {
                        Text(
                            text = payload?.title ?: "HTML Preview",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val typeName = payload?.analysisResult?.programType?.displayName ?: "HTML Preview"
                        val timingSuffix = loadDurationMs?.let { String.format(Locale.US, " • %.1f ms", it) } ?: ""
                        val subText = if (pageTitle.isNotBlank() && pageTitle != payload?.title) {
                            "$pageTitle • $typeName$timingSuffix"
                        } else {
                            "$typeName$timingSuffix"
                        }
                        Text(
                            text = subText,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onReload) {
                        Icon(Icons.Default.Refresh, contentDescription = strings.refresh)
                    }
                    IconButton(onClick = onOpenInBrowser) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = strings.openInExternalBrowser)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == WebRunnerTab.PREVIEW,
                    onClick = { onActiveTabChanged(WebRunnerTab.PREVIEW) },
                    leadingIcon = { Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.preview, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                )

                FilterChip(
                    selected = activeTab == WebRunnerTab.CONSOLE,
                    onClick = { onActiveTabChanged(WebRunnerTab.CONSOLE) },
                    leadingIcon = { Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(strings.console, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            if (errorCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.error
                                ) {
                                    Text(
                                        text = "$errorCount",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            } else if (warningCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFD29922)
                                ) {
                                    Text(
                                        text = "$warningCount",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                )

                FilterChip(
                    selected = activeTab == WebRunnerTab.SPLIT,
                    onClick = { onActiveTabChanged(WebRunnerTab.SPLIT) },
                    leadingIcon = { Icon(Icons.Default.VerticalSplit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.splitView, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                )

                if (activeTab == WebRunnerTab.PREVIEW) {
                    Spacer(modifier = Modifier.width(8.dp))
                    ViewportMode.entries.forEach { mode ->
                        FilterChip(
                            selected = viewportMode == mode,
                            onClick = { onViewportModeChanged(mode) },
                            label = { Text(mode.displayName, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        }
    }
}

private data class LoadedPayloadSignature(
    val htmlLength: Int,
    val htmlHash: Int,
    val baseUrl: String?,
    val reloadTrigger: Int
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebPreviewContainer(
    viewportMode: ViewportMode,
    state: WebRunnerUiState,
    reloadTrigger: Int,
    onWebViewCreated: (WebView) -> Unit,
    onProgress: (progress: Int, loading: Boolean, durationMs: Double?, canGoBack: Boolean) -> Unit,
    onJsDialog: (JsDialogState) -> Unit,
    onAddLogMessage: (WebConsoleMessage) -> Unit,
    onClearLogs: () -> Unit,
    onPageTitleChanged: (String) -> Unit,
    onActiveTabChanged: (WebRunnerTab) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentPayload by rememberUpdatedState(state.payload)
    val currentOnAddLog by rememberUpdatedState(onAddLogMessage)
    val currentOnClearLogs by rememberUpdatedState(onClearLogs)
    val currentOnTitle by rememberUpdatedState(onPageTitleChanged)
    val currentOnTabSwitch by rememberUpdatedState(onActiveTabChanged)
    val currentOnProgress by rememberUpdatedState(onProgress)
    val currentOnJsDialog by rememberUpdatedState(onJsDialog)

    var lastLoadedSignature by remember { mutableStateOf<LoadedPayloadSignature?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageStartNano by remember { mutableLongStateOf(SystemClock.elapsedRealtimeNanos()) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                removeJavascriptInterface("ECODE_Bridge")
                clearHistory()
                destroy()
            }
            webViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceDim),
        contentAlignment = Alignment.Center
    ) {
        val widthModifier = when (viewportMode) {
            ViewportMode.RESPONSIVE -> Modifier.fillMaxSize()
            ViewportMode.MOBILE -> Modifier
                .widthIn(max = 375.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
            ViewportMode.TABLET -> Modifier
                .widthIn(max = 768.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
        }

        Surface(
            modifier = widthModifier,
            color = Color.White
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            allowFileAccess = false
                            allowContentAccess = true
                            javaScriptCanOpenWindowsAutomatically = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }

                        val bridge = WebConsoleBridge(
                            scope = coroutineScope,
                            onMessage = { currentOnAddLog(it) },
                            onTitleChanged = { currentOnTitle(it) },
                            onTabSwitchRequested = { currentOnTabSwitch(it) },
                            onClearRequested = { currentOnClearLogs() }
                        )
                        addJavascriptInterface(bridge, "ECODE_Bridge")

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                val loading = newProgress < 100
                                val duration = if (!loading) {
                                    (SystemClock.elapsedRealtimeNanos() - pageStartNano) / 1_000_000.0
                                } else {
                                    null
                                }
                                currentOnProgress(newProgress, loading, duration, view?.canGoBack() == true)
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                title?.let { currentOnTitle(it) }
                            }

                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                consoleMessage?.let { msg ->
                                    val level = when (msg.messageLevel()) {
                                        ConsoleMessage.MessageLevel.ERROR -> LogLevel.ERROR
                                        ConsoleMessage.MessageLevel.WARNING -> LogLevel.WARN
                                        ConsoleMessage.MessageLevel.LOG -> LogLevel.LOG
                                        ConsoleMessage.MessageLevel.TIP -> LogLevel.INFO
                                        ConsoleMessage.MessageLevel.DEBUG -> LogLevel.DEBUG
                                        else -> LogLevel.LOG
                                    }
                                    val elapsed = (SystemClock.elapsedRealtimeNanos() - pageStartNano) / 1_000_000.0
                                    currentOnAddLog(
                                        WebConsoleMessage(
                                            level = level,
                                            message = msg.message() ?: "",
                                            source = msg.sourceId()?.substringAfterLast('/')?.takeIf {
                                                it.isNotBlank() && it != "about:blank" && it != WebRunnerContentBuilder.VIRTUAL_HOST
                                            },
                                            lineNumber = msg.lineNumber().takeIf { it > 0 },
                                            timestamp = System.currentTimeMillis(),
                                            elapsedMs = elapsed
                                        )
                                    )
                                }
                                return true
                            }

                            override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                if (message != null && result != null) {
                                    currentOnJsDialog(JsDialogState.Alert(message, result))
                                    return true
                                }
                                return false
                            }

                            override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                if (message != null && result != null) {
                                    currentOnJsDialog(JsDialogState.Confirm(message, result))
                                    return true
                                }
                                return false
                            }

                            override fun onJsPrompt(view: WebView?, url: String?, message: String?, defaultValue: String?, result: JsPromptResult?): Boolean {
                                if (message != null && result != null) {
                                    currentOnJsDialog(JsDialogState.Prompt(message, defaultValue ?: "", result))
                                    return true
                                }
                                return false
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val url = request?.url ?: return null
                                if (url.host.equals(WebRunnerContentBuilder.VIRTUAL_HOST, ignoreCase = true)) {
                                    val payload = currentPayload ?: return null
                                    return resolveVirtualAsset(
                                        url = url,
                                        payload = payload,
                                        onMissing = { missingPath ->
                                            val elapsed = (SystemClock.elapsedRealtimeNanos() - pageStartNano) / 1_000_000.0
                                            currentOnAddLog(
                                                WebConsoleMessage(
                                                    level = LogLevel.ERROR,
                                                    message = "404 Not Found: $missingPath",
                                                    source = missingPath.substringAfterLast('/'),
                                                    timestamp = System.currentTimeMillis(),
                                                    elapsedMs = elapsed
                                                )
                                            )
                                        }
                                    )
                                }
                                return null
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url ?: return false
                                val scheme = url.scheme?.lowercase() ?: ""
                                if (url.host.equals(WebRunnerContentBuilder.VIRTUAL_HOST, ignoreCase = true) ||
                                    scheme == "about" ||
                                    scheme == "data" ||
                                    scheme == "blob"
                                ) {
                                    return false
                                }
                                if ((scheme == "https" || scheme == "http") && request.isForMainFrame && request.hasGesture()) {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, url).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {}
                                    return true
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                pageStartNano = SystemClock.elapsedRealtimeNanos()
                                currentOnProgress(10, true, null, view?.canGoBack() == true)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                val duration = (SystemClock.elapsedRealtimeNanos() - pageStartNano) / 1_000_000.0
                                currentOnProgress(100, false, duration, view?.canGoBack() == true)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - pageStartNano) / 1_000_000.0
                                val desc = error?.description?.toString() ?: "Unknown network error"
                                val code = error?.errorCode ?: -1
                                val reqUrl = request?.url?.toString() ?: ""
                                currentOnAddLog(
                                    WebConsoleMessage(
                                        level = LogLevel.ERROR,
                                        message = "Resource error ($code): $desc - $reqUrl",
                                        source = reqUrl.substringAfterLast('/').takeIf { it.isNotBlank() },
                                        timestamp = System.currentTimeMillis(),
                                        elapsedMs = elapsed
                                    )
                                )
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: WebResourceResponse?
                            ) {
                                val status = errorResponse?.statusCode ?: return
                                if (status >= 400) {
                                    val elapsed = (SystemClock.elapsedRealtimeNanos() - pageStartNano) / 1_000_000.0
                                    val reqUrl = request?.url?.toString() ?: ""
                                    currentOnAddLog(
                                        WebConsoleMessage(
                                            level = LogLevel.ERROR,
                                            message = "HTTP $status ${errorResponse.reasonPhrase ?: ""} - $reqUrl".trim(),
                                            source = reqUrl.substringAfterLast('/').takeIf { it.isNotBlank() },
                                            timestamp = System.currentTimeMillis(),
                                            elapsedMs = elapsed
                                        )
                                    )
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - pageStartNano) / 1_000_000.0
                                currentOnAddLog(
                                    WebConsoleMessage(
                                        level = LogLevel.ERROR,
                                        message = "WebView renderer process terminated (${if (detail?.didCrash() == true) "crash" else "system kill"}). Tap Reload to recover.",
                                        timestamp = System.currentTimeMillis(),
                                        elapsedMs = elapsed
                                    )
                                )
                                return true
                            }
                        }

                        webViewRef = this
                        onWebViewCreated(this)
                    }
                },
                update = { webView ->
                    val payload = state.payload
                    if (payload != null) {
                        val sig = LoadedPayloadSignature(
                            htmlLength = payload.htmlToLoad.length,
                            htmlHash = payload.htmlToLoad.hashCode(),
                            baseUrl = payload.baseUrl,
                            reloadTrigger = reloadTrigger
                        )
                        if (sig != lastLoadedSignature) {
                            lastLoadedSignature = sig
                            pageStartNano = SystemClock.elapsedRealtimeNanos()
                            webView.loadDataWithBaseURL(
                                payload.baseUrl,
                                payload.htmlToLoad,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun resolveVirtualAsset(
    url: Uri,
    payload: WebRunnerPayload,
    onMissing: (String) -> Unit
): WebResourceResponse {
    val rawPath = (url.path ?: "").trimStart('/')
    if (rawPath.isEmpty()) {
        val bytes = payload.htmlToLoad.toByteArray(Charsets.UTF_8)
        return WebResourceResponse("text/html", "UTF-8", ByteArrayInputStream(bytes))
    }

    val normalizedRel = normalizeRelativeAssetPath(rawPath)
    val fileNameOnly = normalizedRel.substringAfterLast('/').lowercase(Locale.ROOT)
    val lowerRel = normalizedRel.lowercase(Locale.ROOT)

    val inMemoryContent = payload.openAssetFiles[lowerRel] ?: payload.openAssetFiles[fileNameOnly]
    if (inMemoryContent != null) {
        val finalContent = if (fileNameOnly.endsWith(".html") || fileNameOnly.endsWith(".htm")) {
            WebRunnerContentBuilder.injectBridgeIntoHtml(inMemoryContent)
        } else {
            inMemoryContent
        }
        val mime = guessMimeType(normalizedRel)
        return WebResourceResponse(mime, "UTF-8", ByteArrayInputStream(finalContent.toByteArray(Charsets.UTF_8)))
    }

    val rootDir = payload.workspaceRootPath?.let { File(it) } ?: payload.baseDirPath?.let { File(it) }
    if (rootDir != null && rootDir.exists()) {
        try {
            val rootCanon = rootDir.canonicalPath
            val candidate = File(rootDir, normalizedRel)
            val candidateCanon = candidate.canonicalPath
            val isInsideRoot = candidateCanon == rootCanon || candidateCanon.startsWith("$rootCanon${File.separator}")
            if (isInsideRoot && candidate.exists() && candidate.isFile) {
                val mime = guessMimeType(candidate.name)
                if (mime == "text/html") {
                    val html = WebRunnerContentBuilder.injectBridgeIntoHtml(candidate.readText(Charsets.UTF_8))
                    return WebResourceResponse(mime, "UTF-8", ByteArrayInputStream(html.toByteArray(Charsets.UTF_8)))
                }
                return WebResourceResponse(mime, null, FileInputStream(candidate))
            }
        } catch (_: Exception) {}
    }

    onMissing(normalizedRel)
    return WebResourceResponse(
        "text/plain",
        "UTF-8",
        404,
        "Not Found",
        emptyMap(),
        ByteArrayInputStream(ByteArray(0))
    )
}

private fun normalizeRelativeAssetPath(rawPath: String): String {
    val segments = mutableListOf<String>()
    for (part in rawPath.split('/')) {
        when (part) {
            "", "." -> {}
            ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
            else -> segments.add(part)
        }
    }
    return segments.joinToString("/")
}

private fun guessMimeType(fileName: String): String {
    return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "mjs", "cjs" -> "application/javascript"
        "json" -> "application/json"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "ico" -> "image/x-icon"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        "xml" -> "application/xml"
        "txt" -> "text/plain"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        else -> "application/octet-stream"
    }
}

private fun buildReplEvalScript(code: String): String {
    val escaped = JSONObject.quote(code)
    return """
        (function() {
            var t0 = (typeof performance !== 'undefined' && performance.now) ? performance.now() : 0;
            try {
                var res = (0, eval)($escaped);
                var dt = ((typeof performance !== 'undefined' && performance.now) ? performance.now() : 0) - t0;
                var formatted = (typeof window.__ecode_serialize__ === 'function')
                    ? window.__ecode_serialize__(res)
                    : (res === undefined ? 'undefined' : String(res));
                return JSON.stringify({ ok: true, val: formatted, ms: dt, epoch: Date.now() });
            } catch (e) {
                var dtErr = ((typeof performance !== 'undefined' && performance.now) ? performance.now() : 0) - t0;
                var msg = (e && e.name) ? (e.name + ': ' + e.message) : String(e);
                return JSON.stringify({
                    ok: false,
                    val: msg,
                    stack: (e && e.stack) ? String(e.stack) : '',
                    ms: dtErr,
                    epoch: Date.now()
                });
            }
        })();
    """.trimIndent()
}

private fun parseReplEvalResult(rawJson: String?): WebConsoleMessage {
    val fallbackNow = System.currentTimeMillis()
    if (rawJson.isNullOrBlank() || rawJson == "null") {
        return WebConsoleMessage(
            level = LogLevel.RESULT,
            message = "< undefined",
            timestamp = fallbackNow
        )
    }
    return try {
        val unquoted = if (rawJson.startsWith("\"") && rawJson.endsWith("\"")) {
            JSONObject("{\"s\":$rawJson}").getString("s")
        } else {
            rawJson
        }
        val obj = JSONObject(unquoted)
        val ok = obj.optBoolean("ok", true)
        val value = obj.optString("val", "undefined")
        val stack = obj.optString("stack", "").takeIf { it.isNotBlank() }
        val ms = if (obj.has("ms")) obj.optDouble("ms", -1.0).takeIf { it >= 0.0 } else null
        val epoch = obj.optLong("epoch", fallbackNow)
        WebConsoleMessage(
            level = if (ok) LogLevel.RESULT else LogLevel.ERROR,
            message = if (ok) "< $value" else value,
            stack = stack,
            timestamp = epoch,
            elapsedMs = ms
        )
    } catch (_: Exception) {
        WebConsoleMessage(
            level = LogLevel.RESULT,
            message = "< $rawJson",
            timestamp = fallbackNow
        )
    }
}

@Composable
private fun WebConsoleView(
    logs: List<WebConsoleMessage>,
    totalLogsCount: Int,
    activeFilter: LogLevel?,
    searchQuery: String,
    evalCode: String,
    onEvalCodeChange: (String) -> Unit,
    onExecuteEval: (String) -> Unit,
    onFilterChanged: (LogLevel?) -> Unit,
    onSearchChanged: (String) -> Unit,
    onClearLogs: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val dateFormat = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 1.dp
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChanged,
                        placeholder = { Text(strings.filterConsolePlaceholder, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChanged("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = strings.clear, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(onClick = onClearLogs) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.clearConsole, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = activeFilter == null,
                        onClick = { onFilterChanged(null) },
                        label = { Text("${strings.allLabel} ($totalLogsCount)", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = activeFilter == LogLevel.LOG,
                        onClick = { onFilterChanged(if (activeFilter == LogLevel.LOG) null else LogLevel.LOG) },
                        label = { Text(strings.logLabel, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = activeFilter == LogLevel.INFO,
                        onClick = { onFilterChanged(if (activeFilter == LogLevel.INFO) null else LogLevel.INFO) },
                        label = { Text(strings.infoLabel, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = activeFilter == LogLevel.WARN,
                        onClick = { onFilterChanged(if (activeFilter == LogLevel.WARN) null else LogLevel.WARN) },
                        label = { Text(strings.warnLabel, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = activeFilter == LogLevel.ERROR,
                        onClick = { onFilterChanged(if (activeFilter == LogLevel.ERROR) null else LogLevel.ERROR) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        label = { Text(strings.errorsLabel, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.consoleIsEmpty,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                    Text(
                        text = strings.consoleEmptySub,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }
        } else {
            SelectionContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    items(logs, key = { it.id }) { msg ->
                        ConsoleLogRow(
                            msg = msg,
                            dateFormat = dateFormat,
                            onCopy = {
                                val textToCopy = buildString {
                                    append(msg.message)
                                    if (msg.source != null || msg.lineNumber != null) {
                                        append(" (")
                                        if (msg.source != null) append(msg.source)
                                        if (msg.lineNumber != null) {
                                            append(":${msg.lineNumber}")
                                            if (msg.columnNumber != null) append(":${msg.columnNumber}")
                                        }
                                        append(")")
                                    }
                                    if (msg.stack != null) {
                                        append('\n')
                                        append(msg.stack)
                                    }
                                }
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Console Log", textToCopy))
                            }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                            thickness = 0.5.dp
                        )
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ">",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp)
                )

                OutlinedTextField(
                    value = evalCode,
                    onValueChange = onEvalCodeChange,
                    placeholder = { Text(strings.jsEvalPlaceholder, fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onExecuteEval(evalCode) }),
                    modifier = Modifier.weight(1f),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = { onExecuteEval(evalCode) },
                    enabled = evalCode.isNotBlank()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.executeJs,
                        tint = if (evalCode.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsoleLogRow(
    msg: WebConsoleMessage,
    dateFormat: SimpleDateFormat,
    onCopy: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }

    val (icon, tint, bgColor) = when (msg.level) {
        LogLevel.ERROR -> Triple(
            Icons.Default.Error,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
        )
        LogLevel.WARN -> Triple(
            Icons.Default.Warning,
            Color(0xFFD29922),
            Color(0xFFD29922).copy(alpha = 0.1f)
        )
        LogLevel.INFO -> Triple(
            Icons.Default.Info,
            Color(0xFF58A6FF),
            Color.Transparent
        )
        LogLevel.DEBUG -> Triple(
            Icons.Default.PlayArrow,
            MaterialTheme.colorScheme.primary,
            Color.Transparent
        )
        LogLevel.RESULT -> Triple(
            Icons.AutoMirrored.Filled.Send,
            Color(0xFF3FB950),
            Color(0xFF3FB950).copy(alpha = 0.08f)
        )
        LogLevel.LOG -> Triple(
            Icons.Default.Terminal,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Color.Transparent
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .clickable { isExpanded = !isExpanded }
            .padding(start = 6.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(15.dp)
                .padding(top = 2.dp)
        )

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (msg.source != null || msg.lineNumber != null) {
                    val location = buildString {
                        if (msg.source != null) append(msg.source)
                        if (msg.lineNumber != null) {
                            if (msg.source != null) append(':') else append("line ")
                            append(msg.lineNumber)
                            if (msg.columnNumber != null) append(":${msg.columnNumber}")
                        }
                    }
                    Text(
                        text = location,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (msg.elapsedMs != null) {
                        Text(
                            text = String.format(Locale.US, "+%.2fms", msg.elapsedMs),
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
                        )
                    }
                    Text(
                        text = dateFormat.format(Date(msg.timestamp)),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = msg.message,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = if (msg.level == LogLevel.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = if (isExpanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis
            )

            if (isExpanded && msg.stack != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = msg.stack,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                )
            }
        }

        if (isExpanded || msg.level == LogLevel.ERROR) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy log",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private fun openInExternalBrowser(context: Context, payload: WebRunnerPayload) {
    try {
        val standaloneHtml = WebRunnerContentBuilder.buildStandaloneExportHtml(payload)
        val tempDir = File(context.cacheDir, "web_preview").apply { mkdirs() }
        val tempFile = File(tempDir, "preview.html")
        FileOutputStream(tempFile).use { it.write(standaloneHtml.toByteArray(Charsets.UTF_8)) }

        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/html")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Open in Browser"))
    } catch (_: Exception) {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, WebRunnerContentBuilder.buildStandaloneExportHtml(payload))
                type = "text/html"
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Web Preview"))
        } catch (_: Exception) {}
    }
}
