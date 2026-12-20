---
name: ux-laws
description: Review Zen's screens against mobile UX laws (Fitts, Hick, Jakob), a strict 4dp grid, tap feedback and measured motion smoothness, with evidence and fixes. Use for a UX review of a screen or flow.
---

# UX laws review

Uses the device setup, restore rules, state matrix, dump and screenshot steps of `ui-check` and `test-on-device` (read them first). Output in `orchestration/runs/ux-<yyyyMMdd-HHmmss>/` (gitignored, keep local). Each finding: `law | screen/state | evidence (node, number, file:line, screenshot) | fix`. No evidence, no finding. Taste goes to the owner as a question. The limits below marked "owner rule" are the owner's bar, not claims from the cited sources.

## 1. Fitts's law (https://lawsofux.com/fittss-law/)
Targets are 48dp or more (https://developer.android.com/guide/topics/ui/accessibility/apps). Owner rule: a screen's primary actions sit in the lower third. From the dump: centre y over 2/3 of screen height, bounds at least 48x48 dp (allow 0.5dp rounding). Skip standard top-bar back/up buttons (Jakob expects them there) and a toolbar the owner moved to the top in Settings.

## 2. Hick's law (https://lawsofux.com/hicks-law/)
Count clickable nodes per screen, menu and sheet. Over about 7 at one level is a candidate (heuristic, not from the law): propose grouping or a default. The count is the evidence; the limit is the owner's call.

## 3. Jakob's law (https://lawsofux.com/jakobs-law/)
On the same phone, with the browser the owner already has (Chrome or Firefox, if installed), compare: back gesture, link long-press menu, tab switcher, share sheet, text selection, find in page, pull to refresh. Report only differences you saw in both apps. A missing convention is a finding; "feels different" is a question.

## 4. Grid, strict (owner rule: 4dp, as DESIGN.md:158)
Any spacing, margin, padding or size not a multiple of 4dp fails. Exempt 0 and 1dp hairlines (assumption: owner confirms) and the documented 6dp page-card inset below.
- Side insets: the page card sits 6dp from the left and right screen edges (DESIGN.md:158) on every screen and state (DESIGN.md says Settings and History use the same card; check Bookmarks and Downloads too). Any other side inset, or the same screen differing between states, fails. Content padding inside the card must be the same on every screen (a multiple of 4dp).
- Static: `Get-ChildItem app\src\main\java -Recurse -Filter *.kt | Select-String -Pattern '\b\d+(\.\d+)?\.dp\b'`. Fail values given to `padding`, `size`, `width`, `height`, `offset`, `spacedBy`, `Spacer` where `abs(v) % 4 != 0`, except a 6dp that is the card inset (file:line each). List the rest (radii, elevation, strokes, icon sizes, `toPx` drag distances, computed or named values the grep cannot see) as "check by hand".
- Device: from the dump, left and right inset of the page card and the padding of content inside it, per screen, in dp (round px to the nearest px first, allow 0.5dp), and the same left edge across screens.
- DESIGN.md's spacing scale is 4, 8, 12, 16, 24, 32, 48dp plus the 6dp `page-inset` (the owner removed the old 2dp step). Strokes such as the 2dp current-tab outline (DESIGN.md:181) are "check by hand". Do not edit DESIGN.md in a review; a scale change needs the owner.

## 5. Micro interactions (https://lawsofux.com/doherty-threshold/: respond under 400 ms)
- Static: `Select-String` for `indication = null`, `noRipple`, `clickable` with no visible press state. `durationMillis`, `tween(`, `spring(`: owner rule 100 to 300 ms; exempt `infiniteRepeatable` and loading spinners, ask the owner about onboarding; durations in constants or Material defaults are missed by grep.
- Feedback: every target shows a ripple or press state; haptics where a gesture commits (`HapticFeedback` is used in `TabSwipeUi.kt`, `TabTray.kt`). Short `adb shell screenrecord --time-limit 5` clips (pull, then `adb shell rm`; keep local; private windows record black) are for feedback only, not timing, since the frame rate varies.
- Pull to refresh: none in `app/src/main/java`; report as a Jakob gap for the owner, do not add it.
- States: open `adb shell am start -a android.intent.action.VIEW -d https://localhost:1/ app.zen.browser` (no personal data) for the error state, a slow page for loading, a download or import for success; close the test tab after. A missing visible loading, success or error state is a finding.

## 6. Motion smoothness (measured; only Zen's own UI frames)
Use a release or minified build (`install-phone.ps1 -Apk`); debug numbers say "indicative only". Per animation (tab tray, toolbar show/hide, tab swipe, menus): warm up once, then 3 runs of `adb shell dumpsys gfxinfo app.zen.browser reset`, trigger with `adb shell input tap/swipe`, wait about 1 s, `adb shell dumpsys gfxinfo app.zen.browser`. Record `Total frames rendered`, `Janky frames` (not the "legacy" line), 90th and 95th percentile ms, `Number Missed Vsync`, `Number Slow UI thread`, `Number High input latency`. Frames over the refresh interval are jank (https://developer.android.com/topic/performance/vitals/render). Owner rule, proposed: fail at median above 2% janky, or any frame over 700 ms (read the histogram or `gfxinfo app.zen.browser framestats`). Under 30 frames: "not measured". GeckoView page scrolling is not counted here and is out of scope.

## Report
At most 12 lines, worst first, then "Questions for the owner" and "Not covered". Real bugs go in `orchestration/BUGLOG.md`.
