package com.example.editor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.editor.engine.AutoIndent
import com.example.editor.engine.BracketHelper
import com.example.editor.engine.EditorState
import com.example.editor.settings.EditorFont
import com.example.editor.settings.EditorSettings
import com.example.editor.settings.LocalAppStrings
import com.example.editor.shortcuts.EditorShortcutActions
import com.example.editor.shortcuts.EditorShortcuts
import com.example.editor.syntax.LanguageDefinition
import com.example.editor.syntax.SyntaxTheme
import com.example.editor.syntax.SyntaxVisualTransformation
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MIN_EDITOR_FONT_SP = 8f
private const val MAX_EDITOR_FONT_SP = 36f
private const val DEFAULT_EDITOR_FONT_SP = 14f

@Composable
fun CodeEditorView(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    language: LanguageDefinition,
    settings: EditorSettings,
    theme: SyntaxTheme,
    searchRanges: List<IntRange> = emptyList(),
    activeSearchRangeIndex: Int = -1,
    shortcutActions: EditorShortcutActions? = null,
    scrollToCursorTrigger: Int = 0,
    onFontSizeChange: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val verticalScrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    var liveFontSizeSp by remember { mutableFloatStateOf(settings.fontSizeSp.toFloat().coerceIn(MIN_EDITOR_FONT_SP, MAX_EDITOR_FONT_SP)) }
    var lastExternalFontSizeSp by remember { mutableIntStateOf(settings.fontSizeSp) }
    var isPinching by remember { mutableStateOf(false) }
    var showZoomHud by remember { mutableStateOf(false) }

    val latestOnFontSizeChange by rememberUpdatedState(onFontSizeChange)

    LaunchedEffect(settings.fontSizeSp) {
        if (!isPinching) {
            liveFontSizeSp = settings.fontSizeSp.toFloat().coerceIn(MIN_EDITOR_FONT_SP, MAX_EDITOR_FONT_SP)
        }
        if (settings.fontSizeSp != lastExternalFontSizeSp) {
            lastExternalFontSizeSp = settings.fontSizeSp
            showZoomHud = true
        }
    }

    LaunchedEffect(liveFontSizeSp, isPinching, showZoomHud) {
        if (showZoomHud && !isPinching) {
            delay(1400)
            showZoomHud = false
        }
    }

    val text = value.text
    val cursor = value.selection.start

    // Compute line start offsets
    val lineOffsets = remember(text) {
        EditorState.getLineStartOffsets(text)
    }

    val matchingBracketPositions = remember(text, cursor) {
        BracketHelper.findMatchingBracket(text, cursor)
    }

    // Font configuration
    val fontFamily = when (settings.editorFont) {
        EditorFont.MONOSPACE -> FontFamily.Monospace
        EditorFont.SANS_SERIF -> FontFamily.SansSerif
        EditorFont.SERIF -> FontFamily.Serif
    }

    val textStyle = TextStyle(
        fontFamily = fontFamily,
        fontSize = liveFontSizeSp.sp,
        lineHeight = (liveFontSizeSp * 1.55f).sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        color = theme.text
    )

    // Visual transformation with syntax highlighting
    val visualTransformation = remember(
        language,
        theme,
        searchRanges,
        activeSearchRangeIndex,
        matchingBracketPositions,
        settings.syntaxHighlightingEnabled
    ) {
        if (settings.syntaxHighlightingEnabled) {
            SyntaxVisualTransformation(
                language = language,
                theme = theme,
                searchRanges = searchRanges,
                activeSearchRangeIndex = activeSearchRangeIndex,
                matchingBracketPositions = matchingBracketPositions
            )
        } else {
            SyntaxVisualTransformation(
                language = LanguageDefinition.PLAIN_TEXT,
                theme = theme,
                searchRanges = searchRanges,
                activeSearchRangeIndex = activeSearchRangeIndex,
                matchingBracketPositions = matchingBracketPositions
            )
        }
    }

    // Always enforce LTR layout direction inside the code editor
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(theme.background)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var pinchActive = false
                        var accumulatedZoom = 1f
                        var startFontSize = liveFontSizeSp

                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressedChanges = event.changes.filter { it.pressed }
                            if (pressedChanges.size >= 2) {
                                val zoomFactor = event.calculateZoom()
                                if (zoomFactor != 1f && !zoomFactor.isNaN() && !zoomFactor.isInfinite()) {
                                    accumulatedZoom *= zoomFactor
                                    if (!pinchActive && abs(accumulatedZoom - 1f) > 0.03f) {
                                        pinchActive = true
                                        isPinching = true
                                        startFontSize = liveFontSizeSp
                                        showZoomHud = true
                                    }
                                    if (pinchActive) {
                                        liveFontSizeSp = (startFontSize * accumulatedZoom)
                                            .coerceIn(MIN_EDITOR_FONT_SP, MAX_EDITOR_FONT_SP)
                                        pressedChanges.forEach { it.consume() }
                                    }
                                } else if (pinchActive) {
                                    pressedChanges.forEach { it.consume() }
                                }
                            } else if (pinchActive) {
                                pinchActive = false
                                isPinching = false
                                val committed = liveFontSizeSp.roundToInt()
                                    .coerceIn(MIN_EDITOR_FONT_SP.toInt(), MAX_EDITOR_FONT_SP.toInt())
                                liveFontSizeSp = committed.toFloat()
                                lastExternalFontSizeSp = committed
                                latestOnFontSizeChange(committed)
                            }
                        } while (event.changes.any { it.pressed })

                        if (pinchActive) {
                            isPinching = false
                            val committed = liveFontSizeSp.roundToInt()
                                .coerceIn(MIN_EDITOR_FONT_SP.toInt(), MAX_EDITOR_FONT_SP.toInt())
                            liveFontSizeSp = committed.toFloat()
                            lastExternalFontSizeSp = committed
                            latestOnFontSizeChange(committed)
                        }
                    }
                }
        ) {
            val containerHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

            LaunchedEffect(scrollToCursorTrigger) {
                if (scrollToCursorTrigger > 0) {
                    val layout = textLayoutResult ?: return@LaunchedEffect
                    val safeCursor = cursor.coerceIn(0, layout.layoutInput.text.length)
                    val rect = layout.getCursorRect(safeCursor)
                    val targetY = (rect.top - containerHeightPx * 0.25f).toInt()
                        .coerceIn(0, verticalScrollState.maxValue)
                    verticalScrollState.animateScrollTo(targetY)
                    if (!settings.wordWrap && horizontalScrollState.maxValue > 0) {
                        val targetX = (rect.left - 120f).toInt()
                            .coerceIn(0, horizontalScrollState.maxValue)
                        horizontalScrollState.animateScrollTo(targetX)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(verticalScrollState)
            ) {
                // Line numbers gutter
                if (settings.showLineNumbers) {
                    val lineCount = maxOf(1, lineOffsets.size)
                    val charWidth = (liveFontSizeSp * 0.65f).dp
                    val calculatedWidth = charWidth * (lineCount.toString().length + 2) + 14.dp
                    val gutterWidth = if (calculatedWidth < 38.dp) 38.dp else calculatedWidth

                    Box(
                        modifier = Modifier
                            .width(gutterWidth)
                            .background(theme.background)
                            .padding(top = 8.dp, bottom = 24.dp, start = 4.dp, end = 8.dp),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        val linesString = remember(lineCount) {
                            (1..lineCount).joinToString("\n")
                        }

                        Text(
                            text = linesString,
                            style = textStyle.copy(
                                color = theme.lineNumbers,
                                textAlign = TextAlign.End,
                                fontWeight = FontWeight.Normal
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Vertical dividing line
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(theme.lineNumbers.copy(alpha = 0.25f))
                    )
                }

                // Editor Text Field Area
                val horizontalModifier = if (!settings.wordWrap) {
                    Modifier.horizontalScroll(horizontalScrollState)
                } else {
                    Modifier.fillMaxWidth()
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(horizontalModifier)
                        .padding(start = 12.dp, end = 48.dp, top = 8.dp, bottom = 24.dp)
                ) {
                    val widthModifier = if (settings.wordWrap) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .widthIn(min = 600.dp)
                    }

                    BasicTextField(
                        value = value,
                        onValueChange = { incoming ->
                            var finalValue = incoming

                            // 1. Intercept ENTER to compute auto-indentation
                            if (settings.autoIndent && incoming.text.length == text.length + 1) {
                                val changedIdx = incoming.selection.start - 1
                                if (changedIdx >= 0 && changedIdx < incoming.text.length && incoming.text[changedIdx] == '\n') {
                                    val indentStr = AutoIndent.calculateEnterIndent(
                                        text = incoming.text,
                                        cursorOffset = changedIdx,
                                        tabSize = settings.tabSize,
                                        useSpaces = settings.useSpacesForTab,
                                        supportsColonIndent = language.supportsColonIndent
                                    )
                                    if (indentStr.isNotEmpty()) {
                                        val newText = incoming.text.substring(0, changedIdx + 1) + indentStr + incoming.text.substring(changedIdx + 1)
                                        finalValue = TextFieldValue(
                                            text = newText,
                                            selection = TextRange(changedIdx + 1 + indentStr.length)
                                        )
                                    }
                                }
                            }

                            // 2. Intercept single-character typing for bracket auto-close
                            if (settings.autoCloseBrackets && incoming.text.length == text.length + 1) {
                                val typedIdx = incoming.selection.start - 1
                                if (typedIdx in incoming.text.indices) {
                                    val typedChar = incoming.text[typedIdx]
                                    if (typedChar in "()[]{}\"'`") {
                                        val processed = BracketHelper.processCharInsertion(
                                            current = value,
                                            char = typedChar,
                                            autoCloseEnabled = true
                                        )
                                        if (processed != null) {
                                            finalValue = processed
                                        }
                                    }
                                }
                            }

                            // 3. Intercept backspace between matching brackets
                            if (incoming.text.length == text.length - 1 && value.selection.start == value.selection.end) {
                                val backspaceProcessed = BracketHelper.processBackspace(value)
                                if (backspaceProcessed != null) {
                                    finalValue = backspaceProcessed
                                }
                            }

                            onValueChange(finalValue)
                        },
                        onTextLayout = { layout -> textLayoutResult = layout },
                        textStyle = textStyle,
                        cursorBrush = SolidColor(theme.cursor),
                        visualTransformation = visualTransformation,
                        modifier = Modifier
                            .testTag("code_editor_text_field")
                            .then(
                                if (shortcutActions != null) {
                                    Modifier.onPreviewKeyEvent { event ->
                                        EditorShortcuts.handleKeyEvent(event, shortcutActions)
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .then(widthModifier)
                            .drawBehind {
                                if (settings.highlightCurrentLine) {
                                    val layout = textLayoutResult
                                    if (layout != null && layout.lineCount > 0) {
                                        val safeCursor = cursor.coerceIn(0, layout.layoutInput.text.length)
                                        val visualLine = layout.getLineForOffset(safeCursor)
                                            .coerceIn(0, layout.lineCount - 1)
                                        val top = layout.getLineTop(visualLine)
                                        val bottom = layout.getLineBottom(visualLine)
                                        drawRect(
                                            color = theme.currentLineBackground,
                                            topLeft = Offset(0f, top),
                                            size = Size(size.width, (bottom - top).coerceAtLeast(1f))
                                        )
                                    }
                                }
                            }
                    )
                }
            }

            // Live Zoom HUD badge (tap to reset to 100%)
            AnimatedVisibility(
                visible = showZoomHud,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 24.dp)
            ) {
                val zoomPercent = ((liveFontSizeSp / DEFAULT_EDITOR_FONT_SP) * 100f).roundToInt()
                val fontSpInt = liveFontSizeSp.roundToInt()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .testTag("editor_zoom_hud")
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            liveFontSizeSp = DEFAULT_EDITOR_FONT_SP
                            lastExternalFontSizeSp = DEFAULT_EDITOR_FONT_SP.toInt()
                            latestOnFontSizeChange(DEFAULT_EDITOR_FONT_SP.toInt())
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$zoomPercent% ($fontSpInt sp)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // High-precision fast scrollbar handle pinned to the right edge
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .align(Alignment.CenterEnd)
            ) {
                FastScrollerOverlay(
                    scrollState = verticalScrollState,
                    totalLines = maxOf(1, lineOffsets.size),
                    fallbackHeightPx = containerHeightPx
                )
            }
        }
    }
}

@Composable
private fun FastScrollerOverlay(
    scrollState: ScrollState,
    totalLines: Int,
    fallbackHeightPx: Float
) {
    var measuredTrackHeightPx by remember { mutableFloatStateOf(fallbackHeightPx) }
    val trackHeightPx = if (measuredTrackHeightPx > 0f) measuredTrackHeightPx else fallbackHeightPx
    val maxScroll = scrollState.maxValue
    if (maxScroll <= 0 || trackHeightPx <= 0f) return

    val strings = LocalAppStrings.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var dragThumbOffset by remember { mutableFloatStateOf(0f) }

    val verticalPadPx = with(density) { 4.dp.toPx() }
    val minThumbPx = with(density) { 44.dp.toPx() }
    val hitSlopPx = with(density) { 16.dp.toPx() }
    val badgeXOffsetPx = with(density) { (-54).dp.roundToPx() }

    val usableTrackPx = (trackHeightPx - verticalPadPx * 2f).coerceAtLeast(1f)
    val thumbHeightPx = (usableTrackPx * (trackHeightPx / (trackHeightPx + maxScroll)))
        .coerceIn(minThumbPx.coerceAtMost(usableTrackPx * 0.5f), usableTrackPx * 0.45f)
    val availableTravel = (usableTrackPx - thumbHeightPx).coerceAtLeast(1f)

    val currentRatio = (scrollState.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
    val syncedThumbOffset = currentRatio * availableTravel
    val displayThumbOffset = if (isDragging) dragThumbOffset.coerceIn(0f, availableTravel) else syncedThumbOffset
    val displayRatio = (displayThumbOffset / availableTravel).coerceIn(0f, 1f)
    val currentLine = (displayRatio * (totalLines - 1)).roundToInt().coerceIn(0, totalLines - 1) + 1

    val latestMaxScroll by rememberUpdatedState(maxScroll)
    val latestThumbHeight by rememberUpdatedState(thumbHeightPx)
    val latestAvailableTravel by rememberUpdatedState(availableTravel)
    val latestSyncedThumbOffset by rememberUpdatedState(syncedThumbOffset)

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.dp,
        label = "scrollbar_thumb_width"
    )

    Box(
        modifier = Modifier
            .testTag("editor_fast_scroller")
            .fillMaxHeight()
            .width(48.dp)
            .onSizeChanged { measuredTrackHeightPx = it.height.toFloat() }
            .pointerInput(scrollState) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val travel = latestAvailableTravel
                    val tHeight = latestThumbHeight
                    val syncedOffset = latestSyncedThumbOffset
                    val touchY = down.position.y - verticalPadPx

                    val touchedThumb = touchY in (syncedOffset - hitSlopPx)..(syncedOffset + tHeight + hitSlopPx)
                    val grabDelta = if (touchedThumb) {
                        (touchY - syncedOffset).coerceIn(0f, tHeight)
                    } else {
                        tHeight / 2f
                    }

                    down.consume()
                    isDragging = true

                    val initialThumbOffset = (touchY - grabDelta).coerceIn(0f, travel)
                    dragThumbOffset = initialThumbOffset
                    if (!touchedThumb) {
                        val initialTarget = ((initialThumbOffset / travel) * latestMaxScroll)
                            .roundToInt()
                            .coerceIn(0, latestMaxScroll)
                        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            scrollState.scrollTo(initialTarget)
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pointer = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                        if (pointer == null || !pointer.pressed) break

                        pointer.consume()
                        val nextThumbOffset = ((pointer.position.y - verticalPadPx) - grabDelta)
                            .coerceIn(0f, travel)
                        dragThumbOffset = nextThumbOffset

                        val targetScroll = ((nextThumbOffset / travel) * latestMaxScroll)
                            .roundToInt()
                            .coerceIn(0, latestMaxScroll)
                        if (scrollState.value != targetScroll) {
                            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                scrollState.scrollTo(targetScroll)
                            }
                        }
                    }

                    isDragging = false
                }
            }
    ) {
        // Subtle track rail visible while scrubbing
        if (isDragging) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxHeight()
                    .padding(end = 5.dp, top = 4.dp, bottom = 4.dp)
                    .width(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
            )
        }

        // Fast scroller thumb handle pinned to the edge
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(x = 0, y = (verticalPadPx + displayThumbOffset).roundToInt()) }
                .padding(end = 3.dp)
                .width(thumbWidth)
                .height(with(density) { thumbHeightPx.toDp() })
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (isDragging) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    }
                )
        )

        // Line number badge during fast scrub
        if (isDragging) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        IntOffset(
                            x = badgeXOffsetPx,
                            y = (verticalPadPx + displayThumbOffset + thumbHeightPx / 2f - 20f)
                                .roundToInt()
                                .coerceIn(10, (trackHeightPx - 44f).roundToInt().coerceAtLeast(10))
                        )
                    },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 6.dp
            ) {
                Text(
                    text = "${strings.line} $currentLine / $totalLines",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
