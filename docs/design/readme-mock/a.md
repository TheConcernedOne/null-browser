<img src="docs/design/readme-mock/assets/app-icon.svg" alt="zen-android app icon: three concentric rings" width="56" height="56">

# zen-android

A calm, Zen-style browser for Android, built on Firefox's engine.

> [!NOTE]
> **Unofficial community project.** Not made, endorsed or supported by the Zen Browser team or by Mozilla. It borrows ideas from [Zen Browser](https://github.com/zen-browser/desktop) and runs on Mozilla's GeckoView. If you want the real Zen Browser, go to [zen-browser.app](https://zen-browser.app).

**Alpha.** It is the author's daily driver, but most testing has been on one phone. Expect rough edges, and don't rely on it where a browser bug would hurt.

[Download v0.6.1](../../releases/latest) · [Website](https://zen-android.j4515415.workers.dev/) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md)

## What works

- **Tabs.** A full-screen tab manager with thumbnails, groups, search, drag to reorder and Undo when you close one.
- **Private tabs.** Kept in memory only, nothing written to disk. Can sit behind a passcode.
- **Privacy.** No account, no usage data. Searches go to the engine you pick (DuckDuckGo by default). The only other network calls are a daily update check against GitHub Releases (you can turn it off), add-on downloads and translation models.
- **Everyday browsing.** Address bar suggestions from open tabs, bookmarks and history, find in page, downloads, reader view, full-screen browsing, add to home screen.
- **Add-ons.** Install Firefox add-ons from addons.mozilla.org. [uBlock Origin](https://github.com/gorhill/uBlock) is one tap away in the menu.
- **Passwords and import.** Save and fill logins, stored encrypted on the device. Bring over bookmarks, history and logins from a Firefox export.
- **Media and translation.** Background audio, picture-in-picture, on-device page translation.

**Less tested:** the light theme, the tablet tab strip, TalkBack actions, camera, microphone and notification prompts, and opening real files from the Downloads screen.

## What is not here

- **Sync.** There is no Firefox Sync. It needs a Mozilla-registered client ID this project does not have.
- **Zen desktop extras.** Split view, containers, Glance, Mods, Boosts and Live Folders. None are planned soon.
- **Workspaces and bookmark folders.** Tab groups stand in for workspaces, and bookmarks are a flat list.
- **App stores.** No Play Store or F-Droid builds.

## Screenshots

<p>
<img src="docs/design/readme-mock/assets/shot-browse.svg" alt="Screenshot of a web page with the address bar: coming soon" width="100">
<img src="docs/design/readme-mock/assets/shot-tabs.svg" alt="Screenshot of the tab manager: coming soon" width="100">
<img src="docs/design/readme-mock/assets/shot-settings.svg" alt="Screenshot of settings: coming soon" width="100">
</p>

Real screenshots are coming soon.

## Install

1. On an Android 8.0 or newer arm64 phone, download `zen-browser-v0.6.1.apk` (about 101 MB) from [Releases](../../releases/latest). The release notes list its SHA-256.
2. Open it and allow installs from that source when Android asks.

The APK is signed with a debug key, not a store key, so Android will warn you, and updates only install over builds signed with the same key. The package name is `app.zen.browser`.

## Build from source

You need JDK 21 and the Android SDK with platform 37.2 (GeckoView 162 requires it). The first build downloads GeckoView from `maven.mozilla.org`.

```sh
./gradlew :app:assembleGeckoviewDebug
```

On Windows use `.\gradlew.bat`. If the SDK is not found, copy `local.properties.example` to `local.properties` and set `sdk.dir`.

## Contributing

Bug reports and pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) first, and see [SECURITY.md](SECURITY.md) to report a security problem. Much of the code was written with AI coding assistants; changes are built, unit-tested and checked on a device before a release.

## License

[Mozilla Public License 2.0](LICENSE). The app bundles GeckoView and other libraries under their own licenses, listed in [NOTICE.md](NOTICE.md).

## Credits

[Zen Browser](https://github.com/zen-browser/desktop) for the design this project borrows from, [Mozilla GeckoView](https://mozilla.github.io/geckoview/) for the engine, and [uBlock Origin](https://github.com/gorhill/uBlock) for the content blocker. "Zen Browser", "Firefox" and "Mozilla" belong to their owners and are named only to say what this project is inspired by and built on.
