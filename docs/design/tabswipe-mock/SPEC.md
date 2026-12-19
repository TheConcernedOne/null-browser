# Toolbar tab swipe: motion and gesture spec (mock, nothing built)

Status: mock for QoL idea 2 in `docs/qol-research-2026-12-19.md`. Open `index.html`, `a.html`, `b.html`. Units are dp. Not run on a device.

## Shared rules (A and B)

| Item | Value |
|---|---|
| Zone | The whole 56 dp toolbar row except 32 dp at each screen edge (296 dp wide on a 360 dp phone). A drag may start on Back, the pill, the tab count or the menu; taps on them behave as today (a drag past slop cancels the press). The edge strips stay clear of the system back gesture. |
| Engage | Horizontal travel > touch slop (`viewConfiguration.touchSlop`, about 8 dp; the "8 dp" figure is not confirmed by Android docs) and `|dx| > 1.5 x |dy|`. A drag that goes vertical first is released untouched. |
| Tap | Unchanged: tap focuses the address. Taps on site info and reload still work. |
| Off when | Address focused; fewer than 2 tabs in this mode; setting off; tablet strip showing (smallest width >= 600 dp, `TabStrip.kt:60`); toolbar hidden by full-screen browsing or hide-on-scroll. |
| Order | Tray order of the current mode; no wrap; normal and private never mix (`privateHidden` tabs unreachable). Tab groups do not stop the swipe. |
| Direction | Swipe left = next tab (LTR); mirrored in RTL. |
| Commit | Finger travel `|dx| >= T` (A 48 dp, B 64 dp) or fling >= 500 dp/s after >= 24 dp. A fling against the drag cancels. |
| Haptic | One light tick when armed (and when it disarms on the way back); one reject tick the first time the rubber-band cap is reached; nothing on release. No haptics exist in the chrome today. |
| Motion | `ZenMotionSpec`: Standard (0.2, 0, 0, 1). Commit 220 ms, cancel 220 ms, end-of-list return 120 ms, page crossfade 120 ms (starts at 100 ms), chip hold 1.5 s and fade 120 ms. No overshoot. |
| Reduce motion | Drag still follows the finger; settle, crossfade, chip fade and hint nudge snap or are skipped. |
| Hint | One card above the toolbar "Swipe the address bar to switch tabs." with "Turn off" and "Got it"; the moving part nudges 22 dp once (240 ms Emphasized out, 240 ms Standard back). Shown once (store in `MarkerStore`) on the third tray tab pick with 3+ tabs open. Dismiss on a successful swipe, a tap, or after 8 s. |
| Setting | Appearance, new `SwitchRow` "Swipe address bar to switch tabs" / "Swipe left or right on the address bar to move between tabs." Default on. New key in `PrefKeys.kt` (every key needs a consumer, see that file's header). |
| Accessibility | TalkBack custom actions "Previous tab" and "Next tab" on the address node; after a switch announce "Tab 4 of 7, slowcooker.cafe" (polite); omit an action when there is no neighbour. Hint buttons 48 dp tall, hint card on the menu container fill for 4.5:1 contrast. The tab manager (ring button) is the always-present non-gesture path (WCAG 2.5.1, 2.5.7). |

## Direction A: Slide the pill

- Pill travels 1.5x the finger inside the slot (gain 1.5, so the next host is readable after a short thumb movement); slot edges fade over 10 dp. Neighbour pill (host only) sits 8 dp away. While dragging, lock and reload icons hide and the neighbour's host starts 14 dp from its edge. Opacity: current 1 to 0.4, neighbour 0.4 to 1 across 220 dp of pill travel.
- Armed: neighbour pill takes the stronger translucent layer (white 15% dark, ink 12% light, lilac 19% private) plus a 1 dp accent edge at 55%: it is the thing about to change.
- Release: past T commits with a 220 ms slide of the remaining distance; the page crossfades 120 ms from 100 ms in (needs the target tab's thumbnail, else instant swap).
- Chip: 28 dp tall, Title Small, Tile Strong fill, `n of N` plus group name and dot, 1.5 s hold, up to toolbar width. Not accent coloured.
- End of list: pill offset `1.5 * cap * tanh(|dx| / (2.5 * cap))` with cap 19 dp of finger (28 dp of pill). No wrap.

## Direction B: Page carries

- Page card and neighbour thumbnail card move at 2.0x the finger (64 dp of finger = 128 dp of page = 37% of the 348 dp card), 8 dp gap, same 16 dp radius and hairline.
- Pill is static. Host text slides 12 dp and crossfades: current fades out by 50% of T, neighbour fades in after.
- Release past T: 220 ms slide to full, live page replaces the thumbnail at the end.
- End of list: cap 14 dp of finger (28 dp of page). No wrap. No chip.

## Research notes (sources; only confirmed items are stated as fact)

- Vivaldi: swipe right/left on the address bar or bottom toolbar switches to next/previous tab; swipe down opens the tab switcher; a setting "Enable Address Bar Swipe Gesture" exists (confirmed on https://vivaldi.com/blog/tips/tip-84/; 5.3 changelog snippet says a toggle was added).
- Firefox (Fenix): setting "Swipe toolbar sideways to switch tabs" (search snippet only, fetch failed); known issues with toolbar at top in one-handed mode and with the swipe area overlapping the toolbar (https://bugzilla.mozilla.org/show_bug.cgi?id=1813334).
- Chrome Android and Samsung Internet: swipe on the toolbar switches tabs (snippets: https://www.phonearena.com/news/Chrome-for-Android-gets-update-to-support-gestures_id47908, https://developer.samsung.com/internet/android). Chrome help page returned 404.
- Brave: toolbar swipe has broken repeatedly on the bottom toolbar and users ask for Safari-style 1:1 feedback (https://community.brave.app/t/use-one-to-one-gestures-like-safari-for-tab-switching-by-swiping-on-the-toolbar/439654). That request is the argument for visible feedback in both A and B.
- NOT confirmed for any browser: thresholds, velocities, haptics, first/last-tab behaviour, private tabs, tab groups, RTL, onboarding hints. Those values in this spec are design choices, not copied behaviour.
- WCAG 2.5.1 Pointer Gestures (Level A): path-based gestures need a single-pointer alternative (https://www.w3.org/WAI/WCAG22/Understanding/pointer-gestures). Touch targets 48 dp (https://support.google.com/accessibility/android/answer/7101858). `getScaledTouchSlop()` is density-scaled and not a fixed 8 dp (https://developer.android.com/reference/android/view/ViewConfiguration).

## Gemini audit (agy, gemini-4-neon-high, read-only over the PNGs)

Verdict from the audit: A "ship after fixes", B "do not ship". Kept, ignored and why:

| # | Finding | Decision |
|---|---|---|
| 1 | A: neighbour barely visible at armed (just a lock icon), armed cue too faint | **Kept.** Gain 1.5 and commit 48 dp of finger; lock and reload icons hide while dragging, neighbour host starts 14 dp from the edge, armed neighbour gets a 1 dp accent edge. "Preview the group chip during the drag" **ignored**: more chrome during a gesture that should stay quiet; the chip shows after landing. |
| 2 | B: leading letter clipped, host swaps too early, 2x gain breaks coupling | **Kept** the clipped letter (slide 12 dp, was 28) and made the swap finish at armed. **Ignored** removing the 2x gain: the finger is on the toolbar, not on the page, so there is no content under it to stay glued to; commit is now 64 dp (was 80). Gain stays a phone-tuning item. |
| 3 | Zone too narrow (Jakob, Fitts), reload trap, bottom gesture bar | **Kept.** Zone is now the whole toolbar row minus 32 dp edges; drag past slop cancels button presses. The bottom bar already sits above the 24 dp gesture inset. |
| 4 | A: muddy crossfade, sheared reload icon | **Partly kept.** Reload hides while dragging; static settling frame now at 20% fade. A crossfade always ghosts mid-way; it is 120 ms. |
| 5 | B: no orientation across 20 to 40 tabs | **Ignored for B** (design difference, the page motion is the cue); it is one reason A is preferred. |
| 6 | Private pill crowds the host; 200% font | **Noted, not changed.** The private icon plus lock plus host layout is the app's existing pill (`ZenChrome.kt:400-408`). Chip may grow to toolbar width. 200% font scale is not mocked; check on the phone. |
| 7 | Accessibility: hint contrast in light mode, 48 dp buttons, "Turn off" weight, reduce motion, TalkBack ends, chip hold | **Kept**: hint card on the menu container fill, 48 dp buttons, "Turn off" in muted ink, TalkBack action omitted at ends, chip 1.5 s. Reduce motion was already in the spec; the mock now has a switch. |
| 8 | RTL back arrow not mirrored; captions say 3 of 7; "(A)" copy on B; Settings copy second sentence | **Kept** all four. |

Not verified by the audit or by me: real thumb reach on a phone, haptic feel, 200% font scale, GeckoView behaviour, how the toolbar-hide offset interacts with a horizontal drag.
