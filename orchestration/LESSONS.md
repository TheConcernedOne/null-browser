# Lessons (process rules learned from how we work)

Rules for this file: skill `lessons-loop`. Cap 25 active lessons, ~6 KB. Bugs go in `BUGLOG.md`, decisions in `DECISIONS.md`. Evidence must exist in the repo or its PRs (`TheConcernedOne/zen-android-unofficial`). Seeded 2026-12-20 from the first week of parallel sessions.

## Active and candidate

L-003 | briefs, merge | active | hits 1 | last 2026-12-20 | supersedes -
Parallel briefs name the files each session may touch; where two must share a file, the PR bodies state who merges first.
Check: `gh pr view <n> --json files` for every PR of a wave shows no unplanned overlap | ev: PR #12 and PR #19 both edit `ZenChrome.kt` and `MainViewModel.kt`; PR #10 is stacked on #9. No conflict recorded after merging, so this is a risk found, not a failure. Related rule: `docs/WORKFLOW.md:25` ("disjoint files"). A second real overlap or conflict promotes it: add "state merge order in the PR body" there (PR + review-gate).

L-005 | tokens, review | candidate | hits 0 | last 2026-12-20 | supersedes -
Haiku Explore digests (under 60 lines) replace wide reads by the lead; record lead tool calls and digest count in the budget line to prove the saving.
Check: handoff `Budget:` lines of 3 sessions show tool calls with and without digests | ev: `docs/WORKFLOW.md:8`, `docs/WORKFLOW.md:23` (budgets are starting values, not measurements). Delete if unconfirmed by 2027-01-03.

L-007 | device, ui | candidate | hits 0 | last 2026-12-20 | supersedes -
On the phone, fullscreen browsing (default on) hides Zen's toolbar and the status bar after any page loads, and reveals them only briefly on a swipe up. A scripted tap on the toolbar must follow the swipe within about 0.7 s, in one `adb shell` call; a tap sent later lands on the web page. "Close all tabs" (tray menu) cleans up test tabs.
Check: next device run opens the tab tray by swipe-up then tap without a stray page tap | ev: `app/src/main/java/app/zen/browser/ui/main/FullscreenBrowsing.kt:11` (swipe UP reveals), `MainViewModel.kt:360` (default true); the baseline run on 2026-12-20 sent a tap that hit the page. Delete if unconfirmed by 2027-01-03.

## Already promoted (pointer only; delete at the next consolidation)
- L-001 build, tests: never run Gradle from a Claude shell on the owner's PC (JVM loopback blocked); use the Terminal panel and a no-space `user.home` junction for Robolectric. In `AGENTS.md:14`; seen again at `orchestration/STATE.md:16`. Not in `BUGLOG.md`.
- L-002 git, gh: `.git/config` and the active `gh` account are shared across parallel sessions; re-check email before commit and account before push. In `AGENTS.md:23` (rule 6) and `docs/WORKFLOW.md:57`; PR #17 (git identity for sessions).
- L-006 ui: UI/UX work starts with a mock, a filtered mock review and owner OK. In `CLAUDE.md:20`; PR #7; `DECISIONS.md` 2026-12-20 tab swipe and pin tabs ("Built as approved").

## Unverified (not lessons yet)
- Worker sessions claiming tests passed that CI did not run: no incident found in the repo (handoffs say "tests not run" plainly). Rule already in `AGENTS.md` ("A build is verified only when the command was run and its output quoted").

## Loop metrics (one row per consolidation; `n/a` when not measurable)

| Period | Budget actual/plan | Review findings (h/m/l) per PR | CI first-pass | Lead interventions | Merge overlaps |
|---|---|---|---|---|---|
| 2026-12-20 (baseline) | n/a | n/a | not tallied; branch `qol-pin` had a failed first run, then passed | n/a | 2 pairs (#12/#19, #9/#10) |
