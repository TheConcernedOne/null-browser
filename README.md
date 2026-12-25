<p align="center">
  <img src="docs/readme/app-icon.svg" alt="Pocket Zen app icon: nested pentagons on a dark tile" width="112" height="112">
</p>

<h1 align="center">Pocket Zen</h1>

<p align="center">A calm, private browser for Android, built on Firefox's engine.</p>

<p align="center">
  <a href="https://github.com/oauracle/pocket-zen/releases/latest"><b>Download</b></a>&nbsp;&nbsp;·&nbsp;&nbsp;<a href="https://pocket-zen.pages.dev/">Website</a>&nbsp;&nbsp;·&nbsp;&nbsp;<a href="https://github.com/oauracle/pocket-zen/releases">Releases</a>
</p>

<p align="center">
  <a href="https://github.com/oauracle/pocket-zen/releases/latest"><img src="https://img.shields.io/github/v/release/oauracle/pocket-zen?label=release" alt="Latest release"></a>
  <a href="https://github.com/oauracle/pocket-zen/releases"><img src="https://img.shields.io/github/downloads/oauracle/pocket-zen/total" alt="Total downloads"></a>
  <a href="https://github.com/oauracle/pocket-zen/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/oauracle/pocket-zen/ci.yml?branch=master&label=build" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?logo=kotlin&logoColor=white" alt="Built with Kotlin and Jetpack Compose">
  <img src="https://img.shields.io/badge/engine-GeckoView-FF7139?logo=firefoxbrowser&logoColor=white" alt="Engine: GeckoView">
</p>

<p align="center">
  <img src="docs/readme/shot-newtab.png" alt="New tab page with Essentials" width="24%">
  <img src="docs/readme/shot-tabs.png" alt="Tab manager" width="24%">
  <img src="docs/readme/shot-private.png" alt="Private tab" width="24%">
  <img src="docs/readme/shot-appearance.png" alt="Appearance settings" width="24%">
</p>

<h2 align="center">Features</h2>

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/panel-features-1-dark.png"><img src="docs/readme/panel-features-1-light.png" alt="Essentials and new tab: Your sites, bookmarks or a blank page. Tabs: Groups, pins, Undo, locked groups. Glance: Peek at a link without leaving the page. Compact mode: One setting for how much toolbar you see. Bookmarks: Folders, and a new-tab page to match. Add-ons and Mods: uBlock Origin and layout options. Home screen: Search widget and icon shortcuts." width="380"></picture><picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/panel-features-2-dark.png"><img src="docs/readme/panel-features-2-light.png" alt="Private tabs: Not saved; lock some with a passcode. Passwords: Encrypted, with autofill and generator. Privacy: Tracking protection and clear on exit. Backup: To a file, with an optional password. Your look: Light or dark, a colour dial, grain. Reading: Reader, translation, save as PDF. Downloads: Pause, resume and retry." width="380"></picture>
</p>

<p align="center">No account, and the app sends no usage data. The engine still downloads Safe Browsing lists,<br>and Android may back up your settings, tabs, history and bookmarks. Details are in the <a href="PRIVACY.md">privacy notice</a>.</p>

<h2 align="center">Coming soon</h2>

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/panel-soon-1-dark.png"><img src="docs/readme/panel-soon-1-light.png" alt="Boosts: Make a site look and read your way. Split view: Two pages on one screen." width="380"></picture>
</p>

## Install

1. Download `pocket-zen-v1.2.0.apk` (102 MB) from [Releases](https://github.com/oauracle/pocket-zen/releases/latest).
2. Open it and allow installs from that source.

Coming from v0.6.1 or older? This version is signed with a different key, so Android will not install it over those. Uninstalling the old app deletes its tabs, bookmarks, passwords and settings.

Needs Android 8.0+ and an arm64 phone. Debug-signed, so Android will warn you and updates only install over builds signed with the same key. SHA-256 is in the release notes.

<details>
<summary><b>Build from source</b></summary>

You need JDK 21 and the Android SDK with platform 37.2. The first build downloads GeckoView from `maven.mozilla.org`.

```sh
./gradlew :app:assembleGeckoviewDebug        # debug APK
./gradlew :app:testGeckoviewDebugUnitTest    # unit tests
```

On Windows use `.\gradlew.bat`. Copy `local.properties.example` to `local.properties` if the SDK is not found.

Main folders in `app/src/main/java/app/zen/browser/`:

```text
ui/                          Compose screens
gecko/                       GeckoView sessions, prompts, extensions
db/ prefs/ passwords/        Room, DataStore, encrypted logins
importer/ service/ updates/  Firefox import, downloads, update check
```

</details>

## Documentation

**Use it** &nbsp; [Website](https://pocket-zen.pages.dev/) · [Releases and notes](https://github.com/oauracle/pocket-zen/releases) · [Install](#install)

**Build it** &nbsp; [Design](DESIGN.md) · [Product goals](PRODUCT.md)

**Contribute** &nbsp; [Contributing](CONTRIBUTING.md) · [Rules for people and agents](AGENTS.md) · [Claude Code guide](CLAUDE.md) · [Agent workflow](docs/WORKFLOW.md) · [Security](SECURITY.md)

**Project** &nbsp; [Roadmap](orchestration/MVP.md) · [State](orchestration/STATE.md) · [Decisions](orchestration/DECISIONS.md) · [Bug log](orchestration/BUGLOG.md) · [License](LICENSE) · [Third-party notices](NOTICE.md) · [Privacy notice](PRIVACY.md)

## Credits

Design ideas from [Zen Browser](https://github.com/zen-browser/desktop), engine by [Mozilla GeckoView](https://mozilla.github.io/geckoview/), ad blocking by [uBlock Origin](https://github.com/gorhill/uBlock). "Zen Browser", "Firefox" and "Mozilla" are trademarks of their respective owners, named only to say what this project is inspired by and built on. For the real Zen Browser, see [zen-browser.app](https://zen-browser.app). Much of the code was written with AI coding assistants.
