# Bookmark folders and the new-tab view: spec (draft, waiting for the owner's OK)

Mock: `index.html`, section "Bookmark folders and the new tab". Base: master `81b19bb`. Paths are under `app/src/main/java/app/zen/browser/` (`…/`) unless noted. Line numbers are from that commit.

## Decisions (my calls, change any)
- **Flat, one level.** A folder holds bookmarks only, never folders. Reason: one-hand phone list, no breadcrumbs, and Firefox imports flatten cleanly (below).
- **A bookmark is in one place.** `url` stays the primary key, so a page is either at the top level or in one folder. Moving it changes its folder; it is not copied.
- **Delete folder moves its bookmarks to the top level** (dialog default). The second button deletes them too. Both show an Undo snackbar. An empty folder deletes at once with Undo.
- **Order:** folders are manual (Move earlier / Move later, same pattern as Essentials, no drag). Bookmarks stay newest first. Folders list above the loose bookmarks.
- **Search is global:** it looks through every folder; each result shows its folder name at the end of the title line.
- **The star saves to the last folder used** (top level for a new install). Snackbar: "Saved to Reading" with Change (opens the folder picker sheet) and Undo. In a private tab the star saves to the top level and does not update the last folder, so it leaves no trace of which folder a private page went to.
- **Names:** 1 to 40 characters after trimming, unique ignoring case; blank is refused with the Create button disabled. Cap 50 folders.
- **Not included:** nested folders, drag reorder, folder icons or colours, bookmarks in several folders, sync, a bookmarks bar.

## Database (sensitive: see Audit)
Current version is 5 (`db/ZenDatabase.kt:46`); schemas 1-5 are in `app/schemas/app.zen.browser.db.ZenDatabase/`. Essentials took 4 to 5 (`ZenDatabase.kt:80`). Name the new table `bookmark_folders`; `TabFolder` (tab groups) already exists.

**Version 6**
```
model/BookmarkFolder.kt   @Entity(tableName = "bookmark_folders", indices = [Index("sortOrder")])
  id TEXT PRIMARY KEY NOT NULL        // UUID string, like tab_folders
  name TEXT NOT NULL
  sortOrder INTEGER NOT NULL
  createdAt INTEGER NOT NULL
model/Bookmark.kt         + val folderId: String? = null     // null = top level; index on folderId
```
```
MIGRATION_5_6:
CREATE TABLE IF NOT EXISTS `bookmark_folders` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))
CREATE INDEX IF NOT EXISTS `index_bookmark_folders_sortOrder` ON `bookmark_folders` (`sortOrder`)
ALTER TABLE `bookmarks` ADD COLUMN `folderId` TEXT
CREATE INDEX IF NOT EXISTS `index_bookmarks_folderId` ON `bookmarks` (`folderId`)
```
- No foreign key: `ADD COLUMN` cannot add a validated one and the DAO deletes in a transaction instead (`@Transaction` in `BookmarkDao`). A dangling `folderId` (after a restore, say) is shown as top level: the list query uses `LEFT JOIN` and treats a missing folder as null.
- Existing bookmarks get `folderId = NULL`, so nothing is lost or moved.
- Files: `db/ZenDatabase.kt` (entity list line 25-38, `version = 6`, `addMigrations(… MIGRATION_5_6)` at line 73, new `internal val MIGRATION_5_6`), `model/Bookmark.kt`, new `model/BookmarkFolder.kt`, `db/BookmarkDao.kt` (new folder queries, `moveToFolder(url, folderId)`, `deleteFolderKeepBookmarks(id)`, `deleteFolderWithBookmarks(id)`, `countByFolder`), **commit `app/schemas/app.zen.browser.db.ZenDatabase/6.json`** (Gradle writes it on build; the PR must contain it).
- `BookmarkDao.add` is `OnConflictStrategy.REPLACE` (line 22): undo of a delete must re-add the full row including `folderId`; "add if absent" in the star path must not overwrite an existing row's folder.

## Tests (each is the check for a requirement)
- `db/BookmarkMigrationTest.kt`: extend `checkUpgrade` to 6 (it lists 2/1/3/4 to 5 at lines 28-31: rename to "To6", add `upgrade5To6`, register `MIGRATION_5_6`). Assert a v3+ bookmark survives with `folderId` null, tabs, history and Essentials survive, and Room validates the schema.
- `db/BookmarkDaoTest.kt`: create/rename folder (duplicate name refused), move, delete keep, delete with bookmarks, dangling folderId reads as top level, search is global, undo restores the folder and each bookmark's folder.
- `importer/BookmarksParsersTest.kt`, `PlacesSqliteTest.kt`, `FirefoxImporterTest.kt`: folder cases below.
- `backup/DbBackupTest.kt`: a v6 database with folders round-trips through backup and restore.
- UI unit test (`ui/bookmarks/`): the pure function that groups bookmarks into folders and loose bookmarks, and the new-tab section rule (below).

## Import from Firefox (sensitive)
Today `ImportBookmark(url, title, createdAt)` (`importer/ImportData.kt:12`) drops all folders. Add `folder: String? = null`, and make `storeBookmarks` (`FirefoxImporter.kt:82-92`) create the folder (case-insensitive match to an existing one, else new at the end) before adding the bookmark.
- **Flatten rule (all three formats):** Firefox's own roots (Bookmarks Menu, Bookmarks Toolbar, Other Bookmarks, Mobile Bookmarks) are not folders. A bookmark directly in a root goes to the top level. A bookmark in a folder directly under a root goes to a folder of that name. A deeper folder is flattened into its top-level ancestor, so `Toolbar / Reading / Long` becomes `Reading`.
- **JSON** `importer/FirefoxBookmarksJson.kt:39-60`: the loop pops nodes with no path; carry the top-level folder title with each pending node. Titles come from `node.string("title")`.
- **HTML** `importer/NetscapeBookmarksHtml.kt:12-30`: today a flat regex over `<A>`. Track `<H3>` titles and `<DL>` / `</DL>` depth to find the top-level folder. Ignore comments as now.
- **Places** `importer/PlacesSqlite.kt:19-32`: the query joins `moz_places` and filters `type = 1`; add `b.parent` and walk `moz_bookmarks` rows with `type = 2` up to a root (`guid` of `menu________`, `toolbar_____`, `unfiled_____`, `mobile______`). Bound the walk (depth 64) so a cyclic file cannot loop.
- **Limits:** a folder name is trimmed and cut to 40 characters; blank becomes "Imported"; more than 50 folders: the rest go to the top level. A page that is in two Firefox folders goes to the first one met (duplicates are already skipped, `FirefoxImporter.kt:86`). The result screen counts bookmarks as now; folders created are not counted separately.
- The depth guard in the JSON reader (256) and the plain-text limits stay.

## Backup and restore (sensitive)
Backup copies the whole `zen_browser.db` after a WAL checkpoint (`backup/DbBackup.kt:32,101`), so folders travel with it and need no code. Restoring a v5 backup into this version runs `MIGRATION_5_6` on open. Restoring a v6 file into an older app is not supported, as with every schema bump (record in `DECISIONS.md`). Folder names are user data like bookmark titles; `DbBackup`'s sanitising (it removes saved logins and the passcode hash) does not touch them. Confirm with the test above, and read `ZenBackupAgent.kt` and `DbBackup.kt` once for a table allow-list; if there is one, add `bookmark_folders`.

## Bookmarks screen (`ui/bookmarks/BookmarksActivity.kt`, `BookmarksViewModel.kt`)
- **List (BookmarksActivity.kt:101-176):** search field; then folder rows (folder icon, name, count, chevron), then the heading "Bookmarks" and loose bookmarks. Empty: the empty state in the mock (raised star tile, one title, (i): "Open the page menu and tap the star to save a page.") replaces the plain text at line 143.
- **Folder screen:** back, folder name, ⋮ menu (Rename, Show on new tab, Move earlier, Move later, Delete folder). Rows are the same `BookmarkRow` (line 180-206).
- **Row actions (long press or ⋮):** Open in new tab, Copy link, **Move to folder**, Delete (existing at lines 200-202; add the third row). Move to folder is a bottom sheet: Bookmarks (top level), each folder with a check on the current one, New folder (a name sheet; creating it moves the bookmark there). Snackbar "Moved to Recipes" with Undo.
- **New folder** also from the toolbar icon, with an empty folder allowed.
- **Delete folder dialog:** title "Delete “Reading”?", one line "Its 4 bookmarks move to Bookmarks." Buttons stacked: Delete folder (primary), Delete folder and bookmarks (red text), Cancel. Empty folder: no dialog.
- **Search:** `BookmarksViewModel.kt:23-24` keeps using `dao.search`; the result row gets the folder name at the end of the title line. Searching ignores the open folder.
- **State:** the open folder id goes in `SavedStateHandle` like `query` (line 21) so rotation keeps it. Back from a folder returns to the list; system Back does too.
- **TalkBack:** folder row reads "Reading, folder, 4 bookmarks"; Move earlier/later announce "Moved to 2 of 3".

## Add bookmark (`ui/main/MainViewModel.kt:1091-1109`, `MainActivity.kt:611-616`)
- The star behaves as today (instant save, no extra tap). `toggleBookmark` creates `Bookmark(url, title, now, folderId = lastFolder)`. `BrowserEvent.BookmarkChanged` carries the folder name; the snackbar reads "Saved to Reading" with **Change** and Undo (Undo at `MainActivity.kt:615`).
- **Change** opens the sheet in the mock: editable title, folder picker (same rows as Move to folder, plus New folder), Remove, Done. The title edit is new; keep it to this sheet.
- Last folder: `ZenPrefs` key (add to `prefs/PrefKeys.kt`), the folder id; cleared when that folder is deleted. Not written from a private tab.
- Removing a bookmark with the star (page already saved) keeps working and Undo restores its folder.

## New-tab view (`ui/main/BrowserViewport.kt:196-275`, `NewTabPage`)
Master already shows: the Zen mark, Recent tabs (not in private), Essentials near the toolbar. The address field is the toolbar; the page has none. Keep that. Add one block.

**Order, top to bottom** (with the toolbar at the bottom; with it at the top Essentials move up, as now at line 258):
1. Zen mark (72dp).
2. Recent tabs (existing).
3. **Bookmarks block (new).**
4. Gap.
5. Essentials, directly above the toolbar where the thumb is (existing, `thumbAtBottom`).
Nothing else: no feed, news, suggestions or search box on the page.

**Bookmarks block**
- Shown only when there is at least one bookmark. With no folder chosen for the new tab it is a single row, star icon, "Bookmarks", chevron, which opens the Bookmarks screen.
- When a folder is chosen (folder ⋮ menu, "Show on new tab", one folder at a time; stored as a pref, the folder id) the block is the header "<folder name>" with "All bookmarks" at the end, then its newest bookmarks as rows. Each row: letter disc (reuse `TabAvatar`, so no network favicons), title on one line (ellipsis), host on a second line. Two lines per row at most.
- **Row budget:** the page scrolls (it already uses `verticalScroll`, line 244), but the first screen must fit on a 360 x 760dp phone: with Essentials, 1 recent tab and 2 bookmarks; without Essentials, 2 recent tabs and up to 4 bookmarks. At 130% text or more, Recent tabs and Bookmarks each cap at 2 rows and the page scrolls. The long-press and Edit on Essentials stay as in `docs/design/essentials-mock/SPEC.md`.
- Tapping a row opens the page in this tab (the new tab is replaced). Long-press opens the same actions as the Bookmarks screen (Open in new tab, Copy link, Move to folder, Delete).
- A deleted chosen folder clears the pref, and the block falls back to the single row.
- **Empty states:** no bookmarks: the block is absent and the page is the mark (plus Recent tabs and Essentials if any). Nothing to say about it on the page. First run with nothing at all: the mark alone, as now.
- **Essentials and a bookmark folder together:** both show; Essentials stay lowest. Without Essentials the empty space sits at the bottom, where the toolbar already is.

**Private new tab:** the existing Private Page (`BrowserViewport.kt:218-229`, DESIGN.md "Private Page") is unchanged: no Essentials, no bookmarks, no recent tabs, the raised tile and "Private tab". `isPrivate` already returns before the new block, so the block lives after that `return@BoxWithConstraints`.

## Files to touch
`model/Bookmark.kt`, new `model/BookmarkFolder.kt`, `db/BookmarkDao.kt`, `db/ZenDatabase.kt`, `app/schemas/…/6.json`, `importer/ImportData.kt`, `FirefoxBookmarksJson.kt`, `NetscapeBookmarksHtml.kt`, `PlacesSqlite.kt`, `FirefoxImporter.kt`, `ui/bookmarks/BookmarksActivity.kt`, `BookmarksViewModel.kt`, `ui/main/BrowserViewport.kt`, `MainViewModel.kt` (`toggleBookmark`, new-tab bookmark flow, `bookmarkWrites` mutex lines 152-153), `MainActivity.kt` (snackbar), `prefs/PrefKeys.kt`, `prefs/ZenPrefs.kt`. Tests as above. Two sessions edit `MainViewModel.kt` often: keep the change to the bookmark functions and lock it in `STATE.md`.

## Audit (AGENTS.md "Audit")
Sensitive by `scripts/audit-rules.ps1`: `app/schemas/6.json`; everything under `…/db/` (`ZenDatabase.kt`, `BookmarkDao.kt`); everything under `…/importer/` (all four importer files and `ImportData.kt`); `ui/settings/ImportFirefox*.kt` only if touched; `backup/` only if the allow-list check above forces an edit. **Not** on the list: `model/`, `ui/bookmarks/`, `BrowserViewport.kt`, `MainViewModel.kt`, `MainActivity.kt` (note: `MainActivity.kt` is on the list as permission/restore code, so an edit there counts), `prefs/`. The one private-data rule to review by hand: a private tab must not change the last-folder pref. So: one audited PR for database, migration and importer; split the UI into a second ordinary PR so it needs no audit (Codex and Gemini audit Claude's work; Claude Opus only as fallback).

## Edge cases
- Bookmark whose folder was removed by a restore: shows at top level.
- Rename to an existing name (any case): refused with one line under the field, no helper text elsewhere.
- Moving to the folder it is already in: no-op, no snackbar.
- Two quick star taps: the existing `bookmarkWrites` mutex serialises them.
- Large lists: folder counts come from one grouped query, not one query per folder.
- URL already bookmarked in another folder when importing: skipped as duplicate.

## Gemini review
Not run by this part. The lead runs it once on the assembled page.
