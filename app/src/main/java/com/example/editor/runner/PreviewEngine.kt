package com.example.editor.runner

/**
 * Program types supported by the preview eligibility detector.
 * Only HTML documents support live visual preview.
 */
enum class ProgramType(val displayName: String, val isVisualCapable: Boolean) {
    HTML_DOCUMENT("HTML Preview", true),
    UNSUPPORTED("Preview Unavailable", false)
}

/**
 * Renderer types used by the HTML preview engine.
 */
enum class PreviewRendererType {
    WEB_RENDERER,
    UNSUPPORTED
}

/**
 * Result of analyzing whether a source file supports live HTML preview.
 */
data class ProgramAnalysisResult(
    val programType: ProgramType,
    val rendererType: PreviewRendererType,
    val explanationEn: String,
    val explanationAr: String
)

/**
 * Automatically determines whether the active file/language supports live HTML preview.
 * Non-HTML languages (Kotlin, Python, JS, CSS, C, C++, JSON, etc.) are explicitly excluded.
 */
object ProgramTypeDetector {

    fun isHtmlPreviewable(fileName: String, languageId: String? = null): Boolean {
        if (languageId != null) {
            return languageId.equals("html", ignoreCase = true)
        }
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext == "html" || ext == "htm"
    }

    fun analyze(
        fileName: String,
        languageId: String? = null,
        @Suppress("UNUSED_PARAMETER") content: String = ""
    ): ProgramAnalysisResult {
        return if (isHtmlPreviewable(fileName, languageId)) {
            ProgramAnalysisResult(
                programType = ProgramType.HTML_DOCUMENT,
                rendererType = PreviewRendererType.WEB_RENDERER,
                explanationEn = "Live HTML document rendered in WebView.",
                explanationAr = "معاينة مستند HTML التفاعلي في محرك الويب."
            )
        } else {
            ProgramAnalysisResult(
                programType = ProgramType.UNSUPPORTED,
                rendererType = PreviewRendererType.UNSUPPORTED,
                explanationEn = "Preview is available only for HTML documents.",
                explanationAr = "المعاينة متوفرة لملفات HTML فقط."
            )
        }
    }
}
