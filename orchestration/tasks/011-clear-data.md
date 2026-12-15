# Task: Delete browsing data (MVP 3.2, F6)

## Goal
One Firefox-style "Delete browsing data" screen that clears the chosen kinds of data for all sites, plus a "Delete history" action in the History screen. Global only (containers and workspaces are dropped).

## Context
- Settings: `ui/settings/SettingsActivity.kt`. Section `DATA` ("Browsing data") :130 renders `DataSettings` :330, which today has two separate rows (cookies and site data, cache) with a confirm dialog each. `ui/settings/SettingsViewModel.kt:71` `clearData(target, onDone)` calls `runtime.storageController.clearData(flags)`; `ClearTarget` enum :76.
- History: `db/HistoryDao.kt` (`delete(url)` :41, `observeAll()` :31; table `history`, column `lastVisitedAt` epoch ms). `ui/history/HistoryActivity.kt` (TopAppBar :80), `ui/history/HistoryViewModel.kt`.
- Tabs: Room `tabs` via `db/TabDao.kt`; the open tabs are owned by `ui/main/MainViewModel.kt` (live engine sessions in `sessions`, thumbnails in `ThumbnailStore` `ui/main/ThumbnailStore.kt:55 delete(tabId)`, `closeTabs` :~305 with Undo, `closeAllTabs(isPrivate)`). Settings is opened from `ui/main/MainActivity.kt:173` `openSettings` with plain `startActivity` (not for result). The History screen uses a result launcher at `MainActivity.kt:145` as the pattern.
- GeckoView 162 `StorageController.ClearFlags`: `SITE_DATA`, `ALL_CACHES`, `PERMISSIONS` (and others; check with the classes on the classpath, don't guess names).
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## What to build
1. **Browsing data section** (replaces the two rows in `DataSettings`): a checkbox list like Firefox for Android's "Delete browsing data":
   - "Open tabs" with the count of normal tabs (e.g. "19 tabs"); unchecked by default.
   - "Browsing history" with the number of history entries ("6 addresses"); checked.
   - "Cookies and site data" with "You'll be signed out of most sites"; checked.
   - "Cached images and files" with "Frees up storage space"; checked.
   - "Site permissions"; unchecked by default.
   - A "Delete browsing data" button, disabled when nothing is checked, opening a confirm dialog that names the chosen items and says it can't be undone. Then one snackbar: "Browsing data deleted", or which part failed.
   Checkbox choices don't need to be remembered between visits.
2. **Clearing**:
   - Engine data: one `storageController.clearData(flags)` call with the OR of the chosen engine flags (site data, all caches, permissions).
   - History: `HistoryDao.deleteAll()` (new).
   - Open tabs: Settings can't reach the main ViewModel. Open Settings with a result launcher (as History does) and return a result extra (e.g. `SettingsActivity.EXTRA_CLOSE_ALL_TABS`) when "Open tabs" was deleted; `MainActivity` then calls a new `MainViewModel` function that closes all normal tabs WITHOUT Undo (no snackbar, `lastClosed` cleared), destroys their sessions and saved states, deletes their rows and their thumbnails (`ThumbnailStore`, including any pending Undo batch's thumbnails), and leaves the new-tab page. Private tabs are not touched. Settings finishes itself after a successful delete that included open tabs so the result is delivered at once; otherwise it stays open.
3. **History screen**: a trash icon in the History top bar (contentDescription "Delete history") opening a dialog with three choices like Firefox: "Last hour", "Today and yesterday", "Everything", plus Cancel. Deletes entries whose `lastVisitedAt` is at or after the range start (Everything = all). Snackbar or toast "History deleted". Hide the icon when history is empty.
   - Add `HistoryDao.deleteSince(since: Long)` and `deleteAll()`.
   - Put the range-start computation in a pure function (e.g. `historyDeleteStart(range, now, zone): Long?`, null for Everything; "Today and yesterday" = start of yesterday in the local zone) in `ui/history/HistoryGrouping.kt` or a new file.
4. **Tests**: DAO tests for `deleteSince` / `deleteAll` (extend `HistoryDaoTest`), unit tests for the range-start function (including a DST-free zone and a "just after midnight" case), and a unit test for the engine-flag combination if you make it a pure function.

## Constraints
- Sandbox: workspace-write. Files you may change/create (under `app/src/main/java/app/zen/browser/`): `ui/settings/SettingsActivity.kt`, `ui/settings/SettingsViewModel.kt`, `ui/history/*`, `db/HistoryDao.kt`, `db/TabDao.kt` (only if a delete-all query is needed), `ui/main/MainActivity.kt`, `ui/main/MainViewModel.kt`, `ui/main/ThumbnailStore.kt`, and tests under `app/src/test/java/app/zen/browser/`. No Room schema change (no new entities/columns, version stays 2).
- No dependency/plugin/version changes. Follow AGENTS.md. Keep private tabs, history recording, downloads and the existing settings working.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).

## Acceptance criteria
- [ ] Settings > Browsing data shows the five checkboxes with counts for tabs and history; the button is disabled with nothing checked; confirm dialog before deleting.
- [ ] Engine data is cleared in one `clearData` call with exactly the chosen flags (evidence: file:line).
- [ ] Deleting "Open tabs" closes all normal tabs without Undo, removes their thumbnails, keeps private tabs, and returns to an empty new-tab page.
- [ ] History screen: trash icon with Last hour / Today and yesterday / Everything; entries in the range disappear.
- [ ] New unit tests pass; existing tests unchanged (orchestrator runs `:app:testGeckoviewDebugUnitTest`, baseline 148).

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`. Use `open_questions` for anything you had to guess.
