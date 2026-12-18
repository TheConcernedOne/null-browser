# Task: Import from Firefox (passwords CSV, bookmarks HTML/JSON, history + bookmarks from places.sqlite)

## Goal
The user is moving from Firefox to Zen and starts empty. Add Settings > "Import from Firefox" that imports the files Firefox can produce, picked with the system file picker (Storage Access Framework, no storage permission):
1. **Saved passwords** from Firefox's logins CSV export (Firefox for Android: Settings > Passwords > ⋮ > Export; desktop: about:logins > ⋯ > Export).
2. **Bookmarks** from Firefox desktop's "Export Bookmarks to HTML" (Netscape bookmark file) and "Backup…" JSON (`.json` / `.jsonlz4` is out of scope; plain `.json` only).
3. **History and bookmarks** from a copied Firefox profile `places.sqlite` (desktop profile folder).

## Context
- Passwords: `app/src/main/java/app/zen/browser/passwords/LoginRepository.kt`, `PasswordCipher.kt`, `LoginOrigins.kt`; `db/LoginDao.kt`; model `model/SavedLogin.kt`; Gecko storage `gecko/LoginStorage.kt` (`LoginInput`). Imported passwords MUST go through the same encryption path as saved ones.
- Bookmarks: `model/Bookmark.kt` (flat: `url` primary key, `title`, `createdAt`; no folders), `db/BookmarkDao.kt`.
- History: `model/HistoryEntry.kt`, `db/HistoryDao.kt` (`insertVisit`, `recordVisit`, `incrementVisit`), rules for what is recordable in `gecko/HistoryRules.kt`.
- Settings UI: `ui/settings/SettingsActivity.kt`, `SettingsViewModel.kt`, `ui/settings/PasswordSettings.kt` (style). Hilt: `di/AppModule.kt`.
- Firefox CSV header (both platforms): `"url","username","password","httpRealm","formActionOrigin","guid","timeCreated","timeLastUsed","timePasswordChanged"` — RFC 4180 quoting (quotes doubled, fields may contain commas/newlines); times are ms epoch. Rows may have empty `httpRealm` or `formActionOrigin`.
- `places.sqlite`: tables `moz_places(id, url, title, visit_count, last_visit_date µs epoch, hidden)`, `moz_bookmarks(id, type 1=bookmark/2=folder/3=separator, fk → moz_places.id, parent, title, dateAdded µs)`. Open a copy (copy the picked document to `cacheDir` first, open read-only with framework `SQLiteDatabase`, delete the copy afterwards; if `places.sqlite-wal` is not included the copy may be slightly stale — fine).
- Bookmarks HTML: `<DT><A HREF="..." ADD_DATE="seconds" ...>Title</A>`, nested `<DL>` folders; JSON backup: nested `children`, leaves with `type: "text/x-moz-place"`, `uri`, `title`, `dateAdded` (µs).
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design
1. A pure-Kotlin `importer/` package (no Android types in parsers so they unit-test on the JVM): `FirefoxLoginsCsv` parser, `NetscapeBookmarksHtml` parser (regex/state machine is fine; decode HTML entities), `FirefoxBookmarksJson` parser (kotlinx-serialization JSON element or `org.json` — whichever is already used in the project), and a `PlacesSqlite` reader (Android `SQLiteDatabase`, kept thin).
2. Import rules:
   - Only `http`/`https` URLs (skip `place:`, `javascript:`, `about:`, `file:`, `moz-extension:` etc.). Folders are flattened; keep the bookmark title (fallback: URL).
   - Bookmarks: skip URLs already bookmarked (don't overwrite titles); `createdAt` from the source date.
   - History: one row per URL with `visitCount` and `lastVisitedAt` from `moz_places` (`hidden = 0`, `visit_count > 0`); merge with existing rows (keep the newer `lastVisitedAt`, add counts); respect `HistoryRules`. Cap at the 10 000 most recent to keep it fast.
   - Passwords: origin normalised the same way `LoginOrigins` does; a login with the same origin + username + httpRealm/formActionOrigin as an existing one is skipped (count as duplicate), never overwritten. Keep Firefox's times.
   - Everything in one Room transaction per import type; runs off the main thread.
3. UI: Settings > General (or its own row near Passwords) "Import from Firefox" screen with three cards: "Passwords (CSV)", "Bookmarks (HTML or JSON)", "History and bookmarks (places.sqlite)", each with one short line on where Firefox exports it, and a Choose file button (`ACTION_OPEN_DOCUMENT`, MIME `text/*`/`text/csv`/`text/html`/`application/json`/`*/*` for sqlite). While importing: progress indicator; afterwards a result line, e.g. "Imported 42 passwords · 3 duplicates skipped · 1 invalid row". Errors (wrong file type, unreadable) show a friendly message, never crash. After a password import, show a note: "Delete the CSV file now: it holds your passwords in plain text."
4. Passwords import screen/flow is FLAG_SECURE and never logs row contents.

## Out of scope
Firefox Sync, `.jsonlz4` backups, Chrome import, open tabs, bookmark folders in Zen, form/address/card data.

## Constraints
- Sandbox: workspace-write. Files you may change: `app/src/main/java/app/zen/browser/**`, `app/src/main/res/**`, `app/src/main/AndroidManifest.xml` (only if a new activity is needed), `app/src/test/**`. New files allowed (MPL header).
- No dependency/version/plugin changes. No Room schema change (current version 4).
- Do NOT run Gradle; the orchestrator builds and resumes you with failures. Do not commit.

## Acceptance criteria
- [ ] A Firefox logins CSV imports with encrypted passwords; the logins appear in Settings > Passwords and fill on their sites; re-importing the same file adds 0 and reports duplicates.
- [ ] A Firefox bookmarks HTML and JSON export import flat http(s) bookmarks with titles; existing bookmarks are not duplicated or renamed.
- [ ] A `places.sqlite` imports history (newest first in History, counts merged) and bookmarks.
- [ ] Bad files (an image, an empty file, a CSV with other headers) give a clear error and import nothing.
- [ ] JVM unit tests for the CSV parser (quotes, commas, newlines in fields, missing optional columns), HTML parser (nested folders, entities), JSON parser, URL filter and duplicate rules; Robolectric test for the places.sqlite reader if the project already has Robolectric (it does: see `app/build.gradle.kts`). `:app:testGeckoviewDebugUnitTest` and `:app:assembleGeckoviewDebug` green when the orchestrator runs them.

## Output
Answer in the provided JSON schema. Evidence for format assumptions in `findings[].evidence`. Every modified file in `files_changed`.
