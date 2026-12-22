<p align="center">
  <img src="docs/readme/app-icon.svg" alt="Pocket Zen app icon: nested pentagons on a dark tile" width="112" height="112">
</p>

<h1 align="center">Pocket Zen</h1>

<p align="center">A calm, private browser for Android, built on Firefox's engine.</p>

<p align="center">
  <a href="https://github.com/oauracle/pocket-zen/releases/latest"><b>Download</b></a>&nbsp;&nbsp;·&nbsp;&nbsp;<a href="https://zen-android.j4515415.workers.dev/">Website</a>&nbsp;&nbsp;·&nbsp;&nbsp;<a href="https://github.com/oauracle/pocket-zen/releases">Releases</a>
</p>

<p align="center">
  <a href="LICENSE"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/chip-license-dark.svg"><img src="docs/readme/chip-license-light.svg" alt="License: MPL-2.0" width="118" height="22"></picture></a>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/chip-platform-dark.svg"><img src="docs/readme/chip-platform-light.svg" alt="Platform: Android 8.0 and newer" width="96" height="22"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/chip-engine-dark.svg"><img src="docs/readme/chip-engine-light.svg" alt="Engine: GeckoView" width="125" height="22"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/chip-kotlin-dark.svg"><img src="docs/readme/chip-kotlin-light.svg" alt="Built with Kotlin and Jetpack Compose" width="111" height="22"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/chip-status-dark.svg"><img src="docs/readme/chip-status-light.svg" alt="Status: alpha" width="94" height="22"></picture>
  <a href="https://github.com/oauracle/pocket-zen/releases/latest"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/chip-release-dark.svg"><img src="docs/readme/chip-release-light.svg" alt="Latest release: v1.0.0" width="105" height="22"></picture></a>
</p>

<p align="center">Independent community project with a design inspired by Zen Browser. Not made, endorsed or supported by the Zen Browser team or Mozilla</p>

## Features

<p>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/features-1-dark.svg"><img src="docs/readme/features-1-light.svg" alt="Tabs and groups: thumbnails, search, Undo. Private tabs: in memory, optional passcode. Add-ons: Firefox add-ons, uBlock Origin. Passwords: encrypted on the device." width="330"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/features-2-dark.svg"><img src="docs/readme/features-2-light.svg" alt="Import from Firefox: bookmarks, history, logins. Media: background audio and picture-in-picture. Translation: on-device, per page. No account, no usage data." width="330"></picture>
</p>

Besides the pages you visit and the search engine you choose, the app only calls out for a daily update check (can be turned off), add-on downloads and translation models.

## Screenshots

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/readme/phones-dark.svg"><img src="docs/readme/phones-light.svg" alt="Three phone screens, screenshots coming soon: browsing, tab manager, settings" width="600"></picture>
</p>

<p align="center">Browse, tabs and settings. Real screenshots coming soon.</p>

## Install

1. Download `pocket-zen-v1.0.0.apk` (101 MB) from [Releases](https://github.com/oauracle/pocket-zen/releases/latest).
2. Open it and allow installs from that source.

Already have Null Browser or Zen Android? Install this over it to keep your tabs and settings. Older versions cannot announce this update, because the project moved.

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

**Use it** &nbsp; [Website](https://zen-android.j4515415.workers.dev/) · [Releases and notes](https://github.com/oauracle/pocket-zen/releases) · [Install](#install)

**Build it** &nbsp; [Design](DESIGN.md) · [Product goals](PRODUCT.md)

**Contribute** &nbsp; [Contributing](CONTRIBUTING.md) · [Rules for people and agents](AGENTS.md) · [Claude Code guide](CLAUDE.md) · [Agent workflow](docs/WORKFLOW.md) · [Security](SECURITY.md)

**Project** &nbsp; [Roadmap](orchestration/MVP.md) · [State](orchestration/STATE.md) · [Decisions](orchestration/DECISIONS.md) · [Bug log](orchestration/BUGLOG.md) · [License](LICENSE) · [Third-party notices](NOTICE.md) · [Privacy notice](PRIVACY.md)

## Credits

Design ideas from [Zen Browser](https://github.com/zen-browser/desktop), engine by [Mozilla GeckoView](https://mozilla.github.io/geckoview/), ad blocking by [uBlock Origin](https://github.com/gorhill/uBlock). "Zen Browser", "Firefox" and "Mozilla" are trademarks of their respective owners, named only to say what this project is inspired by and built on. For the real Zen Browser, see [zen-browser.app](https://zen-browser.app). Much of the code was written with AI coding assistants.
