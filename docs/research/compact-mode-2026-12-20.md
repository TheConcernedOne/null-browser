# Compact mode for Zen Android: research (2026-12-20)

Research only. No mock, no app code. Mods were not researched (on hold).
Labels: **V** = Verified (primary source fetched, URL given), **R** = Reported (secondary or forum, or seen only in a search snippet), **I** = Inference (mine, not a source claim). "As shown" dates are the dates printed on the pages. Section 9 lists what could not be verified.
File paths are relative to `app/src/main/java/app/zen/browser/` unless they start with `docs/` or `orchestration/`.

## 0. Summary

1. **Most of the mobile mechanics already exist.** "Full-screen browsing" (default ON) hides the toolbar and system bars on web pages and reveals them for 3 s after a finger-up page swipe; further touches extend the reveal (section 3). "Hide toolbar while scrolling" (default ON) is a second, older mechanism that does nothing while Full-screen browsing is ON (`ui/main/MainActivity.kt:389-390`, `:803-807`). Both are plain switches in Settings; neither is called "Compact mode". The legacy `zen.compact.*` keys in `prefs/PreferenceKeys.java:56-60` have no reader (V, from code).
2. **Desktop Compact mode is hover-driven** (V, section 2). Hover does not exist on a phone, so the part to port is the idea (chrome hidden, summoned on demand, one persistent switch), not the trigger.
3. **What is new for Android** is not a new hiding engine. It is: one named setting that replaces two overlapping switches, a reveal that does not depend on a hidden gesture, a TalkBack/switch-access fallback, and a decision on tab swipe while the toolbar is hidden (today it is off, `ui/main/MainActivity.kt:726`).
4. **Recommended: Design C "Compact, with a peek handle"** (section 7). Size **M** (6-7 Kotlin files plus strings and tests, section 8), no new GeckoView API.
5. GeckoView names: `setDynamicToolbarMaxHeight` and `setVerticalClipping` exist on `GeckoView` and are already used. **`ToolbarMode` was not found** in the docs read (section 4). Docs read were 164-central, not 162 (the app pins `162.0.20261214154921`, `gradle.properties:29`).

## 1. Method

Five Haiku digests (repo state, Zen docs/source, Zen issues/history, mobile browsers, GeckoView/UX), two gap-fill passes, then my own spot-checks of the repo lines quoted below (`MainActivity.kt:360-400`, `BrowserViewport.kt:80-110`, `ZenGeckoView.kt:10-30`, `FullscreenBrowsing.kt`, `PageSwipe.kt`, `SettingsActivity.kt:436-464`, `gradle.properties:29`). An Opus review checked the Verified claims afterwards (see Review log at the end).

## 2. How desktop Zen Compact mode works

### 2.1 What the docs say (V)
Source: https://docs.zen-browser.app/user-manual/compact-mode (fetched).
- Purpose (paraphrase): hides all browser toolbars and gives a wider view of the site you are visiting.
- Enable: right-click an empty toolbar area, then Compact Mode, then "Enable compact mode"; the page also says "or use Ctrl+S keyboard shortcut" (see conflict below).
- **Single toolbar mode:** enabling hides the tab sidebar. Hover the side edge to reveal it. Which edge depends on the "Tabs on the right" setting.
- **Multiple / Collapsed toolbar mode:** three options under Compact Mode: "Hide sidebar" (reveal by hovering the side edge), "Hide toolbar" (reveal by hovering the top edge), "Hide both".
- Persistent reveal shortcuts (stay shown until pressed again): Toggle Floating Sidebar = Alt+Ctrl+S; Toggle Floating Toolbar = Alt+Ctrl+W (Multiple/Collapsed only). Changeable in Settings > Keyboard Shortcuts.
- The page does not cover animation, URL bar focus, popups, fullscreen, new tabs, pinned tabs or hide delays.

**Shortcut conflict (unresolved, V on both sides):** https://docs.zen-browser.app/user-manual/shortcuts lists Toggle Compact Mode = Alt+Ctrl+C, Toggle Floating Sidebar = Alt+Ctrl+S, Toggle Floating Toolbar = Alt+Ctrl+T, and also "Save Page = Ctrl+S". The compact-mode page says Alt+Ctrl+W for the toolbar and Ctrl+S for enable. GitHub release listing for query "compact mode" (https://github.com/zen-browser/desktop/releases?page=3&q=compact+mode) shows 1.15b notes saying new profiles get "toggle compact mode as ctrl+S" (V as listed, not opened as a single release). I could not tell which is current without running the app. Do not copy any shortcut into a spec.

### 2.2 What the source does (V)
Source: https://raw.githubusercontent.com/zen-browser/desktop/stable/src/zen/compact-mode/ZenCompactMode.mjs (branch `stable`, commit not visible; read in full, 34,403 chars). The `main` raw path returned 404 for the first agent.
- **Prefs read, with the default written in the call:**
  `zen.view.compact.toolbar-flash-popup` = true; `.toolbar-flash-popup.duration` = 800; `.animate-sidebar` = true; `.show-sidebar-and-toolbar-on-hover` = true; `.outside-window-edge-offset.horizontal` = 250; `.outside-window-edge-offset.vertical` = 150; `.hover-hack-delay` = 0; `.enable-at-startup` = false; `.debug` = false; `.show-background-tab-toast` = true.
- **Read with no default in the call** (default lives elsewhere, not found): `zen.view.compact.hide-tabbar`, `.hide-toolbar`, `.toolbar-hide-after-hover.duration`, `.sidebar-keep-hover.duration`, `zen.tabs.vertical.right-side`. `zen.view.use-single-toolbar` is not read in the `.mjs`, only in the CSS media query (`zen-compact-mode.css`, same directory). The pref YAML (`prefs/zen.yaml`) returned 404 on both branches, so those defaults are **not verified**.
- **Three menu modes** (V): "just tabs" sets `hide-tabbar=true, hide-toolbar=false`; "just toolbar" the reverse; "hide both" sets both true. `checkIfIllegalState()` can force `hide-tabbar=true, hide-toolbar=false`.
- **Toggle:** the context-menu item runs command `cmd_zenCompactModeToggle`; `_updateEvent` sets the `zen-compact-mode` attribute, writes `zen.view.compact.enable-at-startup` only when `_wasInCompactMode` is undefined, and dispatches `ZenCompactMode:Toggled`. The key binding is not defined in this file.
- **URL bar:** the hover selector includes `#urlbar:focus-within`, so a focused URL bar keeps the chrome active; the enter handler skips while `_hasHoveredUrlbar` is set (the check sits in the delayed callback).
- **Popups/panels:** panels are handled by attribute selectors (`[panelopen]`, `[open]`, `[breakout-extend]`); `onEnter()` ignores events from inside a `panel`.
- **Fullscreen:** `flashSidebarIfNecessary(aInstant)` is commented as called "after exiting DOM fullscreen mode" (V). A digest also reported that the CSS excludes `[inDOMFullscreen='true']`; the Opus review did not find that identifier in the `.mjs` and did not re-fetch the CSS, so treat that part as R.
- **Tab switch / new tab:** the sidebar "flashes" (attribute `flash-popup`, 800 ms default) if the flash pref is on and Glance is not animating; a background tab opened while the sidebar is hidden shows a toast.
- **Timers:** hover enter/leave use `HOVER_HACK_DELAY` (default 0 ms); outside-window tracking uses the 250/150 px offsets; sidebar motion duration 0.1 with a spring; a 500 ms `setTimeout` in `animateCompactMode` resets the transition. The mouse-tracker fallback hide delay is `toolbar-hide-after-hover.duration`, which has no default in the file.
- **Per-tab state:** none seen in the file. State is a window/profile pref (I, from reading prefs only; the file was not searched for tab-scoped state).
- `zen-compact-mode.css` has no transition properties and no hover-zone sizes (V). `sidebar.inc.css` and `toolbar.inc.css` were not read.

### 2.3 History (partly V)
- Earliest GitHub release matching "compact mode": **1.10.2b**, heading date 2025-03-25 (V as listed: https://github.com/zen-browser/desktop/releases?page=4&q=compact+mode). This is only the earliest search hit; the **introduction release is not verified**.
- R (search snippets of GitHub release pages): 1.11.1b (2025-04-05) compact fix; 1.12.6b (2025-05-20) better support for multiple toolbars; 1.14b (2025-06-29) single toolbar button replaces a submenu; 1.15b (2025-08-26) gap between sidebar and window edge; 1.17b (2025-10-21) toolbar button to toggle compact mode.
- V (https://zen-browser.app/release-notes, as shown): 1.19.6b (Apr 3, 2026) toggle appeared checked incorrectly; 1.19.7b (Apr 7) add-on install blocked in compact mode; 1.19.8b (Apr 9) sites with permissions disabled; 1.19.10b (Apr 27) video controls off screen; 1.21.10b (Jul 29) right-edge activation; 1.21.11b (Aug 5) mouse tracked after leaving the window (Windows/macOS); 1.22.2b (Sep 16) sidebar not hiding with URL bar open; 1.22.3b (Sep 23) add-on install; 1.27b (Dec 16) sidebar held open by a tooltip. The page was read in chunks of an over-100k-character page; the order looked inconsistent, so treat this list as a sample, not a full changelog.

### 2.4 Known issues (V, GitHub, as shown)
Search page https://github.com/zen-browser/desktop/issues?q=compact+mode showed 1,355 results; only page 1 was read.
- #16004 hover above URL bar makes the sidebar jitter and close (Windows; opened Oct 18, 2026, closed).
- #16018 sidebar collapses under the cursor in 1.23.3b (closed duplicate).
- #13651 page/UI jitter with compact mode and sidebar-size hotkeys (**open**, opened May 11, 2026): a contributor attributes it to web content painting one frame behind the sidebar animation.
- #9939 compact mode "keeps getting disabled randomly" (opened Aug 19, 2025; closed as not planned; close date not shown).
- #17273 sidebar pops out when exiting fullscreen video with the cursor over it (opened Dec 13, 2026).
- #17231 "Can't access the preview panel in compact mode" (closed Dec 13, 2026); #17197 menu showed "Hide both" while only the toolbar was hidden (PR #17198 merged Dec 11, 2026; the issue itself still showed as open in review); #17034 "The tab bar disappears and becomes inaccessible" (closed Dec 6, 2026).
- Pattern (I): almost every issue is about **reveal reliability** (hover timing, popups holding the chrome open, fullscreen exit, URL bar focus), not about hiding. Expect the same class of bugs on Android: transient UI (menus, prompts, IME) fighting the hide logic. The app already pins chrome for many such cases (section 3.2).
- Not found, absence unverified: keyboard-accessibility issues, new-tab behaviour issues (no targeted search run).

### 2.5 Zen on Android (not verified)
Search snippets only (not fetched): https://piunikaweb.com/2026/12/01/zen-creator-hopes-mobile-version-soon/ and https://docs.zen-browser.app/faq (said to state no plans for Android/iOS). Treat both as **unverified**. This app is unofficial; nothing here implies an official mobile design to follow.

## 3. What this app has today (V, from code at worktree HEAD 77f29c1; origin/master has since moved two commits, #22 and #23, which do not touch these files)

### 3.1 States and triggers
| State | When | Where |
|---|---|---|
| Visible | default for new-tab page, loading, focus, menus | `ui/main/MainActivity.kt:366-367` |
| **Immersive** (toolbar + status/nav bars hidden) | `fullscreenBrowsing` ON (default), real web page, nothing pinning the chrome | `:369-370`, `:379`, `:388` |
| Scroll-hidden (toolbar slides by scroll offset) | only if `fullscreenBrowsing` is OFF and `hideToolbar` is ON | `:389-390`; `gecko/ZenGeckoView.kt:16-20` |
| Page fullscreen (video) | Gecko `onFullScreen` | `gecko/ZenGeckoSession.kt:316-318`; `ui/main/MainActivity.kt:322-323`, `:966-968` |

- **Reveal in immersive:** a completed vertical swipe on the page. `pageSwipe()` returns `UP` when the finger moves up (`gecko/PageSwipe.kt:9-15`); `browsingChromeReveal` turns `UP` into "now" (`ui/main/FullscreenBrowsing.kt:14-19`); `DOWN` cancels; a non-directional touch refreshes an existing reveal. Chrome hides again after `BROWSING_CHROME_TIMEOUT_MS = 3_000L` (`FullscreenBrowsing.kt:9`; `MainActivity.kt:380-385`). Wiring: `MainActivity.kt:809-811`.
- **Inference (I), check on device:** `pageSwipe()` is called on every completed vertical touch past the slop with no scroll filter (`gecko/ZenGeckoView.kt:105`). A finger moving **up** is the normal "read further down" gesture, so by the code every such swipe reveals the bar for 3 s, and a finger moving **down** (scrolling back up the page) cancels the reveal (`FullscreenBrowsing.kt:17`). That is the opposite of Chrome and Vivaldi, where scrolling back up shows the bar. Not run on a phone.
- **Direction wording used below:** "finger-up swipe" = content scrolls down; "finger-down swipe" = content scrolls back up. Today's reveal is a finger-up swipe.
- **No button or non-gesture reveal found** (digest: "Button: NOT FOUND"). The system-bar edge reveal is separate (`MainActivity.kt:981-991`). `DESIGN.md:205` says "Don't add gestures that are the only way to reach a feature."
- **Pinned visible** while any of: address focused, find, menu, tray, crash, no session (`needsToolbar`, `:366`); loading (`forceToolbar`, `:367`); site info, translation, link menu, extension popup/prompt/error, page prompt, download offer, external intent (`pinBrowsingChrome`, `:374-377`).
- Offset reset on tab change, load, position change, pref change or forced show: `MainActivity.kt:397-399`.

### 3.2 Settings and prefs
- Settings screen (`ui/settings/SettingsActivity.kt:436-462`): radio "Toolbar position" (Bottom "easier to reach" / Top), switches "Hide toolbar while scrolling", "Swipe address bar to switch tabs", "Full-screen browsing" (string `R.string.fullscreen_browsing`, summary "Hide the address bar and system bars on web pages. Swipe up to show them.").
- Keys (`prefs/PrefKeys.kt:26-33`, read in `MainViewModel.kt:370-373`, `:391-393`): `zen.appearance.toolbar_position` = "bottom"; `zen.appearance.hide_toolbar_while_scrolling` = true; `zen.appearance.fullscreen_browsing` = true; `zen.appearance.tab_swipe` = true; `zen.appearance.tab_swipe_hint_seen` = false. Store: DataStore (`prefs/PreferencesRepositoryImpl.kt`).
- **Overlap problem (V from code):** with the defaults (both ON) the "Hide toolbar while scrolling" switch has no effect, because `onScroll` is guarded by `!fullscreenBrowsing` (`MainActivity.kt:803-807`) and the animation target returns 0 when `fullscreenBrowsing` is true (`:389`). The UI does not say so.
- **Dead legacy keys:** also `zen.general.compact_mode` (`prefs/PreferenceKeys.java:24`, unread). `prefs/PreferenceKeys.java:56-60` defines `zen.compact.enabled`, `.auto_hide_toolbar`, `.auto_hide_sidebar`, `.trigger_threshold_dp`, `.animation_duration_ms`; `prefs/ZenPrefs.kt:96-98` mentions them; no consumer in `app/src/main` was found. `orchestration/MVP.md:18` still lists "Compact mode" as "partly built".
- **Sidebar:** `MVP.md` lists a vertical sidebar as partly built, but a grep for "sidebar" under `app/src/main/java` hit only `prefs/ZenPrefs.kt` and `ui/main/MainViewModel.kt` (not read). I found no sidebar UI. The Android analogue of desktop's sidebar is the tab tray (I).

### 3.3 Tab swipe and the hidden toolbar
- Shipped on master (commit `ad47b34`, ancestor of origin/master, checked). Files: `ui/main/TabSwipe.kt`, `TabSwipeUi.kt`, attached to the toolbar row at `ZenChrome.kt:227-249`, `:336`. Constants match the mock SPEC (`docs/design/tabswipe-mock/SPEC.md` on `origin/qol-tabswipe-mock`; the SPEC still says "nothing built").
- Gate: `swipeActive = tabSwipe && !tablet && !fullscreen && toolbarAtRest` (`MainActivity.kt:726`), `toolbarAtRest` = fully shown (`:697`). **When the toolbar is hidden (immersive or scroll-hidden), tab swipe is off.** The swipe needs at least two tabs and an unfocused address bar (`ZenChrome.kt:230`). Off on tablets.
- Consequence for Compact mode: the gesture that makes sense in a compact UI (swipe the bar to switch tabs) is unavailable exactly when the bar is hidden. A peek handle could host the same gesture (I).

### 3.4 Insets, keyboard, GeckoView (V)
- `enableEdgeToEdge` with transparent system bars: `ui/theme/ZenTheme.kt:341-351`. Manifest `windowSoftInputMode="adjustResize"` (`AndroidManifest.xml:64`). Normal screens: `safeDrawingPadding` (`MainActivity.kt:749`). Immersive: `displayCutoutPadding().imePadding()` (`:748`). Page fullscreen: no insets (`:747`).
- System bars: `BrowserSystemBars` (`MainActivity.kt:954-992`): immersive uses `BEHAVIOR_DEFAULT` and hides status+navigation bars (`:970-975`); page fullscreen uses `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE` (`:966-968`). Edge reveal is ignored while the IME is visible (`:982-990`).
- Gecko calls in use: `GeckoView.setDynamicToolbarMaxHeight` (`ui/main/BrowserViewport.kt:90`), `GeckoView.setVerticalClipping(toolbarClipping(...))` (`:93`, `gecko/ZenGeckoView.kt:22`; clipping is negative while the toolbar slides away), `ScrollDelegate.onScrollChanged` (`gecko/ZenGeckoSession.kt:157-161`), `ContentDelegate.onFullScreen` (`:316`). Not used/not found: viewport-fit handling, `ToolbarMode`.

### 3.5 What desktop Compact adds versus today
| Desktop Compact (V, section 2) | Today | Gap |
|---|---|---|
| One named, persistent switch, plus per-part options (sidebar / toolbar / both) | Two overlapping switches, no name; one inert in default state | Unify; name it |
| Hover at edge reveals | Upward page swipe reveals for 3 s | Reveal is gesture-only, not discoverable (`DESIGN.md:205`) |
| Keyboard toggle to pin the reveal | Nothing (no button) | Needs a touch/a11y equivalent |
| Chrome pinned while URL bar focused / popup open | Yes, broad pin list (`MainActivity.kt:366-377`) | None; already stronger |
| Fullscreen video excluded | Yes (`!fullscreen`) | None |
| Hide sidebar separately | No sidebar UI found | Not applicable; tab tray is on demand |
| Flash on tab switch / background-tab toast | No equivalent | Optional (peek flash on tab change) |
| Tabs reachable while hidden (sidebar hover) | Tab swipe off while hidden | Decision needed |
| Animation toggle pref | `ZenTheme.motion` honours the Reduce motion setting and the system animation scale (`ZenTheme.kt:325-337`) | None; reuse `motion` |

## 4. GeckoView dynamic toolbar APIs
Docs reached: https://mozilla.github.io/geckoview/javadoc/mozilla-central/ reports "geckoview 164.0.20261219085230 API". The `mozilla-release` javadoc URL returned 404. **No 162 doc was read**; the app pins `162.0.20261214154921` (`gradle.properties:29`). Everything below is V for 164-central, I for 162.
- `GeckoView.setDynamicToolbarMaxHeight(int)` exists: "Set the maximum height of the dynamic toolbar(s)", total if several. https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoView.html; source https://searchfox.org/firefox-main/source/mobile/android/geckoview/src/main/java/org/mozilla/geckoview/GeckoView.java
- `GeckoView.setVerticalClipping(int)` exists: javadoc says it updates the amount of vertical space clipped or visibly obscured in the bottom portion of the view. Same URLs. (A "tells gecko where to put bottom fixed elements" phrase from a digest was not confirmed in the javadoc; it may be a source comment.) `GeckoView` resets clipping to 0 right after setting max height (source comment); Bug 1674104 ties this to misaligned `position:fixed` (R): https://bugzilla.mozilla.org/show_bug.cgi?id=1674104
- `GeckoSession.setDynamicToolbarMaxHeight` is a `native` method inside the nested `Compositor` class, no javadoc (source). The public API is on `GeckoView`.
- `GeckoSession.ScrollDelegate.onScrollChanged(session, scrollX, scrollY)` exists; `GeckoSession.ContentDelegate.onFullScreen(session, boolean)` exists; `onMetaViewportFitChange(session, String)` exists (the only viewport-fit API found).
- **Not found:** a `ToolbarMode` type, a `DynamicToolbarAnimator` type, a public `ViewportFit` type, `GeckoSession.setViewportFit`. Absence is from the package summary and the first ~100k characters of `GeckoSession.java` only, so "not found", not "proven absent".
- Bug trail (R, titles per review): Bug 1586144 (viewport units resolved using the max toolbar height; the max-height API was one of its patches), Bug 1586147 (toolbar shown/hidden notification request; resolved as a duplicate), Bug 1914524 (assertion from invalid values passed to `setVerticalClipping`). https://bugzilla.mozilla.org/show_bug.cgi?id=1586144, https://bugzilla.mozilla.org/show_bug.cgi?id=1586147, https://bugzilla.mozilla.org/show_bug.cgi?id=1914524. How Fenix implements scroll-to-hide could not be read from source (paths 404); only bug-report-level (R).
- Implication (I): the app already uses the whole documented surface it needs. Compact mode needs no new Gecko API; it needs state-machine and UI changes.

## 5. Mobile analogues

| Browser | Reveal / hide behaviour | Label, source |
|---|---|---|
| Chrome Android | From Chrome 135 the page draws edge-to-edge; the bottom "chin" moves away on scroll; address bar "dynamically expands and retracts itself as you scroll" (scroll-linked). Since Chrome 56 the URL bar does not resize `vh` units. | V: https://developer.chrome.com/docs/css-ui/edge-to-edge and https://developer.chrome.com/blog/url-bar-resizing. Bottom address bar and flags: not verified. |
| Firefox Android | Dynamic address bar hides on scroll; Mozilla dev: resizing the engine view reflows content and changes `vh`, "shifts the content under the user's finger" (paraphrase). Menu path "Scroll to hide toolbar" not verified. | R: https://bugzilla.mozilla.org/show_bug.cgi?id=1894316 (fetched; the bug title is about hiding the status bar, the resize/`vh` point is in a later comment). Support page fetch hit a bot challenge. |
| Safari iOS 15+ | Beta 6 added a toggle to put the address bar at the top instead of bottom. Compact tab bar, tap-to-expand: not verified (Apple page returned nav text only). | R: https://www.macrumors.com/2021/08/17/apple-safari-design-changes-ios-15-beta-6/ |
| Samsung Internet | Setting "Show menu bars while scrolling" under Settings > Layout and menus keeps top and bottom bars always visible (beta 25.0.0.31); the article is dated March 22, 2024. Hide-on-scroll implied as default (not stated). | R: https://www.sammobile.com/news/samsung-internet-beta-update-persistent-menu-bars-when-scrolling/ |
| Brave Android | Bottom address bar via Menu > Appearance > Address bar, or long-press the bar (V). Bars hide on scroll; users report no setting to stop it (R). | V: https://brave.com/whats-new/bottom-address-bar/ ; R: https://community.brave.app/t/address-bar-and-navigation-tool-bar-auto-hide/643072 |
| Vivaldi Android | Toolbars hide on scroll down, return on scroll up; "Settings > Appearance & Theme > Show Toolbars While Scrolling" keeps them visible; "Address Bar At Bottom" under Tabs. Explicit toggle. | V: https://help.vivaldi.com/android/android-vivaldi-mobile-interface/ |
| Kiwi | README: archived, unmaintained after January 2025. No toolbar info. | V: https://github.com/kiwibrowser/src.next |
| Arc Search | Arc page says Arc shuts down Dec 22, 2026 and a "lite version" of the mobile browser remains. No toolbar info. | V (as fetched): https://arc.net/search |

Patterns (I from the table): the common default is scroll-linked hide with scroll-up reveal; Samsung and Vivaldi expose an explicit opt-out; none of the fetched sources documents a persistent "hidden until summoned" mode like desktop Compact. That mode is closer to iOS/Android immersive reading.

User complaints (R, paraphrased, one per category):
- Jitter/distraction, wants an off switch: https://community.brave.app/t/add-a-setting-to-disable-toolbar-addressbar-hiding-on-scroll/661043
- Layout shifts as bars move: https://community.brave.app/t/top-bottom-bars-keep-jumping-in-and-out-when-scrolling-reading/644310 (replies blamed one site's JS)
- Can't bring the bar back without scrolling up; wants a button: https://community.brave.app/t/address-bar-and-navigation-tool-bar-auto-hide/643072
- Content shifts under the finger when the engine view resizes: https://bugzilla.mozilla.org/show_bug.cgi?id=1894316
- Inconsistency (the opposite complaint, bar does not hide): https://community.brave.app/t/toolbars-do-not-hide-on-scroll-on-android/564431
- Gesture-nav conflicts and accessibility-service interference with auto-hide appear only in unfetched snippets (Android Central thread, Vivaldi forum posts); **not verified**.

## 6. Mobile UX principles (sources)
- **Thumb zone.** Hoober, "How Do Users Really Hold Mobile Devices?" (UXmatters, 2013): 49% of touching users used one hand; reach charts "only approximate". http://www.uxmatters.com/mt/archives/2013/02/how-do-users-really-hold-mobile-devices.php (V). **A 2017 comment by the author on that page asks readers to ignore the drawings and says people touch the centre faster and more accurately than corners or edges (V, same page); a 2013 comment calls the drawings coarse. "Small informal sample" was not confirmed verbatim.** So "primary controls in the lower third" is a reasonable product rule (this app already defaults the toolbar to the bottom: `DESIGN.md:158`, `PRODUCT.md:19`) but the source does not support a hard lower-third claim. Hoober's 2017 article was not fetched.
- **Fitts's law.** T = a + b·log2(2D/w); edges are infinite targets for a mouse but were slower to hit on touchscreens (NN/g). https://www.nngroup.com/articles/fitts-law/ (V). Supports bigger/closer reveal targets; says edge zones are not free on touch.
- **Gesture conflicts (V).** https://developer.android.com/training/gestures/gesturenav : back is an inward swipe from the left/right edge; apps can opt out with `setSystemGestureExclusionRects`; home/quick-switch bottom swipes cannot be opted out (use mandatory gesture insets); the page says immersive mode disables system gestures, in a games context (this app's immersive state uses `BEHAVIOR_DEFAULT`, `MainActivity.kt:972`, where hidden bars come back with an edge swipe). https://developer.android.com/develop/ui/views/layout/edge-to-edge : use `systemGestures()` insets for swipeable views. **The "200 dp" exclusion cap is not on the official page I read; a secondary snippet says total height, not per edge. Unverified.**
  - Consequence (I): a "swipe up from the bottom edge" reveal collides with the home gesture on gesture-nav phones. Reveal gestures should start on the page, not on the very edge, or be a tap.
- **Accessibility (V).** WCAG 2.5.1 Pointer Gestures (A): functionality using multipoint or path-based gestures needs a single-pointer alternative; it applies to author-defined gestures, not OS gestures. https://www.w3.org/WAI/WCAG22/Understanding/pointer-gestures.html . WCAG 2.5.8 Target Size (AA): 24×24 CSS px minimum with exceptions. https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html . Android's Switch Access checklist asks whether touch-gesture functionality is also available as selectable controls or custom actions. https://developer.android.com/guide/topics/ui/accessibility/testing . (I) An auto-hidden bar with a gesture-only reveal is unreachable by switch and TalkBack users unless a focusable control exists.
- **Reduced motion.** `Settings.Global.ANIMATOR_DURATION_SCALE` = 0.0 makes animations end immediately; apps can read, not write. https://developer.android.com/reference/android/provider/Settings.Global (V). The label of the user-facing "Remove animations" setting was not verified. **The app already honours both** a Reduce motion setting (`PrefKeys.REDUCE_MOTION`, `prefs/PrefKeys.kt:63`, `ui/settings/SettingsActivity.kt:868`) and the system scale (`ui/theme/ZenTheme.kt:325-337`), so compact animations only need to use `ZenTheme.motion` (V, from code).
- **Discoverability.** Apple HIG gesture guidance (R, snippet): gestures as shortcuts, and if the navigation bar is hidden let people restore it with a simple gesture such as a tap. Not fetched. The NN/g hidden-navigation article URL 404ed (unverified). The app's own rule is `DESIGN.md:205`.
- **State: per tab or global.** Desktop keeps compact mode as a window pref (I, section 2.2). Mobile browsers in section 5 expose it as a global setting (Samsung, Vivaldi, Brave). No source found arguing for per-tab. Recommend global, with the 3 s reveal as the only temporary state (I).

## 7. Candidate designs
All three keep the current pin list (focus, menus, loading, prompts) and page fullscreen behaviour. Wireframes: `[ ]` = toolbar, `===` = peek handle, `|` = page.

### A. Scroll-smart (Chrome/Vivaldi pattern)
One setting "Toolbar: Always show / Hide while scrolling". Scroll down hides, any scroll up shows. No immersive mode, status/nav bars stay.
```
visible            scrolling down      scroll up
+---------+        +---------+         +---------+
| status  |        | status  |         | status  |
| page    |        | page    |         | page    |
| page    |        | page    |         | page    |
| [ bar ] |        |         |         | [ bar ] |
+---------+        +---------+         +---------+
```
- Reveal: scroll up (anywhere on the page). Alternative for a11y: none unless added.
- Thumb rule: bar stays bottom (lower third) when visible; reveal needs no reach. Pass.
- Cost: this is today's "Hide toolbar while scrolling" made default. **S.** Weakness: not "compact"; no desktop-like persistent hidden state; the repeated layout motion is the top complaint in section 5.

### B. Peek handle, explicit mode
Setting "Compact mode" ON: toolbar and system bars hidden; a 4 dp pill remains at the bottom edge inside a 48 dp-high touch target. Tap or drag it up to reveal; stays until tapped away or 3 s idle.
```
hidden                 revealed
+---------+            +---------+
| page    |            | page    |
| page    |            | page    |
| page    |            | [ bar ] |
|  ====   |            |  ====   |
+---------+            +---------+
```
- Reveal: tap/drag the handle; also the finger-up page swipe (today's behaviour).
- Thumb rule: handle and bar both in the lower third. Pass. Gesture-nav: handle sits above the system home-gesture zone only if kept clear of the bottom inset (I; tune on device). Top-toolbar users: the handle stays at the bottom, so the revealed bar appears far from the thumb. Flag.
- Accessibility: handle is a focusable button with a content description (TalkBack-reachable).
- Cost: **M** (new composable, gesture arbitration with Gecko touches, tests).

### C. Compact (recommended): one 3-state setting + handle + a11y fallback
Setting "Toolbar" with three choices: **Always visible / Hide while scrolling / Compact**. "Compact" = today's Full-screen browsing + the peek handle from B + (optional, decision 3b) a finger-down swipe that reveals the bar, as Chrome and Vivaldi do. Existing prefs migrate into this one choice. Under TalkBack or switch access, "Compact" falls back to always visible (proposal, I).
```
Settings > Toolbar
 ( ) Always visible
 ( ) Hide while scrolling
 (o) Compact: hide the bar and system bars; swipe up on the page or tap the handle
```
- Tab swipe: allowed on the revealed bar; optional later: swipe the handle (decision in section 8).
- Thumb rule: same as B; the setting text names the handle so the reveal is discoverable (`DESIGN.md:205`).
- Cost: **M**.

| Criterion | A | B | C |
|---|---|---|---|
| Primary controls in lower third (bottom position) | Yes | Yes | Yes |
| Works for top-position users | Reveal anywhere: yes | Handle at bottom: partial | Handle at bottom: partial |
| Non-gesture reveal (WCAG 2.5.1, Switch Access) | No | Yes (handle) | Yes (handle + fallback) |
| Gesture-nav safe (no bottom-edge swipe) | Yes | Yes if above inset | Yes if above inset |
| Matches desktop "persistent mode" idea | No | Yes | Yes |
| Layout motion complaints (section 5) | Highest | Lowest | Low (hide state is mostly static) |
| Replaces the two overlapping switches | Partly | No | Yes |
| Size | S | M | M |

## 8. Cost of a persistent Compact setting
Starting from today's code (the mechanics exist), adding a named setting with defined reveal:
- **Files:** `prefs/PrefKeys.kt` (one new enum pref; the migration from `hide_toolbar_while_scrolling` and `fullscreen_browsing` probably belongs in the prefs repository, I), `ui/main/MainViewModel.kt` (`:370-373` read), `ui/main/MainActivity.kt` (`:366-399` state, `:726` tab-swipe gate, `:803-811` scroll/gesture wiring), `ui/main/FullscreenBrowsing.kt` (reveal rules), `ui/main/ZenChrome.kt` (handle composable and a11y action), `ui/settings/SettingsActivity.kt:436-462` and `res/values/strings.xml`, plus `FullscreenBrowsingTest.kt` / `TabSwipeTest.kt` and a new test for the migration. Delete or wire the dead `zen.compact.*` keys (`prefs/PreferenceKeys.java`, `prefs/ZenPrefs.kt`).
- **Risk (V/I):** (1) migration must preserve both existing choices; (2) handle versus Gecko touch arbitration (`ZenGeckoView.kt:76-133` already intercepts touches for pull-to-refresh and swipe classification); (3) system-bar hide/show changes insets, which can shift the page (I; `BrowserSystemBars`, `MainActivity.kt:954-992`); (4) IME open while compact (immersive already adds `imePadding`, `:748`); (5) the real-device behaviour of the current upward-swipe reveal is unverified (section 3.1). Gradle cannot run in Claude shells, so no build was attempted for this research.
- **Size:** unify setting + migration **S**; handle + a11y fallback **M**; finger-down-swipe reveal in immersive **S-M** (needs a direction filter in `FullscreenBrowsing.kt`); tab swipe on the handle **M** (optional). Total for Design C: **M** (6-7 Kotlin files plus `strings.xml`, and about 3 test files including a new migration test). Design A alone: **S**.

## 9. Not verified
- Desktop: the introduction release of Compact mode; defaults of `zen.view.compact.hide-tabbar`, `.hide-toolbar`, `zen.view.use-single-toolbar`, `zen.view.sidebar-expanded` (pref YAML 404); current default toggle shortcut (docs disagree); `sidebar.inc.css`/`toolbar.inc.css` hover zone sizes; GitHub Discussions; issues beyond page 1 of the search; no targeted search for keyboard-accessibility or new-tab issues.
- Zen Android/mobile plans (snippets only).
- Mobile: Chrome bottom address bar and flags; Firefox Android setting names (support page blocked); Safari compact tab bar (Apple page gave no text on it); Samsung's official page; Kiwi/Arc Search toolbar behaviour (no source); gesture-nav and accessibility-service complaints (snippets only); one-handed-reach complaints (none found).
- GeckoView: 162-specific docs (read 164-central); full `GeckoSession.java` and `PanZoomController` method list; Fenix scroll-to-hide source.
- UX: the 200 dp exclusion cap; Hoober 2017 article; Apple HIG text; NN/g hidden-navigation article; the "Remove animations" label.
- Repo: nothing built or run on a device; PR #12 state not checked; the upward-swipe re-reveal while reading (section 3.1) is code-reading only.

## 10. Recommendation, open decisions, next mock

**Recommendation:** Design C. It ships the idea of desktop Compact mode (one persistent, named switch that hides chrome, summoned on demand) while fixing the two real gaps found in the code: two overlapping switches and a reveal that is gesture-only. Defaults: new installs Compact? Not decided (below).

**Open decisions for the owner**
1. Default for new installs: today Full-screen browsing is ON. Keep "Compact" as default, or default to "Always visible"?
2. Keep the name "Full-screen browsing" or rename to "Compact mode"? (Desktop users know "Compact".)
3. Reveal lifetime: keep the 3 s auto-hide, or stay until tapped away? And (3b) keep the finger-up swipe as the reveal (today), switch to finger-down like Chrome/Vivaldi, or accept both?
4. Peek handle: always drawn (discoverable) or only after first-use hint?
5. Top-position users: handle at the bottom edge anyway, or next to the bar?
6. TalkBack/switch access: auto-fallback to always visible (proposal), or an explicit warning only?
7. Tab swipe while hidden: leave off, or let the handle switch tabs?
8. Flash the bar briefly on tab switch (desktop does this for the sidebar)? Probably skip for v1.
9. Is a "hide the system bars too" sub-option wanted, or is Compact always both?
10. v1.0.0 scope: ship only the setting unification (S) now and the handle after v1?

**Mock next (the sequence is mock, filtered Gemini review via `agy`, owner OK, then build; no mock made here):** the three states (hidden, peek, revealed) × bottom/top toolbar × IME open × TalkBack on; the Settings row copy; the first-use hint; and the tab-swipe-on-handle variant.

## Review log
Loop 1 (Opus subagent, one pass): all repo `file:line` cites confirmed; the "inert switch", "tab swipe off while hidden", "no reader for `zen.compact.*`" and "no sidebar UI" claims confirmed. Most V web claims confirmed (shortcut conflict, `.mjs` prefs and defaults, issues, release entries, GeckoView 164 methods, Hoober, NN/g, gesture-nav, WCAG, Vivaldi, Brave, Chrome, Settings.Global). Fixed in this version: non-verbatim docs quote; #9939 date; #17197 state; `setVerticalClipping` quote; Bug 1586144/1586147/1894316 descriptions; Hoober attribution; immersive-mode caveat; `_updateEvent`/`onEnter`/500 ms wording; the `inDOMFullscreen` claim downgraded to R; reduced-motion row (the app already has it); the finger-up vs finger-down reveal contradiction and its understated inference; file counts; missed legacy key; HEAD wording; agy step. Not checked by the review: section 2.5 snippets, the Safari/Samsung/Kiwi/Arc rows, Brave threads, searchfox source comments, the CSS, 1.11.1b to 1.17b snippets. No second loop needed (no wrong or unsupported finding remains open).
