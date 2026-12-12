package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.editor.engine.AutoIndent
import com.example.editor.engine.BracketHelper
import com.example.editor.engine.EditorState
import com.example.editor.engine.SearchEngine
import com.example.editor.engine.SimpleCodeFormatter
import com.example.editor.io.EncodingDetector
import com.example.editor.syntax.LanguageDefinition
import com.example.editor.syntax.LanguageRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorEngineTest {

    @Test
    fun testLanguageDetectionByExtension() {
        assertEquals("python", LanguageRegistry.detectLanguage("test.py").id)
        assertEquals("javascript", LanguageRegistry.detectLanguage("app.js").id)
        assertEquals("kotlin", LanguageRegistry.detectLanguage("MainActivity.kt").id)
        assertEquals("rust", LanguageRegistry.detectLanguage("main.rs").id)
        assertEquals("csharp", LanguageRegistry.detectLanguage("Program.cs").id)
        assertEquals("html", LanguageRegistry.detectLanguage("index.html").id)
        assertEquals("json", LanguageRegistry.detectLanguage("data.json").id)
        assertEquals("markdown", LanguageRegistry.detectLanguage("README.md").id)
        assertEquals("sql", LanguageRegistry.detectLanguage("queries.sql").id)
        assertEquals("clojure", LanguageRegistry.detectLanguage("core.clj").id)
        assertEquals("zig", LanguageRegistry.detectLanguage("main.zig").id)
        assertEquals("nim", LanguageRegistry.detectLanguage("app.nim").id)
        assertEquals("crystal", LanguageRegistry.detectLanguage("server.cr").id)
        assertEquals("solidity", LanguageRegistry.detectLanguage("Token.sol").id)
        assertEquals("fsharp", LanguageRegistry.detectLanguage("Program.fs").id)
        assertEquals("ocaml", LanguageRegistry.detectLanguage("main.ml").id)
        assertEquals("fortran", LanguageRegistry.detectLanguage("calc.f90").id)
        assertEquals("cobol", LanguageRegistry.detectLanguage("payroll.cbl").id)
        assertEquals("d", LanguageRegistry.detectLanguage("app.d").id)
        assertEquals("ballerina", LanguageRegistry.detectLanguage("service.bal").id)
    }

    @Test
    fun testLanguageDetectionByShebang() {
        val pythonShebang = "#!/usr/bin/env python3\nprint('hello')"
        assertEquals("python", LanguageRegistry.detectLanguage("script", pythonShebang).id)

        val nodeShebang = "#!/usr/bin/env node\nconsole.log('hi')"
        assertEquals("javascript", LanguageRegistry.detectLanguage("runner", nodeShebang).id)

        val bashShebang = "#!/bin/bash\necho test"
        assertEquals("shell", LanguageRegistry.detectLanguage("build", bashShebang).id)
    }

    @Test
    fun testSearchEngine() {
        val sample = "val apple = 1\nval banana = 2\nval applePie = 3"

        // Plain search
        val matches = SearchEngine.findMatches(sample, "apple", matchCase = true, wholeWord = false, useRegex = false)
        assertEquals(2, matches.size)

        // Whole word search
        val wholeWordMatches = SearchEngine.findMatches(sample, "apple", matchCase = true, wholeWord = true, useRegex = false)
        assertEquals(1, wholeWordMatches.size)
        assertEquals(sample.indexOf("val apple").plus(4), wholeWordMatches[0].range.first)

        // Regex search
        val regexMatches = SearchEngine.findMatches(sample, "val \\w+ =", matchCase = false, wholeWord = false, useRegex = true)
        assertEquals(3, regexMatches.size)

        // Replace all
        val (replaced, count) = SearchEngine.replaceAll(sample, "val", "def", matchCase = true, wholeWord = false, useRegex = false)
        assertEquals(3, count)
        assertTrue(replaced.startsWith("def apple"))
    }

    @Test
    fun testAutoIndent() {
        val code = "def my_func():\n"
        val indent = AutoIndent.calculateEnterIndent(code, code.length, tabSize = 4, useSpaces = true, supportsColonIndent = true)
        assertEquals("    ", indent)

        val indentedLines = AutoIndent.indentLines("hello\nworld", 0, 11, tabSize = 4, useSpaces = true)
        assertEquals("    hello\n    world", indentedLines.first)

        val dedentedLines = AutoIndent.dedentLines("    hello\n    world", 0, 19, tabSize = 4, useSpaces = true)
        assertEquals("hello\nworld", dedentedLines.first)
    }

    @Test
    fun testBracketHelper() {
        // Auto-close opening bracket
        val initial = TextFieldValue("abc", TextRange(3))
        val processed = BracketHelper.processCharInsertion(initial, '(', autoCloseEnabled = true)
        assertNotNull(processed)
        assertEquals("abc()", processed?.text)
        assertEquals(4, processed?.selection?.start)

        // Step-over closing bracket
        val atParen = TextFieldValue("abc)", TextRange(3))
        val stepped = BracketHelper.processCharInsertion(atParen, ')', autoCloseEnabled = true)
        assertNotNull(stepped)
        assertEquals("abc)", stepped?.text)
        assertEquals(4, stepped?.selection?.start)

        // Backspace between pairs
        val between = TextFieldValue("abc()", TextRange(4))
        val backspaced = BracketHelper.processBackspace(between)
        assertNotNull(backspaced)
        assertEquals("abc", backspaced?.text)
    }

    @Test
    fun testEditorStateUndoRedo() {
        val state = EditorState()
        state.reset("version 1")

        state.recordChange(TextFieldValue("version 2", TextRange(9)))
        assertTrue(state.canUndo)
        assertFalse(state.canRedo)

        val undone = state.undo()
        assertNotNull(undone)
        assertEquals("version 1", undone?.text)
        assertTrue(state.canRedo)

        val redone = state.redo()
        assertNotNull(redone)
        assertEquals("version 2", redone?.text)
    }

    @Test
    fun testEncodingDetector() {
        // UTF-8 BOM
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(), 'H'.code.toByte(), 'i'.code.toByte())
        val detectedBom = EncodingDetector.detect(utf8Bom)
        assertTrue(detectedBom.hasBom)
        assertEquals("UTF-8 BOM", detectedBom.name)
        assertEquals("Hi", EncodingDetector.decode(utf8Bom, detectedBom))

        // Standard UTF-8
        val utf8 = "Hello, ECODE!".toByteArray(Charsets.UTF_8)
        val detectedUtf8 = EncodingDetector.detect(utf8)
        assertFalse(detectedUtf8.hasBom)
        assertEquals("Hello, ECODE!", EncodingDetector.decode(utf8, detectedUtf8))
    }

    @Test
    fun testWebRunnerDetectionAndPayload() {
        val builder = com.example.editor.runner.WebRunnerContentBuilder
        assertTrue(builder.isWebRunnable("index.html"))
        assertTrue(builder.isWebRunnable("page.htm"))
        assertTrue(builder.isWebRunnable("untitled.txt", "html"))
        assertFalse(builder.isWebRunnable("main.py"))
        assertFalse(builder.isWebRunnable("Main.kt"))
        assertFalse(builder.isWebRunnable("style.css"))
        assertFalse(builder.isWebRunnable("script.js"))
        assertFalse(builder.isWebRunnable("data.json"))
        assertFalse(builder.isWebRunnable("main.rs"))
        assertFalse(builder.isWebRunnable("index.html", "kotlin"))
        assertFalse(builder.isWebRunnable("index.html", "python"))

        val htmlPayload = builder.buildPayload(
            title = "index.html",
            rawContent = "<!DOCTYPE html><html lang=\"en\"><head><title>Test</title></head><body><h1>Hello</h1></body></html>",
            fileType = com.example.editor.runner.WebFileType.HTML,
            fileDir = null,
            workspaceRoot = null,
            openTabs = emptyList()
        )
        assertEquals("${builder.VIRTUAL_BASE_ORIGIN}/", htmlPayload.baseUrl)
        assertTrue(htmlPayload.htmlToLoad.contains("ECODE_Bridge"))
        assertTrue(htmlPayload.htmlToLoad.contains("performance.now()"))
        assertTrue(htmlPayload.htmlToLoad.contains("Date.now()"))
        assertTrue(htmlPayload.htmlToLoad.contains("<h1>Hello</h1>"))

        val fragmentPayload = builder.buildPayload(
            title = "snippet.html",
            rawContent = "<div class=\"card\">Snippet</div>",
            fileType = com.example.editor.runner.WebFileType.HTML,
            fileDir = null,
            workspaceRoot = null,
            openTabs = emptyList()
        )
        assertTrue(fragmentPayload.htmlToLoad.contains("<!DOCTYPE html>"))
        assertTrue(fragmentPayload.htmlToLoad.contains("ECODE_Bridge"))
        assertTrue(fragmentPayload.htmlToLoad.contains("<div class=\"card\">Snippet</div>"))
    }

    @Test
    fun testRealtimeContentLanguageDetection() {
        assertEquals("plaintext", LanguageRegistry.detectLanguage("notes.txt", "").id)
        assertTrue(LanguageRegistry.shouldAutoDetectFromContent("notes.txt"))
        assertTrue(LanguageRegistry.shouldAutoDetectFromContent("untitled"))
        assertFalse(LanguageRegistry.shouldAutoDetectFromContent("Main.kt"))
        assertFalse(LanguageRegistry.shouldAutoDetectFromContent("app.py"))

        assertEquals("html", LanguageRegistry.detectLanguageFromContent("<!DOCTYPE html><html><body>Hi</body></html>")?.id)
        assertEquals("html", LanguageRegistry.detectLanguageFromContent("<div class=\"box\"><p>Text</p></div>")?.id)
        assertEquals("python", LanguageRegistry.detectLanguageFromContent("def greet(name):\n    print(name)\n")?.id)
        assertEquals("kotlin", LanguageRegistry.detectLanguageFromContent("fun main() {\n    println(\"Hello\")\n}")?.id)
        assertEquals("javascript", LanguageRegistry.detectLanguageFromContent("const sum = (a, b) => a + b;\nconsole.log(sum(1, 2));")?.id)
        assertEquals("typescript", LanguageRegistry.detectLanguageFromContent("interface User { id: number; name: string }\nconst u: User = { id: 1, name: 'A' };")?.id)
        assertEquals("css", LanguageRegistry.detectLanguageFromContent("body {\n  display: flex;\n  color: #222;\n}")?.id)
        assertEquals("json", LanguageRegistry.detectLanguageFromContent("{\n  \"name\": \"ecode\",\n  \"version\": 1\n}")?.id)
        assertEquals("sql", LanguageRegistry.detectLanguageFromContent("SELECT id, name FROM users WHERE active = 1;")?.id)
        assertEquals("cpp", LanguageRegistry.detectLanguageFromContent("#include <iostream>\nint main() { std::cout << 1; }")?.id)
        assertEquals("rust", LanguageRegistry.detectLanguageFromContent("fn main() {\n    println!(\"hi\");\n}")?.id)
        assertEquals(null, LanguageRegistry.detectLanguageFromContent("Just a plain English note about tomorrow."))
    }

    @Test
    fun testSimpleCodeFormatter_braceAndWhitespace() {
        val rawKotlin = "fun greet() {\nval msg = \"}\"\nif (true) {\nprintln(msg)\n}\n}"
        val formattedKotlin = SimpleCodeFormatter.formatCode(rawKotlin, LanguageRegistry.KOTLIN, indentSpaces = 4, useSpaces = true)
        assertEquals(
            "fun greet() {\n    val msg = \"}\"\n    if (true) {\n        println(msg)\n    }\n}",
            formattedKotlin
        )

        val rawPython = "def f():   \r\n    return 1  \r\n"
        val formattedPython = SimpleCodeFormatter.formatCode(rawPython, LanguageRegistry.PYTHON, indentSpaces = 4, useSpaces = true)
        assertEquals("def f():\n    return 1\n", formattedPython)
    }

    @Test
    fun testSearchEngine_regexValidation() {
        assertTrue(SearchEngine.isValidRegex("", useRegex = true))
        assertTrue(SearchEngine.isValidRegex("[a-z]+", useRegex = true))
        assertFalse(SearchEngine.isValidRegex("[unclosed", useRegex = true))
        assertTrue(SearchEngine.isValidRegex("[unclosed", useRegex = false))

        val brokenMatches = SearchEngine.findMatches("abc", "[unclosed", matchCase = false, wholeWord = false, useRegex = true)
        assertTrue(brokenMatches.isEmpty())
    }
}
