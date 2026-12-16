# Task: Bookmarks + Add to home screen, and quick wins M1, M2, M8, M9, L1 (UX audit)

## Goal
Fix audit items H5, M1, M2, M8, M9 and L1 from `docs/ux-audit-2026-12-15/REPORT.md` (lines 45, 50, 51, 57, 58, 63). Work on branch `feat/bookmarks-quickwins` (already checked out). Do not commit.

## Context
- DB: `app/src/main/java/app/zen/browser/db/ZenDatabase.kt` (version 2, `exportSchema = true`, `MIGRATION_1_2` pattern at ~71). `fallbackToDestructiveMigration()` is set, so a missing or wrong migration WIPES the user's tabs and history. Schemas are exported to `app/schemas/` (1.json, 2.json). Entity/DAO pattern: `model/HistoryEntry` + `db/HistoryDao.kt`.
- History screen pattern (Activity + ViewModel + Compose list): `ui/history/{HistoryActivity,HistoryViewModel,HistoryGrouping}.kt`, opened from the menu via `historyLauncher` in `ui/main/MainActivity.kt` (returns a URL with RESULT_OK).
- Toolbar/menu: `ui/main/ZenChrome.kt` (`ToolbarActions` ~123, `ToolbarMenu` ~460, Back/Forward `AnimatedVisibility` ~248-262), `ui/main/ZenFrame.kt` (`ZenRingButton(count, isPrivate, progress)` ~106).
- New-tab page: `ui/main/BrowserViewport.kt` `NewTabPage` (~141, has its own search box that only focuses the address bar); shown from `MainActivity.kt` ~413 when `session == null`.
- Address suggestions: `ui/main/AddressSuggestions.kt` (`addressSuggestions(...)`, pure and unit-tested), `MainViewModel.suggestAddress`.
- VIEW intents: `MainActivity.kt` ~109 handles `Intent.ACTION_VIEW` with a URL.
- Closed-tab Undo snackbars: `MainActivity.kt` ~242 and ~249 (`SnackbarDuration.Short`); `MainViewModel.restoreClosedTab()`.
- Downloads: `ZenGeckoSession.onExternalResponse` (~268) -> `MainViewModel.offerDownload` (~702).
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## What to build
### H5 Bookmarks and Add to home screen
- New entity `Bookmark(url PK, title, createdAt)` + `BookmarkDao` (observeAll by createdAt DESC, isBookmarked(url) Flow, add, delete, search(query) for suggestions). Bump the DB to version 3 with `MIGRATION_2_3`, which only creates the `bookmarks` table and its index; add it to `addMigrations`. The orchestrator will check the exported `3.json` against the migration SQL.
- Toolbar menu: "Bookmark" / "Remove bookmark" item with a star (filled when bookmarked) for the current page; tapping toggles it with a snackbar "Bookmarked" / "Bookmark removed" + Undo. Private tabs may bookmark too (it's an explicit user action).
- Menu item "Bookmarks" opening a `BookmarksActivity` modelled on `HistoryActivity` (same theme, search field, rows with title + URL; tap opens in the current tab via the same RESULT_OK route; long-press menu: Open in new tab, Copy link, Delete with Undo). Empty state: "No bookmarks yet. Use Bookmark in the menu to keep a page."
- Bookmarks appear in address suggestions with a star icon, ranked between open tabs and history; de-duplicate URLs across sources.
- Menu item "Add to home screen": `ShortcutManagerCompat.requestPinShortcut` with the page title as label, the app icon, and an `ACTION_VIEW` intent for the URL to `MainActivity`. If pinning isn't supported, show "Your launcher doesn't support shortcuts". Hidden in private tabs.

### M1 New-tab page
- The tab ring counter must count the current new-tab page as a tab (it shows 0 on launch). Find where `tabCount = modeTabs.size` comes from and fix it at the source; explain the rule you chose in the result.
- Remove the duplicate search box on the new-tab page (`NewTabPage` card). The bottom address bar stays the only field.
- If the address bar is focused on launch, the keyboard must actually show; otherwise don't focus it (the audit saw focus without keyboard, which hid the tabs button and menu).

### M2 Load feedback
- While `runtime.isLoading`, show a 2dp progress line along the page card's edge that faces the toolbar (bottom edge when the toolbar is at the bottom, top when at the top), accent colour, determinate when progress > 0, indeterminate before. Keep the ring arc.

### M8 Undo
- Closed-tab snackbars use `SnackbarDuration.Long`.
- Add "Recently closed" (the last 10 normal tabs closed in this process; private tabs never) to the tab manager's overflow menu: a sheet listing title + URL; tapping restores that tab (generalise `restoreClosedTab` to restore a chosen entry).

### M9 Empty tab after a download
- When a tab's only navigation became a download (opened for that URL, `canGoBack` false, nothing rendered), close that tab after the download is offered and return to the previous tab, like Firefox. Never close a tab that has shown a page.

### L1 Back/Forward rule
- Hide Back when it's unavailable, as Forward already is. Keep the animation.

## Constraints
- Sandbox: workspace-write. Files you may change: `db/ZenDatabase.kt`, new `db/BookmarkDao.kt`, new `model/Bookmark.kt`, new `ui/bookmarks/*`, `ui/main/{MainActivity,MainViewModel,ZenChrome,ZenFrame,BrowserViewport,TabTray,AddressSuggestions}.kt`, `gecko/ZenGeckoSession.kt` (only if M9 needs a hook), `app/src/main/AndroidManifest.xml` (register `BookmarksActivity` only), new tests under `app/src/test/java/app/zen/browser/`.
- No dependency/version changes (check that `ShortcutManagerCompat` is already available via androidx.core before using it). No schema change other than the new table. Follow AGENTS.md and the theme (`ZenTheme`, `ZenSpacing`, `ZenSize`); match `HistoryActivity` for the new screen.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).
- Don't edit `orchestration/STATE.md` or `DECISIONS.md`.

## Acceptance criteria
- [ ] Upgrading a version-2 database keeps all tabs and history and adds an empty `bookmarks` table (migration registered; destructive fallback never triggered).
- [ ] Menu > Bookmark toggles; the Bookmarks screen lists, opens, searches and deletes with Undo; bookmarks show in suggestions.
- [ ] Menu > Add to home screen pins a shortcut that opens the URL in Zen.
- [ ] New-tab page: correct tab count, one search field, no focus without keyboard.
- [ ] A progress line shows on the card edge while loading.
- [ ] Closed-tab Undo stays ~10 s; Recently closed restores a chosen tab.
- [ ] A download opened in a new tab leaves no empty tab.
- [ ] Back is hidden when unavailable, like Forward.
- [ ] Unit tests for the pure pieces (suggestion merge with bookmarks, recently-closed cap/order, the M9 close rule). The existing 195 tests still compile.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`.
