# AGENTS.md: shared engineering rules (Claude Code, Codex, Gemini)

## Project
Pocket Zen (independent community project, MPL 2.0; repo `oauracle/pocket-zen`): Kotlin, Jetpack Compose, GeckoView, Hilt, Room, DataStore. Single module `:app`, flavor `geckoview`.
- App source: `app/src/main/java/app/zen/browser/` (subfolders by area, e.g. `ui/`, `db/`, `gecko/`, `prefs/`, `service/`; list the folder).
- Build config: `settings.gradle.kts` (plugin resolution pins), `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts` (version fields: see `docs/WORKFLOW.md` "Versions").
- Archived side projects (not part of the app build; don't build or edit): `archive/KaptRescue/`, `archive/compiler-plugins/`. History: `docs/archive/kapt-investigation/` (stale).
- Helper scripts: `scripts/`. MVP scope: `orchestration/MVP.md`. Live state: `orchestration/STATE.md`. Workflow playbook: `docs/WORKFLOW.md`.

## Build & verify (Windows, JDK 21)
- `.\orchestration\bin\verify-build.ps1` runs `:app:assembleGeckoviewDebug` and prints a short summary; the full log goes to `orchestration/runs/` (gitignored). `-Fast` adds `--profile` (and skips lintVital for release builds).
- Area tests only: `-Tasks ':app:testGeckoviewDebugUnitTest' -ExtraArgs '--tests','app.zen.browser.<package>.*'` (run from a PowerShell prompt). The full suite and the assemble run once per wave, by the lead.
- Phone install: `.\orchestration\bin\install-phone.ps1 [-Apk <path>]` (`adb install -r`, then `cmd package compile -m speed -f`; uncompiled debug builds are ~4x slower to open pages, BUG-023).
- Windows quirks (owner's PC): run Gradle from Claude's PowerShell tool through `.\orchestration\bin\gradle-turn.ps1` (one build at a time across worktrees, JDK 21, no-space user folder). If it fails with "Unable to establish loopback connection", use the owner's Terminal panel. Robolectric DB tests also fail when the user folder has a space (it opens the folder name with `%20`); set `$env:JAVA_TOOL_OPTIONS = '-Duser.home=C:\<no-space junction to the user folder>'` before running them.
- A build is "verified" only when the command was run and its output quoted. "Should work" is not verification.

## Rules
1. **Evidence:** every claim cites `file:line` or command output. Label inference as inference.
2. **Context hygiene:** do not read `app/build/`, `orchestration/runs/`, `orchestration/archive/`, `docs/archive/` or `archive/` unless the task names them; grep them. Read digests from subagents, not raw logs.
3. **Scope:** change only what the task requires. No dependency, plugin, Kotlin/AGP/Gradle version or repository changes without explicit approval in the brief.
4. **Preserve user work:** never revert, reformat or delete files you did not create. `*.bak` / `*_fixed.kt` / `*.diff` belong to the user.
5. **Secrets and privacy:** never read, print, edit or commit `local.properties`, keystores, `auth.json` or tokens. No emails, personal paths or phone identifiers in committed files.
6. **Git:** GitHub remote `origin` (public) = oauracle/pocket-zen, default branch `master`. Branches and PRs only; never push to `master`, never merge your own PR. Push as the GitHub account with write access that the brief names (`gh auth switch --user <it>` first; if the brief does not name one, ask the owner). Conventional commit messages. MPL header only on new source files. Don't commit, push, rebase or reset unless the brief says so. **Commit identity:** before any commit in a session or worktree, set `git config user.email` to the noreply address of the GitHub account you push as (`<id>+<login>@users.noreply.github.com`, id from `gh api user --jq .id` while that account is active) and `user.name` to the login. Never the owner's personal address. `.git/config` and the active `gh` account are shared by every worktree and session, so check `git config user.email` right before committing and run `gh auth switch --user <it>` right before pushing. CI runs the unit tests (`.github/workflows/ci.yml`) and the audit check (`audit.yml`) on PRs (kept by DECISIONS 2026-12-19 "Release signing dropped").
7. **Disagreement:** don't accept another agent's conclusion on authority. Re-check the source, or run the test.
8. **Bug log:** before fixing a bug or build failure, search `orchestration/BUGLOG.md` for the error text or file. After fixing it (or after a failed attempt), append an entry in its format, including what did not work.

9. **UI look:** no hard border lines on cards, tiles, buttons or sheets; depth comes from light, highlight and shadow (`DESIGN.md` "Elevation & Depth"). Welcome and first-run text is one short line. No helper text under titles or rows; where a name is not enough, an (i) opens one short line. A prompt has at most two buttons (owner, 2026-12-25).

## Lanes (who does what)
This section and the two below are the only source for who does what; `CLAUDE.md` and `docs/WORKFLOW.md` point here.
- **Claude** leads: plans, integrates, verifies. Sonnet 5.5 implements (lead or subagent); Haiku explores and researches (read-only digests) and makes small mechanical edits.
- **Codex** and **Gemini** (`agy`) also implement well-scoped pieces, each in its own worktree. They do not run Gradle unless the brief names one compile-only task; the lead builds and sends failures back (BUG-003).
- **Every model audits only work it did not write** (next section).
- **NVIDIA NIM is off.**
- Max 3 live sessions, one writer per file set. Lean gates by default; the full four-gate flow only for a real release.
- Use the skill that fits. Claude briefs a worker with `ten-x` when the goal is measurable or a reproducible bug (else `orchestration/tasks/TEMPLATE.md`), and turns a repeated multi-step command into a script with `script-it`.
- **When running under another agent as a worker or auditor** (`codex exec`, `agy -p`): do the brief, answer in the requested JSON schema, and stop. Don't start further agent runs. Don't edit `orchestration/STATE.md` or `DECISIONS.md` (the lead owns them). If the brief is ambiguous, return `status: "needs_input"` with questions instead of guessing.

## Audit (sensitive changes only)
Audit only a change that touches sensitive data or security (owner, 2026-12-22). Docs, UI and ordinary features get tests and the author's own checks, no audit. `scripts/audit-rules.ps1` holds the exact list of sensitive files: database and schemas, passwords and passcode, permissions, history, private tabs, links from outside, page prompts, downloads, stored thumbnails, backup and import, gecko extensions, updates, Gradle and build files, `.github/`, `scripts/`, release branches. If a change handles private data or security in a file outside the list, audit it too. `MainViewModel.kt` and `SettingsViewModel.kt` are left out on purpose, since nearly every feature edits them: audit those edits when they touch private tabs, clearing data or logins.

The auditor is never from the author's vendor. Run `.\scripts\audit.ps1 -Author <who wrote it>` once, when the work is finished, verify each finding, and paste its `## Audit` block into the PR (skill `review-gate`). Add `-ForceRisky` for a change in a file outside the list that still handles private data or security. `.github/workflows/audit.yml` fails a sensitive PR without a valid block and passes every other PR, unless its block says `Risk: risky` (from `-ForceRisky`), which it then checks too.

| Author | Auditors |
|---|---|
| Claude | Codex and Gemini |
| Codex | Gemini and Claude Opus |
| Gemini | Codex and Claude Opus |
| Mixed or human | Two, at least one from outside |

- **Fallback:** if an outside auditor fails or is out of quota, try the other; only then a Claude Opus subagent, with a `Fallback:` line saying why. A sensitive change with no outside auditor waits.
- CI runs the audit script and rules from the PR's base commit, so a change to them takes effect after it merges. `audit.yml` itself comes from the PR, so read any PR that edits it.
- The check reads the PR text; it cannot prove an audit ran. Never write an auditor line for a run that did not happen.

## Every issue becomes a check
A bug or a serious audit finding gets fixed with an automated check in the same PR, so it cannot come back (smaller audit findings may be listed in the PR for later): a unit test for code, a script or CI check for a process mistake. Each high or medium finding in the PR ends with `test: <path>`, `no-test: <why nothing can be automated>` or `declined: <why it is not real>`. A written lesson (`orchestration/LESSONS.md`) is the last resort, not the fix.
