# Workflow playbook: token economy for Claude Pro limits

Goal: use the 5-hour usage window fully, at low cost, without lowering quality. Rules for who does what are in `CLAUDE.md` and `AGENTS.md`; this file is the why and the how.

## 1. The cost model
**Cost = model calls x context size.** Every call re-reads the whole context (mostly as cheap cache reads), so a long session pays for its history on every turn. A token report from another of the owner's projects (measurement only) shows the shape: 96-99% of all tokens were cache reads and under 0.4% were output; the biggest spend was long multi-subagent Opus sessions (one session alone was about a billion tokens). So:
- Shorten and split sessions. Do not try to make answers shorter.
- Keep big output out of the lead: subagents return digests, scripts print one-line summaries.
- Use the expensive model (Opus) for one bounded call (the PR review), not for whole sessions.

## 2. Lanes and model routing
| Work | Who | Notes |
|------|-----|-------|
| Plan, integrate, implement, run checks | Sonnet 5.5 lead (or Sonnet subagent) | Default model |
| Explore, research, log triage | Haiku `Explore` subagents | Read-only, digest under 60 lines |
| Small mechanical edits | Haiku 5.5 | Rename, format, repeated one-line changes |
| Review before every PR | Opus subagent (`Agent`, `model: opus`) | Skill `review-gate`; never the author |
| Small well-scoped code pieces | Codex in its own worktree (`-Worktree`) | Skill `codex-delegate`; reviewed by a different agent; no Gradle |

NVIDIA NIM is off. Max 3 live sessions; one writer per file set.

## 3. Sizing sessions for a Pro 5-hour window
Starting values, not measurements. Check them after each wave and adjust.
- **One session per stage or task**, ending in one PR, one research digest or one handoff file. Bridge sessions with a handoff file (skill `handoff`), not by carrying history.
- **Run at most 3 sessions at once**, started together, each with disjoint files. Estimate: three medium sessions fit one window; five probably do not.
- **Stop and hand off** when a session has used about 60 tool calls, or its context feels heavy (long diffs or logs pasted in). `/compact` only at a stage boundary if you stay.
- **Put the Opus review at the end of the session, once.** Budget one review per PR, not one per commit. If the review finds real issues, fix and re-check only those, at most 2 loops.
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

## 6. Opus review checklist (what the reviewer is told to check)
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
- PR goes to `TheConcernedOne/zen-android-unofficial`, base `master`, using `.github/pull_request_template.md`. Never merge your own PR; the owner merges.
- Conventional commits (`feat:`, `fix:`, `docs:`, `chore:`). No attribution lines. MPL header only on new source files.
- Quote the commands you ran and their results. Say what was skipped or not verified.
- No CI workflows (removed on purpose). `verify-build.ps1` is the check.

## 8. Versions (source of truth)
The release identity is the **annotated git tag `vX.Y.Z` on `master`**. `BuildConfig.RELEASE_TAG` in `app/build.gradle.kts` must equal the tag; the in-app update notice (`updates/ReleaseUpdates.kt`) compares it with GitHub's latest release, so bump it in the release commit, before tagging. `versionName` (`1.0.0-alpha`) and `versionCode` (`1`) are placeholders that have never tracked releases; `versionName` is only what Android reports (Settings > About reads it). Do not change them as part of workflow or feature work; changing them is a separate decision (DECISIONS.md).

## 9. What was not adopted, and why
- **OpenWolf `.wolf/` bookkeeping** (per-file anatomy, memory ledger, buglog JSON, validator): two extra writes per file edit and a large directory contract. For one Gradle module, `git log`, `STATE.md`, `BUGLOG.md` and a short handoff cover continuity at far lower cost.
- **Recursive self-improvement (RSI) proposal:** searched in a private repo of the owner's (all three branches); no such document exists, and no automated lessons loop. The nearest practice, human-kept decision and bug logs, already exists here (`DECISIONS.md`, `BUGLOG.md`). Lessons go there, one line each, via the `handoff` skill.
- **CI, NIM, video/design/HIPAA/GSD skills:** off or irrelevant to this repo.
