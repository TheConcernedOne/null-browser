# Orchestration state

_Owner: Claude Code (orchestrator). Update at the end of every task._

## Current goal
**v0.1: personal daily driver** (see `orchestration/MVP.md`). Current phase: **Phase 1** (1.1 and the UI pass done; 1.2 next).

## In flight
| Task | Owner | Files locked | Status |
|------|-------|--------------|--------|
| — | — | — | — |
## Next steps
- **Tabs, Firefox approach (git batches, DECISIONS 2026-12-13).** Batch 1 (phone-check fixes) and batch 2 (`feat/tab-tray`: full-screen tab manager replaces the sidebar) merged into master 2026-12-14. Batch 2 device-checked on the Xiaomi 2026-12-14: grid + page pictures, swipe close + Undo (BUG-011), long-press select, drag reorder, Close all + confirm + Undo, picture kept after Undo (BUG-012), pictures reload after restart. Build 68/68 tests.
  - Batch 3 (`feat/tab-groups`: tab groups replace workspaces, DECISIONS 2026-12-14) merged 2026-12-14. No schema change (groups = `tab_folders` + `Tab.parentId`). Build 77/77 tests (TabGroupsTest 9 new). Device-checked on the Xiaomi: a real "Work" workspace with 1 tab converted to a yellow "Work" group after the 2 existing tabs, workspace row removed, no tab lost; group card (title bar, count, 2×2 pictures, current outline); group sheet; select → Add to group → New group ("Group 2" default, blue) → card + "Added to Group 2"; Delete group → "Closed …" + Undo brings the group back with name and colour; Ungroup keeps the tab; an emptied group is purged at the next start. Follow-up device check 2026-12-14 13:29-13:32: long-press-drag a tab onto a group card adds it ("Added to Group 1", count 2); Edit group renamed to "Reading" and recoloured green; list view shows the group as a colour/name/"2 tabs" row with ⋮ and opens the sheet; accessibility tree (`uiautomator dump --windows`) labels the card "Tab group Reading, 2 tabs" and "Menu for Reading". NOT checked: TalkBack custom actions (Edit/Ungroup/Delete group, Move earlier/later) — needs TalkBack switched on.
  - Batch 4 (`feat/tab-strip`: Firefox-style tab strip on tablets, `ui/main/TabStrip.kt`, DECISIONS 2026-12-14) merged 2026-12-14. Build `build-20261214-134009.log` BUILD SUCCESSFUL, 83/83 tests (TabStripTest 6 new), no new warnings. **NOT device-checked** (user chose to skip): the phone is 360dp wide; to see the strip, `adb shell wm density 190` (606dp), check, then `wm density reset` — needs the user's OK each time (system setting). To check: strip shows above the address bar (top and bottom toolbar), selected tab raised, close X, + New tab, group colour line, scrolls to the selected tab with many tabs, hidden in page fullscreen.
  - TalkBack custom actions on group cards and tabs are still unchecked: adb could not drive TalkBack (focus stuck under a system notification prompt). Option the user declined for now: add `testImplementation("androidx.compose.ui:ui-test-junit4")` (needs approval) and test semantics in Robolectric.
  - **Tabs track (batches 1–4) is done.** MVP.md roadmap brought up to date 2026-12-14 (1.3/1.4 covered by the overhaul, Phase 2 superseded by tab groups, containers F4 awaiting a user decision).
- **MVP 1.5 downloads: DONE 2026-12-14** (branch `feat/downloads`, merged). See Done. **Phase 1 basics are complete.** Phase 3: 3.1 private tabs and 3.3 + 3.4 history done 2026-12-14 (see Done); next: 3.2 clear data (global; containers dropped for v0.1). BUG-014 (black PDF page) fixed 2026-12-14 (branch `fix/pdf-black`, merged; see Done). Future features are listed in `orchestration/tasks/HANDOFF-BUG-014-pdf-black.md`. After that, a user decision: containers (F4) or Phase 3 (history, private tabs, clear data).
  - Installs on the Xiaomi wipe all app data (fresh install, BUG-013); not an app bug. Copy the DB out and back to test with old data.
  - Testing note: `uiautomator dump` between closing a tab and tapping Undo made Undo fail; screenshot instead.
- **V1 overhaul (2026-12-13), build-verified, NOT device-verified.** `build-20261213-120101.log:71` BUILD SUCCESSFUL; unit tests 57/57 (new: EngineConfigTest 4, ExternalLinksTest 5, ReorderTabsTest 6; BackNavigationTest rewritten, 16). Phone install blocked: `INSTALL_FAILED_USER_RESTRICTED` (Xiaomi "Install via USB" needs re-enabling). Device checklist when it installs: (1) cold start shows surface colour, not black, then the page; (2) tab switch has no black flash; (3) a killed content process shows "This tab stopped working" + Reload; (4) drawer, drag reorder, undo close, pin; (5) workspace create/rename/delete; (6) keyboard: bottom toolbar rides above the IME, page inputs not covered; (7) a link from another app while running opens a new tab; (8) settings: HTTPS-Only shows the error page on an http-only site, theme and toolbar position switch live; (9) font scale 200%, rotation, TalkBack labels on toolbar and tab rows.
- Known gaps: no downloads list screen (files are in the system Downloads folder); site permission prompts not implemented (all denied); split view/glance/folders/mods/extensions/sync UIs removed from reach (activities and DAOs still in tree); two deprecation warnings (value-based BasicTextField `ZenChrome.kt:214`, Slider `SettingsActivity.kt:362`).
0. (Superseded by the overhaul) UI audit follow-ups: A.3 theme + dark mode (brief 009), A.4 dead-controls cleanup = 1.3 (brief 010) (address-bar items (a)-(d) are fixed, see Done). Then Phase B/C in the plan file.
1. User: phone-check 1.2 (installed 18:30:09): system Back from a second page, the toolbar Back/Forward, Back collapsing the sidebar and closing glance, and Back on a tab with no history leaving the app.
2. Then 1.3: a dev flag that hides stub screens and dead prefs (F7).

## Done
- **3.1 private tabs (2026-12-14, Codex brief `tasks/010-private-tabs.md`, `feat/private-tabs`):** private tabs live only in `MainViewModel._privateTabs` (memory); every DAO / `ThumbnailStore` call skips them (create, url/title listener, lastAccessed, close/undo, thumbnails, pin, reorder, duplicate, groups). Menu "New private tab"; purple toolbar + private icon (`BrowserModeTheme`, `ZenTheme.kt`); tab manager Tabs / Private switch; private new-tab page without recent tabs. A cookie-keeper session holds private cookies while only blank/suspended private tabs remain; closing the last private tab destroys all private sessions. Pure helpers in `ui/main/PrivateTabs.kt` with `PrivateTabsTest`.
  - Verified: `build-20261214-211444.log` BUILD SUCCESSFUL; 146 tests, 0 failures (119 + 27).
  - Phone-checked (Xiaomi, 21:33–21:35): menu item; private tab with purple toolbar, icon and count 1; example.net loaded; DB afterwards: 19 tabs, 0 `isIncognito`, example.net in neither tabs nor history; tab manager Private section "1 private tab" without thumbnail, Tabs section 19 tabs; after force-stop + start: "0 private tabs" with the empty-state text, normal tabs intact. Not checked: Undo of a closed private tab, private cookies dropped after the last private tab closes, tablet tab strip, light theme colours. After the restart the first screen was blank with an empty address bar (19 tabs present); not investigated.
  - The install was a fresh install again (BUG-013): data restored from the copy taken just before.
- **3.3 + 3.4 history (2026-12-14, Codex brief `tasks/009-history.md` + Claude fixes, `feat/history`):** visits in normal tabs are saved to a new Room table `history` (one row per URL: title, last visit, visit count); DB version 2 with a real migration (`ZenDatabase.MIGRATION_1_2`), so upgrades keep tabs and groups. `GeckoSession.HistoryDelegate` only on non-private sessions (`ZenGeckoSession`), rules in `gecko/HistoryRules.kt`, writes through `MainViewModel`. History screen `ui/history/HistoryActivity.kt`: search, Today/Yesterday/Last 7 days/Older, delete (X), tap opens in the current tab; "History" menu item after "New tab".
  - Claude fixes after Codex: `HistoryMigrationTest` rewritten (Room's `MigrationTestHelper` fails on Windows under Robolectric; v1 DB built from 1.json, Room migrates and validates); schemas added as debug assets (`app/build.gradle.kts`, debug APK only); BUG-015 fallback for pages GeckoView does not report (Cross-Origin-Opener-Policy).
  - Verified: `build-20261214-203857.log` BUILD SUCCESSFUL; 119 tests, 0 failures (98 + 21).
  - Phone-checked (Xiaomi, 20:18–20:44): upgrade from v1 kept all 6 tabs (`PRAGMA user_version` 2); visits recorded with titles (example.com, PDF, Wikipedia, GitHub, iana.org, mozilla.org); menu item; search "example" → 3 rows; delete removed one; tapping a row opened it in the current tab. Not checked: private tabs (no UI to open one until 3.1; enforced in code: no delegate and no recorder when `isIncognito`), the Yesterday/older groups (unit-tested only).
  - Data loss during testing: a timed-out install prompt uninstalled the app (BUG-013 update); restored from a db copy, all tabs back.
- **BUG-014 black PDF after leaving the app (2026-12-14, Claude, `fix/pdf-black`):** pdf.js GPU canvases lose their content when the app goes to the background and are never redrawn. Fix: `gecko/GeckoPrefs.kt` writes a GeckoView config file (`pdfjs.enableHWA: false`) at runtime start; `EngineConfig.runtimeSettings(configFilePath)` points GeckoView at it (`ZenBrowserApp.kt`). DECISIONS 2026-12-14.
  - Verified: verify-build BUILD SUCCESSFUL in 13m 5s; 98 tests, 0 failures (96 + 2 `GeckoPrefsTest`).
  - Phone-checked (Xiaomi, 18:16–18:19): PDF + Home + return shows the page at 4 s and 15 s (was black for good); example.com is black ~1 s after return, then fine (was ~5 s; GeckoView's own redraw, not fixed); switching to the PDF tab works; tab thumbnails of PDFs no longer black. Not re-run: Zen's dialog alone (never reproduced) and the system notification prompt (same app stop as Home).
  - Seen, not fixed: hidden tabs' content processes get killed in the background on this phone; crash recovery reloads them on return (pre-existing).
- **1.5 downloads (2026-12-14, Claude, `feat/downloads`):** Gecko's download response is streamed (not re-fetched) by a rewritten `service/DownloadService.kt` (dataSync foreground service) into MediaStore Downloads (Android 10+) or the app's external Downloads folder + FileProvider (8–9). A "Download file?" prompt with name and size comes first (user decision); notifications are requested on the first Download tap on Android 13+. Progress notification with Cancel, completion notification "Download complete · Tap to open", failure notification, and an in-app "Saved to Downloads: <name> · Open" snackbar. Name/type logic in `service/DownloadNaming.kt` (pure; `DownloadNamingTest` 13 tests).
  - Verified: `build-20261214-144513.log` BUILD SUCCESSFUL in 8m 51s; 96 tests, 0 failures (83 + 13); no `w:` warnings (same as baseline).
  - Phone-checked on the Xiaomi (Android SDK 37), 15:12–15:15: a PDF opens in Gecko's built-in pdf.js viewer; its Download button → prompt "dummy.pdf" → notification permission prompt (allowed) → `/sdcard/Download/dummy.pdf` 13,264 bytes; a second download became `dummy (1).pdf` with the notification "Download complete · Tap to open"; tapping it opened the system "Open with" and the Mi PDF reader showed the file. `proof.ovh.net/files/10Mb.dat`: prompt "10Mb.dat (10 MB)", progress notification shown, saved byte-exact (10,485,760), snackbar "Saved to Downloads: 10Mb.dat · Open".
  - NOT checked: a download that needs the site's cookies/login; a `data:`/`blob:` page download other than pdf.js; the "notifications refused" path; Cancel from the progress notification; the progress bar moving (10 MB finished in under 2 s); Android 8–9 path (no device).
  - Observed, not fixed: (a) after the dialogs, the pdf.js page in the tab turned black (BUG-014, open); (b) a download link opened in a new tab (here from an external intent) leaves an empty tab behind; Firefox closes such a tab.
- **UI audit + Phase A.1/A.2 (2026-12-12):** 28-item UI/UX audit (plan file `D:\ClaudeCode\config\claude\plans\audit-zen-tell-me-crispy-swing-of-4d060d84-54d8-49fa-ab35-7a4c9ada934e.md`). Fixes so far:
  - **A.1 (Claude):** sessions default to mobile UA + viewport (`ZenGeckoSession.kt:41-42`); they were DESKTOP, which made pages render at ~10px.
  - **A.2, brief 008, done by Codex:** compact 40dp address pill (host + lock/info icon when idle, full URL + clear when focused, reload/stop), 2dp load progress bar, overflow menu with only New tab + Settings (the toolbar "+" is gone), `displayHost`/`isSecureUrl` in `ui/main/AddressDisplay.kt`, in-memory `MainViewModel.loadProgress`. Codex run `20261212-203757-address-bar`; diff reviewed by the orchestrator.
  - Verified: `build-20261212-204416.log:81` BUILD SUCCESSFUL, unit tests 37/37 (TabDaoTest 2, AddressDisplayTest 4, AddressInputTest 15, BackNavigationTest 16). One new warning: deprecated value-based `BasicTextField` (`ZenChrome.kt:262`).
  - Phone-checked by the orchestrator (adb screenshots, 20:50-20:54): readable page text, "iana.org" + lock + reload, tap on the empty part of the pill focuses it and selects all, clear (X) shows, Menu has exactly 2 items. NOT confirmed visually: the progress bar and the Stop button (reloads finish too fast; a ProgressBar node was seen once in the UI tree at t=4s).
  - Observed, not fixed: (a) select-all on focus is racy: a second tap on a field with text left the cursor mid-text; (b) on one cold launch the address field was focused with the keyboard open, cause unknown; (c) a failed load (`onPageStop success=false`) leaves a blank white page with no error page; (d) the first ~6s of a cold start show a blank page with no loading feedback.
  - **Glitch fixes (Claude, 2026-12-13):** (a) select-all on focus now holds for a 250ms grace window (`ZenChrome.kt`, `SELECT_ALL_GRACE_MS`); (b) was not an app bug: adb Back/Enter put the device in non-touch mode, which focuses the first field; (c) new `gecko/ErrorPage.kt` + `onLoadError` in `ZenGeckoSession.kt` show a themed error page (title, hint, failed URL, Try again); the address bar keeps the failed URL and shows a warning icon instead of a lock (`MainViewModel.failedTabs`, `NavigationListener.onLoadFailed`); (d) `loadUrl` signals page start immediately, and the progress bar is indeterminate until Gecko reports progress.
  - Also fixed: a pre-existing race in the tab store. `_tabs` is replaced from the DB flow on every change (`MainViewModel.kt:150`), and `updateTabTitle/Favicon/Url` wrote full rows from a stale copy, so a title write could reset the URL to `about:blank` (address bar went empty on the failed page). They now use single-column DAO writes (`TabDao.setTabUrl/setTabTitle/setTabFavicon`, test `TabDaoTest.singleColumnWrites_doNotClobberEachOther`).
  - Verified: `build-20261213-082046.log:74` BUILD SUCCESSFUL, unit tests pass (41 plus the new DAO test = 42). Phone-checked (adb screenshots, 08:20): error page in the dark theme with readable URL text and a themed button, failed URL in the bar, select-all holds when tapping a field with text, animated progress bar and Stop (X) visible at t=3s of a cold start, Reload shown after. Gecko reports the failed URL itself as the location (not the data: URI), so the failed flag is now cleared by `onPageStop` when no load error occurred (`ZenGeckoSession.kt`, `loadAttemptFailed`). Phone-checked on the final build (08:26-08:27): the failed page shows the red warning icon (event log: `onPageStop success=false failed=true`), and a normal page (iana.org) shows the lock again. The address-bar glitch fixes are all verified on the device.
  - Phone install needed "Install via USB" re-enabled on the Xiaomi (it had reset); a restricted install returns `INSTALL_FAILED_USER_RESTRICTED`.
- **1.2 (2026-12-12), brief 007, done by Codex:**
  - One `BackHandler`, driven by `resolveBackAction` (`ui/main/BackNavigation.kt`): glance → tab menu → sidebar → page back → leave the app.
  - The toolbar has Back (always shown, disabled without history) and Forward (animated in only when available). The bottom-bar buttons are enabled from history, with AutoMirrored icons.
  - Verified: `build-20261212-182634.log:80`, BackNavigationTest 16/16, AddressInputTest 15/15, TabDaoTest 2/2. Phone check pending.
- **UI pass review fixes (2026-12-12, Claude):** a subagent reviewed the UI pass in `597afc8` and found no crashes, no GeckoView detach and no Back interception while collapsed. Fixed:
  - (1) BackHandler is now gated on `sidebarVisible`, and the panel collapses when the sidebar is hidden.
  - (2) Folder expand state is persisted via `FolderDao.setFolderExpanded`.
  - (3) The address hint shows only while focused and the text differs from the page URL.
  - (4) `classifyAddressInput` and `resolveAddressInput` share `addressUrl()` (new regression test for a custom `https://%s` template).
  - (5) Tabs already present when the panel opens don't replay the enter animation.
  - (7) Compact mode off restores the `vertical_tabs` pref instead of forcing the sidebar on.
  - Not fixed: (6) a drag-handle long-press may also trigger glance (plausible, pre-existing); not reported in the phone check.
  - Verified: `build-20261212-181147.log:82`, AddressInputTest 15/15, TabDaoTest 2/2, no new warnings. Phone check passed (user, 2026-12-12; 18:14:56 install): layout, sidebar collapse paths, hint, folders, drag reorder, glance.
- **1.1 (2026-12-12), brief 006, done by Codex:**
  - Address-bar search fallback (`ui/main/AddressInput.kt`): DuckDuckGo default, Google, Startpage, Brave, and a custom `https://` + `%s` template. Bare domains, localhost and IPv4 load as https.
  - Settings has a search-engine picker dialog.
  - Codex run `20261212-173115-search-fallback`; diff reviewed by the orchestrator.
  - Verified: `build-20261212-173623.log:86`, AddressInputTest 12/12 and TabDaoTest 2/2; phone checks 1–5 passed (user, 17:46 install).
  - The combined tree with the UI pass: assemble `build-20261212-175554.log` BUILD SUCCESSFUL, unit tests `build-20261212-175408.log` (AddressInputTest 14/14, TabDaoTest 2/2).
- **UI pass (2026-12-12), done by Claude on top of brief 006's output:**
  - Layout is now toolbar / [rail | page] / bottom bar. Before, the 280dp sidebar and toolbar overlaid the GeckoView and the bottom bar drew at the top-left.
  - Sidebar: a 56dp rail (`SidebarRail`) stays in the layout. The expanded panel overlays the page with a scrim, and has swipe, chevron, scrim-tap and Back to collapse.
  - Address bar shows a live SEARCH/OPEN hint (`classifyAddressInput`, 2 new tests) and names the engine.
  - Motion is in `ZenMotion` (`ZenChrome.kt`): a mobile-oriented ease-out approximation (cubic-bezier 0.1,0.9,0.2,1, 300ms), explicitly NOT a measured 1:1 copy of Zen desktop timings.
  - Tab enter/exit, press scale, colour fades and the folder expand are animated. The folder toggle works now (local state).
  - Verified: unit tests BUILD SUCCESSFUL in 1m 33s (compile + AddressInputTest + TabDaoTest). Assemble pending when this was written. Brief 006's `git diff` is still not reviewed and its phone checks are not done.
  - Open: the "vertical tabs" pref only hides the rail, with no pref for default-expanded; the tab-drag reorder and glance long-press are not re-tested on the phone.
- **0.6b (2026-12-12), brief 005, done by Claude:**
  - Compose BOM 2024.08.00 → 2026.12.00 (Compose 1.13.1, material3 1.5.0).
  - Java/JVM target 1.8 → **17**, user approved; Compose 1.13 needs JVM 11+.
  - The drag-source API is migrated at `MainActivity.kt:543`.
  - Verified: assemble `build-20261212-165435.log:75`; unit tests 2/2 `build-20261212-170322.log:58`.
  - New deprecation: `ListItem(headlineContent=...)` (MainActivity, SettingsActivity).
  - On-device smoke test passed (user, 2026-12-12): cold start, example.com, Settings and tab drag. APK installed via `adb install -r` at 17:18:22. 0.6b is fully accepted.
- **0.6 (2026-12-12), brief 004, done by Claude:**
  - compileSdk **37.2** (`release(37) { minorApiLevel = 2 }`, BUG-006), targetSdk 37, GeckoView 162.0.20261204170453, Robolectric 4.18.1.
  - AAR checks re-enabled. Removed `suppressUnsupportedCompileSdk`, Jetifier, `mavenLocal()`, the dead zen-browser repo and two duplicate maven.mozilla.org entries.
  - Installed `platforms;android-37.2` (user approved).
  - Verified: assemble BUILD SUCCESSFUL in 19m 36s, with `checkGeckoviewDebugAarMetadata` executed (`build-20261212-160446.log:27,144`); no new `w:` warnings vs 0.5 (diff); unit tests BUILD SUCCESSFUL, TabDaoTest 2/2 (`build-20261212-162637.log:58`).
  - GeckoView 162 is now in the Gradle cache (from maven.mozilla.org).
  - Smoke steps 1–2 passed on the user's phone (2026-12-12; APK installed via `adb install -r`, targetSdk=37 per `dumpsys package`). 0.6 is fully accepted.
- **0.6 brief drafted and approved (2026-12-12):**
  - Smoke steps 1–2 for 0.5 passed on the user's phone, so 0.5 is fully accepted.
  - Re-verified research: GeckoView 162.0.20261204170453 pulls androidx.core 1.19.1 (minCompileSdk 37); Robolectric 4.18.1; Hilt 2.61 is still the latest; AGP 9.5.3 supports API 37 with Build Tools 36.0.0; zen-browser/maven-repo returns 404.
  - Found that GeckoView 161 resolves only from `mavenLocal()` (`~/.m2`).
  - Decisions: Compose BOM deferred to 0.6b, Jetifier removed, Java 8 stays (DECISIONS 2026-12-12).
- **0.5 (2026-12-12), brief 003, done by Claude:**
  - Versions: Gradle 9.8.1, AGP 9.5.3 (built-in Kotlin), Kotlin 2.4.21, KSP 2.3.15, Hilt 2.61, Room 2.8.5, kotlinx-serialization 1.13.0.
  - KAPT is removed, along with the 2.1.21 force pins, the KAPT debug flags and jvmargs, and the `printArtifactPaths` task.
  - Kotlin 2.5.0 failed first (BUG-005).
  - Verified: assemble BUILD SUCCESSFUL in 23m 5s (`build-20261212-144726.log:160`); unit tests BUILD SUCCESSFUL, 2/2 (`build-20261212-151106.log:65`).
  - The wrapper was regenerated, and `gradlew.bat` now exits 0 (BUG-002 closed).
  - Open: on-device smoke test (user). Warnings left for later: the Java 8 source/target values are "obsolete", `android.enableJetifier` is deprecated, and `ZenDatabase.kt:61` still uses `fallbackToDestructiveMigration` (Phase 2.1).
- **BUG-003 decision (2026-12-12):** option a. Codex doesn't run Gradle; Claude builds and tests. Deleted the 3.85 GB sandbox Gradle home. Also fixed BUG-004: mojibake from PowerShell read-modify-write in AGENTS.md and BUGLOG.md.
- **0.4 (2026-12-12), repo hygiene:** applied the user-approved list.
  - Deleted 50 untracked root dumps, `classes.jar`, the Gradle zip, `temp_jar/`, `org/`, `values/` and KaptRescue's build dirs (326 MB freed).
  - Moved 28 reports and 2 Gradle helpers to `docs/archive/kapt-investigation/`, `KaptRescue/` and `compiler-plugins/` to `archive/`, and 2 scripts to `scripts/`. Archived `ImportProfileActivity_fixed.kt` to `docs/archive/`.
  - Removed `install-sdk37.ps1`, `list-platforms.ps1`, 3 root `.bak`, 3 `.diff`, 2 `_fixed.kt` and 7 backups in `app/src/main` (all recoverable from `bbfecf9`).
  - Updated AGENTS.md, BUGLOG, brief 001 and `.gitignore`.
  - Verified: assemble + unit tests BUILD SUCCESSFUL (`build-20261212-131233.log:67`).
  - Not touched: `.gradle/zen-android-verify-356a14cf82` (3.85 GB, from the Codex run, BUG-003). It is kept pending the user's BUG-003 decision.
- **0.3 (2026-12-12), brief 002:** Codex wrote `app/src/test/java/app/zen/browser/db/TabDaoTest.kt` (Robolectric + in-memory Room, 2 tests) and added 4 approved testImplementation deps plus `testOptions` to `app/build.gradle.kts`. The Codex run TIMED OUT at 30 min without a result (BUG-003). The orchestrator reviewed the diff (scope OK) and verified it: `testGeckoviewDebugUnitTest` BUILD SUCCESSFUL, TabDaoTest 2/2 passed (`build-20261212-130207.log:51`); assemble BUILD SUCCESSFUL (`build-20261212-130800.log:52`).
- **0.1 (2026-12-12):** KAPT and assemble are both green on the current pins (BUG-001 is stale and now marked fixed). Debug APK: `app/build/outputs/apk/geckoview/debug/app-geckoview-debug.apk`, 563 MB, which likely includes every GeckoView ABI (inference). Also fixed BUG-002 in `verify-build.ps1`: cmd cwd / `NoDefaultCurrentDirectoryInExePath`, and `gradlew.bat` always exiting 1.

## Notes
- 2026-12-12: orchestration set up (baseline commit `bbfecf9`). Delegation was verified read-only; see RUNS.md.
- 2026-12-12: MVP direction settled with the user; see `MVP.md` and `DECISIONS.md`. The scouting findings are summarized in `MVP.md`, under "Starting point".
