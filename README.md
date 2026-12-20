<h1 align="center">Null Browser</h1>

<h3 align="center">A calm, private browser for your phone, built on Firefox's engine.</h3>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MPL--2.0-brightgreen" alt="License: MPL-2.0"></a>
  <img src="https://img.shields.io/badge/platform-Android%208.0%2B-3ddc84?logo=android&logoColor=white" alt="Platform: Android 8.0 and newer">
  <img src="https://img.shields.io/badge/engine-GeckoView-ff7139?logo=firefoxbrowser&logoColor=white" alt="Engine: GeckoView">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?logo=kotlin&logoColor=white" alt="Built with Kotlin and Jetpack Compose">
  <img src="https://img.shields.io/badge/status-alpha-orange" alt="Status: alpha">
</p>

<p align="center">
  <a href="https://zen-android.j4515415.workers.dev/"><b>Website</b></a>&nbsp;&nbsp;&nbsp;
  <a href="../../releases"><b>Download</b></a>&nbsp;&nbsp;&nbsp;
  <a href="CONTRIBUTING.md"><b>Contributing</b></a>&nbsp;&nbsp;&nbsp;
  <a href="SECURITY.md"><b>Security</b></a>
</p>

<br>

<p align="center">
  <img src="docs/readme/hero.png" alt="Placeholder for a screenshot of Null Browser showing a web page with the quiet toolbar" width="900">
</p>

> Null Browser is an independent community project. Its design is inspired by Zen Browser. It is not made, endorsed or supported by the Zen Browser team or by Mozilla. "Zen Browser", "Firefox" and "Mozilla" are trademarks of their respective owners; they are named here only to say what this project is inspired by and built on. If you want the real Zen Browser, go to [zen-browser.app](https://zen-browser.app).

**What it is:** an Android browser whose design is inspired by [Zen Browser](https://github.com/zen-browser/desktop), running on GeckoView (the engine inside Firefox) instead of Chrome's.

**Who it is for:** people who like Firefox's engine and a quiet, content-first design, and don't mind trying an early build. It is the author's daily driver, but it has mostly been tested on one phone (a Xiaomi). Expect rough edges, and don't rely on it where a browser bug would hurt.

**Website:** <https://zen-android.j4515415.workers.dev/>

## How to try it

Screenshots are on the way. These are placeholders until the real ones land.

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/readme/step1.png" alt="Placeholder for a screenshot of a web page with the address bar" width="260"><br><sub><b>1. Browse</b><br>The page is the hero; the toolbar stays quiet.</sub></td>
    <td align="center" width="33%"><img src="docs/readme/step2.png" alt="Placeholder for a screenshot of the full-screen tab manager with tab groups" width="260"><br><sub><b>2. Organise tabs</b><br>Tab manager with groups, search and Undo.</sub></td>
    <td align="center" width="33%"><img src="docs/readme/step3.png" alt="Placeholder for a screenshot of the settings screen" width="260"><br><sub><b>3. Make it yours</b><br>Search engine, toolbar position, themes and privacy.</sub></td>
  </tr>
</table>

## Features

- **Tabs:** a full-screen tab manager with page thumbnails, swipe to close with Undo, drag to reorder, tab groups (with colours), tab search, recently closed tabs and an optional "close inactive tabs" setting. A Firefox-style tab strip for wide screens exists but is not checked on a real tablet.
- **Private tabs:** kept in memory only (no history, no thumbnails, nothing written to disk). They can optionally be hidden behind a passcode (Settings > Privacy and security).
- **Everyday browsing:** address bar with suggestions (open tabs, bookmarks, history), bookmarks, history with search, find in page, pull to refresh, link and image long-press menus, downloads with a Downloads screen, "Add to home screen", reader view, full-screen browsing (swipe up to show the address bar) and opening links in other apps.
- **Extensions:** install Firefox add-ons from addons.mozilla.org, with [uBlock Origin](https://github.com/gorhill/uBlock) available from the menu.
- **Passwords:** save and fill logins, stored encrypted on the device.
- **Import from Firefox:** bring over bookmarks, history and logins from a Firefox export.
- **Media and translation:** background audio with a notification, picture-in-picture, and on-device page translation (language models are downloaded when you ask for them).
- **Pages that ask questions:** dropdowns, `alert`/`confirm`/`prompt`, HTTP sign-in dialogs, file pickers and site permission prompts with "Allow once". Location is the most tested; camera, microphone and notifications less so.
- **Settings:** search engine (DuckDuckGo by default, plus Google, Startpage, Brave or your own), HTTPS-only mode, toolbar at the top or bottom, hide toolbar on scroll, delete browsing data, and dark and light themes (light is the less tested one).
- **Privacy:** no account and no usage data sent. Searches go to the engine you choose. Null itself makes only these other network calls: a once-a-day update check against GitHub Releases (on by default, can be turned off in Settings > About), add-on downloads and translation model downloads.

## What is not here (yet)

- **Sync.** There is no Firefox Sync; it needs a Mozilla-registered client ID that this project does not have.
- **Zen desktop extras (not part of Null):** split view, containers, Glance, Mods, Boosts and Live Folders. Some were prototyped early on and have been removed from the UI; none are planned for the near term.
- **Workspaces.** Tab groups replace them.
- **Bookmark folders.** Bookmarks are a flat list.
- **App stores.** There are no Play Store or F-Droid builds.

## Install

Pre-built APKs are on the [Releases](../../releases) page.

- They are **arm64-only** (`arm64-v8a`) and need **Android 8.0 or newer**.
- They are signed with a **debug key**, not a store key. That is fine for trying it out, but an update only installs over a build signed with the same key, and Android will warn you about installing from outside a store.
- The package name is `app.zen.browser`.

## How it works

Null is one Android app (a single Gradle module, `:app`). Compose draws the toolbar, tab manager and settings around a GeckoView surface. GeckoView renders the web page. Room stores tabs, groups, history, bookmarks and logins; DataStore stores preferences; Hilt wires it together.

## Built with

| | |
|---|---|
| Language and UI | Kotlin, Jetpack Compose, Material 3 |
| Web engine | [Mozilla GeckoView](https://mozilla.github.io/geckoview/) |
| Storage | Room (database), DataStore (preferences) |
| Dependency injection | Hilt |
| Build | Gradle, JDK 21, one `geckoview` flavor |

## Build from source

You need:

- **JDK 21**
- **Android SDK** with platform **37.2** (`platforms;android-37.2`; GeckoView 162 needs compileSdk 37.2) and a recent build-tools package
- Internet access on the first build: GeckoView is fetched from `maven.mozilla.org`

```powershell
# Debug build (the "geckoview" flavor is the only one)
.\gradlew.bat :app:assembleGeckoviewDebug

# Unit tests
.\gradlew.bat :app:testGeckoviewDebugUnitTest

# Release build (R8 shrinking; slow, 10 to 25 minutes on a modest PC)
.\gradlew.bat :app:assembleGeckoviewRelease
```

On macOS or Linux use `./gradlew` instead. If your SDK location is not found automatically, create a `local.properties` with `sdk.dir=...` (see `local.properties.example`).

The APK is large because it contains the whole Gecko engine.

## Project layout

```
app/src/main/java/app/zen/browser/
  gecko/        GeckoView sessions, prompts, permissions, extensions, translations
  ui/           Compose screens: main (toolbar, tab manager), settings, history, bookmarks, downloads
  db/           Room database (tabs, groups, history, bookmarks, logins) and DAOs
  prefs/        DataStore preferences
  passwords/    Saved-login storage and encryption
  importer/     Import from Firefox
  model/        Data classes (tabs, groups, bookmarks, history)
  provider/     File provider for opening downloaded files
  service/      Download and media playback services
  updates/      GitHub release update check
  backup/       Local database backup and restore
  onboarding/   First-run welcome
  di/           Hilt modules
```

`DESIGN.md` and `PRODUCT.md` describe the visual design and the product goals. `docs/` holds the contributor workflow, an old UX audit and archived notes. `archive/` holds side projects that are **not** part of the app build.

## Documentation

| | |
|---|---|
| [CONTRIBUTING.md](CONTRIBUTING.md) | How to report bugs and send pull requests |
| [SECURITY.md](SECURITY.md) | How to report a security problem |
| [DESIGN.md](DESIGN.md) and [PRODUCT.md](PRODUCT.md) | Visual design and product goals |
| [AGENTS.md](AGENTS.md) and [docs/WORKFLOW.md](docs/WORKFLOW.md) | Engineering rules and the AI-assisted workflow |
| [NOTICE.md](NOTICE.md) | Third-party licenses |

## Contributing

Bug reports and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first. To report a security problem, see [SECURITY.md](SECURITY.md).

Much of the code was written with AI coding assistants (Claude Code and Codex). Changes are built, unit-tested and checked on a device before a release.

## License

Licensed under the **Mozilla Public License 2.0**. See [LICENSE](LICENSE). New source files should carry the standard MPL header (see CONTRIBUTING.md).

The app bundles GeckoView and other third-party libraries under their own licenses. See [NOTICE.md](NOTICE.md).

## Credits

- [Zen Browser](https://github.com/zen-browser/desktop), the desktop browser whose design inspired this project.
- [Mozilla GeckoView](https://mozilla.github.io/geckoview/), the engine.
- [uBlock Origin](https://github.com/gorhill/uBlock), offered as a one-tap add-on.
