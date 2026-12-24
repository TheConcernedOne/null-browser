# SPEC: Compact mode (one "Toolbar" setting)

Mock: `index.html`, section 1 (`parts/compact.html`). Research: `docs/research/compact-mode-2026-12-20.md`. Line numbers are from master at 81b19bb; re-grep before editing.

## 1. What it does
One 3-way **Toolbar** setting (Settings > Appearance, segmented control, with an (i)) replaces the switches "Hide toolbar while scrolling" and "Full-screen browsing":

| Choice | Pref value | Behaviour |
|---|---|---|
| Always | `always` | Toolbar and system bars always shown. |
| Hide on scroll | `scroll` | Today's scroll-linked hide (`toolbarHiddenOffset`). **New-install default.** |
| Compact | `compact` | Today's full-screen browsing (toolbar + status/nav bars hidden on web pages) plus a **peek handle**. |

**Owner, 2026-12-24 (approved with this change):** the mock's "Hide on scroll" segment has too little side padding; its label nearly touches the edges of the selected tile. In the build every segment keeps at least 12dp between its label and the tile edge on both sides. Size the segments by their label instead of equal thirds, and stack them vertically (as in the Mods 200% phone) when they no longer fit on one line. Do it in the shared segmented control (`SegmentedGroup`, `SettingsActivity.kt:996`, or the theme control it uses) so every setting gets it. Check at 320dp and 360dp width and at 1.0x, 1.3x and 2x font. No label may be cut or wrapped mid-option.

Compact details:
- **Handle:** glass capsule 56x20dp with a 32x4dp pill, inside a 96x48dp touch target, 20dp above the bottom edge (top toolbar: 36dp below the top edge, under the cut-out). Button with content description "Show toolbar" and a click action, so TalkBack and Switch Access can reach it. Tap or drag toward the page centre reveals the toolbar.
- **Reveal:** the handle, or the finger-up page swipe that exists today (`browsingChromeReveal`). Lifetime 3 s after the last touch (`BROWSING_CHROME_TIMEOUT_MS`); touching the toolbar restarts it. While revealed the handle is hidden.
- **Pinned visible** exactly as today (`pinBrowsingChrome`, `needsToolbar`, loading). New-tab page and non-web pages: toolbar visible, no handle (`immersivePage` already false).
- **Keyboard:** the page already lifts above the keyboard (`imePadding`), the handle is inside the page box, so it rides above the keyboard. No new code. Edge reveal stays off while the IME shows (existing).
- **Top toolbar:** handle at the top edge; reveal slides the bar down.
- **TalkBack:** while touch exploration is on, the effective mode is `always` for Compact. The stored value does not change; when TalkBack goes off the mode returns. The (i) on the Toolbar row switches to one line: "TalkBack keeps the toolbar visible." Switch Access is not detected in v1; those users keep Compact because the handle is a focusable control.
- **Private tabs:** same behaviour; handle and bars use the private (plum) scheme through the existing `BrowserModeTheme`/colour scheme. Nothing about the reveal is stored. The first-use hint is shared (not per mode).
- **First use:** the first time Compact is active on a web page, the handle is 76x26dp, tinted with the accent, with a one-line bubble "Tap to bring the toolbar back" above it. Any touch, or the first reveal, clears it and sets `zen.appearance.compact_hint_seen` = true (same pattern as `TAB_SWIPE_HINT_SEEN`). Bubble text is a string resource.
- Motion uses `ZenTheme.motion` (reduce-motion and system animation scale already honoured); no pulsing.
- Tab swipe stays off while the bar is hidden (`MainActivity.kt:764` gate unchanged); it works on the revealed bar.

## 2. Preferences and migration
New keys in `prefs/PrefKeys.kt` (next to :28-29):
- `TOOLBAR_MODE = "zen.appearance.toolbar_mode"` (String: `always|scroll|compact`; default when absent: `scroll`).
- `COMPACT_HINT_SEEN = "zen.appearance.compact_hint_seen"` (Boolean, default false).
- `TOOLBAR_MODE_MIGRATED = "zen.migration.toolbar_mode"` (Boolean; beside the existing `zen.migration.*` flags).

Old keys `HIDE_TOOLBAR_WHILE_SCROLLING` and `FULLSCREEN_BROWSING` stay defined and in storage but nothing reads them (a downgrade keeps working; deleting is a later clean-up). Remove their reads from `MainViewModel` and `SettingsViewModel`.

**Mapping** (absent old key = its old default `true`):

| hide_toolbar_while_scrolling | fullscreen_browsing | New mode |
|---|---|---|
| true | true | `compact` |
| false | true | `compact` |
| true | false | `scroll` |
| false | false | `always` (Always) |

(Rule: `fullscreen != false` -> compact; else `hide != false` -> scroll; else always. Hide-while-scrolling was inert when full-screen was on, so the first two rows behave exactly as before.)

**Who is "existing":** old defaults are both true and unset keys are not stored, so absent keys cannot tell an updating user from a new install. A user counts as existing when `ONBOARDING_DONE == true` or either old key is present. Rule, run once:
1. If `TOOLBAR_MODE_MIGRATED` is true: stop.
2. If `TOOLBAR_MODE` is already stored: just set the flag.
3. If existing: write `TOOLBAR_MODE` from the table.
4. If not existing (fresh install): write nothing, so the default `scroll` applies.
5. Set `TOOLBAR_MODE_MIGRATED` = true in every case (so a new user who finishes onboarding later is not treated as existing).

**Where:** a pure function `decideToolbarMode(onboardingDone: Boolean, hide: Boolean?, full: Boolean?): ToolbarMode?` (null = write nothing) plus `suspend fun migrateToolbarMode(prefs: PreferencesRepository)` in a new `prefs/ToolbarModeMigration.kt` (the `prefs/` folder is not on the audit list). Called once from `ZenBrowserApp.onCreate`, main process only, with `runBlocking` (the file already does `runBlocking { EngineConfig.load(...) }` at :52; this is one small local DataStore read/write), so the first frame already shows the right mode. `PreferencesRepository.get` has no "is set" call; reading old keys as nullable needs `get` with a sentinel default (read as String-free Boolean twice with defaults `true` and `false`, comparing the two reads) or a small `contains(key)` added to the interface; pick the sentinel to avoid touching the interface (Ponytail).
Backup/restore: no code reads these prefs elsewhere (grep of `zen.appearance` outside the settings and main view models found nothing), so no backup change; a restored profile from before this version keeps old keys and runs the migration on first start.

## 3. Files to touch
| File | Change |
|---|---|
| `prefs/PrefKeys.kt:28-29` | add the three keys. |
| `prefs/ToolbarModeMigration.kt` (new) | `enum class ToolbarMode(pref)` with `fromPref` (unknown -> `scroll`), `decideToolbarMode`, `migrateToolbarMode`. Enum could live beside `ToolbarPosition` (`ui/main/MainViewModel.kt:99`) to match style; either is fine. |
| `ZenBrowserApp.kt` (`onCreate`, ~:62-66) | call the migration (main process). |
| `ui/main/MainViewModel.kt:375-376` | replace the two Boolean flows with `toolbarMode: StateFlow<String>`; add `compactHintSeen`. |
| `ui/main/MainActivity.kt:334-335` | `val hideToolbar = mode == SCROLL`; `val fullscreenBrowsing = mode == COMPACT && !touchExploration`. Everything downstream (:393, :413, :421, :849-855) keeps working unchanged. |
| `ui/main/MainActivity.kt` (new, near :335) | `touchExploration` state: `AccessibilityManager.isTouchExplorationEnabled` with a `TouchExplorationStateChangeListener` in a `DisposableEffect`. |
| `ui/main/MainActivity.kt` (inside the page `Box`, after `PageViewport` ~:846 and the `BrowserModeTheme` block, ~:870) | draw `CompactHandle` when `hideBrowsingChrome` is true and not fullscreen; on click set `lastReveal = SystemClock.uptimeMillis()`. Touches on the toolbar already refresh via `onPageGesture`; add a toolbar-touch refresh if the existing wiring does not cover it (verify on device). |
| `ui/main/CompactHandle.kt` (new) | composable + the handle's position rule (bottom/top). |
| `ui/main/FullscreenBrowsing.kt` | unchanged (3 s constant, reveal rules kept). |
| `ui/settings/SettingsActivity.kt:164-168, :222, :309, :437-468` | drop the `hideToolbarWhileScrolling` parameter plumbing; new `Group("Toolbar", info = ...)` with `SegmentedGroup` (:996) using the three options; remove both old switches; the "Swipe address bar to switch tabs" row moves to Mods (key `TAB_SWIPE` unchanged). When TalkBack is on, the (i) line changes (see section 1). |
| `ui/settings/SettingsViewModel.kt:159` | `toolbarMode = state(PrefKeys.TOOLBAR_MODE, ToolbarMode.SCROLL.pref)`; remove `fullscreenBrowsing`. |
| `res/values/strings.xml:29-30` | replace `fullscreen_browsing*` with `toolbar_setting`, `toolbar_always`, `toolbar_scroll`, `toolbar_compact`, `toolbar_info`, `toolbar_info_talkback`, `compact_handle_label`, `compact_hint`. |
| `test/.../ui/theme/ZenSurfaceTest.kt:111` | `fullscreenKeepsItsHelp` checks `R.string.fullscreen_browsing_summary`; change it to check `R.string.toolbar_info` (the help that says the handle brings the bar back). |
| `README.md` / `docs` | one line where full-screen browsing is mentioned (grep). |

Dead keys `zen.compact.*` (`prefs/PreferenceKeys.java:56-60`, `ZenPrefs.kt:96-98`) are not part of this change.

## 4. Tests (area tests only; Gradle runs in the owner's terminal)
- `test/.../prefs/ToolbarModeMigrationTest.kt` (pure JUnit): all four old-key combinations for an existing user; absent keys + onboarding done = `compact`; absent keys + onboarding not done = null (nothing written); only one old key present; unknown stored value -> `scroll`. Plus one Robolectric-free fake `PreferencesRepository` test of `migrateToolbarMode`: runs once, flag set in every case, a second run after the user chose another mode changes nothing, a fresh install that finishes onboarding later is not migrated to compact.
- `FullscreenBrowsingTest.kt`: unchanged cases stay; add an `effectiveToolbarMode(mode, touchExploration)` test if that helper is extracted (compact + TalkBack -> always; others unchanged).
- `ZenSurfaceTest`: updated help-string check (above).
- Manual on the phone (cannot be unit tested): handle tap and drag, gesture-nav clearance of the handle, finger-up swipe not flashing the bar while reading (research section 3.1 inference is unverified), IME, top toolbar, TalkBack toggle live, private tab.

## 5. Audit (AGENTS.md "Audit", `scripts/audit-rules.ps1`)
- `MainActivity.kt`, `SettingsActivity.kt` and `ZenBrowserApp.kt` all match the listed pattern `/(MainActivity|SettingsActivity|ZenBrowserApp)\.kt$`, so **this PR is "sensitive" by file list and needs the audit block**, even though the logic is UI and a preference migration (no permission, history or passcode code is touched). Run `.\scripts\audit.ps1 -Author claude` once at the end; Claude-written work gets Codex and Gemini (Opus only as the recorded fallback).
- New files (`CompactHandle.kt`, `ToolbarModeMigration.kt`), `PrefKeys.kt`, both view models, strings and tests are not on the list. Audit focus for reviewers: the migration cannot lose or flip a user's choice, private-tab behaviour unchanged, the handle never appears over non-web pages.
- If the owner wants to avoid the audit, the only way is keeping all edits out of those three files, which is not practical (the mode is read in `MainActivity` and set in `SettingsActivity`).

## 6. Out of scope
Finger-down reveal, tab swipe on the handle, flash on tab switch, a "bars" sub-option, deleting old keys, desktop-style hover or shortcuts, per-site or per-tab modes.
