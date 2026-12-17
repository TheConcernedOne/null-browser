# AGENTS.md — shared engineering rules (Claude Code + Codex)

## Project
zen-android (unofficial community project, MPL 2.0): Kotlin, Jetpack Compose, GeckoView, Hilt, Room, DataStore. Single module `:app`, flavor `geckoview`.
- App source: `app/src/main/java/app/zen/browser/` (`ui/`, `db/`, `di/`, `gecko/`, `prefs/`, `service/`, `model/`).
- Build config: `settings.gradle.kts` (plugin resolution pins), `build.gradle.kts`, `gradle.properties` (version extras), `app/build.gradle.kts`.
- Archived side projects (not part of the app build; don't build or edit): `archive/KaptRescue/` (diagnostic tool), `archive/compiler-plugins/`.
- History: the KAPT investigation reports (Dec 5–8) are in `docs/archive/kapt-investigation/`. They are stale: the build is green as of 2026-12-12 (BUGLOG BUG-001).
- Helper scripts: `scripts/` (`download-geckoview.ps1`, `install-sdk37-v2.ps1`).
- MVP scope and roadmap: `orchestration/MVP.md`. Live orchestration state: `orchestration/STATE.md`.

## Build & verify (Windows, JDK 21)
- `.\orchestration\bin\verify-build.ps1` runs `:app:assembleGeckoviewDebug` and prints a short summary; the full log goes to `orchestration/runs/`.
- Other tasks: `-Tasks ':app:kaptGeckoviewDebugKotlin'`, `-Tasks ':app:testGeckoviewDebugUnitTest'`.
- Phone install: `.\orchestration\bin\install-phone.ps1 [-Apk <path>]` runs `adb install -r` and then `cmd package compile -m speed -f`. Uncompiled debug builds are ~4x slower to open pages (BUG-023).
- A build is "verified" only when the command was run and its output is quoted. "Should work" is not verification.

## Rules
1. **Evidence:** every claim cites `file:line` or command output. Label inference as inference.
2. **Context hygiene:** do NOT read the root `*.txt` / `*.log` dumps (up to 25 MB each) or `app/build/` unless the task names them. If you need them, grep them.
3. **Scope:** change only what the task requires. No dependency, plugin, Kotlin/AGP/Gradle version or repository changes without explicit approval in the brief.
4. **Preserve user work:** never revert, reformat or delete files you did not create. `*.bak` / `*_fixed.kt` / `*.diff` belong to the user.
5. **Secrets:** never read, print or edit `local.properties`, keystores, `auth.json` or tokens.
6. **Git:** GitHub remote `origin` (public) (TheConcernedOne/zen-android-unofficial, branch `master`). Don't commit, push, rebase or reset unless the brief says so.
7. **Disagreement:** don't accept the other agent's conclusion on authority. Re-check the source, or run the test.
8. **Bug log:** before fixing a bug or build failure, search `orchestration/BUGLOG.md` for the error text or file. After fixing it (or after a failed attempt), append an entry in its format, including what did not work.

## Roles
- **Claude Code** is the orchestrator: planning, task breakdown, delegation, review, integration, and keeping `orchestration/` up to date.
- **Codex** is the implementation specialist: it writes and fixes code against a precise brief. It does not run Gradle unless the brief names an allowed compile-only task; the orchestrator runs builds/tests and returns failures via resume (DECISIONS 2026-12-12, BUG-003). Exploration, investigation and review are done by Claude's own subagents, not Codex.
- **When running as Codex under `codex exec`:** do the brief, answer in the requested JSON schema, and stop. Do not start further Codex/Claude runs or sub-delegations. Do not edit `orchestration/STATE.md` or `DECISIONS.md` (the orchestrator owns them). If the brief is ambiguous, return `status: "needs_input"` with questions instead of guessing.
