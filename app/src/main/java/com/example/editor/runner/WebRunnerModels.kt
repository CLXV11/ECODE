package com.example.editor.runner

import java.util.UUID

/**
 * Log severity levels supported by the HTML Preview Console.
 */
enum class LogLevel {
    LOG,
    INFO,
    WARN,
    ERROR,
    DEBUG,
    RESULT
}

/**
 * Supported file types for the preview runner (HTML only).
 */
enum class WebFileType(val displayName: String) {
    HTML("HTML Preview"),
    UNKNOWN("Unsupported")
}

/**
 * Represents a single log, warning, network error, or exception captured from the WebView.
 * Includes millisecond-accurate wall-clock timestamp and monotonic elapsed time from page load.
 */
data class WebConsoleMessage(
    val id: String = UUID.randomUUID().toString(),
    val level: LogLevel,
    val message: String,
    val source: String? = null,
    val lineNumber: Int? = null,
    val columnNumber: Int? = null,
    val stack: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val elapsedMs: Double? = null
)

/**
 * Encapsulates the assembled HTML payload and local workspace resolution metadata.
 */
data class WebRunnerPayload(
    val title: String,
    val fileType: WebFileType,
    val htmlToLoad: String,
    val baseUrl: String?,
    val originalFilePath: String? = null,
    val baseDirPath: String? = null,
    val workspaceRootPath: String? = null,
    val openAssetFiles: Map<String, String> = emptyMap(),
    val analysisResult: ProgramAnalysisResult = ProgramAnalysisResult(
        programType = ProgramType.HTML_DOCUMENT,
        rendererType = PreviewRendererType.WEB_RENDERER,
        explanationEn = "Live HTML document rendered in WebView.",
        explanationAr = "معاينة مستند HTML التفاعلي في محرك الويب."
    )
)

/**
 * Tabs available in the HTML Preview dialog.
 */
enum class WebRunnerTab {
    PREVIEW,
    CONSOLE,
    SPLIT
}

/**
 * Viewport simulation modes.
 */
enum class ViewportMode(val displayName: String, val widthDp: Int?) {
    RESPONSIVE("Responsive", null),
    MOBILE("Mobile (375px)", 375),
    TABLET("Tablet (768px)", 768)
}

/**
 * State of the HTML Preview screen/dialog.
 */
data class WebRunnerUiState(
    val isVisible: Boolean = false,
    val payload: WebRunnerPayload? = null,
    val logs: List<WebConsoleMessage> = emptyList(),
    val activeTab: WebRunnerTab = WebRunnerTab.PREVIEW,
    val viewportMode: ViewportMode = ViewportMode.RESPONSIVE,
    val isLoading: Boolean = false,
    val loadProgress: Int = 0,
    val pageTitle: String = "",
    val jsEvalInput: String = "",
    val logFilter: LogLevel? = null,
    val logSearchQuery: String = ""
) {
    val errorCount: Int get() = logs.count { it.level == LogLevel.ERROR }
    val warningCount: Int get() = logs.count { it.level == LogLevel.WARN }

    val filteredLogs: List<WebConsoleMessage>
        get() {
            var result = logs
            if (logFilter != null) {
                result = result.filter { it.level == logFilter }
            }
            if (logSearchQuery.isNotBlank()) {
                val q = logSearchQuery.trim().lowercase()
                result = result.filter { msg ->
                    msg.message.lowercase().contains(q) ||
                        (msg.source?.lowercase()?.contains(q) == true) ||
                        (msg.stack?.lowercase()?.contains(q) == true)
                }
            }
            return result
        }
}
