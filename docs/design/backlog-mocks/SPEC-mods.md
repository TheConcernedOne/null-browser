# SPEC: Mods (Settings > Appearance > Mods)

Mock: `parts/mods.html` (group "Mods" in `index.html`). Older plan: `docs/mods/PLAN.md` (cut down here). Line numbers are from master at 81b19bb; re-grep before editing.

## What it is
One screen of 8 built-in options in 3 groups. No packs, page CSS, scripts, import/export or per-site values. Name: **Mods** (short; PLAN D8 suggested "Customise", the owner's brief names it Mods).

Settings > Appearance gets one row, "Mods", after the existing rows. Accent colours stay in Appearance (`ZenAccent.kt`, `AccentSwatches.kt`); Mods does not repeat them, but the preview uses the live accent.

## Option list (exact)
| # | Group | Name | Values (default first) | Pref key (`PrefKeys.kt`, "Appearance" block) | Hooks into | Private tabs |
|---|---|---|---|---|---|---|
| 1 | Layout | Toolbar height | `regular` 56dp, `snug` 48dp | `zen.mods.toolbar_height` | `ZenChrome.kt:384` (`.height(ZenSize.toolbar)`); also `FindInPage.kt:49` to match. Hit targets stay 48dp, so snug only trims padding | Yes, same |
| 2 | Layout | Address bar | `pill`, `square` (radius `ZenRadius.m`) | `zen.mods.address_shape` | `pillShape` at `ZenChrome.kt:535` (also `TabSwipeUi.kt:231` pill while swiping) | Yes |
| 3 | Reading | Reader font | `serif`, `sans`, `mono` | `zen.mods.reader_font` | Reader extension: `assets/extensions/reader/reader.css` (font-family today fixed), set via `reader.js` | Yes |
| 4 | Reading | Line spacing | `normal` 1.65, `tight` 1.4, `loose` 1.95 | `zen.mods.reader_spacing` | `reader.css` line-height (today 1.65) | Yes |
| 5 | Reading | Text width | `medium` 38em, `narrow` 30em, `wide` 48em | `zen.mods.reader_width` | `reader.css:76` (`main { max-width: 38em }`) | Yes |
| 6 | Gestures | Swipe address bar for tabs | on / off | **existing** `TAB_SWIPE` (`PrefKeys.kt:31`) | gate `MainActivity.kt:764` (`swipeActive`). Row moves from Appearance (`SettingsActivity.kt:466`) to Mods; key unchanged, so no migration | Yes |
| 7 | Gestures | Pull to refresh | on / off (on) | `zen.mods.pull_to_refresh` | `pullEnabled` argument at `MainActivity.kt:846`, which feeds `ZenGeckoView.pullEnabled` (`ZenGeckoView.kt:51`); AND the pref in | Yes |
| 8 | Gestures | Haptic feedback | on / off (on) | `zen.mods.haptics` | `HapticFeedback.tick()` `TabSwipeUi.kt:101`, `:152`, `TabTray.kt:989` | Yes |

All defaults equal today's behaviour, so a fresh install and an upgrade look identical. Rows 1-2 and 6-8 are read in `MainViewModel.kt` next to `tabSwipe` (`:377`); `ZenChrome` already receives such values as parameters. Rows 3-5 are read by `SettingsViewModel`/`ReaderView` and pushed to the extension.

### (i) popovers (one line each, only where the name is not enough)
- Toolbar height: "Snug trims the bar. Buttons stay 48 dp to tap."
- Reader font: "Used in Reader view. Reader keeps its own size and theme buttons."
- Swipe address bar for tabs: "The tab ring button still opens your tabs."
- Haptic feedback: "Short ticks while you swipe tabs."
No helper text under titles or rows (AGENTS rule 9).

## Reader options: how they reach the extension
Today reader prefs (`theme`, `fontSize`) live in the extension's `browser.storage.local` (`reader.js:14-24`). Rows 3-5 live in DataStore instead (so they back up with prefs and the screen can show them). `ReaderView.kt` (`toggle()` near `:102`) posts `{type:"options", font, spacing, width}` over the existing port when Reader opens and whenever a pref changes; `reader.js` validates each against a fixed list and sets `data-` attributes that `reader.css` styles. Unknown values fall back to the default. Reader's own A-/A+ and theme stay in the extension (not duplicated in Mods). No CSS text ever crosses the port.

## Decisions
- **Live preview: yes**, a fixed card at the top of the screen (not sticky, so lists stay roomy): mini toolbar plus a reader-style sample. It reacts to rows 1-5. Gestures cannot be previewed; they are plain switches. In the app the preview is a Compose composable using the same `ZenChrome` constants (height, shape) and the three reader values, so it cannot drift from the real thing. Preview uses the active theme and accent; in a private tab it is purple.
- **Reset to defaults: yes.** A text button "Reset Mods" at the bottom, disabled (dimmed) when everything is default. Resets the 8 Mods keys only (including `TAB_SWIPE` to on), never theme, accent, toolbar position or Compact mode. Shows a snackbar "Mods reset" with **Undo** (4 s); Undo restores the values read just before. No confirmation dialog because it is undoable and touches no data.
- **Compact mode's Toolbar setting stays out of Mods.** Mods has no hide/show-toolbar option and no toolbar position row; both belong to Appearance (Compact session's 3-way "Toolbar": Always / Hide while scrolling / Compact). The mock shows it in Appearance as "Toolbar" (Always / Hide on scroll / Compact), directly under "Toolbar position", with the Mods row below. The tab-swipe switch that compact's mock still shows in Appearance moves into Mods (row 6).
- **Private tabs:** every option applies the same (they are chrome and reading style, not page data) and nothing about pages is stored. Settings screens are not tab-specific, so there is no separate private variant to build; the mock's purple phone shows the look.

## Dropped, and why
- **Page corner radius / page inset:** the page is not a card today (full-bleed GeckoView, `BrowserViewport.kt`); clipping a Gecko surface is new rendering machinery.
- **Toolbar button chooser, one-handed "reach" mode:** touches the same hot file as Compact mode and risks hiding the tab ring and menu (PLAN: never both).
- **Page text size / zoom:** already in Settings > Accessibility (`FONT_SCALE_PERCENT`, `SettingsActivity.kt:845`); not repeated.
- **Reader theme/size in Mods:** already in Reader's toolbar.
- **Tab view grid/list:** already in Tabs settings.
- **Action choice for the tab swipe** (switch / open tray): extra enum plus migration for little gain; stays an on/off switch.
- **Per-site values, packs, page CSS, accent presets beyond the five:** out of scope (brief).
- **Pull to refresh was not a pref before:** only the gesture exists; adding a switch is trivial, so kept.

## Layout, a11y, edge cases
- Rows are the existing `Group` / `SegmentedGroup` / `SwitchRow` composables (`SettingsActivity.kt:919`, `:996`, `:957`). Add `Section.MODS` as a child of `Section.APPEARANCE` (pattern at `SettingsActivity.kt:209-212`).
- Segmented rows: 48dp minimum height; at font scale >= 1.5 (or when labels do not fit) they stack vertically (mock phone 5). Switch labels wrap; (i) button is 48dp.
- TalkBack: segmented groups announce "Toolbar height, Snug, selected"; reset announces "Mods reset" via the snackbar; preview has a content description "Preview of your choices" and is not focusable per word.
- Reduced motion: preview transitions use `ZenMotion` durations (0 when reduced).
- Snug at 200% font still keeps address text at >= 16sp: address bar height is a minimum, not fixed, below that scale.
- Corrupt or unknown stored value: read as the default.
- Tablet strip, fullscreen browsing and focused address field behave as today (gesture gates unchanged).

## Migrations
None. New keys only; `TAB_SWIPE` keeps its name and meaning. Reader's old `readerPreferences` object is untouched.

## Files to touch
`prefs/PrefKeys.kt`, `ui/settings/SettingsActivity.kt` (new `ModsSettings`, remove the tab-swipe row at `:466`, add the Mods row), `ui/settings/SettingsViewModel.kt` (`:158-180` pattern), `ui/main/MainViewModel.kt` (`:377` pattern), `ui/main/ZenChrome.kt`, `ui/main/FindInPage.kt`, `ui/main/MainActivity.kt` (`:764`, `:846` only), `ui/main/TabSwipeUi.kt`, `ui/main/TabTray.kt`, `gecko/ReaderView.kt`, `assets/extensions/reader/{reader.js,reader.css}`, `res/values/strings.xml`. Hot files `ZenChrome.kt`, `MainViewModel.kt`, `MainActivity.kt` are also edited by Compact mode and Glance: build Mods after them (record the lock in `STATE.md`).

## Tests
- Unit: option enums parse known and unknown strings (default on unknown); reset writes exactly the 8 defaults and leaves theme/accent/position alone; undo restores a snapshot.
- Reader: a script or JS test that `reader.js` rejects values outside the fixed lists.
- Existing `TabSwipe` tests still pass (no gesture maths change); `PullEnabled` AND-ed with the pref has a small test where `canStartPull` is tested.
- By eye on a phone: 360dp, 200% font, light/dark, private tab, RTL.

## Sensitive under AGENTS.md "Audit"?
- `assets/extensions/` (reader files) is on the sensitive list (`scripts/audit-rules.ps1:18`): the Reader pieces (rows 3-5) need an outside audit. They accept only fixed strings from DataStore, add no permission and no network.
- `gecko/ReaderView.kt` is not matched by `/gecko/(Extension\w*|LoginStorage|ZenGeckoSession)\.kt$`, but read it with the extension change.
- Rows 1, 2, 6, 7, 8, the Settings screen and `PrefKeys.kt` are ordinary UI: no audit. Split the PR if wanted: 1a UI options (no audit) and 1b Reader options (audit).
