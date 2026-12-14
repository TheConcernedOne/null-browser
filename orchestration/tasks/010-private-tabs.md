# Task: Private tabs (MVP 3.1, F6)

## Goal
Let the user open private tabs, mark them clearly, and never persist them: no Room rows, no thumbnail files, no history, no saved session state on disk. They are gone after the app process is killed. Model: Firefox for Android private browsing (a separate set of tabs with its own section in the tab manager and a distinct, darker/purple toolbar).

## Context
- Tab model: `model/Tab.kt` (`isIncognito` field already exists, line 21). Room is today the single source of truth for tabs: `ui/main/MainViewModel.kt:123` `tabs` flow from `tabDao.getTabsByWorkspace`; tab creation `createNewTab` :234 (inserts into Room), `selectTab` :252, `showTab` :257 (writes lastAccessed :270), `closeTabs` :280 with Undo (`lastClosed`, `restoreClosedTab` :311), thumbnails `captureThumbnail` :336 → `ThumbnailStore` (files on disk), `duplicateTab` :347, pin :352, reorder :357, groups :372–:445, `sessionFor` :470 (passes `isIncognito`), navigation listener writes url/title to Room at :506/:510, `trimSessions` :569 / `onTrimMemory` :582 (in-memory `savedStates`), `currentTab()` :217, `currentUrl()` :456.
- Engine: `gecko/ZenGeckoSession.kt` already sets `usePrivateMode(isIncognito)` and skips history for private sessions. Gecko clears private-browsing data itself when the last private session closes.
- Tab manager: `ui/main/TabTray.kt` (`TabTray` :158, top bar `TrayTopBar` :350 shows "N tabs", bottom bar + FAB `TrayBottomBar` :400/:447, "Close all tabs" confirm text :274, grid/list items, thumbnails `Thumbnail` :915). Tablet strip: `ui/main/TabStrip.kt`.
- Toolbar/address bar: `ui/main/ZenChrome.kt` (`BrowserToolbar` :125, `AddressPill` :285, `TabCountButton` :382, `ToolbarMenu` :401). New-tab page with "Recent tabs": `ui/main/BrowserViewport.kt:193` (`NewTabPage`). Wiring in `ui/main/MainActivity.kt` (`NewTabPage(` :334, `TabTray(` :359). Theme colours: `ui/theme/ZenTheme.kt`.
- External VIEW intents (`MainActivity.openFromIntent`) must keep opening normal tabs.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## What to build
1. **In-memory private tabs** in `MainViewModel`: a `MutableStateFlow<List<Tab>>` of private tabs (`isIncognito = true`), never passed to any DAO. Expose `privateTabs: StateFlow<List<Tab>>`. Every function that takes a tab id must work for private ids (select, close, close-all of the current mode, Undo of a close, url/title updates from the navigation listener, `currentTab()`, `currentUrl()`, `loadUrl`): route by membership instead of writing to Room. Skip `updateLastAccessed`, thumbnails (never call `ThumbnailStore` for private tabs; don't capture them), pin, reorder, duplicate and all group operations for private tabs (the UI hides them; the ViewModel ignores private ids defensively). `savedStates`/Undo state stay in memory only. Normal `tabs` flow and all existing behaviour for normal tabs stay unchanged.
2. **Opening**: `createNewTab(url, select, private: Boolean = false)` (or a separate `createPrivateTab`). A "New private tab" item in `ToolbarMenu` directly after "New tab" (icon: a private/incognito-style icon available in material-icons-extended, e.g. `Icons.Outlined.VisibilityOff` if no mask icon exists; don't add dependencies). A private new tab opens the new-tab page in private style (see 4) and focuses the address bar like a normal new tab.
3. **Tab manager**: a two-option switch at the top of `TabTray` ("Tabs" / "Private", e.g. Material 3 `SegmentedButton` or `PrimaryTabRow`), opening on the mode of the current tab. The Private section lists private tabs (grid/list as configured, no thumbnails: show the site letter/favicon placeholder the tray already uses when no thumbnail exists), its title reads "N private tabs", the FAB opens a private tab, "Close all" closes all private tabs (confirm text says private tabs), no group/pin/select-to-group actions. Empty private section: short text "Private tabs aren't saved and don't keep history. They close when Zen is closed." The tablet `TabStrip` shows the tabs of the current tab's mode only.
4. **Marker**: while the current tab is private, the toolbar uses a distinct private colour scheme (dark purple surface; define it in `ZenTheme.kt` as named colours, readable contrast in light and dark theme) and the address pill shows a private icon at the start with contentDescription "Private tab". The tab count button counts the current mode's tabs. The private new-tab page shows no "Recent tabs" list (never list private tabs there, and don't show normal recent tabs either), just the search field and a one-line note "Private tab: Zen won't save history or this tab."
5. **Lifecycle**: nothing private is written to Room, DataStore or files. Switching from a private tab back to normal mode keeps the private tabs alive in memory. When the last private tab is closed, its sessions are closed (so Gecko drops the private cookies). A cold start has no private tabs; if the app restores a "current tab" id at start-up, a private id must never be stored as that value.
6. **Keep unit-testable logic pure**, e.g. a small helper deciding which tab to show after closing tabs in a mode, or the routing of an id to normal/private; add tests for it.

## Constraints
- Sandbox: workspace-write. Files you may change/create (under `app/src/main/java/app/zen/browser/` unless shown otherwise): `ui/main/MainViewModel.kt`, `ui/main/MainActivity.kt`, `ui/main/ZenChrome.kt`, `ui/main/TabTray.kt`, `ui/main/TabStrip.kt`, `ui/main/BrowserViewport.kt`, `ui/theme/ZenTheme.kt`, new files under `ui/main/`, and new tests under `app/src/test/java/app/zen/browser/`. Do not change the Room schema, DAOs or `ZenGeckoSession.kt` (it already handles private sessions).
- No dependency/plugin/version changes. Follow AGENTS.md. Keep tabs, groups, history, downloads and the PDF fix working as they are for normal tabs.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).

## Acceptance criteria
- [ ] Menu "New private tab" opens a private tab; its toolbar is visibly different and the address pill shows the private icon ("Private tab").
- [ ] Tab manager has Tabs/Private sections; each lists only its tabs; FAB and Close all act on the shown section.
- [ ] No code path passes a private `Tab` or private tab id to a DAO or to `ThumbnailStore` (state where this is enforced, with file:line).
- [ ] Private visits never appear in History (already enforced in `ZenGeckoSession`; keep it).
- [ ] After force-stopping the app and starting it again, no private tab exists and normal tabs are unchanged.
- [ ] New unit tests for the pure helpers pass; existing tests unchanged (orchestrator runs `:app:testGeckoviewDebugUnitTest`, baseline 119).

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`. Use `open_questions` for anything you had to guess.
