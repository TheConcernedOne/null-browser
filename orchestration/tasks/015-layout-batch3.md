# Task: Menu sheet, tab manager layout, hide-on-scroll toolbar, Downloads screen (UX audit M3, M4, M5, M6)

## Goal
Fix audit items M3, M4, M5 and M6 from `docs/ux-audit-2026-12-15/REPORT.md` (lines 52-55). Work on branch `feat/layout-batch3` (already checked out). Do not commit.

## Context
- Menu: `app/src/main/java/app/zen/browser/ui/main/ZenChrome.kt` `ToolbarMenu` (~447, a `DropdownMenu` with 14 items), `ToolbarActions` (~127). The address pill already has Reload/Stop and the lock icon that opens Site information (`onSiteInfo`, ~374).
- Toolbar and page card: `ui/main/ZenChrome.kt` `BrowserToolbar` (~153), `ui/main/ZenFrame.kt` (card insets, `ZenRingButton`, the M2 progress line), `ui/main/MainActivity.kt` (~400-460 lays out card + toolbar; `toolbarPosition` top/bottom from settings).
- Engine view: `ui/main/BrowserViewport.kt` `PageViewport` (~53) creates a plain `GeckoView` inside `AndroidView`. `gecko/ZenGeckoSession.kt` sets the session delegates (no `ScrollDelegate` yet).
- GeckoView 162 API reference: the AAR is at `D:\.gradle\caches\modules-2\files-2.1\org.mozilla.geckoview\geckoview\162.0.20261204170453\6223d122dd6d7b072ad93f208eda36627d8f587c\geckoview-162.0.20261204170453.aar`. Check exact signatures there (e.g. extract `classes.jar` and run `javap -cp`), don't guess. Relevant: `GeckoView.setDynamicToolbarMaxHeight(int)`, `GeckoView.setVerticalClipping(int)`, `GeckoSession.ScrollDelegate.onScrollChanged`, `PanZoomController.onTouchEventForDetailResult` / `InputResultDetail` (`handledResult`, `scrollableDirections`, `overscrollDirections`).
- Tab manager: `ui/main/TabTray.kt` `TabTray` (~170): `PrimaryTabRow` Tabs/Private at the top (~259), "N tabs" title under it, `TrayBottomBar` (⋮ menu and + FAB, ~487-540).
- Downloads: `service/DownloadService.kt` `object Downloads` (~69) writes to MediaStore Downloads on Android 10+ (`openMediaStoreTarget` ~306) and to a file on older versions (`openFileTarget`). minSdk 26.
- Screen pattern to copy for a new list screen: `ui/bookmarks/BookmarksActivity.kt` (+ `ui/history/HistoryActivity.kt`), launched from MainActivity.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## What to build
### M3 Menu as a bottom sheet
- Replace the dropdown with a Material 3 `ModalBottomSheet`.
- Top: an icon row of 4 equal labelled buttons: Forward (disabled when `!canGoForward`), Bookmark (star, filled when bookmarked), Share, Find in page. Page actions are disabled (not hidden) on the new-tab page.
- Then a list: New tab, New private tab, Bookmarks, History, Downloads (new, M6), Add to home screen (hidden in private tabs, as now), Copy link, Desktop site (switch), Settings.
- Remove Reload/Stop and Site information from the menu (they stay in the pill). No Translate item (out of scope).
- Back and swipe-down close the sheet; every item closes it after acting.

### M4 Tab manager layout
- Header first: the "N tabs" / "N private tabs" title at the top.
- Move the Tabs/Private switch into the bottom bar, between ⋮ and +, as a compact segmented control (`SingleChoiceSegmentedButtonRow` or equivalent), within thumb reach.
- Add a search icon in the header that opens a search field filtering the visible tabs by title or URL (case-insensitive, live). A group shows if any of its tabs match. Empty result: "No tabs match". Back closes the search first.
- Keep everything else (grid/list, groups, select mode, drag, Recently closed, Close all) working.

### M5 Toolbar yields to the page
- Hide on scroll: when the page scrolls down, the toolbar slides away; scrolling up (or reaching the top, loading a new page, focusing the address field, opening the find bar or menu) brings it back. Use GeckoView's dynamic toolbar so the page isn't relaid out every frame: `setDynamicToolbarMaxHeight(toolbarHeightPx)` and `setVerticalClipping(...)` as the toolbar moves (check the sign convention for a bottom toolbar). Works for both toolbar positions. Drive it from vertical scroll deltas (a `GeckoView` subclass, e.g. new `gecko/ZenGeckoView.kt`, using `onTouchEventForDetailResult` or the session's `ScrollDelegate`; your choice, explain it).
- The card's rounded corners and the M2 progress line must still look right while the bar is hidden (the progress line may ride with the toolbar).
- Pull to refresh: when the page is at the top and the user drags down, show a pull indicator and reload on release past the threshold. Don't steal gestures from pages that handle them (only when the page reports it did not consume the gesture / cannot scroll up).
- Add a setting "Hide toolbar while scrolling" (default on) next to the existing toolbar position setting, persisted like `toolbarPosition` (find its pref key in `prefs/`). Pull to refresh is always on.

### M6 Downloads screen
- New `ui/downloads/DownloadsActivity.kt` (+ ViewModel if needed) in the style of `BookmarksActivity`: files Zen downloaded, newest first, with file name, size and date. Tap opens the file with `ACTION_VIEW` (grant read permission; show "No app can open this file" on failure). Long-press or trailing menu: Open, Share, Delete (confirm dialog: "Delete <name>? This removes the file from your phone.").
- Android 10+: query `MediaStore.Downloads.EXTERNAL_CONTENT_URI` filtered to Zen's own files (`OWNER_PACKAGE_NAME` = this package; no storage permission). Android 8-9: list the directory `openFileTarget` writes to. Put the query in `service/DownloadService.kt` or a new `service/DownloadList.kt`.
- Empty state: "No downloads yet." Reached from the menu (M3), and from the download-finished snackbar if one exists (check MainActivity; add a "Show" action if it fits).

## Constraints
- Sandbox: workspace-write. Files you may change: `ui/main/{ZenChrome,ZenFrame,BrowserViewport,MainActivity,MainViewModel,TabTray}.kt`, `gecko/ZenGeckoSession.kt`, new `gecko/ZenGeckoView.kt`, new `ui/downloads/*`, `service/DownloadService.kt` or new `service/DownloadList.kt`, `prefs/*` (one new key), the settings screen file under `ui/settings/` that holds the toolbar position setting, `app/src/main/AndroidManifest.xml` (register `DownloadsActivity` only), new tests under `app/src/test/java/app/zen/browser/`. You may update existing tests only where a changed signature forces it; list them.
- No dependency/version changes. Material 3 from the existing Compose BOM only (check the APIs you use exist in it). No DB schema change.
- Follow AGENTS.md and the theme (`ZenTheme`, `ZenSpacing`, `ZenSize`); touch targets ≥ 48dp.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).
- Don't edit `orchestration/STATE.md` or `DECISIONS.md`.

## Acceptance criteria
- [ ] Menu opens as a bottom sheet with the icon row above the list; no Reload or Site information; Downloads present.
- [ ] Tab manager: title on top, Tabs/Private switch in the bottom bar, search filters tabs live.
- [ ] Scrolling a long page hides the toolbar and scrolling up shows it, in both toolbar positions; the setting turns it off.
- [ ] Pulling down at the top of a page reloads it; scrolling inside a page doesn't trigger it.
- [ ] Downloads screen lists Zen's downloads, opens, shares and deletes (with confirm).
- [ ] Unit tests for the pure pieces (tab search filter incl. groups, toolbar offset/visibility state, pull threshold, download list sorting/mapping). The existing 213 tests still compile.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`.
