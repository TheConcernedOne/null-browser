# Idea: Layout

Size: **M**. Status: not scheduled. Sources S1-S13 are in `../SPEC.md`.

## User story
As the owner, I want to arrange the browser's chrome (where the toolbar sits, how dense it is, what the tab view shows) to suit how I hold my phone.

## Desktop-Zen precedent
- Compact Mode hides the sidebar, the toolbar or both [S8] (Verified). It is built separately for v1 here; this idea does not touch it.
- A setting named "Tabs on the right" is quoted on the compact-mode page [S8]; a "Toggle Sidebar Width" shortcut exists [S9] (both Verified as text). Width as a setting was not found.
- Community mods adjust the desktop sidebar and tab chrome, e.g. "Clickable Scrollbar", "No pinned tab reset btn" (registry listing text only, detail pages not opened) [S1] (Reported).
- Mods as a whole are desktop CSS [S2]; the Android equivalent is typed settings.

## Feasible on Android / GeckoView
Already in the app, so this idea is mostly about exposing and grouping:
- Toolbar top/bottom: `PrefKeys.kt:26-27`, enum `MainViewModel.kt:97`, setting at `SettingsActivity.kt:443-448`.
- Tab view grid/list: `PrefKeys.kt:39-40`, setting `SettingsActivity.kt:404-416`.
- Hide toolbar while scrolling and fullscreen browsing: `PrefKeys.kt:28-29`, settings `SettingsActivity.kt:449-466`.
- Tab strip on wide screens only, smallest width >= 600 dp (`ui/main/TabStrip.kt:64-66`).
New, candidates (each needs a mock): toolbar density (compact/regular row height), which buttons show in the toolbar row (reload, tab count, menu), one-handed "reach" mode that moves the tab ring button. All are Compose changes in `ui/main/ZenChrome.kt` (Inference; the file is heavily locked, see `PLAN.md`).
Not feasible or off-limits: a sidebar (`DESIGN.md` L115 and L204 say no sidebar), split view (PRODUCT L25), anything Compact-mode-shaped.

## Data / storage
DataStore keys only, e.g. `zen.layout.density` ("regular"|"compact"), `zen.layout.toolbar_buttons` (bitmask or comma list from a fixed set, validated on read). Existing keys stay as they are; a new "Layout" screen groups them. Auto Backup carries them (`backup_rules.xml:4-8`).

## UI entry points (words and ASCII; mock first)
Settings > Appearance or a new "Layout" section (`SettingsActivity.kt:175` Section enum):
```
Layout
  Toolbar position     (o) Bottom ( ) Top
  Toolbar density      (o) Regular ( ) Compact
  Toolbar buttons      [x] Reload  [x] Tab count  [ ] Share
  Tabs view            (o) Grid ( ) List
  Hide bar when scrolling   [on]
```

## Risks
- Security/privacy: none (typed prefs). No new network or data.
- Performance: low; density change recomposes the chrome once.
- Product: "Every existing flow keeps working" (`PRODUCT.md` L41) means removing a toolbar button must leave another route (menu or tray); never allow hiding the tab ring and the menu both.
- Touch targets stay >= 48 dp (`DESIGN.md` L158), so "compact" cannot shrink hit areas, only padding.
- Merge risk: `ZenChrome.kt`, `MainViewModel.kt`, `MainActivity.kt` are locked by other live work (`orchestration/STATE.md` "In flight" rows); schedule after those land.

## Acceptance criteria
1. Every new layout option has a default equal to today's behaviour; fresh install unchanged.
2. Hit areas never below 48 dp at any density; address text never below 16 sp (`DESIGN.md` L154).
3. At least one of {menu, tab ring} cannot be hidden; the app still reaches Settings and tabs with any combination (test or checked by hand and recorded).
4. Works at 360 dp, tablet strip width, 200% font scale, RTL.
5. Settings screen groups existing layout keys without changing their stored names (no migration).
