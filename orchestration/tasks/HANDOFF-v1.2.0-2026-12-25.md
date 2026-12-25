# Handoff: v1.2.0 released, v1.2.1 and v1.3.0 next (2026-12-25)
Budget: lead + about 15 agents | plan: v1.2.0 published on 2026-12-25 | actual: published 17:26, after 6 audit rounds

## Done
- v1.2.0 (#56): locked tab groups, two kinds of private tabs, backup file, pause and resume downloads, site search, colour dial, widget, password generator, new tab choice, Recently closed kept, new logo on the error page. Look and behaviour: `docs/design/v1.2.0-mocks/SPEC.md`.

## Verified
- CI on the tagged code: `test`, `audit-rules` and `audit` pass. Release build and signing check on the same commit. The public download has the tested checksum.
- On an OPPO phone (Android 16), on side copies of **earlier** commits: password generator, save prompt, locked group, Glance hand-over, Desktop site, site search, download pause and resume, backup and restore (before the last backup fixes), update from one side copy to another.

## Not verified
- Nothing of the final commit ran on a phone. Check first: update the owner's v1.1.0 to v1.2.0 (back up first, compare tabs, history and bookmarks), the error page logo, export and restore, "Remove lock" with a wrong and a right passcode.
- The widget, launcher shortcuts, TalkBack by ear, Clear on exit with reopen, light theme and large text on the new screens.

## Next: v1.2.1 (small, one session)
1. **BUG-116 first** (high): the restore folder of adb.
2. BUG-117 to BUG-120, then BUG-114 (nine small ones, listed there), BUG-084, BUG-085.
3. Uploads from a locked tab do not work: opening the file picker locks the tab. Needs a decision.
4. Two-button rule (`DESIGN.md`): the passcode, saved login and date picker dialogs still have three. Mock first.
5. The phone checks above. Remove the old side copy (`app.zen.browser.test`) and `slow*.bin` / `pocket-zen-2026-12-25*.zbk` in Download from the owner's phone.

## Then: v1.3.0, Boosts and Split view
- **Phone spike first**, before any mock: (a) a second built-in extension applies CSS for a site before the page paints; (b) two live pages draw correctly side by side. If either fails, go back to the owner.
- Boosts: built-in extension `assets/extensions/boosts/` like the reader one; tap to hide parts of a page with undo, tint, font and dark look per site. No custom JavaScript; Kotlin checks every selector and colour. Reuse the unused `boosts` table and `BoostDao`. The hard-coded reader id in `ReaderState.kt` becomes a list. Private tabs save nothing.
- Split view: stacked upright, side by side in landscape or on wide screens (owner). A second tab id next to the current one; the "is this the current tab" checks in `MainViewModel.kt` become "is this tab on screen"; both halves are kept from unloading. Never mixes private and normal tabs. Not on low-memory phones.
- One mock page, one owner OK, one audit, one release.

## Lessons
- Every audit round found something new, also in the fixes of the round before. Agree with the owner before the first audit which severity stops a release, and look for whole classes (all writable inputs, all row limits) instead of the one finding.
- CI runs all unit tests in under 3 minutes, faster than the PC. Push early and let it test.
- Try each feature on a real page on the phone as soon as it builds: the password generator never appeared until then (BUG-086).
- The phone was gone at the end again (L-010). Do the update of the real app in the middle, not last.
- Start the release build and the audit at the same moment on two worktrees; the build takes 15 minutes, the audit 20 to 27.
- metrics: final audit Codex 1 high, 3 medium; Gemini 1 high (the same), 1 medium (the same as one of Codex), 1 low | owner corrections: speed (3), three-button prompt, old logo
