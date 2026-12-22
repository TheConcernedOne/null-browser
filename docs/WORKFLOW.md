# Workflow playbook: token economy for Claude Pro limits

Goal: use the 5-hour usage window fully, at low cost, without lowering quality. Rules for who does what are in `CLAUDE.md` and `AGENTS.md`; this file is the why and the how.

## 1. The cost model
**Cost = model calls x context size.** Every call re-reads the whole context (mostly as cheap cache reads), so a long session pays for its history on every turn. A token report from another of the owner's projects (measurement only) shows the shape: 96-99% of all tokens were cache reads and under 0.4% were output; the biggest spend was long multi-subagent Opus sessions (one session alone was about a billion tokens). So:
- Shorten and split sessions. Do not try to make answers shorter.
- Keep big output out of the lead: subagents return digests, scripts print one-line summaries.
- Use the expensive model (Opus) only for a bounded audit call, not for whole sessions.

## 2. Lanes and model routing
Who implements and who audits: `AGENTS.md`, "Lanes" and "Audit". Why the audit crosses vendors: a model tends to miss the same things it missed while writing, so another vendor reads the diff. Keep Claude usage down by giving well-scoped pieces to Codex and Gemini.

## 3. Sizing sessions for a Pro 5-hour window
Starting values, not measurements. Check them after each wave and adjust.
- **One session per stage or task**, ending in one PR, one research digest or one handoff file. Bridge sessions with a handoff file (skill `handoff`), not by carrying history.
- **Run at most 3 sessions at once**, started together, each with disjoint files. Estimate: three medium sessions fit one window; five probably do not.
- **Stop and hand off** when a session has used about 60 tool calls, or its context feels heavy (long diffs or logs pasted in). `/compact` only at a stage boundary if you stay.
- **Audit only sensitive changes** (`AGENTS.md` "Audit"), once, at the end of the session. Smaller findings can be listed in the PR for later; fix a serious one, add its check and audit the new head once more.
- **Batch checks into one command** (build + tests + grep of the summary), and run parallel subagents in the foreground so they report together.
- **Order the window:** research and implementation sessions first, the lead's single serialized assemble when they are done, reviews and PRs last.
- Prefer one feature per release; minor fixes go to the next release instead of blocking.

## 4. Budget line (first message of every session, repeated in the handoff)
```
Budget: <session name> | lead <model> | plan: <n> stages, <n> subagents (haiku <n>, sonnet <n>, opus <n, max 1; 2 only if a fix was large or touched security>) | stop at: <tool calls or stage> | actual: <fill at handoff>
```
Example: `Budget: search-speed | lead sonnet-5.5 | plan: research, implement, review; 2 subagents (haiku 1, opus 1) | stop at: ~60 tool calls | actual: 48 calls, 1 review loop`.
Checks: the plan names its stop point; actual is filled in at handoff; if actual is more than 1.5x the plan, say why in the handoff so the next wave sizes better.

## 5. Research-first checklist (mandatory, before any code)
- [ ] `orchestration/STATE.md` read directly (it is small); `BUGLOG.md` and `DECISIONS.md` grepped for the area (or a Haiku digest).
- [ ] Source files for the area located and summarized with `file:line`.
- [ ] Existing helper, pattern or dependency that already solves it listed (reuse before writing).
- [ ] Smaller or better approach considered; what you will not build said in one line.
- [ ] Risks: data loss, migrations, permissions, GeckoView version behaviour, phone-only behaviour.
- [ ] A 10-15 line findings summary kept for the PR description.

## 6. Audit checklist
What every auditor checks:
- Does the diff do what the brief says, nothing more? Dead code, stray files, unrelated reformatting?
- Correctness: edge cases, threading (main vs background), lifecycle, null and empty states, Room migrations and schemas.
- Security and privacy: secrets, tokens, personal data in logs or committed files, exported components, intents and deep links, GeckoView JavaScript injection, raw SQL, file paths from input.
- Contradictions or stale references between `CLAUDE.md`, `AGENTS.md`, this file, skills and `STATE.md`.
- Tests: are the new branches covered, and were the area's tests actually run (output quoted)?
- What would waste tokens or break a future session (huge files to read, wrong paths, rules that conflict).
Each finding: severity, `file:line`, concrete fix. Verify each against the code before acting; ignore pattern-matches with no evidence.

## 7. PR rules
- **Commit identity:** before any commit in a session or worktree, set `git config user.email` to the noreply address of the GitHub account you push as (`<id>+<login>@users.noreply.github.com`, id from `gh api user --jq .id` while that account is active) and `user.name` to the login. Never the owner's personal address. `.git/config` and the active `gh` account are shared by every worktree and session, so check `git config user.email` right before committing and run `gh auth switch --user <it>` right before pushing.
- Branch from `master`, name `<area>-<slug>` (for example `wave0-workflow`). One topic per PR, small.
- PR goes to `oauracle/pocket-zen`, base `master`, using `.github/pull_request_template.md`. Never merge your own PR; the owner merges.
- Conventional commits (`feat:`, `fix:`, `docs:`, `chore:`). No attribution lines. MPL header only on new source files.
- Quote the commands you ran and their results. Say what was skipped or not verified.
- CI runs the unit tests (`ci.yml`) and the audit check (`audit.yml`, which asks for an audit only on sensitive files); wait for both to be green. `verify-build.ps1` is the local assemble check.

## 8. Versions (source of truth)
The release identity is the **annotated git tag `vX.Y.Z` on `master`**, and it has one source in the code: `val releaseTag = "vX.Y.Z"` at the top of `app/build.gradle.kts`. `versionName` (`X.Y.Z`), `versionCode` (`X*10000 + Y*100 + Z`, so it only rises; minor and patch must stay below 100) and `BuildConfig.RELEASE_TAG` are derived from it, and the release APK is named `pocket-zen-<tag>.apk`. Settings > About shows `VERSION_NAME`; the in-app update notice (`updates/ReleaseUpdates.kt`) compares `RELEASE_TAG` with GitHub's latest release. Never edit those three separately (DECISIONS 2026-12-20).

Release checklist (`ReleaseVersionTest` fails if one is missed): bump `releaseTag` in the release commit, then change the version in `PRIVACY.md` and its copy in `app/src/main/assets/legal/` (re-read the notice first), the APK name in `website/index.html`, the version in `STATE.md` and the install filename in `README.md` Install in the same commit, then tag.

**Signing key:** since v1.0.0 every release must be signed with the key whose certificate SHA-256 is `6ecf6d3b0640b11b4aa64568164db025bf7ad10a46a4e7b371d26a2abce04d9a`. Before tagging, run `.\scripts\check-release-apk.ps1 <apk>` on the exact file you will upload; it fails on any other key (add `-Sdk <folder>` if your SDK is only set in `local.properties`). The pinned key is the one of the published v1.0.0, so this is also the comparison with the latest published APK. A wrong key means nobody can update in place (BUG-030). Keep a private backup of the key; never commit it.

## 9. What was not adopted, and why
- **OpenWolf `.wolf/` bookkeeping** (per-file anatomy, memory ledger, buglog JSON, validator): two extra writes per file edit and a large directory contract. For one Gradle module, `git log`, `STATE.md`, `BUGLOG.md` and a short handoff cover continuity at far lower cost.
- **Recursive self-improvement (RSI) proposal:** no such document exists in the owner's private repo (all three branches), and no automation is adopted. Adopted in reduced form: the human-run `lessons-loop` skill and `orchestration/LESSONS.md` for process lessons, via the `handoff` skill. Bugs stay in `BUGLOG.md`, decisions in `DECISIONS.md`.
- **NIM, video/design/HIPAA/GSD skills:** off or irrelevant to this repo.

## 10. Release notes
Write every GitHub release body from `docs/release-notes-template.md` (install steps, SHA-256, and what the debug-key signature means for updates). Keep README Install in step with it.
