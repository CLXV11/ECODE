package com.example.editor.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.editor.engine.EditorState
import com.example.editor.io.EditorFile
import com.example.editor.io.RenameTarget
import com.example.editor.runner.WebRunnerContentBuilder
import com.example.editor.runner.WebRunnerDialog
import com.example.editor.settings.LocalAppStrings
import com.example.editor.settings.ThemeMode
import com.example.editor.shortcuts.EditorShortcutActions
import com.example.editor.shortcuts.editorKeyboardShortcuts
import com.example.editor.syntax.LanguageDefinition
import com.example.editor.syntax.LanguageIcon
import com.example.editor.syntax.LanguageRegistry
import com.example.editor.syntax.SyntaxTheme
import com.example.editor.ui.components.AutocompletePopup
import com.example.editor.ui.components.CodeEditorView
import com.example.editor.ui.components.EditorBottomBar
import com.example.editor.ui.components.EditorStatusBar
import com.example.editor.ui.components.EditorTabBar
import com.example.editor.ui.components.FileExplorerDrawer
import com.example.editor.ui.components.SearchReplaceBar
import com.example.editor.ui.dialogs.ConfirmDeleteDialog
import com.example.editor.ui.dialogs.ConfirmUnsavedDialog
import com.example.editor.ui.dialogs.FilePropertiesDialog
import com.example.editor.ui.dialogs.GoToLineDialog
import com.example.editor.ui.dialogs.KeyboardShortcutsDialog
import com.example.editor.ui.dialogs.LanguageSelectorDialog
import com.example.editor.ui.dialogs.NewFileDialog
import com.example.editor.ui.dialogs.RenameDialog
import com.example.editor.ui.dialogs.SafTreeBrowserDialog
import com.example.editor.ui.dialogs.SettingsDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    // SAF Launchers
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.openSafUri(it) }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        uri?.let { viewModel.createSafDocument(it) }
    }

    val openDocumentTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            viewModel.openSafTreeBrowser(it)
        }
    }

    // Handle snackbar notifications
    LaunchedEffect(uiState.infoMessage) {
        uiState.infoMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.dismissInfo()
        }
    }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { err ->
            snackbarHostState.showSnackbar(err, duration = SnackbarDuration.Long)
            viewModel.dismissError()
        }
    }

    val strings = LocalAppStrings.current

    // Determine syntax theme
    val isSystemDark = isSystemInDarkTheme()
    val syntaxTheme = when (uiState.settings.themeMode) {
        ThemeMode.BLACK -> SyntaxTheme.PitchBlack
        ThemeMode.DARK -> SyntaxTheme.Dark
        ThemeMode.LIGHT -> SyntaxTheme.Light
        ThemeMode.SYSTEM -> if (isSystemDark) SyntaxTheme.PitchBlack else SyntaxTheme.Light
    }

    val activeTab = uiState.openTabs.getOrNull(uiState.activeTabIndex)
    val activeLanguage = activeTab?.language ?: LanguageDefinition.PLAIN_TEXT
    val isWebRunnable = activeTab != null && WebRunnerContentBuilder.isWebRunnable(activeTab.file.name, activeTab.language.id)

    val shortcutActions = remember(viewModel, activeTab, uiState.activeTabIndex, uiState.openTabs.size, isWebRunnable) {
        EditorShortcutActions(
            onSave = { viewModel.saveActiveFile() },
            onSaveAs = {
                createDocumentLauncher.launch(activeTab?.file?.name ?: "untitled.txt")
            },
            onUndo = { viewModel.undo() },
            onRedo = { viewModel.redo() },
            onSearch = { viewModel.toggleSearch(true) },
            onGoToLine = { viewModel.setShowGoToLineDialog(true) },
            onCloseTab = {
                if (uiState.openTabs.isNotEmpty()) {
                    viewModel.requestCloseTab(uiState.activeTabIndex)
                }
            },
            onNewFile = { viewModel.setShowNewFileDialog(true) },
            onSelectAll = { viewModel.selectAll() },
            onDuplicateLine = { viewModel.duplicateLineOrSelection() },
            onDeleteLine = { viewModel.deleteCurrentLine() },
            onToggleComment = { viewModel.toggleComment() },
            onIndent = { viewModel.indentSelection() },
            onDedent = { viewModel.dedentSelection() },
            onRunPreview = if (isWebRunnable) { { viewModel.runActiveFileWebPreview() } } else null,
            onOpenSettings = { viewModel.setShowSettingsDialog(true) },
            onZoomIn = { viewModel.zoomIn() },
            onZoomOut = { viewModel.zoomOut() },
            onZoomReset = { viewModel.resetZoom() }
        )
    }

    var topMenuExpanded by remember { mutableStateOf(false) }
    var drawerWidthPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(drawerWidthPx, drawerState.currentValue) {
        if (drawerState.currentValue == DrawerValue.Closed && !drawerState.isAnimationRunning) {
            val offset = drawerState.currentOffset
            if (drawerWidthPx > 0f && !offset.isNaN() && offset > -drawerWidthPx + 0.5f) {
                drawerState.snapTo(DrawerValue.Closed)
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !uiState.webRunnerState.isVisible,
        drawerContent = {
            FileExplorerDrawer(
                modifier = Modifier
                    .onSizeChanged { drawerWidthPx = it.width.toFloat() }
                    .graphicsLayer {
                        val offset = drawerState.currentOffset
                        val isSettledClosed = drawerState.currentValue == DrawerValue.Closed &&
                            !drawerState.isAnimationRunning &&
                            (drawerWidthPx <= 0f || offset <= -drawerWidthPx + 0.5f)
                        alpha = if (offset.isNaN() || isSettledClosed) 0f else 1f
                    },
                currentDir = uiState.currentDirectory ?: context.filesDir,
                isRoot = uiState.currentDirectory?.absolutePath == context.filesDir.resolve("workspace").absolutePath,
                items = uiState.workspaceItems,
                recentFiles = uiState.recentFiles,
                onItemClick = { item ->
                    viewModel.openWorkspaceItem(item)
                    coroutineScope.launch { drawerState.close() }
                },
                onNavigateUp = { viewModel.navigateWorkspaceUp() },
                onNewFileClick = { viewModel.setShowNewFileDialog(true, isFolder = false) },
                onNewFolderClick = { viewModel.setShowNewFileDialog(true, isFolder = true) },
                onOpenSafDocument = {
                    openDocumentLauncher.launch(arrayOf("*/*"))
                    coroutineScope.launch { drawerState.close() }
                },
                onOpenSafTree = {
                    openDocumentTreeLauncher.launch(null)
                    coroutineScope.launch { drawerState.close() }
                },
                onOpenSafCreateDocument = {
                    createDocumentLauncher.launch("untitled.txt")
                    coroutineScope.launch { drawerState.close() }
                },
                onRefresh = { viewModel.refreshWorkspace() },
                onRenameItem = { item -> viewModel.setItemToRename(item) },
                onDeleteItem = { item -> viewModel.requestDeleteWorkspaceItem(item) },
                onShareItem = { item ->
                    try {
                        val contentUri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            item.file
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_STREAM, contentUri)
                            type = "text/plain"
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "${strings.share} ${item.name}"))
                    } catch (_: Exception) {
                        val fallbackContent = runCatching { item.file.readText() }.getOrDefault(item.name)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_TEXT, fallbackContent)
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "${strings.share} ${item.name}"))
                    }
                },
                onPropertiesItem = { item -> viewModel.setShowFilePropertiesDialog(true, item) },
                onRecentFileClick = { recent ->
                    viewModel.openRecentFile(recent)
                    coroutineScope.launch { drawerState.close() }
                },
                onRenameRecent = { recent ->
                    if (recent.isInternal) {
                        val item = uiState.workspaceItems.firstOrNull { it.file.absolutePath == recent.pathOrUri }
                            ?: com.example.editor.io.WorkspaceItem(
                                file = java.io.File(recent.pathOrUri),
                                name = recent.name,
                                isDirectory = false,
                                extension = "",
                                languageName = recent.languageId,
                                sizeBytes = 0L,
                                lastModified = recent.lastOpened
                            )
                        viewModel.setRenameTarget(RenameTarget.Workspace(item))
                    } else {
                        viewModel.setRenameTarget(RenameTarget.SafDocument(android.net.Uri.parse(recent.pathOrUri), recent.name))
                    }
                },
                onRemoveRecentFile = { recent -> viewModel.removeRecentFile(recent) },
                onRunWebFile = { item ->
                    viewModel.runFileWebPreview(item.file)
                    coroutineScope.launch { drawerState.close() }
                },
                onRunRecentWebFile = { recent ->
                    if (recent.isInternal) {
                        viewModel.runFileWebPreview(java.io.File(recent.pathOrUri))
                    } else {
                        viewModel.runSafUriWebPreview(android.net.Uri.parse(recent.pathOrUri), recent.name)
                    }
                    coroutineScope.launch { drawerState.close() }
                }
            )
        }
    ) {
        BackHandler(enabled = drawerState.isOpen || uiState.isSearchVisible || uiState.webRunnerState.isVisible) {
            when {
                drawerState.isOpen -> coroutineScope.launch { drawerState.close() }
                uiState.isSearchVisible -> viewModel.toggleSearch(false)
                uiState.webRunnerState.isVisible -> viewModel.dismissWebRunner()
            }
        }

        Scaffold(
            modifier = modifier.fillMaxSize().editorKeyboardShortcuts(shortcutActions),
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ECODE",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            // Interactive language switcher chip with badge and dropdown arrow
                            Surface(
                                onClick = { viewModel.setShowLanguageDialog(true) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.testTag("language_selector_chip")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    LanguageIcon(
                                        iconDef = activeLanguage.icon,
                                        size = 18.dp
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = activeLanguage.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Switch Language",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                }
                            },
                            modifier = Modifier.testTag("drawer_menu_button")
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = strings.openDrawer)
                        }
                    },
                    actions = {
                        // HTML Preview button (shown ONLY for HTML documents)
                        if (isWebRunnable) {
                            IconButton(
                                onClick = { viewModel.runActiveFileWebPreview() },
                                modifier = Modifier.testTag("run_web_preview_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = strings.runPreview,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Save file button
                        IconButton(
                            onClick = { viewModel.saveActiveFile() },
                            modifier = Modifier.testTag("save_file_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = strings.saveFile)
                        }

                        // Overflow menu
                        Box {
                            IconButton(
                                onClick = { topMenuExpanded = true },
                                modifier = Modifier.testTag("top_menu_overflow")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = strings.moreOptions)
                            }

                            DropdownMenu(
                                expanded = topMenuExpanded,
                                onDismissRequest = { topMenuExpanded = false },
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.formatCode) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.AutoFixHigh,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    enabled = activeTab != null,
                                    onClick = {
                                        topMenuExpanded = false
                                        viewModel.formatCurrentCode()
                                    }
                                )
                                if (isWebRunnable) {
                                    DropdownMenuItem(
                                        text = { Text(strings.runPreview) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            topMenuExpanded = false
                                            viewModel.runActiveFileWebPreview()
                                        }
                                    )
                                }
                                if (activeTab != null) {
                                    DropdownMenuItem(
                                        text = { Text(strings.renameFile) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.DriveFileRenameOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            topMenuExpanded = false
                                            viewModel.requestRenameActiveFile()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(strings.newExternalFile) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.AutoMirrored.Filled.NoteAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        topMenuExpanded = false
                                        createDocumentLauncher.launch("untitled.txt")
                                    }
                                )
                                if (activeTab != null) {
                                    DropdownMenuItem(
                                        text = { Text(strings.fileProperties) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Info,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            topMenuExpanded = false
                                            viewModel.setShowFilePropertiesDialog(true)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(strings.settings) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        topMenuExpanded = false
                                        viewModel.setShowSettingsDialog(true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.shortcuts) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Keyboard,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        topMenuExpanded = false
                                        viewModel.setShowShortcutsDialog(true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.shareCode) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Share,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    enabled = uiState.editorValue.text.isNotEmpty(),
                                    onClick = {
                                        topMenuExpanded = false
                                        val content = uiState.editorValue.text
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            putExtra(Intent.EXTRA_TEXT, content)
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, strings.shareCode))
                                    }
                                )
                                if (activeTab != null) {
                                    DropdownMenuItem(
                                        text = { Text(strings.closeTab) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            topMenuExpanded = false
                                            viewModel.requestCloseTab(uiState.activeTabIndex)
                                        }
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                ) {
                    // Line & Column and Auto-Save Status Bar
                    val lineOffsets = remember(uiState.editorValue.text) {
                        EditorState.getLineStartOffsets(uiState.editorValue.text)
                    }
                    val currentLine = remember(uiState.editorValue.selection.start, lineOffsets) {
                        EditorState.getLineNumberForOffset(lineOffsets, uiState.editorValue.selection.start)
                    }
                    val currentColumn = remember(uiState.editorValue.selection.start, lineOffsets) {
                        EditorState.getColumnNumberForOffset(lineOffsets, uiState.editorValue.selection.start)
                    }

                    EditorStatusBar(
                        activeTab = activeTab,
                        line = currentLine,
                        column = currentColumn,
                        isAutoSaving = uiState.isAutoSaving,
                        autoSaveStatusText = uiState.autoSaveStatusText,
                        fontSizeSp = uiState.settings.fontSizeSp,
                        onZoomResetClick = { viewModel.resetZoom() }
                    )

                    // Autocomplete bar if suggestions exist
                    if (uiState.autocompleteSuggestions.isNotEmpty()) {
                        AutocompletePopup(
                            suggestions = uiState.autocompleteSuggestions,
                            onSuggestionClick = { item -> viewModel.applyAutocomplete(item) }
                        )
                    }

                    // Mobile Developer Quick Bar
                    EditorBottomBar(
                        canUndo = uiState.canUndo,
                        canRedo = uiState.canRedo,
                        onUndo = { viewModel.undo() },
                        onRedo = { viewModel.redo() },
                        onTab = { viewModel.insertTab() },
                        onIndent = { viewModel.indentSelection() },
                        onOutdent = { viewModel.dedentSelection() },
                        onInsertSymbol = { sym -> viewModel.insertSymbol(sym) },
                        onSearchClick = { viewModel.toggleSearch() },
                        onGoToLineClick = { viewModel.setShowGoToLineDialog(true) },
                        onZoomOutClick = { viewModel.zoomOut() },
                        onZoomInClick = { viewModel.zoomIn() }
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Tab Bar
                EditorTabBar(
                    tabs = uiState.openTabs,
                    activeIndex = uiState.activeTabIndex,
                    onTabSelected = { idx -> viewModel.selectTab(idx) },
                    onTabClose = { idx -> viewModel.requestCloseTab(idx) },
                    onNewTabClick = { viewModel.setShowNewFileDialog(true) }
                )

                // Search & Replace Bar
                if (uiState.isSearchVisible) {
                    SearchReplaceBar(
                        query = uiState.searchQuery,
                        replaceText = uiState.replaceQuery,
                        matchCase = uiState.matchCase,
                        wholeWord = uiState.wholeWord,
                        useRegex = uiState.useRegex,
                        currentMatchIndex = uiState.activeMatchIndex,
                        totalMatches = uiState.searchMatches.size,
                        isRegexError = uiState.isRegexError,
                        onQueryChange = { q -> viewModel.setSearchQuery(q) },
                        onReplaceChange = { r -> viewModel.setReplaceQuery(r) },
                        onToggleMatchCase = { viewModel.toggleMatchCase() },
                        onToggleWholeWord = { viewModel.toggleWholeWord() },
                        onToggleRegex = { viewModel.toggleRegex() },
                        onNextMatch = { viewModel.nextMatch() },
                        onPreviousMatch = { viewModel.previousMatch() },
                        onReplaceCurrent = { viewModel.replaceCurrentMatch() },
                        onReplaceAll = { viewModel.replaceAllMatches() },
                        onClose = { viewModel.toggleSearch(false) }
                    )
                }

                // Code Editor View
                CodeEditorView(
                    value = uiState.editorValue,
                    onValueChange = { newVal -> viewModel.onEditorValueChanged(newVal) },
                    language = activeLanguage,
                    settings = uiState.settings,
                    theme = syntaxTheme,
                    searchRanges = uiState.searchMatches.map { it.range },
                    activeSearchRangeIndex = uiState.activeMatchIndex,
                    shortcutActions = shortcutActions,
                    scrollToCursorTrigger = uiState.scrollToCursorTrigger,
                    onFontSizeChange = { newSizeSp -> viewModel.setEditorFontSize(newSizeSp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Dialogs
    if (uiState.showNewFileDialog) {
        NewFileDialog(
            initialIsFolder = uiState.newItemInitialIsFolder,
            onConfirm = { name, isFolder -> viewModel.createWorkspaceItem(name, isFolder) },
            onDismiss = { viewModel.setShowNewFileDialog(false) }
        )
    }

    if (uiState.showGoToLineDialog) {
        val offsets = remember(uiState.editorValue.text) {
            EditorState.getLineStartOffsets(uiState.editorValue.text)
        }
        val totalLines = offsets.size
        val currentLine = EditorState.getLineNumberForOffset(offsets, uiState.editorValue.selection.start)
        GoToLineDialog(
            totalLines = totalLines,
            currentLine = currentLine,
            onConfirm = { line -> viewModel.goToLine(line) },
            onDismiss = { viewModel.setShowGoToLineDialog(false) }
        )
    }

    if (uiState.showFilePropertiesDialog) {
        val targetItem = uiState.propertiesTargetItem
        if (targetItem != null) {
            val targetLanguage = LanguageRegistry.detectLanguage(targetItem.name)
            val contentText = if (!targetItem.isDirectory) {
                runCatching { targetItem.file.readText() }.getOrDefault("")
            } else {
                ""
            }
            val lines = if (targetItem.isDirectory) 0 else EditorState.getLineStartOffsets(contentText).size
            val chars = contentText.length
            FilePropertiesDialog(
                file = EditorFile(
                    name = targetItem.name,
                    absolutePath = targetItem.file.absolutePath,
                    fileSize = targetItem.sizeBytes,
                    lastModified = targetItem.lastModified
                ),
                language = targetLanguage,
                lineCount = lines,
                characterCount = chars,
                onDismiss = { viewModel.setShowFilePropertiesDialog(false) }
            )
        } else if (activeTab != null) {
            val lines = EditorState.getLineStartOffsets(uiState.editorValue.text).size
            val chars = uiState.editorValue.text.length
            FilePropertiesDialog(
                file = activeTab.file,
                language = activeLanguage,
                lineCount = lines,
                characterCount = chars,
                onDismiss = { viewModel.setShowFilePropertiesDialog(false) }
            )
        }
    }

    if (uiState.showLanguageDialog) {
        LanguageSelectorDialog(
            currentLanguage = activeLanguage,
            onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
            onDismiss = { viewModel.setShowLanguageDialog(false) }
        )
    }

    if (uiState.showSettingsDialog) {
        SettingsDialog(
            currentSettings = uiState.settings,
            onSaveSettings = { updated -> viewModel.updateSettings(updated) },
            onDismiss = { viewModel.setShowSettingsDialog(false) }
        )
    }

    if (uiState.showShortcutsDialog) {
        KeyboardShortcutsDialog(
            onDismiss = { viewModel.setShowShortcutsDialog(false) }
        )
    }

    if (uiState.tabToCloseIndex != null) {
        val closingTab = uiState.openTabs.getOrNull(uiState.tabToCloseIndex!!)
        ConfirmUnsavedDialog(
            fileName = closingTab?.title ?: "Document",
            onSave = { viewModel.confirmCloseTab(saveChanges = true) },
            onDontSave = { viewModel.confirmCloseTab(saveChanges = false) },
            onCancel = { viewModel.dismissCloseTabDialog() }
        )
    }

    uiState.itemToDelete?.let { item ->
        ConfirmDeleteDialog(
            itemName = item.name,
            isDirectory = item.isDirectory,
            onConfirm = { viewModel.deleteWorkspaceItem(item) },
            onDismiss = { viewModel.setItemToDelete(null) }
        )
    }

    uiState.itemToRename?.let { item ->
        RenameDialog(
            initialName = item.name,
            onConfirm = { newName -> viewModel.renameWorkspaceItem(item, newName) },
            onDismiss = { viewModel.setItemToRename(null) }
        )
    }

    uiState.renameTarget?.let { target ->
        RenameDialog(
            initialName = target.name,
            onConfirm = { newName ->
                when (target) {
                    is RenameTarget.Workspace -> viewModel.renameWorkspaceItem(target.item, newName)
                    is RenameTarget.SafDocument -> viewModel.renameSafDocument(target.uri, newName)
                }
            },
            onDismiss = { viewModel.setRenameTarget(null) }
        )
    }

    uiState.activeSafTreeUri?.let { treeUri ->
        SafTreeBrowserDialog(
            treeUri = treeUri,
            safStorageManager = viewModel.safStorageManager,
            onOpenDocument = { uri -> viewModel.openSafUri(uri) },
            onDismiss = { viewModel.dismissSafTreeBrowser() }
        )
    }

    if (uiState.webRunnerState.isVisible) {
        WebRunnerDialog(
            state = uiState.webRunnerState,
            onDismiss = { viewModel.dismissWebRunner() },
            onActiveTabChanged = { viewModel.setWebRunnerTab(it) },
            onViewportModeChanged = { viewModel.setWebRunnerViewport(it) },
            onLogFilterChanged = { viewModel.setWebRunnerLogFilter(it) },
            onLogSearchChanged = { viewModel.setWebRunnerLogSearch(it) },
            onClearLogs = { viewModel.clearWebRunnerLogs() },
            onAddLogMessage = { viewModel.addWebRunnerLog(it) },
            onPageTitleChanged = { viewModel.setWebRunnerPageTitle(it) }
        )
    }
}
