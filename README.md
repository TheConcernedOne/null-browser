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

<table align="center">
  <tr><td><b>Essentials</b></td><td>Up to 8 favourite sites on the new-tab page</td></tr>
  <tr><td><b>Tabs</b></td><td>Groups, pinned tabs, thumbnails, search and Undo</td></tr>
  <tr><td><b>Private tabs</b></td><td>Not saved, and can be hidden behind a passcode</td></tr>
  <tr><td><b>Full-screen browsing</b></td><td>The page fills the screen; swipe up for the address bar</td></tr>
  <tr><td><b>Add-ons</b></td><td>uBlock Origin and other Firefox add-ons</td></tr>
  <tr><td><b>Privacy</b></td><td>Tracking protection, cookie controls and HTTPS-Only mode</td></tr>
  <tr><td><b>Passwords</b></td><td>Saved and encrypted on the phone, with autofill</td></tr>
  <tr><td><b>Import from Firefox</b></td><td>Bookmarks, history and passwords</td></tr>
  <tr><td><b>Reader view and translation</b></td><td>Clean articles, and pages translated on the phone</td></tr>
  <tr><td><b>Media</b></td><td>Background audio and picture-in-picture</td></tr>
  <tr><td><b>Your look</b></td><td>Light and dark, five accent colours, toolbar at the top or bottom</td></tr>
</table>

<p align="center">No account and no usage data. Besides the pages you visit and the search engine you choose,<br>the app only calls out for a daily update check (can be turned off), add-ons and translation models.</p>

<h2 align="center">Coming soon</h2>

<table align="center">
  <tr><td><b>Glance</b></td><td>Peek at a link without leaving the page</td></tr>
  <tr><td><b>Compact mode</b></td><td>One simple setting for how much toolbar you see</td></tr>
  <tr><td><b>Everyday extras</b></td><td>Launcher shortcuts, save as PDF, clear data on exit, desktop site per website</td></tr>
  <tr><td><b>Bookmark folders</b></td><td>And a new-tab page to match</td></tr>
  <tr><td><b>Mods</b></td><td>Built-in options for layout, reading and gestures</td></tr>
</table>

<h2 align="center">Install</h2>

<p align="center">
  Download <code>pocket-zen-v1.0.0.apk</code> (101 MB) from <a href="https://github.com/oauracle/pocket-zen/releases/latest">Releases</a>, open it, and allow installs from that source.<br>
  Needs Android 8.0 or newer and an arm64 phone.
</p>

<p align="center">
  Already have Null Browser or Zen Android? Install this over it to keep your tabs and settings.<br>
  Older versions cannot announce this update, because the project moved.
</p>

<p align="center">Debug-signed, so Android will warn you, and updates only install over builds signed with the same key.<br>SHA-256 is in the release notes.</p>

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

<h2 align="center">Documentation</h2>

<p align="center"><b>Use it</b> &nbsp; <a href="https://pocket-zen.pages.dev/">Website</a> · <a href="https://github.com/oauracle/pocket-zen/releases">Releases and notes</a> · <a href="#install">Install</a></p>

<p align="center"><b>Build it</b> &nbsp; <a href="DESIGN.md">Design</a> · <a href="PRODUCT.md">Product goals</a></p>

<p align="center"><b>Contribute</b> &nbsp; <a href="CONTRIBUTING.md">Contributing</a> · <a href="AGENTS.md">Rules for people and agents</a> · <a href="CLAUDE.md">Claude Code guide</a> · <a href="docs/WORKFLOW.md">Agent workflow</a> · <a href="SECURITY.md">Security</a></p>

<p align="center"><b>Project</b> &nbsp; <a href="orchestration/MVP.md">Roadmap</a> · <a href="orchestration/STATE.md">State</a> · <a href="orchestration/DECISIONS.md">Decisions</a> · <a href="orchestration/BUGLOG.md">Bug log</a> · <a href="LICENSE">License</a> · <a href="NOTICE.md">Third-party notices</a> · <a href="PRIVACY.md">Privacy notice</a></p>

<h2 align="center">Credits</h2>

<p align="center">Design ideas from <a href="https://github.com/zen-browser/desktop">Zen Browser</a>, engine by <a href="https://mozilla.github.io/geckoview/">Mozilla GeckoView</a>, ad blocking by <a href="https://github.com/gorhill/uBlock">uBlock Origin</a>. "Zen Browser", "Firefox" and "Mozilla" are trademarks of their respective owners, named only to say what this project is inspired by and built on. For the real Zen Browser, see <a href="https://zen-browser.app">zen-browser.app</a>. Much of the code was written with AI coding assistants.</p>
