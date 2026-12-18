# Task: install any extension from addons.mozilla.org, a Site settings screen, and an update notice

## Goal
Three v0.5.1 items in one run:
A. Brief 021 limited installs to uBlock Origin. Let the user install other Firefox add-ons from addons.mozilla.org (AMO), with the same permission prompt and management.
B. Site permissions are only visible per page. Add Settings > "Site settings": every site Zen has stored a permission for, with change/reset per site and "clear all".
C. Tell the user when a newer Zen release exists on GitHub.

## Context
- Extensions: `app/src/main/java/app/zen/browser/gecko/Extensions.kt` (install prompt delegate currently denies any id but `UBLOCK_EXTENSION_ID`, `installUblock()`, list/enable/private/uninstall, action popups), `gecko/ExtensionState.kt`, prompt UI `ui/main/ExtensionPromptUi.kt`, Settings Extensions section in `ui/settings/SettingsActivity.kt` (+ `SettingsViewModel.kt`). Menu: `ui/main/ZenChrome.kt`.
- Page loading/navigation: `gecko/ZenGeckoSession.kt`, `gecko/ExternalLinks.kt`.
- Permissions: `gecko/SitePermissions.kt`, `ui/main/SitePermissions.kt`.
- GeckoView 162: verify every signature in the AAR (`D:/.gradle/caches/modules-2/files-2.1/org.mozilla.geckoview/geckoview/162.0.20261204170453/...`), e.g. `WebExtensionController.install(url, method)` with `INSTALLATION_METHOD_ONDEMAND`/`FROM_FILE`, how GeckoView reports a navigation to an `.xpi` / `application/x-xpinstall` (likely `onExternalResponse` / `ContentDelegate` or `NavigationDelegate`), `StorageController.getAllPermissions()` / `getPermissions(uri, private)`, `setPermission(ContentPermission, value)`, `ContentPermission` fields (`uri`, `permission`, `value`, `privateMode`, `contextId`).
- Release info: repo `TheConcernedOne/zen-android-unofficial`, GitHub API `https://api.github.com/repos/TheConcernedOne/zen-android-unofficial/releases/latest` (`tag_name` like `v0.5`, `html_url`). The app's `versionName` is not the release tag, so the current release tag must be a constant/BuildConfig field the orchestrator bumps per release: add `buildConfigField("String", "RELEASE_TAG", "\"v0.5.1\"")` in `app/build.gradle.kts` (allowed edit, only this line; check `buildFeatures.buildConfig` is on). OkHttp is already a dependency; WorkManager + Hilt-Work too.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design
A. AMO installs
1. Generalise `Extensions`: `install(url: String)` for any `https://addons.mozilla.org/.../*.xpi` (and `https://addons.mozilla.org/firefox/downloads/...`). Only AMO-hosted URLs are accepted (host `addons.mozilla.org`, https); everything else is refused with a message. Keep `installUblock()` as a shortcut.
2. Trigger: when a page navigates to/downloads an `.xpi` from AMO (the "Add to Firefox" button on AMO pages; AMO serves Firefox-for-Android users a direct XPI link), start `install(url)` instead of downloading, and show the existing permission prompt (generalised to any extension name). Not-AMO XPIs: show "Zen only installs add-ons from addons.mozilla.org" and do nothing.
3. Settings > Extensions: add "Find more add-ons" (opens `https://addons.mozilla.org/android/` in a new tab); installed list already generic.
4. Update the 24 h update gate to cover all installed extensions (already generic, verify).
B. Site settings
1. Settings > Privacy > "Site settings": list of sites (host) with stored permissions from `StorageController` (normal mode only; private permissions aren't persisted), each expandable to its permissions (Location, Camera, Microphone, Notifications, Autoplay, Persistent storage, Media key system access, … mapped to plain names) with Allow/Block/Ask (unset) controls that write back via `setPermission`.
2. "Reset" per site and "Clear all site permissions" (confirm dialog).
3. Empty state text.
C. Update notice
1. Once per 24 h (WorkManager periodic or on app start gated by a DataStore timestamp), fetch `releases/latest` with OkHttp (timeout 10 s, no auth, no user data). If `tag_name` > `BuildConfig.RELEASE_TAG` (compare numeric parts, `v` prefix optional), store it.
2. Settings top shows a card "Zen v0.6 is available · Open release page"; About shows "Check for updates" (manual, same call) with the result. A system notification once per new tag (channel "Updates"; respect POST_NOTIFICATIONS on 33+: only notify if already granted, never prompt for it).
3. Settings toggle "Check for updates" (default on).

## Out of scope
Extensions outside AMO, sideloading XPI files from storage, extension sync, auto-downloading the APK.

## Constraints
- Sandbox: workspace-write. Files you may change: `app/src/main/java/app/zen/browser/**`, `app/src/main/res/**`, `app/src/main/AndroidManifest.xml`, `app/src/test/**`, and only the one `buildConfigField` line (+ enabling `buildConfig` if needed) in `app/build.gradle.kts`. New files allowed (MPL header).
- No dependency/version/plugin changes. No Room schema change.
- Do NOT run Gradle; the orchestrator builds and resumes you with failures. Do not commit.

## Acceptance criteria
- [ ] On AMO (e.g. Dark Reader's page) tapping "Add to Firefox" shows Zen's permission prompt; Add installs it; it appears in Settings > Extensions with switches; Cancel installs nothing. A non-AMO XPI is refused.
- [ ] Site settings lists a site after granting it location (or camera); changing to Block takes effect on reload; Reset/Clear all work.
- [ ] With `RELEASE_TAG` older than GitHub's latest, Settings shows the update card and "Check for updates" reports it; with it equal, "You're up to date".
- [ ] JVM tests: AMO URL acceptance, version comparison, permission-name mapping, update gate. `:app:testGeckoviewDebugUnitTest` and `:app:assembleGeckoviewDebug` green when the orchestrator runs them.

## Output
Answer in the provided JSON schema. API evidence (from the AAR) in `findings[].evidence`. Every modified file in `files_changed`.
