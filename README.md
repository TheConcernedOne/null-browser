# Zen Browser for Android

A native Android port of [Zen Browser](https://github.com/zen-browser/desktop) built on **GeckoView** (Firefox's Android engine) with **Kotlin** and **Jetpack Compose**.

## Features Ported from Desktop

| Feature | Status | Implementation |
|---------|--------|----------------|
| **Workspaces (Spaces)** | ✅ Planned | Room DB + Compose UI |
| **Vertical Tabs & Folders** | ✅ Planned | Compose Sidebar + Drag-drop |
| **Compact Mode** | ✅ Planned | Auto-hide toolbar/sidebar |
| **Split View** | ✅ Planned | Multi-pane Compose layout |
| **Glance Mode** | ✅ Planned | Tab/link previews on long-press |
| **Mods System** | ✅ Planned | CSS/JS injection via GeckoView |
| **Boosts (Per-domain CSS)** | ✅ Planned | Domain-matched CSS injection |
| **Space Routing** | ✅ Planned | URL pattern → Workspace rules |
| **Live Folders** | ✅ Planned | Background workers + API fetch |
| **Extensions (WebExtensions)** | ✅ Planned | GeckoView WebExtension API |
| **Firefox Sync** | ✅ Planned | FxA integration |
| **Theming/Tokens** | ✅ Planned | Material3 + Custom tokens |
| **Privacy Features** | ✅ Planned | Tracking protection, DoH, HTTPS-only |

## Architecture

```
app/
├── src/main/
│   ├── java/app/zen/browser/
│   │   ├── ZenBrowserApp.kt          # Application + GeckoRuntime init
│   │   ├── prefs/ZenPrefs.kt         # Type-safe DataStore preferences
│   │   ├── model/                    # Room entities (Tab, Workspace, etc.)
│   │   ├── db/                       # Room database + DAOs
│   │   ├── gecko/ZenGeckoSession.kt  # GeckoView session wrapper
│   │   ├── ui/
│   │   │   ├── main/                 # MainActivity + BrowserScreen
│   │   │   └── settings/             # SettingsActivity + ViewModel
│   │   ├── service/                  # Background workers (Sync, LiveFolders)
│   │   ├── receiver/BootReceiver.kt  # Boot-completed scheduling
│   │   ├── provider/ZenFileProvider.kt
│   │   ├── backup/ZenBackupAgent.kt
│   │   └── di/AppModule.kt           # Hilt DI modules
│   ├── res/
│   │   ├── values/strings.xml
│   │   ├── values/colors.xml
│   │   ├── values/themes.xml
│   │   ├── xml/backup_rules.xml
│   │   ├── xml/data_extraction_rules.xml
│   │   └── xml/file_paths.xml
│   └── AndroidManifest.xml
├── build.gradle.kts
├── proguard-rules.pro
└── gradle.properties
```

## Building

### Prerequisites

- **JDK 21** (required for AGP 8.7+)
- **Android SDK 34** (compileSdk)
- **NDK** (for GeckoView native libs)

### Setup

```bash
# Clone and build
git clone <this-repo>
cd zen-android

# Debug build
./gradlew assembleDebug

# Release build (requires signing config)
./gradlew assembleRelease
```

### GeckoView Version

GeckoView is pinned to match Zen Desktop's Firefox version (currently **153**):

```kotlin
// app/build.gradle.kts
val geckoview_version = "153.0.20250801094322"
implementation("org.mozilla.geckoview:geckoview:$geckoview_version")
```

Update when Zen Desktop rebases to a new Firefox version.

## Key Implementation Details

### GeckoView Integration

`ZenGeckoSession` wraps `GeckoSession` with Zen-specific settings:
- Desktop user agent by default
- Strict tracking protection
- Third-party cookies blocked
- WebExtensions support
- Custom CSS/JS injection for Mods/Boosts

### Preferences System

Mirrors desktop `zen.yaml` structure using **DataStore Preferences**:
```kotlin
// Type-safe keys
object ZenPrefs {
    object General {
        val COMPACT_MODE = booleanPreferencesKey("zen.general.compact_mode", false)
        val VERTICAL_TABS = booleanPreferencesKey("zen.general.vertical_tabs", true)
    }
    // ... 20+ preference categories
}
```

### Database Schema

Room entities for all Zen data:
- `Tab` - with workspace, folder hierarchy, pinned state
- `TabFolder` - nested folder support
- `Workspace` - spaces with custom settings
- `Mod` / `Boost` - CSS/JS modifications
- `SpaceRoutingRule` - URL → workspace mapping
- `LiveFolderSource` - dynamic folder sources
- `Extension` - WebExtension metadata

### UI Architecture

- **MainActivity** - Single activity, Compose navigation
- **BrowserScreen** - Toolbar + Sidebar (vertical tabs) + GeckoView + Bottom toolbar
- **VerticalTabsSidebar** - Pinned tabs, folders, regular tabs with drag-drop
- **SplitViewOverlay** - Horizontal/vertical/grid multi-pane layouts
- **SettingsActivity** - Categorized settings matching desktop

### Background Work

WorkManager workers for:
- **SyncWorker** - Firefox Sync (15 min periodic)
- **LiveFolderRefreshWorker** - Live folder updates (60 min periodic)
- **BootReceiver** - Reschedules workers on boot

## Porting Desktop Features

### CSS/JS Injection (Mods & Boosts)

```kotlin
// In ZenGeckoSession
fun injectCSS(css: String) {
    val script = """
        (function() {
            var style = document.createElement('style');
            style.textContent = ${jsonEncode(css)};
            style.setAttribute('data-zen-injected', 'true');
            document.head.appendChild(style);
        })();
    """
    evaluateJavaScript(script) { _ -> }
}
```

### Extensions

GeckoView's `WebExtensionController` handles MV3 extensions:
```kotlin
fun installExtension(extension: WebExtension): Boolean {
    return extensionController.install(extension)
}
```

### Workspace Routing

```kotlin
// Match URL patterns to workspaces
data class SpaceRoutingRule(
    val pattern: String,  // "github.com/*" or regex
    val workspaceId: String,
    val isRegex: Boolean = false,
    val priority: Int = 0
)
```

## Development

### Running Tests

```bash
./gradlew test          # Unit tests
./gradlew connectedAndroidTest  # Instrumented tests
```

### Linting

```bash
./gradlew lint
```

### Generating Release Build

```bash
# Configure signing in local.properties or gradle.properties
./gradlew bundleRelease
```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Follow Kotlin/Android coding conventions
4. Add tests for new features
5. Submit a PR

## License

Mozilla Public License 2.0 - same as Zen Desktop.

## Related

- [Zen Browser Desktop](https://github.com/zen-browser/desktop)
- [GeckoView Documentation](https://mozilla.github.io/geckoview/)
- [Fenix (Firefox Android)](https://github.com/mozilla-mobile/fenix)