# Lessons (process rules learned from how we work)

Rules for this file: skill `lessons-loop`. Cap 25 active lessons, ~6 KB. Bugs go in `BUGLOG.md`, decisions in `DECISIONS.md`. Evidence must exist in the repo or its PRs (`TheConcernedOne/zen-android-unofficial`). Seeded 2026-12-20 from the first week of parallel sessions.

## Active and candidate

L-003 | briefs, merge | active | hits 1 | last 2026-12-20 | supersedes -
Parallel briefs name the files each session may touch; where two must share a file, the PR bodies state who merges first.
Check: `gh pr view <n> --json files` for every PR of a wave shows no unplanned overlap | ev: PR #12 and PR #19 both edit `ZenChrome.kt` and `MainViewModel.kt`; PR #10 is stacked on #9. No conflict recorded after merging, so this is a risk found, not a failure. Related rule: `docs/WORKFLOW.md:25` ("disjoint files"). A second real overlap or conflict promotes it: add "state merge order in the PR body" there (PR + review-gate).

L-005 | tokens, review | candidate | hits 0 | last 2026-12-20 | supersedes -
Haiku Explore digests (under 60 lines) replace wide reads by the lead; record lead tool calls and digest count in the budget line to prove the saving.
Check: handoff `Budget:` lines of 3 sessions show tool calls with and without digests | ev: `docs/WORKFLOW.md:8`, `docs/WORKFLOW.md:23` (budgets are starting values, not measurements). Delete if unconfirmed by 2027-01-03.

L-007 | device, ui | active | hits 2 | last 2026-12-25 | supersedes -
On the phone, find each control by its label (`uiautomator dump`) right before tapping; never chain taps at fixed coordinates. The toolbar hides again within seconds.
Check: after a scripted run, the exported database matches the backup | ev: 2026-12-20 a tap hit the page; 2026-12-25 text went into an open page (`orchestration/tasks/HANDOFF-v1.1.0-2026-12-24.md`). In Compact mode tap "Show toolbar", then the menu within 1 s.

L-008 | build, review, tokens | active | hits 1 | last 2026-12-24 | supersedes -
In a parallel batch, builders only write code; the lead merges early and runs one full test run and one combined audit (auditors side by side).
Check: a batch handoff lists one Gradle run per merge round, not per branch | ev: `orchestration/tasks/HANDOFF-v1.1.0-2026-12-24.md` (per-branch runs of 5 to 12 minutes queued; the combined run took 10). Owner correction. Use `orchestration/bin/gradle-turn.ps1`.

L-009 | briefs | active | hits 1 | last 2026-12-24 | supersedes -
Brief a bug with a file to start from, and accept "needs a phone" only after the code was read for the cause.
Check: a skipped bug in a report names the lines that were read | ev: BUG-032 to BUG-036, first skipped, then found by reading.

L-010 | device | active | hits 1 | last 2026-12-25 | supersedes -
Ask for the phone in the first message of a release session, so checks by eye run alongside the builds.
Check: the handoff's phone list is empty at release | ev: `orchestration/tasks/HANDOFF-v1.1.0-2026-12-24.md`, "Not done".

## Already promoted (pointer only; delete at the next consolidation)
- L-001 build, tests: Gradle runs from Claude's PowerShell tool since 2026-12-22 (it was blocked before); use `orchestration/bin/gradle-turn.ps1`, which sets JDK 21 and a no-space `user.home` junction for Robolectric. In `AGENTS.md:14`; seen again at `orchestration/STATE.md:16`. Not in `BUGLOG.md`.
- L-002 git, gh: `.git/config` and the active `gh` account are shared across parallel sessions; re-check email before commit and account before push. In `AGENTS.md:23` (rule 6) and `docs/WORKFLOW.md:57`; PR #17 (git identity for sessions).
- L-006 ui: UI/UX work starts with a mock, a filtered mock review and owner OK. In `CLAUDE.md:20`; PR #7; `DECISIONS.md` 2026-12-20 tab swipe and pin tabs ("Built as approved").

## Unverified (not lessons yet)
- Worker sessions claiming tests passed that CI did not run: no incident found in the repo (handoffs say "tests not run" plainly). Rule already in `AGENTS.md` ("A build is verified only when the command was run and its output quoted").

## Loop metrics (one row per consolidation; `n/a` when not measurable)

| Period | Budget actual/plan | Review findings (h/m/l) per PR | CI first-pass | Lead interventions | Merge overlaps |
|---|---|---|---|---|---|
| 2026-12-20 (baseline) | n/a | n/a | not tallied; branch `qol-pin` had a failed first run, then passed | n/a | 2 pairs (#12/#19, #9/#10) |
| 2026-12-24 (v1.1.0) | n/a | combined audit, Codex 1/5/1, Gemini 1/4/2 | n/a | 3 | 6 branches on `MainViewModel.kt` |
