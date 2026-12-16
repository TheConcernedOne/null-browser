# Task: History long-press, Search in text selection, settings fixes, dead-code cleanup (UX audit M7, L2, L3, L4)

## Goal
Fix audit items M7, L2, L3 and part of L4 from `docs/ux-audit-2026-12-15/REPORT.md` (lines 56, 64-66), and remove the dead features listed under "Remove" in that report. Work on branch `feat/batch4-settings` (already checked out). Do not commit.

## Context
- History screen: `app/src/main/java/app/zen/browser/ui/history/HistoryActivity.kt` (rows ~211 `clickable(onClick = onOpen)`, delete button ~230), `HistoryViewModel.kt`. It returns a URL to MainActivity with RESULT_OK via `historyLauncher`. `ui/bookmarks/BookmarksActivity.kt` already has a long-press menu with Open in new tab / Copy link / Delete and an `EXTRA_NEW_TAB` result: reuse that pattern (MainActivity handles `BookmarksActivity.EXTRA_NEW_TAB` in the `historyLauncher` result).
- Text selection: GeckoView's `BasicSelectionActionDelegate` (not set anywhere yet; grep `selectionActionDelegate`). Sessions are configured in `gecko/ZenGeckoSession.kt`. GeckoView 162 AAR for exact signatures: `D:\.gradle\caches\modules-2\files-2.1\org.mozilla.geckoview\geckoview\162.0.20261204170453\6223d122dd6d7b072ad93f208eda36627d8f587c\geckoview-162.0.20261204170453.aar` (extract `classes.jar`, use `javap`).
- Search URL for typed text: find the function the address bar uses to turn a query into a search URL with the chosen engine (grep `ui/main/AddressInput*.kt`, `prefs/`).
- Settings: `ui/settings/SettingsActivity.kt`: `Section` enum (~145), `PermissionsSettings()` (~373, outdated text), `AdvancedSettings` (~498, only remote debugging), About section; `SettingsViewModel.kt`; prefs in `prefs/` (`PrefKeys`).
- External apps: `ui/main/MainActivity.kt` `BrowserEvent.OpenExternal` (~268-281) shows a dialog before leaving the browser; `MainViewModel` emits it from `onLoadRequest` (`LinkTarget.EXTERNAL_APP`, only on a user tap).
- Tabs: `model/Tab.kt` has `lastAccessed`; `db/TabDao.kt`; tab closing and Recently closed in `MainViewModel` (`closeTabsInternal`, `recentlyClosedTabs`); startup work in `MainViewModel`'s `startup` job.
- Dead code (unreachable from the UI): `ui/settings/{ModMarketplaceActivity,ModMarketplaceViewModel,ExtensionStoreActivity,ExtensionStoreViewModel,SyncSignInActivity,ImportProfileActivity,ImportProfileViewModel}.kt`, `service/{ModMarketplaceService,ExtensionStoreService,DesktopImportService,LiveFolderRefreshWorker}.kt`, `receiver/BootReceiver.kt` (schedules `LiveFolderRefreshWorker` on every boot), and their `<activity>`/`<service>`/`<receiver>` entries in `app/src/main/AndroidManifest.xml`.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## What to build
### M7 History long-press
- Long-press on a history row opens a menu: Open in new tab, Open in private tab, Copy link, Share, Delete. Same look as the Bookmarks screen's menu. Open in new/private tab returns to MainActivity, which opens the tab in the background with the existing "Opened in new tab · Switch" snackbar (`createNewTab(..., announce)`), like the link long-press menu. Tap still opens in the current tab.

### L2 Search from a text selection
- Set a selection action delegate (subclass `BasicSelectionActionDelegate`) on every session that adds a "Search" item when text is selected (decide whether to offer it in editable fields; explain). It opens a new tab next to the current one, searching the selected text with the user's search engine (a private tab if the current tab is private). Keep the default items (Copy, Select all, Share, etc.).

### L3 Settings tidy
- Rewrite `PermissionsSettings` to describe what happens now: requests are blocked by default; Zen shows a notice with "Allow once", which allows that permission for that tab until it closes; nothing is saved. Short and plain.
- Remove the Advanced section: move the remote debugging switch to the bottom of About, under "For developers".

### L4 Settings (two of three)
- "Open links in apps" under General: Ask (default, today's dialog) / Always / Never. Always opens the app without the dialog (still only after a user tap, as now). Never keeps the link in the browser if it has a web fallback (`browser_fallback_url` or an https URL), otherwise shows "No web page for this link". Persist in prefs.
- "Close inactive tabs" under Tabs: Never (default) / After 1 day / After 1 week / After 1 month. Applied once at startup (after `startup` restores tabs) and when the setting changes: closes normal tabs whose `lastAccessed` is older than the limit, never the selected tab, never private tabs. Closed tabs go into Recently closed and a snackbar says "Closed N inactive tabs" with Undo. Use a pure function for the selection rule.
- Skip "default view for new tabs" (out of scope).

### Cleanup
- Delete the dead files listed above and their manifest entries. Remove a manifest permission only if nothing else needs it (e.g. `RECEIVE_BOOT_COMPLETED` if only BootReceiver used it); say which.
- Keep all Room entities, DAOs and tables (`Mod`, `Boost`, `SpaceRoutingRule`, `LiveFolderSource`, `Extension`): no schema change. Remove only code that becomes unused and isn't referenced by the database or DI.
- Existing installs may have the periodic live-folder work queued: on startup, cancel it by its unique name or tag (read how `createPeriodicWorkRequest` named or tagged it before deleting the file) so WorkManager doesn't try to run a missing class. Keep the WorkManager dependency and the `AppModule` config.
- Remove tests that only test deleted code; list them.

## Constraints
- Sandbox: workspace-write. Files you may change: `ui/history/*`, `ui/main/{MainActivity,MainViewModel}.kt` and new small files in `ui/main/`, `gecko/ZenGeckoSession.kt` and new files in `gecko/`, `ui/settings/{SettingsActivity,SettingsViewModel}.kt`, `prefs/*`, the dead files above (delete), `app/src/main/AndroidManifest.xml`, `di/*` only to drop bindings for deleted classes, tests under `app/src/test/java/app/zen/browser/` (new ones; edit or delete existing ones only where deleted code or changed signatures force it; list them).
- No dependency/version changes. No DB schema change. Follow AGENTS.md and the theme; touch targets ≥ 48dp.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).
- Don't edit `orchestration/STATE.md` or `DECISIONS.md`.

## Acceptance criteria
- [ ] History: long-press menu with the five actions; new/private tab opens in the background with the Switch snackbar.
- [ ] Selecting text on a page shows "Search", which opens a search tab next to the current one.
- [ ] The Site permissions page matches the real behaviour; no Advanced section; remote debugging under About.
- [ ] Open links in apps: Ask/Always/Never work as described.
- [ ] Close inactive tabs: closes only old, unselected normal tabs at startup, with Undo and Recently closed.
- [ ] Dead files and their manifest entries are gone; the old periodic work is cancelled on startup; nothing references deleted classes.
- [ ] Unit tests for the pure pieces (inactive-tab selection, link-in-app decision, search URL for a selection). The remaining existing tests still compile.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified or deleted in `files_changed`.
