# Handoff: v1.1.0, the whole backlog (2026-12-24)
Budget: lead + about 12 agents | plan: every approved backlog item shipped by 21:00 | actual: see the PR

## Done
- Glance, compact mode, bookmark folders (database v6, Firefox import, screen, star, new tab), Mods, small wins (launcher shortcuts, save as PDF, remembered desktop site, clear on exit) and the open bugs (BUG-031 to BUG-039), merged into `release/v1.1.0`.
- Specs and mocks: `docs/design/backlog-mocks/`, `docs/design/glance-mock/`.
- PRs #51 (v1.0.0 audit leftovers) and #52 (bookmark folders, part A) are contained in the release PR. #53 (audit gaps) is separate.

## Verified
- 684 unit tests, 0 failures, 2 skipped; release build and signing check on the tested commit; Codex and Gemini audits (records in PR #54).
- On an OPPO phone (Android 16, dark theme), v1.1.0 installed over v1.0.0 on 2026-12-25: database v5 to v6 with 10 tabs, 15 history rows and 1 bookmark kept; compact handle and its tip; Glance open and swipe to close; new tab; Bookmarks; Appearance, Mods and Privacy screens; typing at normal speed; private tab with the plum strip and nothing written to history; no crash.

## Not done / not verified
- Phone checks left: Clear on exit with quit and reopen (not tried, it would delete the owner's data; use a side copy), Save as PDF, launcher shortcuts by tap, the New private tab shortcut while locked, the star's bookmark sheet and folders, desktop site after a restart, light theme, 130% and 200% text, 360x760, a white page in a private tab, the welcome button.
- With the keyboard open, the new tab's logo slides under the status bar when Essentials fill the screen (cosmetic).
- Known limits: Glance "Open in tab" reloads the page; Save as PDF has no Cancel; pages restored from the back/forward cache do not re-apply desktop mode; at 360dp with 1.3x text the Toolbar options stack; rotating closes the bookmark sheet; two folder pickers exist (`ui/main/BookmarkNewTab.kt` and `ui/bookmarks/`).
- Still open: the address bar once focused itself on a cold launch (cause not found).
- README image text (`docs/readme/src/panels.py`) still says "Full-screen browsing"; it needs a mock and the owner's OK.
- PR #53 follow-ups: `DownloadsViewModel.kt`, `ExtensionPromptUi.kt`, `GeckoPrefs.kt`, `HistoryActivity.kt` should join the sensitive list; the rename check misses `ExtensionState.kt` and `PrivatePasscode.kt`; a lowercase `## audit` heading is not matched the same way everywhere.

## Next
1. The three open ship-audit findings in PR #54: tabs reachable by TalkBack or keyboard during the start clear; a thumbnail save that ends just after the clear; an add-on prompt from a private tab after the lock.
2. The phone checks above, on a side copy where they delete data.
3. PR #53 and its follow-ups, then the README panels.

## Lessons
- Slowest part: every branch ran its own 5 to 12 minute Gradle run and its own audit through one queue, with under 1 GB of memory free. One combined run took 10 minutes. See L-008; the queue is now `orchestration/bin/gradle-turn.ps1`.
- An idle Gradle daemon held about 2 GB. The queue script uses `--no-daemon`.
- Three tests failed only because the user folder has a space; the queue script now sets a user folder without one.
- Six bugs were skipped as "needs a phone"; reading the code found five causes (L-009).
- The phone was connected only at the end, so checks by eye came after the build was final (L-010).
- Scripted taps at fixed coordinates typed into a real page when the toolbar had moved (L-007). Back up first, compare the database with the backup afterwards, and delete the test rows.
- A trial release build before the final one caught two missing imports early. Builders who may not run Gradle should at least grep that every new symbol is imported.
- Two outside auditors side by side, on two copies of one commit, took half the time of one after the other. The audit must match the last commit, so docs go in before it.
- Removing worktrees with builds in them fails on Windows with "Filename too long"; delete the leftovers by exact `\\?\` path.
- A fix added a selection ring, against the no-lines rule (`AGENTS.md` rule 9); it was removed. Re-read rule 9 when reviewing any UI fix, not only new screens.
- metrics: budget n/a | combined audit findings: Codex 1 high, 5 medium, 1 low; Gemini 1 high (the same), 4 medium, 2 low | owner corrections 3 (why queued, how long, too slow) | overlaps: 6 branches shared `MainViewModel.kt` and `MainActivity.kt`
