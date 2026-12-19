<img src="docs/design/readme-mock/assets/app-icon.svg" alt="zen-android app icon: three concentric rings" width="48" height="48">

# zen-android

A calm, Zen-style browser for Android, built on Firefox's engine.

> **Unofficial community project.** Not made, endorsed or supported by the Zen Browser team or by Mozilla. For the real Zen Browser, go to [zen-browser.app](https://zen-browser.app).

**v0.6.1 alpha** · Android 8.0+, arm64 · GeckoView 162 · MPL-2.0

It is the author's daily driver, but most testing has been on one phone. Expect rough edges, and don't rely on it where a browser bug would hurt.

[Download v0.6.1](../../releases/latest) · [Website](https://zen-android.j4515415.workers.dev/) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md)

## What you get

| Area | In v0.6.1 |
| --- | --- |
| **Tabs** | Full-screen tab manager with thumbnails, groups, search, drag to reorder, Undo on close |
| **Private tabs** | Memory only, nothing written to disk; optional passcode |
| **Browsing** | Suggestions from tabs, bookmarks and history; find in page; downloads; reader view; full-screen mode; add to home screen |
| **Add-ons** | Firefox add-ons from addons.mozilla.org; [uBlock Origin](https://github.com/gorhill/uBlock) from the menu |
| **Passwords** | Save and fill logins, encrypted on the device |
| **Import** | Bookmarks, history and logins from a Firefox export |
| **Media** | Background audio, picture-in-picture, on-device page translation |
| **Privacy** | No account, no usage data. Only extra calls: a daily update check (can be turned off), add-ons, translation models |
| **Less tested** | Light theme, tablet tab strip, TalkBack actions, camera, microphone and notification prompts, opening real files from Downloads |

## What is not here

| Missing | Why or instead |
| --- | --- |
| Firefox Sync | Needs a Mozilla-registered client ID this project does not have |
| Zen desktop extras | Split view, containers, Glance, Mods, Boosts and Live Folders; none planned soon |
| Workspaces | Tab groups stand in for them |
| Bookmark folders | Bookmarks are a flat list |
| Play Store and F-Droid builds | Releases on GitHub only |

## Screenshots

<p>
<img src="docs/design/readme-mock/assets/shot-browse.svg" alt="Screenshot of a web page with the address bar: coming soon" width="100">
<img src="docs/design/readme-mock/assets/shot-tabs.svg" alt="Screenshot of the tab manager: coming soon" width="100">
<img src="docs/design/readme-mock/assets/shot-settings.svg" alt="Screenshot of settings: coming soon" width="100">
</p>

## Install

1. On an Android 8.0 or newer arm64 phone, download `zen-browser-v0.6.1.apk` (about 101 MB) from [Releases](../../releases/latest). The release notes list its SHA-256.
2. Open it and allow installs from that source when Android asks.

The APK is signed with a debug key, not a store key. Android will warn you, and updates only install over builds signed with the same key. Package name: `app.zen.browser`.

<details>
<summary><b>Build from source</b></summary>

You need JDK 21 and the Android SDK with platform 37.2 (GeckoView 162 requires it). The first build downloads GeckoView from `maven.mozilla.org`.

```sh
./gradlew :app:assembleGeckoviewDebug
```

On Windows use `.\gradlew.bat`. If the SDK is not found, copy `local.properties.example` to `local.properties` and set `sdk.dir`.

</details>

## Contributing

Bug reports and pull requests are welcome; read [CONTRIBUTING.md](CONTRIBUTING.md) first. Security problems go through [SECURITY.md](SECURITY.md). Much of the code was written with AI coding assistants, and changes are built, unit-tested and checked on a device before a release.

## License

[Mozilla Public License 2.0](LICENSE). Bundled libraries keep their own licenses, listed in [NOTICE.md](NOTICE.md).

## Credits

Design ideas come from [Zen Browser](https://github.com/zen-browser/desktop); the engine is [Mozilla GeckoView](https://mozilla.github.io/geckoview/); uBlock Origin is by [Raymond Hill](https://github.com/gorhill/uBlock). "Zen Browser", "Firefox" and "Mozilla" belong to their owners and are named only to say what this project is inspired by and built on.
