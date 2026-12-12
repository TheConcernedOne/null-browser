# Orchestration state

_Owner: Claude Code (orchestrator). Update at the end of every task._

## Current goal
**v0.1: personal daily driver** (see `orchestration/MVP.md`). Current phase: **Phase 0a**. The build is already green (task 0.1, 2026-12-12).

## In flight
| Task | Owner | Files locked | Status |
|------|-------|--------------|--------|
| 002-unit-test-scaffold (roadmap 0.3) | Codex (not started) | `app/build.gradle.kts`, `app/src/test/**` | Brief drafted; **awaiting user approval** |

## Next steps
1. Once the user approves, run `tasks/002-unit-test-scaffold.md` via the `codex-delegate` skill (`-Sandbox workspace-write`). Then review the diff, verify and commit.
2. 0.4: repo hygiene. Present the exact delete/archive list to the user first.
3. Phase 0b: write the 0.5 brief (AGP 9 + Gradle 9 + KSP; reuse 001).

## Done
- **0.1 (2026-12-12):** KAPT and assemble are both green on the current pins (BUG-001 is stale and now marked fixed). Debug APK: `app/build/outputs/apk/geckoview/debug/app-geckoview-debug.apk`, 563 MB, which likely includes every GeckoView ABI (inference). Also fixed BUG-002 in `verify-build.ps1`: cmd cwd / `NoDefaultCurrentDirectoryInExePath`, and `gradlew.bat` always exiting 1.

## Notes
- 2026-12-12: orchestration set up (baseline commit `bbfecf9`). Delegation was verified read-only; see RUNS.md.
- 2026-12-12: MVP direction settled with the user; see `MVP.md` and `DECISIONS.md`. The scouting findings are summarized in `MVP.md`, under "Starting point".
