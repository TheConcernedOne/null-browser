# Handoff: v1.1.0, the whole backlog (2026-12-24)
Budget: lead + about 12 agents | plan: every approved backlog item shipped by 21:00 | actual: see the PR

## Done
- Glance, compact mode, bookmark folders (database v6, Firefox import, screen, star, new tab), Mods, small wins (launcher shortcuts, save as PDF, remembered desktop site, clear on exit) and the open bugs (BUG-031 to BUG-039), merged into `release/v1.1.0`.
- Specs and mocks: `docs/design/backlog-mocks/`, `docs/design/glance-mock/`.
- PRs #51 (v1.0.0 audit leftovers) and #52 (bookmark folders, part A) are contained in the release PR. #53 (audit gaps) is separate.

## Verified
- See the release PR: full unit suite, combined audit, release APK signature. Nothing here is claimed twice.

## Not done / not verified
- Phone checks: Glance, compact handle with gesture navigation, new tab at 360x760 and at 130% and 200% text, bookmark sheet, first key after tapping the address bar, private strip over a white page, Settings keyboard focus, welcome button sweep.
- Known limits: Glance "Open in tab" reloads the page; Save as PDF has no Cancel; pages restored from the back/forward cache do not re-apply desktop mode; at 360dp with 1.3x text the Toolbar options stack; rotating closes the bookmark sheet; two folder pickers exist (`ui/main/BookmarkNewTab.kt` and `ui/bookmarks/`).
- Still open: the address bar once focused itself on a cold launch (cause not found).
- README image text (`docs/readme/src/panels.py`) still says "Full-screen browsing"; it needs a mock and the owner's OK.
- PR #53 follow-ups: `DownloadsViewModel.kt`, `ExtensionPromptUi.kt`, `GeckoPrefs.kt`, `HistoryActivity.kt` should join the sensitive list; the rename check misses `ExtensionState.kt` and `PrivatePasscode.kt`; a lowercase `## audit` heading is not matched the same way everywhere.

## Next
- Phone checks above, then the README panels, then the #53 follow-ups.

## Lessons
- Slowest part: every branch ran its own 5 to 12 minute Gradle run and its own audit through one queue, with under 1 GB of memory free. One combined run took 10 minutes. See L-008; the queue is now `orchestration/bin/gradle-turn.ps1`.
- An idle Gradle daemon held about 2 GB. The queue script uses `--no-daemon`.
- Three tests failed only because the user folder has a space; the queue script now sets a user folder without one.
- Six bugs were skipped as "needs a phone"; reading the code found five causes (L-009).
- No phone was connected all session, so nothing was checked by eye (L-010).
- A fix added a selection ring, against the no-lines rule (`AGENTS.md` rule 9); it was removed. Re-read rule 9 when reviewing any UI fix, not only new screens.
- metrics: budget n/a | combined audit findings: Codex 1 high, 5 medium, 1 low; Gemini 1 high (the same), 4 medium, 2 low | owner corrections 3 (why queued, how long, too slow) | overlaps: 6 branches shared `MainViewModel.kt` and `MainActivity.kt`
