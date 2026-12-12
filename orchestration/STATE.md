# Orchestration state

_Owner: Claude Code (orchestrator). Update at the end of every task._

## Current goal
**v0.1: personal daily driver** (see `orchestration/MVP.md`). Current phase: **Phase 1** (1.1 and the UI pass done; 1.2 next).

## In flight
| Task | Owner | Files locked | Status |
|------|-------|--------------|--------|
| — | — | — | — |

## Next steps
1. User: phone-check 1.2 (installed 18:30:09): system Back from a second page, the toolbar Back/Forward, Back collapsing the sidebar and closing glance, and Back on a tab with no history leaving the app.
2. Then 1.3: a dev flag that hides stub screens and dead prefs (F7).

## Done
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
