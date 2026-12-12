# Orchestration state

_Owner: Claude Code (orchestrator). Update at the end of every task._

## Current goal
**v0.1: personal daily driver** (see `orchestration/MVP.md`). Current phase: **Phase 0a**. The build is already green (task 0.1, 2026-12-12).

## In flight
| Task | Owner | Files locked | Status |
|------|-------|--------------|--------|
| — | — | — | — |

## Next steps
1. Once the user approves, run `tasks/003-toolchain-agp9-ksp.md`. Codex edits without running Gradle; Claude builds and tests, resumes Codex with any failures, then regenerates the wrapper and commits.
2. Then 0.6: compileSdk/targetSdk 37, GeckoView 162, Robolectric 4.18.x, Compose BOM, re-enable AAR checks, repo cleanup in `settings.gradle.kts`.

## Done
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
