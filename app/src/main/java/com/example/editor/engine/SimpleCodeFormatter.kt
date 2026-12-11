package com.example.editor.engine

import com.example.editor.syntax.LanguageDefinition
import org.json.JSONArray
import org.json.JSONObject

/**
 * Safe, non-destructive code formatting utilities.
 */
object SimpleCodeFormatter {

    private val BRACE_LANGUAGES = setOf(
        "kotlin", "java", "javascript", "typescript", "jsx", "tsx",
        "c", "cpp", "csharp", "go", "rust", "swift", "dart", "php",
        "css", "scss", "less", "scala", "groovy", "zig", "solidity",
        "objectivec", "objectivecpp", "gradle", "d"
    )

    /**
     * Dispatches formatting according to the active language profile.
     */
    fun formatCode(
        text: String,
        language: LanguageDefinition,
        indentSpaces: Int = 4,
        useSpaces: Boolean = true
    ): String? {
        if (text.isBlank()) return text
        if (language.isJson) {
            return formatJson(text, indentSpaces)
        }
        if (language.id in BRACE_LANGUAGES) {
            return formatBraceIndentation(text, indentSpaces, useSpaces)
        }
        return formatCleanWhitespace(text)
    }

    /**
     * Formats JSON content if valid; returns null if malformed.
     */
    fun formatJson(jsonStr: String, indentSpaces: Int = 4): String? {
        val trimmed = jsonStr.trim()
        return try {
            if (trimmed.startsWith("{")) {
                JSONObject(trimmed).toString(indentSpaces)
            } else if (trimmed.startsWith("[")) {
                JSONArray(trimmed).toString(indentSpaces)
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Normalizes indentation for brace-delimited languages while respecting strings and comments.
     */
    fun formatBraceIndentation(
        text: String,
        indentSpaces: Int = 4,
        useSpaces: Boolean = true
    ): String {
        val indentUnit = if (useSpaces) " ".repeat(indentSpaces.coerceIn(1, 8)) else "\t"
        val normalized = text.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split("\n")
        val result = ArrayList<String>(lines.size)
        var depth = 0
        var inBlockComment = false

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                result.add("")
                continue
            }

            // Count leading closing braces before calculating line indent
            var leadingClosers = 0
            for (ch in trimmed) {
                if (ch == '}' || ch == ']') leadingClosers++ else break
            }
            val effectiveDepth = (depth - leadingClosers).coerceAtLeast(0)
            result.add(indentUnit.repeat(effectiveDepth) + trimmed)

            // Update brace depth outside strings and comments
            var i = 0
            var inSingleQuote = false
            var inDoubleQuote = false
            var escaped = false
            while (i < trimmed.length) {
                val c = trimmed[i]
                if (inBlockComment) {
                    if (c == '*' && i + 1 < trimmed.length && trimmed[i + 1] == '/') {
                        inBlockComment = false
                        i += 2
                        continue
                    }
                    i++
                    continue
                }
                if (inSingleQuote) {
                    if (c == '\\') {
                        escaped = !escaped
                    } else if (c == '\'' && !escaped) {
                        inSingleQuote = false
                    } else {
                        escaped = false
                    }
                    i++
                    continue
                }
                if (inDoubleQuote) {
                    if (c == '\\') {
                        escaped = !escaped
                    } else if (c == '"' && !escaped) {
                        inDoubleQuote = false
                    } else {
                        escaped = false
                    }
                    i++
                    continue
                }
                if (c == '/' && i + 1 < trimmed.length) {
                    if (trimmed[i + 1] == '/') break
                    if (trimmed[i + 1] == '*') {
                        inBlockComment = true
                        i += 2
                        continue
                    }
                }
                when (c) {
                    '\'' -> inSingleQuote = true
                    '"' -> inDoubleQuote = true
                    '{' -> depth++
                    '}' -> depth = (depth - 1).coerceAtLeast(0)
                }
                i++
            }
        }

        return result.joinToString("\n")
    }

    /**
     * Cleans trailing whitespace and normalizes line endings without altering indentation.
     */
    fun formatCleanWhitespace(text: String): String {
        return text.replace("\r\n", "\n").replace("\r", "\n")
            .lines().joinToString("\n") { it.trimEnd() }
    }
}
