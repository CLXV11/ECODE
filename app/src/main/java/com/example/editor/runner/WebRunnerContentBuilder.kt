package com.example.editor.runner

import com.example.editor.tabs.EditorTab
import java.io.File

/**
 * Builds HTML WebView payloads with an injected millisecond-precision console/error bridge
 * and virtual local host asset mapping.
 *
 * Preview availability is strictly limited to HTML documents.
 */
object WebRunnerContentBuilder {

    const val VIRTUAL_HOST = "ecode.local"
    const val VIRTUAL_BASE_ORIGIN = "https://$VIRTUAL_HOST"

    private const val CONSOLE_BRIDGE_SCRIPT = """
<script id="__ecode_runner_bridge__">
(function() {
    if (window.__ecode_injected__) return;
    window.__ecode_injected__ = true;

    var timers = Object.create(null);
    var counters = Object.create(null);
    var lastErrorSig = '';
    var lastErrorTs = 0;

    function nowEpoch() {
        return Date.now();
    }

    function nowPerf() {
        return (typeof performance !== 'undefined' && typeof performance.now === 'function')
            ? performance.now()
            : 0;
    }

    function shortSource(url) {
        if (!url) return '';
        try {
            var clean = String(url).split('?')[0].split('#')[0];
            if (clean === 'about:blank' || clean === 'https://ecode.local/' || clean === 'https://ecode.local') {
                return '';
            }
            var parts = clean.split('/');
            return parts[parts.length - 1] || clean;
        } catch (_) {
            return String(url);
        }
    }

    function parseLocationFromStack(stack) {
        if (!stack) return { source: '', line: 0, col: 0 };
        try {
            var lines = String(stack).split('\n');
            for (var i = 0; i < lines.length; i++) {
                var m = lines[i].match(/(?:at\s+.*?\(?|@)([^\s()]+):(\d+):(\d+)\)?/);
                if (m && m[1].indexOf('__ecode') === -1) {
                    return {
                        source: shortSource(m[1]),
                        line: parseInt(m[2], 10) || 0,
                        col: parseInt(m[3], 10) || 0
                    };
                }
            }
        } catch (_) {}
        return { source: '', line: 0, col: 0 };
    }

    function serialize(val, depth, seen) {
        depth = depth || 0;
        if (val === null) return 'null';
        if (val === undefined) return 'undefined';
        var t = typeof val;
        if (t === 'string') return val;
        if (t === 'number' || t === 'boolean') return String(val);
        if (t === 'bigint') return val.toString() + 'n';
        if (t === 'symbol') return val.toString();
        if (t === 'function') return '[Function' + (val.name ? ': ' + val.name : '') + ']';

        if (val instanceof Error) {
            return val.name + ': ' + val.message;
        }
        if (val instanceof Date) {
            return isNaN(val.getTime()) ? 'Invalid Date' : val.toISOString();
        }
        if (val instanceof RegExp) {
            return val.toString();
        }
        if (typeof Element !== 'undefined' && val instanceof Element) {
            var tag = val.tagName.toLowerCase();
            var id = val.id ? '#' + val.id : '';
            var cls = (val.className && typeof val.className === 'string')
                ? '.' + val.className.trim().split(/\s+/).join('.')
                : '';
            return '<' + tag + id + cls + '>';
        }
        if (typeof Node !== 'undefined' && val instanceof Node) {
            return '[' + val.nodeName + ']';
        }

        if (depth >= 4) return '[Object]';
        if (!seen) seen = new WeakSet();
        try {
            if (seen.has(val)) return '[Circular]';
            seen.add(val);
        } catch (_) {}

        if (val instanceof Map) {
            var entries = [];
            val.forEach(function(v, k) {
                if (entries.length < 30) {
                    entries.push(serialize(k, depth + 1, seen) + ' => ' + serialize(v, depth + 1, seen));
                }
            });
            return 'Map(' + val.size + ') { ' + entries.join(', ') + ' }';
        }
        if (val instanceof Set) {
            var items = [];
            val.forEach(function(v) {
                if (items.length < 30) items.push(serialize(v, depth + 1, seen));
            });
            return 'Set(' + val.size + ') { ' + items.join(', ') + ' }';
        }
        if (Array.isArray(val)) {
            if (val.length === 0) return '[]';
            var arrParts = [];
            var limit = Math.min(val.length, 50);
            for (var i = 0; i < limit; i++) {
                arrParts.push(serialize(val[i], depth + 1, seen));
            }
            if (val.length > limit) arrParts.push('... +' + (val.length - limit) + ' more');
            return '[' + arrParts.join(', ') + ']';
        }
        try {
            var keys = Object.keys(val);
            if (keys.length === 0) return '{}';
            var objParts = [];
            var kLimit = Math.min(keys.length, 40);
            for (var j = 0; j < kLimit; j++) {
                var key = keys[j];
                objParts.push(key + ': ' + serialize(val[key], depth + 1, seen));
            }
            if (keys.length > kLimit) objParts.push('... +' + (keys.length - kLimit) + ' keys');
            return '{ ' + objParts.join(', ') + ' }';
        } catch (_) {
            return Object.prototype.toString.call(val);
        }
    }

    window.__ecode_serialize__ = function(v) {
        return serialize(v, 0, null);
    };

    function emit(level, message, source, line, col, stack, epochMs, perfMs) {
        try {
            var str = String(message);
            if (str.length > 16000) {
                str = str.slice(0, 16000) + '\n... [truncated]';
            }
            var st = stack ? String(stack) : '';
            if (st.length > 8000) {
                st = st.slice(0, 8000) + '\n... [stack truncated]';
            }
            if (window.ECODE_Bridge && window.ECODE_Bridge.postMessage) {
                window.ECODE_Bridge.postMessage(
                    level,
                    str,
                    source || '',
                    line || 0,
                    col || 0,
                    st,
                    epochMs || nowEpoch(),
                    (typeof perfMs === 'number') ? perfMs : nowPerf()
                );
                return true;
            }
        } catch (_) {}
        return false;
    }

    function sendArgs(level, args, prefix) {
        var epoch = nowEpoch();
        var perf = nowPerf();
        var parts = [];
        for (var i = 0; i < args.length; i++) {
            parts.push(serialize(args[i], 0, null));
        }
        var msg = (prefix ? prefix : '') + parts.join(' ');
        var stack = '';
        var loc = { source: '', line: 0, col: 0 };
        if (level === 'ERROR' || level === 'WARN') {
            for (var j = 0; j < args.length; j++) {
                if (args[j] instanceof Error && args[j].stack) {
                    stack = args[j].stack;
                    loc = parseLocationFromStack(stack);
                    break;
                }
            }
        }
        return emit(level, msg, loc.source, loc.line, loc.col, stack, epoch, perf);
    }

    function emitErrorOnce(msg, source, line, col, stack, epoch, perf) {
        var sig = String(msg) + '|' + (line || 0) + ':' + (col || 0);
        if (sig === lastErrorSig && (epoch - lastErrorTs) < 50) {
            return;
        }
        lastErrorSig = sig;
        lastErrorTs = epoch;
        emit('ERROR', msg, source, line, col, stack, epoch, perf);
    }

    var origLog = console.log;
    var origInfo = console.info;
    var origWarn = console.warn;
    var origError = console.error;
    var origDebug = console.debug;

    console.log = function() {
        if (!sendArgs('LOG', arguments) && origLog) origLog.apply(console, arguments);
    };
    console.info = function() {
        if (!sendArgs('INFO', arguments) && origInfo) origInfo.apply(console, arguments);
    };
    console.warn = function() {
        if (!sendArgs('WARN', arguments) && origWarn) origWarn.apply(console, arguments);
    };
    console.error = function() {
        if (!sendArgs('ERROR', arguments) && origError) origError.apply(console, arguments);
    };
    console.debug = function() {
        if (!sendArgs('DEBUG', arguments) && origDebug) origDebug.apply(console, arguments);
    };
    console.assert = function(cond) {
        if (!cond) {
            var rest = Array.prototype.slice.call(arguments, 1);
            sendArgs('ERROR', rest.length ? rest : ['Assertion failed'], 'Assertion failed: ');
        }
    };
    console.clear = function() {
        if (window.ECODE_Bridge && window.ECODE_Bridge.clearConsole) {
            window.ECODE_Bridge.clearConsole();
        }
    };
    console.time = function(label) {
        var key = label === undefined ? 'default' : String(label);
        timers[key] = nowPerf();
    };
    console.timeEnd = function(label) {
        var epoch = nowEpoch();
        var perf = nowPerf();
        var key = label === undefined ? 'default' : String(label);
        if (key in timers) {
            var diff = (perf - timers[key]).toFixed(3);
            delete timers[key];
            emit('INFO', key + ': ' + diff + ' ms', '', 0, 0, '', epoch, perf);
        } else {
            emit('WARN', "Timer '" + key + "' does not exist", '', 0, 0, '', epoch, perf);
        }
    };
    console.count = function(label) {
        var epoch = nowEpoch();
        var perf = nowPerf();
        var key = label === undefined ? 'default' : String(label);
        counters[key] = (counters[key] || 0) + 1;
        emit('LOG', key + ': ' + counters[key], '', 0, 0, '', epoch, perf);
    };
    console.countReset = function(label) {
        var key = label === undefined ? 'default' : String(label);
        delete counters[key];
    };
    console.table = function(data) {
        var epoch = nowEpoch();
        var perf = nowPerf();
        try {
            emit('LOG', JSON.stringify(data, null, 2), '', 0, 0, '', epoch, perf);
        } catch (_) {
            emit('LOG', serialize(data, 0, null), '', 0, 0, '', epoch, perf);
        }
    };

    window.addEventListener('error', function(event) {
        var epoch = nowEpoch();
        var perf = nowPerf();
        var target = event && event.target;
        if (target && target !== window && target.tagName) {
            var resUrl = target.src || target.href || target.currentSrc || '';
            emit(
                'ERROR',
                'Resource failed to load: <' + target.tagName.toLowerCase() + '> ' + resUrl,
                shortSource(resUrl),
                0,
                0,
                '',
                epoch,
                perf
            );
            return;
        }
        var err = event && event.error;
        var msg = (event && event.message) ? event.message : (err ? String(err) : 'Script Error');
        var stack = (err && err.stack) ? err.stack : '';
        var src = shortSource(event && event.filename);
        var line = (event && event.lineno) || 0;
        var col = (event && event.colno) || 0;
        if ((!line || !src) && stack) {
            var parsed = parseLocationFromStack(stack);
            if (!src) src = parsed.source;
            if (!line) line = parsed.line;
            if (!col) col = parsed.col;
        }
        emitErrorOnce(msg, src, line, col, stack, epoch, perf);
    }, true);

    window.onerror = function(msg, url, lineNo, columnNo, error) {
        var epoch = nowEpoch();
        var perf = nowPerf();
        var stack = (error && error.stack) ? error.stack : '';
        emitErrorOnce(String(msg), shortSource(url), lineNo || 0, columnNo || 0, stack, epoch, perf);
        return false;
    };

    window.addEventListener('unhandledrejection', function(event) {
        var epoch = nowEpoch();
        var perf = nowPerf();
        var reason = event ? event.reason : null;
        var msg = reason instanceof Error
            ? (reason.name + ': ' + reason.message)
            : (reason !== undefined && reason !== null ? serialize(reason, 0, null) : 'Unhandled Promise Rejection');
        var stack = (reason && reason.stack) ? reason.stack : '';
        var loc = parseLocationFromStack(stack);
        emit('ERROR', 'Unhandled Promise: ' + msg, loc.source, loc.line, loc.col, stack, epoch, perf);
    });

    if (typeof window.fetch === 'function') {
        var origFetch = window.fetch;
        window.fetch = function(input, init) {
            var t0 = nowPerf();
            var url = typeof input === 'string' ? input : (input && input.url ? input.url : '');
            var method = (init && init.method) || (input && input.method) || 'GET';
            return origFetch.apply(this, arguments).then(function(resp) {
                var dur = (nowPerf() - t0).toFixed(2);
                if (!resp.ok) {
                    emit(
                        'ERROR',
                        'HTTP ' + resp.status + ' ' + (resp.statusText || '') + ' - ' + method.toUpperCase() + ' ' + url + ' (' + dur + ' ms)',
                        shortSource(url),
                        0,
                        0,
                        '',
                        nowEpoch(),
                        nowPerf()
                    );
                }
                return resp;
            }, function(err) {
                var dur = (nowPerf() - t0).toFixed(2);
                emit(
                    'ERROR',
                    'Fetch failed - ' + method.toUpperCase() + ' ' + url + ': ' + (err && err.message ? err.message : String(err)) + ' (' + dur + ' ms)',
                    shortSource(url),
                    0,
                    0,
                    (err && err.stack) || '',
                    nowEpoch(),
                    nowPerf()
                );
                throw err;
            });
        };
    }

    if (typeof XMLHttpRequest !== 'undefined') {
        var origOpen = XMLHttpRequest.prototype.open;
        var origSend = XMLHttpRequest.prototype.send;
        XMLHttpRequest.prototype.open = function(method, url) {
            this.__ecode_method = method || 'GET';
            this.__ecode_url = url || '';
            return origOpen.apply(this, arguments);
        };
        XMLHttpRequest.prototype.send = function() {
            var xhr = this;
            var t0 = nowPerf();
            xhr.addEventListener('error', function() {
                var dur = (nowPerf() - t0).toFixed(2);
                emit('ERROR', 'XHR network error - ' + (xhr.__ecode_method || 'GET') + ' ' + (xhr.__ecode_url || '') + ' (' + dur + ' ms)', shortSource(xhr.__ecode_url), 0, 0, '', nowEpoch(), nowPerf());
            });
            xhr.addEventListener('timeout', function() {
                var dur = (nowPerf() - t0).toFixed(2);
                emit('ERROR', 'XHR timeout - ' + (xhr.__ecode_method || 'GET') + ' ' + (xhr.__ecode_url || '') + ' (' + dur + ' ms)', shortSource(xhr.__ecode_url), 0, 0, '', nowEpoch(), nowPerf());
            });
            xhr.addEventListener('load', function() {
                if (xhr.status >= 400) {
                    var dur = (nowPerf() - t0).toFixed(2);
                    emit('ERROR', 'XHR HTTP ' + xhr.status + ' - ' + (xhr.__ecode_method || 'GET') + ' ' + (xhr.__ecode_url || '') + ' (' + dur + ' ms)', shortSource(xhr.__ecode_url), 0, 0, '', nowEpoch(), nowPerf());
                }
            });
            return origSend.apply(this, arguments);
        };
    }

    function syncTitle() {
        if (window.ECODE_Bridge && window.ECODE_Bridge.onTitle) {
            window.ECODE_Bridge.onTitle(document.title || '');
        }
    }

    document.addEventListener('DOMContentLoaded', function() {
        syncTitle();
        var titleEl = document.querySelector('title');
        if (titleEl && typeof MutationObserver !== 'undefined') {
            new MutationObserver(syncTitle).observe(titleEl, { childList: true, characterData: true, subtree: true });
        }
    });
})();
</script>
"""

    fun detectFileType(fileName: String, languageId: String? = null): WebFileType {
        return if (isWebRunnable(fileName, languageId)) WebFileType.HTML else WebFileType.UNKNOWN
    }

    /**
     * Automatically determines whether the given file/language supports live HTML preview.
     * Strictly returns true ONLY for HTML.
     */
    fun isWebRunnable(fileName: String, languageId: String? = null): Boolean {
        return ProgramTypeDetector.isHtmlPreviewable(fileName, languageId)
    }

    fun buildPayload(
        title: String,
        rawContent: String,
        fileType: WebFileType = WebFileType.HTML,
        fileDir: File? = null,
        workspaceRoot: File? = null,
        openTabs: List<EditorTab> = emptyList()
    ): WebRunnerPayload {
        val baseUrl = computeVirtualBaseUrl(fileDir, workspaceRoot)
        val openAssetFiles = buildOpenAssetMap(openTabs, workspaceRoot, fileDir)
        val html = injectBridgeIntoHtml(rawContent)

        val analysis = ProgramTypeDetector.analyze(
            fileName = title,
            languageId = if (fileType == WebFileType.HTML) "html" else null,
            content = rawContent
        )

        return WebRunnerPayload(
            title = title,
            fileType = WebFileType.HTML,
            htmlToLoad = html,
            baseUrl = baseUrl,
            originalFilePath = fileDir?.let { File(it, title).absolutePath },
            baseDirPath = fileDir?.absolutePath,
            workspaceRootPath = workspaceRoot?.absolutePath ?: fileDir?.absolutePath,
            openAssetFiles = openAssetFiles,
            analysisResult = analysis
        )
    }

    /**
     * Builds a self-contained HTML string with open-tab CSS/JS inlined for external browser export.
     */
    fun buildStandaloneExportHtml(payload: WebRunnerPayload): String {
        var processed = payload.htmlToLoad
        val seenNames = mutableSetOf<String>()
        for ((key, content) in payload.openAssetFiles) {
            val fileName = key.substringAfterLast('/')
            if (!seenNames.add(fileName.lowercase())) continue
            if (fileName.endsWith(".css", ignoreCase = true)) {
                val linkRegex = Regex(
                    """<link\s+[^>]*href=["'](?:\.?/)?(?:[^"']*/)?${Regex.escape(fileName)}(?:\?[^"']*)?["'][^>]*>""",
                    RegexOption.IGNORE_CASE
                )
                if (linkRegex.containsMatchIn(processed)) {
                    processed = processed.replace(linkRegex, "<style data-source=\"$fileName\">\n$content\n</style>")
                }
            } else if (fileName.endsWith(".js", ignoreCase = true)) {
                val scriptRegex = Regex(
                    """<script\s+[^>]*src=["'](?:\.?/)?(?:[^"']*/)?${Regex.escape(fileName)}(?:\?[^"']*)?["'][^>]*>\s*</script>""",
                    RegexOption.IGNORE_CASE
                )
                if (scriptRegex.containsMatchIn(processed)) {
                    processed = processed.replace(scriptRegex, "<script data-source=\"$fileName\">\n$content\n</script>")
                }
            }
        }
        return processed
    }

    private fun computeVirtualBaseUrl(fileDir: File?, workspaceRoot: File?): String {
        if (fileDir != null && workspaceRoot != null) {
            try {
                val rootCanon = workspaceRoot.canonicalPath
                val dirCanon = fileDir.canonicalPath
                if (dirCanon == rootCanon) {
                    return "$VIRTUAL_BASE_ORIGIN/"
                }
                if (dirCanon.startsWith("$rootCanon${File.separator}")) {
                    val rel = dirCanon.removePrefix("$rootCanon${File.separator}")
                        .replace(File.separatorChar, '/')
                        .trim('/')
                    return if (rel.isEmpty()) "$VIRTUAL_BASE_ORIGIN/" else "$VIRTUAL_BASE_ORIGIN/$rel/"
                }
            } catch (_: Throwable) {
                // Fallback to origin root
            }
        }
        return "$VIRTUAL_BASE_ORIGIN/"
    }

    private fun buildOpenAssetMap(
        openTabs: List<EditorTab>,
        workspaceRoot: File?,
        fileDir: File?
    ): Map<String, String> {
        val map = linkedMapOf<String, String>()
        val rootCanon = runCatching { workspaceRoot?.canonicalPath }.getOrNull()
        val dirCanon = runCatching { fileDir?.canonicalPath }.getOrNull()

        for (tab in openTabs) {
            val name = tab.file.name
            val path = tab.file.absolutePath
            if (path != null && rootCanon != null) {
                val fileCanon = runCatching { File(path).canonicalPath }.getOrNull()
                if (fileCanon != null && fileCanon.startsWith("$rootCanon${File.separator}")) {
                    val relPath = fileCanon.removePrefix("$rootCanon${File.separator}")
                        .replace(File.separatorChar, '/')
                        .lowercase()
                    map[relPath] = tab.content
                }
            }
            if (path != null && dirCanon != null) {
                val fileCanon = runCatching { File(path).canonicalPath }.getOrNull()
                if (fileCanon != null && fileCanon.startsWith("$dirCanon${File.separator}")) {
                    val relFromDir = fileCanon.removePrefix("$dirCanon${File.separator}")
                        .replace(File.separatorChar, '/')
                        .lowercase()
                    map.putIfAbsent(relFromDir, tab.content)
                }
            }
            map.putIfAbsent(name.lowercase(), tab.content)
        }
        return map
    }

    internal fun injectBridgeIntoHtml(htmlContent: String): String {
        val processed = htmlContent
        val headOpenRegex = Regex("""<head(\s[^>]*)?>""", RegexOption.IGNORE_CASE)
        val htmlOpenRegex = Regex("""<html(\s[^>]*)?>""", RegexOption.IGNORE_CASE)
        val doctypeRegex = Regex("""<!DOCTYPE[^>]*>""", RegexOption.IGNORE_CASE)
        val hasViewport = processed.contains("<meta", ignoreCase = true) &&
            processed.contains("viewport", ignoreCase = true)
        val viewportTag = if (hasViewport) "" else "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"

        val headMatch = headOpenRegex.find(processed)
        if (headMatch != null) {
            val insertPos = headMatch.range.last + 1
            return buildString {
                append(processed, 0, insertPos)
                append('\n')
                append(CONSOLE_BRIDGE_SCRIPT)
                append(processed, insertPos, processed.length)
            }
        }

        val htmlMatch = htmlOpenRegex.find(processed)
        if (htmlMatch != null) {
            val insertPos = htmlMatch.range.last + 1
            return buildString {
                append(processed, 0, insertPos)
                append("\n<head>\n<meta charset=\"UTF-8\">\n")
                append(viewportTag)
                append(CONSOLE_BRIDGE_SCRIPT)
                append("\n</head>\n")
                append(processed, insertPos, processed.length)
            }
        }

        val doctypeMatch = doctypeRegex.find(processed)
        if (doctypeMatch != null) {
            val insertPos = doctypeMatch.range.last + 1
            return buildString {
                append(processed, 0, insertPos)
                append("\n<head>\n<meta charset=\"UTF-8\">\n")
                append(viewportTag)
                append(CONSOLE_BRIDGE_SCRIPT)
                append("\n</head>\n")
                append(processed, insertPos, processed.length)
            }
        }

        return """<!DOCTYPE html>
<html>
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
$CONSOLE_BRIDGE_SCRIPT
</head>
<body>
$processed
</body>
</html>"""
    }
}
