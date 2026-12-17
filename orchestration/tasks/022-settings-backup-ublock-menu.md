# Task: back up settings with the DB, and open uBlock Origin's popup from the browser menu

## Goal
Two small v0.5 items, done in one run:
A. Test installs on the user's Xiaomi often wipe app data (BUG-013). `DbBackup` restores only Room's `zen_browser.db`, so every reinstall resets settings (search engine, toolbar, private-tab passcode). Make export/restore carry the settings too.
B. uBlock Origin (brief 021) can only be managed from Settings > Extensions. Add a menu entry that opens the extension's browser-action popup (the uBO panel with the per-site power button), shown in a bottom sheet over the page.

## Context
- Backup: `app/src/main/java/app/zen/browser/backup/DbBackup.kt` (`export` :27, `restorePending` :48, `exportDir`/`restoreDir` :65-66, `restorePendingOnStart` :69, called from `ZenBrowserApp.onCreate` before Hilt/Room), `backup/DbBackupReceiver.kt` (DUMP-guarded export broadcast), tests `app/src/test/java/app/zen/browser/backup/DbBackupTest.kt`.
- Settings are a Preferences DataStore named `zen_preferences` (`prefs/PreferencesRepositoryImpl.kt:22`), i.e. the file `files/datastore/zen_preferences.preferences_pb`. Note `backup/ZenBackupAgent.kt:22` wrongly backs it up with `SharedPreferencesBackupHelper` (that helper reads `shared_prefs/zen_preferences.xml`, which does not exist). Fix that to back up the real DataStore file (e.g. `FileBackupHelper` with the path relative to `filesDir`), or remove the dead helper; say which.
- Extensions: `gecko/Extensions.kt` (manager, `UBLOCK_EXTENSION_ID` in `gecko/ExtensionState.kt`), started in `ZenBrowserApp.kt` runtime init. Menu bottom sheet: `ui/main/ZenChrome.kt` (icon row + rows; "Desktop site" at ~:547). Page sheets/dialog style: `ui/main/PagePromptUi.kt`, `ui/main/ExtensionPromptUi.kt`. Tabs/sessions: `ui/main/MainViewModel.kt`, `gecko/ZenGeckoSession.kt`, `gecko/ZenGeckoView.kt`, `ui/main/BrowserViewport.kt`.
- GeckoView 162. Verify signatures in the AAR in the Gradle cache (`D:/.gradle/caches/modules-2/files-2.1/org.mozilla.geckoview/geckoview/162.0.20261204170453/...`), e.g. `WebExtension.setActionDelegate(ActionDelegate)`, `ActionDelegate.onBrowserAction(ext, session, action)`, `onTogglePopup`/`onOpenPopup(ext, action)` returning `GeckoResult<GeckoSession>`, `WebExtension.Action.click()`, `Action.title/icon/badgeText/enabled`, and per-session vs global action delegates.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design
A. Settings backup
1. `export` also copies `files/datastore/zen_preferences.preferences_pb` into the export dir (as `zen_preferences.preferences_pb`). Missing file = skip, not an error.
2. `restorePending` / `restorePendingOnStart` also restores it if present in the restore dir, before anything opens DataStore (same early point as the DB). Consume the pending file like the DB. A prefs-only or DB-only restore must both work.
3. Unit tests in `DbBackupTest` (or a new test) for export + restore of the prefs file, including "absent" cases.
B. uBlock popup
1. In `Extensions`, set an action delegate for each installed extension that has a browser action (at least uBO; generic is fine), tracking the action (title, icon if cheap, enabled, badge text) as state.
2. Menu sheet: a row "uBlock Origin" (the action title, with the badge text, e.g. blocked count, when available) shown only when that extension is installed and enabled. Tapping it closes the menu and triggers the popup for the current (normal or private, if allowed) tab via the API's click/popup path.
3. Popup: when Gecko asks for a popup session, create a `GeckoSession` (open it on the runtime, not persisted, not a tab, no history) and show it in a Material 3 modal bottom sheet using a `GeckoView` sized to roughly 60-70% of the screen height. Close the session when the sheet is dismissed or the extension asks to close it. Popup content must be interactive (uBO's power button toggles and reloads the page).
4. If the popup flow is impossible in 162, fall back to opening uBO's dashboard (`optionsPageUrl`) in a new tab, and explain in the result.

## Out of scope
Other extensions' page actions, extension `tabs.create`, badge on the toolbar icon itself, sync.

## Constraints
- Sandbox: workspace-write. Files you may change: `app/src/main/java/app/zen/browser/**`, `app/src/main/res/values/strings.xml`, `app/src/test/**`. New files allowed under those paths (MPL header like existing files).
- No dependency/version/plugin changes. No Room schema change.
- Do NOT run Gradle; the orchestrator builds and resumes you with failures. Do not commit.

## Acceptance criteria
- [ ] Export broadcast writes the DB files and `zen_preferences.preferences_pb`; placing both in the restore dir and restarting brings back tabs and settings (search engine, toolbar position, passcode).
- [ ] `ZenBackupAgent` no longer references a non-existent SharedPreferences file.
- [ ] With uBO installed and enabled, the menu shows "uBlock Origin"; tapping it shows uBO's panel in a sheet; toggling the power button affects the current site; dismissing the sheet closes the popup session. Hidden when uBO is absent or disabled.
- [ ] New unit tests pass; `:app:testGeckoviewDebugUnitTest` and `:app:assembleGeckoviewDebug` green when the orchestrator runs them.

## Output
Answer in the provided JSON schema. API-signature evidence (from the AAR) in `findings[].evidence`. Every modified file in `files_changed`.
