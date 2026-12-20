# AGENTS.md: shared engineering rules (Claude Code + Codex)

## Project
Null Browser (independent community project, MPL 2.0; repo `TheConcernedOne/null-browser`): Kotlin, Jetpack Compose, GeckoView, Hilt, Room, DataStore. Single module `:app`, flavor `geckoview`.
- App source: `app/src/main/java/app/zen/browser/` (subfolders by area, e.g. `ui/`, `db/`, `gecko/`, `prefs/`, `service/`; list the folder).
- Build config: `settings.gradle.kts` (plugin resolution pins), `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts` (version fields: see `docs/WORKFLOW.md` "Versions").
- Archived side projects (not part of the app build; don't build or edit): `archive/KaptRescue/`, `archive/compiler-plugins/`. History: `docs/archive/kapt-investigation/` (stale).
- Helper scripts: `scripts/`. MVP scope: `orchestration/MVP.md`. Live state: `orchestration/STATE.md`. Workflow playbook: `docs/WORKFLOW.md`.

## Build & verify (Windows, JDK 21)
- `.\orchestration\bin\verify-build.ps1` runs `:app:assembleGeckoviewDebug` and prints a short summary; the full log goes to `orchestration/runs/` (gitignored). `-Fast` adds `--profile` (and skips lintVital for release builds).
- Area tests only: `-Tasks ':app:testGeckoviewDebugUnitTest' -ExtraArgs '--tests','app.zen.browser.<package>.*'` (run from a PowerShell prompt). The full suite and the assemble run once per wave, by the lead.
- Phone install: `.\orchestration\bin\install-phone.ps1 [-Apk <path>]` (`adb install -r`, then `cmd package compile -m speed -f`; uncompiled debug builds are ~4x slower to open pages, BUG-023).
- Windows quirks (owner's PC): Claude's own shells cannot run Gradle (JVM loopback blocked: "Unable to establish loopback connection"); run it from the owner's Terminal panel. Robolectric DB tests also fail when the user folder has a space (it opens the folder name with `%20`); set `$env:JAVA_TOOL_OPTIONS = '-Duser.home=C:\<no-space junction to the user folder>'` before running them.
- A build is "verified" only when the command was run and its output quoted. "Should work" is not verification.

## Rules
1. **Evidence:** every claim cites `file:line` or command output. Label inference as inference.
2. **Context hygiene:** do not read `app/build/`, `orchestration/runs/`, `orchestration/archive/`, `docs/archive/` or `archive/` unless the task names them; grep them. Read digests from subagents, not raw logs.
3. **Scope:** change only what the task requires. No dependency, plugin, Kotlin/AGP/Gradle version or repository changes without explicit approval in the brief.
4. **Preserve user work:** never revert, reformat or delete files you did not create. `*.bak` / `*_fixed.kt` / `*.diff` belong to the user.
5. **Secrets and privacy:** never read, print, edit or commit `local.properties`, keystores, `auth.json` or tokens. No emails, personal paths or phone identifiers in committed files.
6. **Git:** GitHub remote `origin` (public) = TheConcernedOne/null-browser, default branch `master`. Branches and PRs only; never push to `master`, never merge your own PR. Push as the GitHub account with write access that the brief names (`gh auth switch --user <it>` first; if the brief does not name one, ask the owner). Conventional commit messages. MPL header only on new source files. Don't commit, push, rebase or reset unless the brief says so. **Commit identity:** before any commit in a session or worktree, set `git config user.email` to the noreply address of the GitHub account you push as (`<id>+<login>@users.noreply.github.com`, id from `gh api user --jq .id` while that account is active) and `user.name` to the login. Never the owner's personal address. `.git/config` and the active `gh` account are shared by every worktree and session, so check `git config user.email` right before committing and run `gh auth switch --user <it>` right before pushing. CI (`.github/workflows/ci.yml`) runs the unit tests on every PR (kept by DECISIONS 2026-12-19 "Release signing dropped").
7. **Disagreement:** don't accept another agent's conclusion on authority. Re-check the source, or run the test.
8. **Bug log:** before fixing a bug or build failure, search `orchestration/BUGLOG.md` for the error text or file. After fixing it (or after a failed attempt), append an entry in its format, including what did not work.

## Lanes (who does what)
- **Sonnet 5.5** implements (lead or Sonnet subagent). **Haiku** explores and researches, read-only, returns digests. Haiku edits only small mechanical changes.
- **Opus review subagent** reads the full diff before every PR (skill `review-gate`). The reviewer is never the author. Opus does not implement.
- **Codex** gets only small, well-scoped pieces, in its own worktree, reviewed by a different agent. It does not run Gradle unless the brief names one compile-only task; the lead runs builds and resumes Codex with failures (BUG-003). No exploration, research or review for Codex.
- **NVIDIA NIM is off.**
- Max 3 live sessions, one writer per file set. Lean gates by default; the full four-gate flow only for a real release.
- **When running as Codex under `codex exec`:** do the brief, answer in the requested JSON schema, and stop. Don't start further Codex/Claude runs. Don't edit `orchestration/STATE.md` or `DECISIONS.md` (the lead owns them). If the brief is ambiguous, return `status: "needs_input"` with questions instead of guessing.
