# Task: Link long-press menu, address suggestions, find in page, permission notices (UX audit H1-H4)

## Goal
Fix the four High findings of `docs/ux-audit-2026-12-15/REPORT.md` (lines 41-44): a long-press on a link or image does nothing; the address bar offers no suggestions; there is no find in page; and site permission requests are refused without any sign. Work on branch `feat/high-ux` (already checked out). Do not commit.

## Context
- `app/src/main/java/app/zen/browser/gecko/ZenGeckoSession.kt`: delegates are set in the init block (`contentDelegate` at ~236, `permissionDelegate` at ~306, which returns `VALUE_DENY`). Listener interfaces are at ~493-526 (`NavigationListener`, `ContentListener` with `onPermissionRequest`, `PromptListener`). The prompt work (brief 012) is the pattern for new listeners: the session calls the listener, and `MainViewModel` wires it per session (~589).
- `app/src/main/java/app/zen/browser/ui/main/MainViewModel.kt`: tab model, `selectTab` (~293), `historyDao` (~102); `contentListener.onPermissionRequest` is a no-op at ~594. Find the existing function that opens a new tab with a URL (used by "New tab", external intents) and reuse it.
- `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt`: `SnackbarHostState` `snackbar` (~140), event handling with Undo (~205-240), `PagePromptUi` rendering (pattern for overlays).
- `app/src/main/java/app/zen/browser/ui/main/ZenChrome.kt`: `ToolbarActions` (~123), `BrowserToolbar`; the address text/`intent`/`submit` logic and the `AddressHint` "page side" slot (~180-205; above the bar when the toolbar is at the bottom, below it when at the top); overflow `DropdownMenu` (~414-460).
- `app/src/main/java/app/zen/browser/db/HistoryDao.kt`: has `search(query)` (substring match, recency order). History rows have `url`, `title`, `visitCount`, `lastVisitedAt`.
- GeckoView 162 APIs: `ContentDelegate.onContextMenu(session, screenX, screenY, ContextElement)` (`linkUri`, `title`, `altText`, `srcUri`, `type` = TYPE_NONE/IMAGE/VIDEO/AUDIO); `session.finder` (`SessionFinder.find(String?, int flags)` returns `GeckoResult<FinderResult>` with `current`/`total`/`found`, `clear()`, `displayFlags`); `PermissionDelegate.ContentPermission` (`permission` = PERMISSION_GEOLOCATION, PERMISSION_DESKTOP_NOTIFICATION, PERMISSION_PERSISTENT_STORAGE, PERMISSION_XR, PERMISSION_AUTOPLAY_*, PERMISSION_MEDIA_KEY_SYSTEM_ACCESS, PERMISSION_STORAGE_ACCESS, `uri`); `onMediaPermissionRequest` / `onAndroidPermissionsRequest`.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## What to build
### H1 Link / image long-press menu
- Implement `onContextMenu`. Ignore elements with no `linkUri` and no `srcUri`.
- Show a `ModalBottomSheet` titled with the link URL (one line, ellipsized; the image alt text as a subtitle when present). Items, shown only when they apply:
  - Link: Open in new tab, Open in private tab (in a private tab: "Open in new private tab" only), Copy link, Share link, Download link.
  - Image/media (`srcUri`): Open image in new tab, Copy image address, Save image (reuse the app's existing download path), Share image address.
- "Open in new tab" opens it in the background (current tab stays selected) and shows the snackbar "Opened in new tab" with action "Switch". Private opens likewise ("Opened in private tab", "Switch").
- Copy uses `ClipboardManager` and shows "Link copied" only below Android 13 (the system shows its own notice on 13+).

### H2 Address bar suggestions
- While editing (`editing` in `BrowserToolbar`), show up to 6 suggestions in the page-side slot, keeping the existing "Go to"/"Search" hint as the first row. Sources:
  1. Open tabs whose URL or title contains the text (normal tabs; private tabs only when the current tab is private): row "Switch to tab" with a tab icon; tapping selects that tab.
  2. History: add a DAO query `suggest(query, limit)` ranking host-prefix matches first, then `visitCount` DESC, then `lastVisitedAt` DESC; exclude URLs already shown as open tabs. History is offered in private tabs too (it is local); private visits are still never recorded.
- Inline autocomplete: when the text is a prefix of the top history host (e.g. "git" -> "github.com"), show the rest as selected text after the cursor; Enter/Go accepts it; backspace removes it. Don't autocomplete while the user is deleting.
- Row: icon (clock for history, tab for open tabs), title (1 line), URL (1 line, display form from `AddressDisplay.kt`). Tap navigates or switches. 56dp rows, ellipsized text.
- Query off the main thread with a ~100 ms debounce; put the ranking/matching/completion logic in a pure, unit-testable helper.
- No network search suggestions.

### H4 Find in page
- Overflow menu item "Find in page" (only when a page is loaded). It replaces the toolbar row with a find bar: text field (focused, keyboard up), "n/m" counter (or "No matches"), previous, next, close. Typing searches incrementally; next/previous use `FINDER_FIND_BACKWARDS`; Enter = next. Close, Back and switching tabs call `finder.clear()` and restore the toolbar.
- Expose minimal methods on `ZenGeckoSession` (`find`, `findNext(backwards)`, `clearFind`) with results delivered through a callback or suspend wrapper.

### H3 Permission notices
- Keep denying by default (no full per-site prompt yet), but for permissions the user would care about (geolocation, desktop notifications, XR, media key system / DRM, and camera/microphone via `onMediaPermissionRequest`) show a snackbar if the asking tab is the current tab: "Blocked location for maps.google.com" with action "Allow once".
- "Allow once": remember an in-memory, per-tab, per-host allowance and reload the page so the next request is granted (`VALUE_ALLOW` / media `grant`). Location and camera/mic also need Android runtime permissions: request them through the Activity (`ActivityResultContracts.RequestMultiplePermissions`) and implement `onAndroidPermissionsRequest` so Gecko gets the real result. Add `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `CAMERA`, `RECORD_AUDIO` to the manifest only if missing; report any manifest change.
- Don't nag: at most one snackbar per host+permission per page load. Autoplay, persistent storage and storage-access requests stay silent.
- Allowances are never persisted (in memory only, gone when the tab closes).

## Constraints
- Sandbox: workspace-write. Files you may change: `gecko/ZenGeckoSession.kt`, new files under `gecko/` and `ui/main/` (e.g. `LinkContextMenu.kt`, `AddressSuggestions.kt`, `FindInPage.kt`, `SitePermissions.kt`), `ui/main/{MainViewModel,MainActivity,ZenChrome,BrowserViewport}.kt`, `db/HistoryDao.kt`, `app/src/main/AndroidManifest.xml` (permissions only), new tests under `app/src/test/java/app/zen/browser/`.
- No DB schema change (queries only, no migration). No dependency/version changes. Follow AGENTS.md and the existing theme (`ZenTheme`, `ZenSpacing`, `ZenSize`, `LocalZenChrome`); match the look of `PagePromptUi.kt`.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).
- Don't edit `orchestration/STATE.md` or `DECISIONS.md`.

## Acceptance criteria
- [ ] Long-press on a link shows the sheet; Open in new tab opens a background tab with the Switch snackbar; Copy/Share/Download work; image items appear for images.
- [ ] Typing "git" with github.com in history shows it as a suggestion and inline-completes; an open tab matching the text shows "Switch to tab".
- [ ] Menu > Find in page finds text with a correct n/m counter; next/previous cycle; close clears highlights.
- [ ] A geolocation request shows "Blocked location for <host>" with "Allow once"; after Allow once (and granting the Android permission) the page gets the location after reload.
- [ ] Unit tests for suggestion ranking/matching, inline completion, and permission labels. The existing 182 tests still compile.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`.
