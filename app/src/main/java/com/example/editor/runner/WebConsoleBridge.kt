package com.example.editor.runner

import android.webkit.JavascriptInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * JavaScript interface bridge exposed to WebView via window.ECODE_Bridge.
 * Captures console output, runtime exceptions, unhandled rejections, resource/network
 * failures with exact JS-side millisecond timestamps, and forwards them to Main thread.
 */
class WebConsoleBridge(
    private val scope: CoroutineScope,
    private val onMessage: (WebConsoleMessage) -> Unit,
    private val onTitleChanged: ((String) -> Unit)? = null,
    private val onTabSwitchRequested: ((WebRunnerTab) -> Unit)? = null,
    private val onClearRequested: (() -> Unit)? = null
) {
    @JavascriptInterface
    fun switchTab(tabName: String) {
        val tab = when (tabName.uppercase()) {
            "CONSOLE" -> WebRunnerTab.CONSOLE
            "PREVIEW" -> WebRunnerTab.PREVIEW
            "SPLIT" -> WebRunnerTab.SPLIT
            else -> WebRunnerTab.CONSOLE
        }
        scope.launch(Dispatchers.Main) {
            onTabSwitchRequested?.invoke(tab)
        }
    }

    @JavascriptInterface
    fun clearConsole() {
        scope.launch(Dispatchers.Main) {
            onClearRequested?.invoke()
        }
    }

    @JavascriptInterface
    fun postMessage(
        levelStr: String,
        messageStr: String,
        sourceStr: String?,
        line: Int,
        col: Int,
        stack: String?,
        epochMs: Long,
        perfMs: Double
    ) {
        val level = try {
            LogLevel.valueOf(levelStr.uppercase())
        } catch (_: Exception) {
            LogLevel.LOG
        }

        val capturedTimestamp = if (epochMs > 0L) epochMs else System.currentTimeMillis()
        val capturedElapsed = if (perfMs >= 0.0 && !perfMs.isNaN() && !perfMs.isInfinite()) perfMs else null

        val msg = WebConsoleMessage(
            level = level,
            message = messageStr,
            source = sourceStr?.takeIf { it.isNotBlank() },
            lineNumber = line.takeIf { it > 0 },
            columnNumber = col.takeIf { it > 0 },
            stack = stack?.takeIf { it.isNotBlank() },
            timestamp = capturedTimestamp,
            elapsedMs = capturedElapsed
        )

        scope.launch(Dispatchers.Main) {
            onMessage(msg)
        }
    }

    @JavascriptInterface
    fun onTitle(title: String) {
        scope.launch(Dispatchers.Main) {
            onTitleChanged?.invoke(title)
        }
    }
}
