<p align="center">
  <img src="docs/design/readme-mock/assets/app-icon.svg" alt="zen-android app icon: three concentric rings" width="96" height="96">
</p>

<h1 align="center">zen-android</h1>

<p align="center">A calm, Zen-style browser for Android, built on Firefox's engine.</p>

<p align="center">
  <a href="../../releases/latest"><b>Download</b></a>&nbsp;&nbsp;·&nbsp;&nbsp;<a href="https://zen-android.j4515415.workers.dev/">Website</a>&nbsp;&nbsp;·&nbsp;&nbsp;<a href="../../releases">Releases</a>
</p>

<p align="center"><sub>Unofficial community project, not made or endorsed by Zen Browser or Mozilla. Alpha, v0.6.1.</sub></p>

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/tile-tabs-dark.svg"><img src="docs/design/readme-mock/assets/tile-tabs-light.svg" alt="Tabs and groups" width="152"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/tile-private-dark.svg"><img src="docs/design/readme-mock/assets/tile-private-light.svg" alt="Private tabs" width="152"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/tile-addons-dark.svg"><img src="docs/design/readme-mock/assets/tile-addons-light.svg" alt="Add-ons" width="152"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/tile-passwords-dark.svg"><img src="docs/design/readme-mock/assets/tile-passwords-light.svg" alt="Passwords" width="152"></picture><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/tile-import-dark.svg"><img src="docs/design/readme-mock/assets/tile-import-light.svg" alt="Firefox import" width="152"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/tile-media-dark.svg"><img src="docs/design/readme-mock/assets/tile-media-light.svg" alt="Media and picture-in-picture" width="152"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/tile-translate-dark.svg"><img src="docs/design/readme-mock/assets/tile-translate-light.svg" alt="Translation" width="152"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/tile-noaccount-dark.svg"><img src="docs/design/readme-mock/assets/tile-noaccount-light.svg" alt="No account" width="152"></picture>
</p>

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/phone-browse-dark.svg"><img src="docs/design/readme-mock/assets/phone-browse-light.svg" alt="Browse screen: screenshot coming soon" width="160"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/phone-tabs-dark.svg"><img src="docs/design/readme-mock/assets/phone-tabs-light.svg" alt="Tabs screen: screenshot coming soon" width="160"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/design/readme-mock/assets/phone-settings-dark.svg"><img src="docs/design/readme-mock/assets/phone-settings-light.svg" alt="Settings screen: screenshot coming soon" width="160"></picture>
</p>

## Install

1. Download `zen-browser-v0.6.1.apk` (101 MB) from [Releases](../../releases/latest).
2. Open it and allow installs from that source.

<sub>Needs Android 8.0+ and an arm64 phone. Signed with a debug key, so Android will warn you. SHA-256 is in the release notes.</sub>

<details>
<summary><b>Build from source</b></summary>

JDK 21 and Android SDK platform 37.2.

```sh
./gradlew :app:assembleGeckoviewDebug
```

On Windows use `.\gradlew.bat`. Copy `local.properties.example` to `local.properties` if the SDK is not found.

</details>

## License and credits

[MPL-2.0](LICENSE) · [Third-party notices](NOTICE.md) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md)

No account and no usage data. Network calls: a daily update check (can be turned off), add-on downloads and translation models.

Design ideas from [Zen Browser](https://github.com/zen-browser/desktop), engine by [Mozilla GeckoView](https://mozilla.github.io/geckoview/), ad blocking by [uBlock Origin](https://github.com/gorhill/uBlock). Those names belong to their owners. Much of the code was written with AI coding assistants.
