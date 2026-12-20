# Idea: Gestures

Size: **S** (choose what a toolbar swipe does) to **M** (more gestures). Status: not scheduled. Sources S1-S13 are in `../SPEC.md`.

## User story
As the owner, I want to choose what swipes do (for example: toolbar swipe switches tabs, or does nothing, or opens the tab tray), so the browser fits my thumb and I never trigger things by accident.

## Desktop-Zen precedent
- Customisable keyboard shortcuts: "Settings > Keyboard Shortcuts" lets the user edit them [S9] (Verified). This is the closest desktop precedent for "choose what an input does" (Inference that it maps to gestures).
- Zen's release notes mention a fix for "trackpad and mouse swipes sometimes scrolling the page" [S10] (Verified text; version not re-checked). No setting or mod for configuring swipes was found; the registry listing page 1 had no gesture mods (not exhaustive).
- Other mobile browsers (secondhand, from the tab swipe spec): Vivaldi swipes the address bar to switch tabs and swipe-down opens the tab switcher, with a setting to turn it off; Firefox and Chrome Android have similar toolbar swipes [S13] (Reported).

## Feasible on Android / GeckoView
- **Shipped and merged:** toolbar swipe switches tabs. Gesture: `ui/main/TabSwipeUi.kt:110-118` (`Modifier.tabSwipeGesture`), 32 dp edge exclusion `TabSwipe.kt:18-19`, no wrap `TabSwipe.kt:15`; on/off key `PrefKeys.kt:30-31` (default on), gate `MainActivity.kt:726`, setting `SettingsActivity.kt:455-460`, one-time hint `MainViewModel.kt:362-378`. Design: `docs/design/tabswipe-mock/SPEC.md` (on `origin/qol-tabswipe-mock`; check it is on `master` before linking). Per that spec (itself unmerged, so Reported), TalkBack actions and the tab tray are the non-gesture path, citing WCAG 2.5.1.
- **Natural extension (S):** turn the on/off switch into an action choice for the same gesture: "Switch tabs" (today), "Off", later "Open tab tray on swipe down". Same zone, same slop and 1.5:1 direction rule, no new hit area.
- **Page swipe** (vertical reveals/hides toolbar): `gecko/PageSwipe.kt:9-14`, `gecko/ZenGeckoView.kt:121-133`. Page-area horizontal gestures collide with web content and the system back gesture; do not remap them (Inference; the tab swipe spec keeps off the edges for this reason).
- No pull-to-refresh exists (none found); adding it is a separate feature, not a mod.
- Not feasible: custom drawn/multi-finger gestures, per-site gestures (no per-site store; Gecko consumes page touches).

## Data / storage
One DataStore key per gesture slot, enum values from a fixed list, e.g. `zen.gesture.toolbar_swipe` = "tabs" | "off". The existing boolean (`PrefKeys.kt:30-31`) needs a one-time migration to the enum (true -> "tabs", false -> "off"); keep reading the old key until migrated. Backed up with prefs.

## UI entry points (words and ASCII; mock first)
Settings > Appearance (where the switch is today) or a "Gestures" section:
```
Gestures
  Swipe the address bar     [ Switch tabs v ]   (Switch tabs / Off)
  Hint about gestures       [Show again]
  Every gesture also has a button: tab ring, menu.
```
The tab ring button and menu stay the always-present route (`DESIGN.md` L205; WCAG 2.5.1 in the tab swipe spec).

## Risks
- Security/privacy: none; local prefs, no new data.
- Product: `PRODUCT.md` L39 "obvious buttons over secret gestures". Every action must have a visible alternative; never ship a gesture-only action.
- Interaction: a wrong swipe in the toolbar loses place or closes things; no destructive actions on swipes (no swipe-to-close in the toolbar).
- Performance: the gesture already exists; extra action branches are trivial.
- Merge risk: `TabSwipe*.kt`, `MainActivity.kt`, `MainViewModel.kt`, `ZenChrome.kt` are touched by other work (`orchestration/STATE.md` "In flight" rows).

## Acceptance criteria
1. Action choice has "Switch tabs" (default, behaviour identical to today) and "Off"; any later action has a visible button path.
2. Existing users' on/off value migrates without a flip (test: old true/false -> new enum).
3. Edge strips, slop and direction rules from the tab swipe spec are unchanged (existing tests still pass).
4. TalkBack actions for the chosen mode exist (as the tab swipe spec requires); setting row is announced with its current value.
5. Hint card text matches the chosen action or is hidden when "Off".
6. No gesture can run while the address is focused, in fullscreen browsing, or on the tablet strip (as today).
