# zen-android (unofficial)

An Android browser built on **GeckoView** (Firefox's engine), written in **Kotlin** and **Jetpack Compose**, and inspired by the look and feel of [Zen Browser](https://github.com/zen-browser/desktop).

> **This is an unofficial community project.** It is not made, endorsed or supported by the Zen Browser team or by Mozilla. "Zen Browser", "Firefox" and "Mozilla" are trademarks of their respective owners; they are named here only to say what this project is inspired by and built on. If you want the real Zen Browser, go to [zen-browser.app](https://zen-browser.app).

**Status: alpha.** It is the author's daily driver and it works, but it has mostly been tested on one phone (a Xiaomi). Expect rough edges, and please don't rely on it for anything where a browser bug would hurt.

## What works today

- **Tabs:** a full-screen tab manager with page thumbnails, swipe to close with Undo, drag to reorder, tab groups (with colours), tab search, recently closed tabs, and an optional "close inactive tabs" setting. There is also a Firefox-style tab strip for wide screens (not yet checked on a real tablet).
- **Private tabs:** kept in memory only (no history, no thumbnails, nothing written to disk). They can optionally be hidden behind a passcode that you set in Settings > Privacy and security.
- **Everyday browsing:** address bar with suggestions (open tabs, bookmarks, history), bookmarks, history with search, find in page, pull to refresh, link and image long-press menus, downloads (with a Downloads screen), "Add to home screen", and opening links in other apps.
- **Pages that ask questions:** dropdowns, `alert`/`confirm`/`prompt`, HTTP sign-in dialogs, file pickers, and site permission prompts with "Allow once" (location is the most tested; camera, microphone and notifications less so).
- **Settings:** search engine (DuckDuckGo by default, plus Google, Startpage, Brave or your own), HTTPS-only mode, toolbar at the top or bottom, hide toolbar on scroll, delete browsing data, and dark and light themes (light is the less tested one).
- **No accounts and no sync.** Your data stays on the device. Searches go to the engine you choose.

## What is not here (yet)

Extensions, sync, split view, workspaces, containers, and most of Zen desktop's extras (Glance, Mods, Boosts, Live Folders). Some of these were prototyped early on and have been removed from the UI; none are planned for the near term.

## Install

Pre-built APKs are on the [Releases](../../releases) page.

- They are **arm64-only** (`arm64-v8a`) and need **Android 8.0 or newer**.
- They are signed with a **debug key**, not a store key. That is fine for trying it out, but it means an update only installs over a build signed with the same key, and Android will warn you about installing from outside a store.
- The package name is `app.zen.browser`.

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

# Release build (R8 shrinking; slow, 30+ minutes on a modest PC)
.\gradlew.bat :app:assembleGeckoviewRelease
```

On macOS or Linux use `./gradlew` instead. If your SDK location is not found automatically, create a `local.properties` with `sdk.dir=...` (see `local.properties.example`).

The APK is large (about 200 MB) because it contains the whole Gecko engine.

## Project layout

```
app/src/main/java/app/zen/browser/
  gecko/     GeckoView sessions, prompts, permissions, downloads glue
  ui/        Compose screens: main (toolbar, tab manager), settings, history, bookmarks
  db/        Room database (tabs, groups, history, bookmarks) and DAOs
  prefs/     DataStore preferences
  service/   Download service
  backup/    Local database export/restore helpers
  di/        Hilt modules
```

`DESIGN.md` and `PRODUCT.md` describe the visual design and the product goals. `docs/` holds an old UX audit and archived build-investigation notes. `archive/` holds side projects that are **not** part of the app build.

## Contributing

Bug reports and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first. To report a security problem, see [SECURITY.md](SECURITY.md).

Much of the code was written with AI coding assistants (Claude Code and Codex). The notes on that workflow are in `AGENTS.md` and `orchestration/`. Changes are built, unit-tested and checked on a device before a release.

## License

This project is licensed under the **Mozilla Public License 2.0**. See [LICENSE](LICENSE). New source files should carry the standard MPL header (see CONTRIBUTING.md).

The app bundles GeckoView and other third-party libraries under their own licenses. See [NOTICE.md](NOTICE.md).

## Credits

- [Zen Browser](https://github.com/zen-browser/desktop), the desktop browser whose design this project borrows ideas from.
- [Mozilla GeckoView](https://mozilla.github.io/geckoview/), the engine.
