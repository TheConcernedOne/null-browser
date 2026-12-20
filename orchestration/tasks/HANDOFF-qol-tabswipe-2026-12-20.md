# Handoff: qol-tabswipe (2026-12-20)
Budget: qol-tabswipe | lead sonnet | plan: 4 stages, 4 subagents (haiku 2, sonnet 0, opus 1) | stop at: ~60 tool calls or PR | actual: ~45 tool calls, 3 subagents (haiku 2, opus 1), within plan.

## Done
- Toolbar swipe, mock direction A: `ui/main/TabSwipe.kt` (pure decisions + `swipeEntries` in tray order), `ui/main/TabSwipeUi.kt` (gesture, settle, neighbour pill, edge fade, chip popup, first-use hint popup, nudge), glue in `ZenChrome.kt` (BrowserToolbar, AddressPill), `MainActivity.kt`, `MainViewModel.kt` (`tabSwipe`, hint counter), Settings row, `PrefKeys.TAB_SWIPE` / `TAB_SWIPE_HINT_SEEN`.
- Tests: `TabSwipeTest.kt` (thresholds, flick, against-flick, ends, RTL, 0/1 tab, order, groups, private).
- Opus review: 3 high, 2 medium, 3 low; all fixed except the low "engage point" note (declared).

## Verified
- Not run locally (Gradle blocked in Claude shells). CI on the PR is the test run.

## Not done / not verified
- Page crossfade (instant swap: ThumbnailStore is locked by the wave2-memory PR).
- No phone check: thumb reach, haptic feel, 200% font scale, TalkBack, long-URL drag over the pill (Initial-pass gesture), popup placement.
- Hint flag is a DataStore boolean, not MarkerStore (MarkerStore is the identity file).
- Thresholds count from the point the drag engages (after touch slop), so about 8 dp more travel than the spec's wording.

## Next
- Owner phone check, then merge. If the hint feels wrong, move its trigger; if edge strips clash with system back, widen them.

## Open decisions for the owner
- Keep "hint dismisses on tap of the card only" (spec said "a tap")?

## Lessons
- `addPointerInputChange` is a separate import from `VelocityTracker`; a gesture over buttons plus a scrollable text field must read in the Initial pass.
