# Orchestration state

_Owner: Claude Code (orchestrator). Update at the end of every task._

## Current goal
**v0.1: personal daily driver** (see `orchestration/MVP.md`). Current phase: **Phase 0b** (0.5 done; 0.6 and 0.6b done; Phase 0b complete, Phase 1 next).

## In flight
| Task | Owner | Files locked | Status |
|------|-------|--------------|--------|
| — | — | — | — |

## Next steps
1. Approve and run brief `tasks/006-search-fallback.md` (roadmap 1.1, F1) through Codex (`-Sandbox workspace-write`) once the user's quota has reset (it was due to reset at about 17:35 on 2026-12-12). Codex owns the six files listed in the brief. The orchestrator builds, tests, reviews `git diff` and installs via adb for the phone checks.

## Done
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
