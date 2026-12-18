# Task: Full-screen browsing, swipe up to show the address bar

## Goal
When a web page is shown, let it take the whole screen: hide the Zen toolbar/address bar AND the Android status + navigation bars, so the page fills the display. Swiping up (an upward swipe anywhere on the page, and a swipe up from the bottom edge) brings the address bar back (plus the system bars, transiently); it hides again on the next scroll down or after the user leaves the address bar / a few seconds of inactivity with the bar unfocused. Add it as a setting so users can turn it off.

## Context
- Toolbar hide-on-scroll already exists: `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt` ~295-345 (`hideToolbar`, `toolbarHidden`, `forceToolbar`, `fullscreen`) and ~688; `BrowserViewport.kt:87` (`setDynamicToolbarMaxHeight`).
- Page (video) fullscreen already hides system bars with `WindowInsetsControllerCompat` + `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`: `MainActivity.kt` ~522-535. Reuse that pattern.
- Edge-to-edge is enabled in `ui/theme/ZenTheme.kt:344`; nav-bar spacer in `ZenChrome.kt:704`.
- Scroll events: `gecko/ZenGeckoSession.kt:157` (ScrollDelegate).
- Prefs: `PrefKeys.HIDE_TOOLBAR_WHILE_SCROLLING`, `MainViewModel.kt:325`, settings row in `ui/settings/SettingsActivity.kt` ~412-430 (Appearance).
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Constraints
- Sandbox: workspace-write. Files: `app/src/main/java/app/zen/browser/**`, `app/src/main/res/values/strings.xml`, `app/src/test/**`.
- No dependency/version changes. Follow AGENTS.md. Do NOT run Gradle.
- New pref `PrefKeys.FULLSCREEN_BROWSING` (default true), switch "Full-screen browsing" with summary "Hide the address bar and system bars on web pages. Swipe up to show them." in Appearance, next to the hide-toolbar row. Include it in settings backup/restore if prefs are listed there explicitly.
- Toolbar must always show on: new-tab page / about:blank, while loading the first paint is fine to keep current behaviour, when the address bar is focused, find-in-page, menus/sheets, tab tray, and page (video) fullscreen behaviour must stay as is.
- Do not break tap targets in the page: detect the upward swipe without consuming normal page scrolling (e.g. observe Gecko scroll deltas / overscroll at top-bottom, or a pointerInput in the Initial pass that never consumes). A swipe up when the page is already at its bottom (can't scroll) must still reveal the bar.
- Content must not jump: when bars show/hide, the page should not reflow (keep dynamic toolbar approach; system bars overlay with transient behaviour).
- Works with toolbar at top and bottom.
- Respect display cutouts (no text hidden under the camera when the bar shows).

## Acceptance criteria
- [ ] Setting on: on a scrolled web page the toolbar and system bars are hidden; swipe up shows the toolbar; scroll down hides it again.
- [ ] Setting off: behaviour identical to today.
- [ ] Unit test(s) for any pure state logic you add (e.g. a small reducer deciding visibility).
- [ ] No Gradle run; list files changed.

## Output
Answer in the provided JSON schema. List every file you modified in `files_changed`.
