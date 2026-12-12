
<div align="center">
  <img
    src="https://capsule-render.vercel.app/api?type=waving&color=0:080D18,50:123B70,100:087EAA&height=240&section=header&text=ECODE&fontSize=85&fontColor=FFFFFF&fontAlignY=38&desc=Native%20Android%20Code%20Editor%20%7C%20Mobile%20Web%20IDE&descSize=16&descAlignY=60&animation=fadeIn"
    width="100%"
    alt="ECODE Banner"
  />
</div>

<div align="center">

**Native Android Code Editor & Mobile Web IDE Engine**


[![CI Pipeline](https://img.shields.io/badge/Build-GitHub%20Actions-2EA043?style=flat&logo=githubactions&logoColor=white)](.github/workflows/build-apk.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.09-4285F4?style=flat&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Android API](https://img.shields.io/badge/API-24%20to%2036-3DDC84?style=flat&logo=android&logoColor=white)](https://developer.android.com)
[![Offline](https://img.shields.io/badge/Runtime-Offline%20First-0969DA?style=flat)](#security--offline-architecture)

<br/>

[![Telegram](https://img.shields.io/badge/Telegram-t.me%2FEPCD11-2AABEE?style=flat&logo=telegram&logoColor=white)](https://t.me/EPCD11)
[![Discord](https://img.shields.io/badge/Discord-Join%20Community-5865F2?style=flat&logo=discord&logoColor=white)](https://discord.gg/FkssmYFY)
[![GitHub](https://img.shields.io/badge/GitHub-CLXV11-181717?style=flat&logo=github&logoColor=white)](https://github.com/CLXV11)
[![Open Source](https://img.shields.io/badge/Open%20Source-Community%20Driven-2EA043?style=flat&logo=github&logoColor=white)](https://github.com/CLXV11/ECODE)

</div>

---

## Technical Specifications

| Parameter | Specification |
| :--- | :--- |
| **Runtime Target** | Android 7.0 (API 24) through Android 16 (API 36) |
| **Language & Toolchain** | Kotlin 2.2.10 / Android Gradle Plugin 9.1.1 / Coroutines & StateFlow |
| **User Interface** | Jetpack Compose (Material Design 3) with Edge-to-Edge insets and full English / Arabic localization |
| **Storage Architecture** | Internal Workspace + Android Storage Access Framework (SAF Document & Persistent Tree Browser) |
| **Editor Engine** | Multi-language lexer tokenizer, active-line highlighting, bracket matching, and brace-aware formatter |
| **Execution Sandbox** | Integrated WebView runner for HTML, CSS, JavaScript, SVG, and Markdown with two-way JS Console REPL |
| **Verification** | JUnit 4 unit tests, Robolectric JVM tests, Roborazzi snapshot tests, and GitHub Actions CI |

---

## Community & Support

| Channel | Handle | Link |
| :--- | :--- | :--- |
| **Telegram** | `@EPCD11` | [t.me/EPCD11](https://t.me/EPCD11) |
| **Discord** | Community Server | [discord.gg/FkssmYFY](https://discord.gg/FkssmYFY) |
| **Developer** | `CLXV11` | [github.com/CLXV11](https://github.com/CLXV11) |

---

## Supported Languages & Official Emblems

ECODE includes custom vector emblems and syntax tokenizers across 50+ languages, markup formats, and configuration files:

<div align="center">

[![Python](https://img.shields.io/badge/Python-3776AB?style=flat&logo=python&logoColor=white)](https://www.python.org)
[![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![JavaScript](https://img.shields.io/badge/JavaScript-F7DF1E?style=flat&logo=javascript&logoColor=black)](https://developer.mozilla.org/en-US/docs/Web/JavaScript)
[![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=flat&logo=typescript&logoColor=white)](https://www.typescriptlang.org)
[![HTML5](https://img.shields.io/badge/HTML5-E34F26?style=flat&logo=html5&logoColor=white)](https://developer.mozilla.org/en-US/docs/Web/HTML)
[![CSS3](https://img.shields.io/badge/CSS3-1572B6?style=flat&logo=css3&logoColor=white)](https://developer.mozilla.org/en-US/docs/Web/CSS)
[![React](https://img.shields.io/badge/JSX%20%2F%20TSX-20232A?style=flat&logo=react&logoColor=61DAFB)](https://react.dev)
[![Java](https://img.shields.io/badge/Java-ED8B00?style=flat&logo=openjdk&logoColor=white)](https://www.oracle.com/java)
[![C++](https://img.shields.io/badge/C%2B%2B-00599C?style=flat&logo=c%2B%2B&logoColor=white)](https://isocpp.org)
[![C#](https://img.shields.io/badge/C%23-239120?style=flat&logo=csharp&logoColor=white)](https://dotnet.microsoft.com)
[![Rust](https://img.shields.io/badge/Rust-000000?style=flat&logo=rust&logoColor=white)](https://www.rust-lang.org)
[![Go](https://img.shields.io/badge/Go-00ADD8?style=flat&logo=go&logoColor=white)](https://go.dev)
[![PHP](https://img.shields.io/badge/PHP-777BB4?style=flat&logo=php&logoColor=white)](https://www.php.net)
[![Ruby](https://img.shields.io/badge/Ruby-CC342D?style=flat&logo=ruby&logoColor=white)](https://www.ruby-lang.org)
[![Swift](https://img.shields.io/badge/Swift-FA7343?style=flat&logo=swift&logoColor=white)](https://swift.org)
[![Dart](https://img.shields.io/badge/Dart-0175C2?style=flat&logo=dart&logoColor=white)](https://dart.dev)
[![SQL](https://img.shields.io/badge/SQL-336791?style=flat&logo=postgresql&logoColor=white)](https://www.postgresql.org)
[![Markdown](https://img.shields.io/badge/Markdown-000000?style=flat&logo=markdown&logoColor=white)](https://daringfireball.net/projects/markdown/)
[![JSON](https://img.shields.io/badge/JSON-000000?style=flat&logo=json&logoColor=white)](https://www.json.org)
[![Shell](https://img.shields.io/badge/Shell%20%2F%20Bash-4EAA25?style=flat&logo=gnubash&logoColor=white)](https://www.gnu.org/software/bash/)

</div>

---

## Architectural Blueprint

```
+--------------------------------------------------------------------------+
|                        Android 7.0 - 16 Runtime                          |
+--------------------------------------------------------------------------+
                                    |
                                    v
+--------------------------------------------------------------------------+
|                       Jetpack Compose UI (M3)                            |
|                                                                          |
|   +------------------------------------------------------------------+   |
|   |  TopAppBar: Language Selector Pill / Web Run / Save / Menu       |   |
|   +------------------------------------------------------------------+   |
|   |  EditorTabBar: Auto-Scrolling Tabs & Modified Indicators         |   |
|   +------------------------------------------------------------------+   |
|   |  SearchReplaceBar: Regex Validation / Whole-Word / Match Case    |   |
|   +------------------------------------------------------------------+   |
|   |  CodeEditorView: Line Gutter / Active Line / Fast Scroller       |   |
|   +------------------------------------------------------------------+   |
|   |  EditorBottomBar: Undo / Redo / Indent / Quick Developer Symbols |   |
|   +------------------------------------------------------------------+   |
|   |  EditorStatusBar: Save Status / Line & Column / Encoding         |   |
|   +------------------------------------------------------------------+   |
|   |  FileExplorerDrawer: Internal Workspace / Recents / SAF Trees    |   |
|   +------------------------------------------------------------------+   |
+--------------------------------------------------------------------------+
                                    |
                                    v
+--------------------------------------------------------------------------+
|                     State Management & ViewModels                        |
|                                                                          |
|   - EditorViewModel (StateFlow<EditorUiState>, Tab & Workspace I/O)      |
|   - AutoSaveManager (Debounced Snapshot Recovery & Storage Sync)         |
|   - EditorShortcuts (Hardware Keyboard Shortcut Dispatching)             |
+--------------------------------------------------------------------------+
                                    |
                                    v
+--------------------------------------------------------------------------+
|                        Engine Core & Services                            |
|                                                                          |
|   - SyntaxHighlighter & SyntaxVisualTransformation                       |
|   - SimpleCodeFormatter (JSON & Brace-Aware Code Formatter)              |
|   - SearchEngine (Regex, Whole-Word, Case-Sensitive Find & Replace)      |
|   - WebRunnerContentBuilder & WebConsoleBridge (WebView + JS REPL)       |
|   - SafStorageManager (Scoped Document & Tree Navigation)                |
+--------------------------------------------------------------------------+
```

---

## Functional Capabilities

### 1. Code Editor Engine
- Syntax highlighting across 50+ programming, web, systems, and config languages with shebang detection.
- Synchronized line numbers gutter, active-line highlight, matching bracket highlights, and fast-scroll scrubber overlay.
- Brace-aware code indentation formatter for C-family, Kotlin, Java, JavaScript/TypeScript, Rust, Go, and JSON pretty-printing.
- Regex Find & Replace with live invalid-regex feedback, whole-word toggle, match case toggle, and smooth cursor scrolling.
- Undo/Redo history stack, keyword autocomplete bar, and full RTL interface support with enforced LTR code editing.

### 2. Live Web Runner & Console REPL
- Built-in WebView sandbox for HTML, CSS, JavaScript/MJS, SVG, and Markdown files.
- Live split view and console panel capturing `console.log`, `console.info`, `console.warn`, and `console.error` with severity filtering.
- Interactive JavaScript REPL input bar for evaluating expressions directly against the active WebView context.
- Responsive viewport presets (`Responsive`, `Mobile 375dp`, `Tablet 768dp`) and external browser export.

### 3. Storage Access Framework (SAF) & Auto-Save
- Scoped Storage compliant external file open (`OpenDocument`), create (`CreateDocument`), and tree browsing (`OpenDocumentTree`) with parent folder navigation.
- Internal workspace explorer with create, rename, delete, share (`FileProvider`), properties inspection, and recent files tracking.
- Configurable auto-save snapshots and optional auto-sync to disk to protect unsaved edits across sessions.

### 4. Editor Themes & Localization
- **Pitch Black (OLED)** (`#000000`): Pure black canvas optimized for AMOLED displays.
- **Dark** (`#161B22`): Low-glare dark slate surface with high-contrast syntax tokens.
- **Light** (`#FFFFFF`): Crisp daylight palette for bright environments.
- **System Follow**: Dynamically switches between Pitch Black and Light based on the Android system theme.
- **Bilingual UI**: Instant switching between English, Arabic, and System language without restarting.

---

## Hardware Keyboard Shortcuts

| Combination | Action |
| :--- | :--- |
| `Ctrl + S` | Save active file |
| `Ctrl + Shift + S` | Save as / Export external document |
| `Ctrl + N` | Create new file |
| `Ctrl + W` | Close active tab |
| `Ctrl + R` | Run / Preview active web file |
| `Ctrl + ,` | Open Settings dialog |
| `Ctrl + F` / `Ctrl + H` | Toggle Find & Replace bar |
| `Ctrl + G` | Jump to line number |
| `Ctrl + Z` | Undo edit |
| `Ctrl + Y` / `Ctrl + Shift + Z` | Redo edit |
| `Ctrl + A` | Select all text |
| `Ctrl + /` | Toggle line comment |
| `Ctrl + D` | Duplicate current line or selection |
| `Ctrl + Shift + K` | Delete current line |
| `Tab` / `Shift + Tab` | Indent / Outdent selection |

---

## GitHub Actions Automated APK Pipeline

Reproducible CI builds are configured in `.github/workflows/build-apk.yml`.

1. **Automated Triggers**: Runs on `push` and `pull_request` to `main` and `master`.
2. **Tag Releases**: Pushing a version tag (`v*`) compiles the APK and publishes a GitHub Release automatically.
3. **Manual Dispatch**: Configurable `build_type` (`debug`, `release`, `both`), `run_tests` toggle, and `create_release` flag.
4. **Build Artifacts**: Uploads the `ECODE-Android-APK` bundle (`ECODE-debug.apk`, optional `ECODE-release.apk`, and `SHA256SUMS.txt`) with 14-day retention.

---

## Local Build & Testing

### Requirements
- JDK 21 (Temurin or OpenJDK)
- Android SDK Platform 36 (`compileSdk = 36`, `minSdk = 24`)

### Commands

```bash
# 1. Clone repository
git clone https://github.com/CLXV11/ECODE.git
cd ECODE

# 2. Grant execute permissions to Gradle wrapper
chmod +x gradlew

# 3. Run unit, Robolectric, and Roborazzi tests
./gradlew :app:testDebugUnitTest

# 4. Assemble Debug APK
./gradlew :app:assembleDebug

# Output path:
# app/build/outputs/apk/debug/app-debug.apk
```

---

## Security & Offline Architecture

- **Zero Trackers**: No analytics SDKs, telemetry, or remote tracking.
- **Offline First**: Code editing, formatting, syntax highlighting, and workspace management run locally without internet access.
- **Least Privilege**: Uses scoped SAF URI permissions and `FileProvider` sharing without requesting broad external storage permissions.

---

## License

This project is open source. See the repository license terms if applicable.
