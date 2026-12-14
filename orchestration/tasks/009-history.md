# Task: History capture and History screen (MVP 3.3 + 3.4, F5)

## Goal
Record the pages the user visits in normal (non-private) tabs into Room, and add a History screen listing them newest first, with search, open and delete. This is MVP Phase 3 tasks 3.3 and 3.4 (feature F5 in `orchestration/MVP.md`). The database is still at version 1 and uses `fallbackToDestructiveMigration()`, so the new table MUST come with a real 1→2 migration: an upgrade must keep the user's tabs and groups.

## Context
- Room DB: `app/src/main/java/app/zen/browser/db/ZenDatabase.kt` (version 1, `exportSchema = true`, an empty placeholder `MIGRATION_1_2` already registered at :57; schema JSON in `app/schemas/app.zen.browser.db.ZenDatabase/1.json`; `room.schemaLocation` set at `app/build.gradle.kts:204`). DAOs live in `db/TabDao.kt`; entities in `model/Tab.kt`. Hilt provides the DB in `di/AppModule.kt:24`.
- Session: `gecko/ZenGeckoSession.kt`. Constructor at :41 has `isIncognito` (→ `usePrivateMode`, :54). Delegates are set at :92 (progress), :123 (navigation, `onLocationChange` :124), :186 (content, `onTitleChange` :187). `NavigationListener` interface at :380. Sessions are created only in `ui/main/MainViewModel.kt:446`.
- Overflow menu: `ui/main/ZenChrome.kt:398` `ToolbarMenu` (items New tab, Reload/Stop, Share, …). Actions come from a `ToolbarActions` holder wired in `ui/main/MainActivity.kt`.
- Other screens are separate Compose activities (e.g. `ui/settings/SettingsActivity.kt`, registered in `AndroidManifest.xml:73`); `MainActivity.openSettings` at :164 shows how they are launched. Theme: `ui/theme/ZenTheme.kt`.
- New-tab page URL constant: `NEW_TAB_URL` (used in `MainViewModel.kt`). Error pages: `gecko/ErrorPage.kt`.
- Test pattern: `app/src/test/java/app/zen/browser/db/TabDaoTest.kt` (Robolectric, in-memory Room). `androidx.room:room-testing` is already a test dependency (`app/build.gradle.kts:182`).
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## What to build
1. **Entity + DAO** (`model/HistoryEntry.kt`, `db/HistoryDao.kt`): one row per URL. Columns: `url` (primary key), `title` (nullable), `lastVisitedAt` (epoch millis, Long), `visitCount` (Int). Index on `lastVisitedAt`. DAO: record a visit (upsert: insert, or on an existing url bump `visitCount` and set `lastVisitedAt`; keep the existing title), update the title for a url, observe all newest first as `Flow<List<HistoryEntry>>`, search (url or title contains the query, case-insensitive, newest first) as a Flow, delete one by url. Add `historyDao()` to `ZenDatabase` and a Hilt provider in `AppModule`.
2. **Migration**: bump the DB to version 2. Replace the empty `MIGRATION_1_2` with SQL that creates exactly the table and index Room generates for the entity (match the exported 2.json). Keep `fallbackToDestructiveMigration()` as is.
3. **Capture**: implement `GeckoSession.HistoryDelegate` in `ZenGeckoSession`, set ONLY when `isIncognito` is false. In `onVisited(session, url, lastVisitedURL, flags)` record the visit when a pure function `shouldRecordVisit(url: String, flags: Int): Boolean` (put it in a new `gecko/HistoryRules.kt`, internal) says so:
   - only top-level visits (`VISIT_TOP_LEVEL` set),
   - not redirect sources (`VISIT_REDIRECT_SOURCE`, `VISIT_REDIRECT_SOURCE_PERMANENT`) and not `VISIT_UNRECOVERABLE_ERROR`,
   - only `http://` and `https://` URLs (so not `about:`, `data:`, `blob:`, `moz-extension:`, `resource:`, the new-tab page or Zen error pages).
   The GeckoResult of `onVisited` completes with `true` when recorded, `false` otherwise; `getVisited` may return `null`. When the content delegate reports a title for the current URL and that URL is recordable, update its title (non-private sessions only). The session must not touch Room directly: pass a small sink interface (e.g. `HistoryRecorder { fun onVisit(url: String); fun onTitle(url: String, title: String) }`, nullable constructor parameter, default `null`) that `MainViewModel` supplies, writing through the DAO off the main thread (`viewModelScope` + `Dispatchers.IO`).
4. **History screen**: new `ui/history/HistoryActivity.kt` (+ a small ViewModel, Hilt), registered in the manifest, styled with `ZenTheme` like Settings. Top bar with Back and title "History"; a search field; list newest first, grouped under headers "Today", "Yesterday", "Last 7 days", "Older" (compute the bucket in a pure, unit-tested function, e.g. `historyBucket(visitedAt: Long, now: Long, zone: ZoneId)`); each row shows title (fallback: host) and the URL/host, plus a delete (X) icon button with contentDescription "Delete". An empty state ("No history yet" / "No matches"). Tapping a row closes the screen and loads the URL in the current tab in MainActivity (return it as an activity result, or an intent extra that MainActivity handles; use `MainViewModel.loadUrl`).
5. **Entry point**: a "History" item in `ToolbarMenu` (icon `Icons.Default.History` or the outlined variant), always shown, placed directly after "New tab".

## Constraints
- Sandbox: workspace-write. Files you may change/create (under `app/src/main/java/app/zen/browser/` unless shown otherwise): `db/ZenDatabase.kt`, new `db/HistoryDao.kt`, new `model/HistoryEntry.kt`, `di/AppModule.kt`, `gecko/ZenGeckoSession.kt`, new `gecko/HistoryRules.kt`, `ui/main/MainViewModel.kt`, `ui/main/MainActivity.kt`, `ui/main/ZenChrome.kt`, new files under `ui/history/`, `app/src/main/AndroidManifest.xml`, new tests under `app/src/test/java/app/zen/browser/`, and `app/build.gradle.kts` ONLY to add the schemas folder as test assets (`sourceSets { getByName("test") { assets.srcDirs(files("$projectDir/schemas")) } }`) for the migration test.
- Do not write `app/schemas/.../2.json` by hand; the orchestrator's build exports it.
- No dependency/plugin/version changes. Follow AGENTS.md. Keep existing behaviour of tabs, groups, downloads and the PDF fix unchanged.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).

## Acceptance criteria
- [ ] DB version 2 with a migration from 1 that keeps existing `tabs`/`tab_folders` rows and creates `history`; a Robolectric `MigrationTestHelper` test (`db/HistoryMigrationTest.kt`) creates a v1 DB with one tab, migrates to 2 with `MIGRATION_1_2` (make it accessible to the test, e.g. `internal`), validates, and asserts the tab is still there and the history table accepts a row.
- [ ] `HistoryDaoTest` (Robolectric, in-memory): repeat visits of one URL give one row with `visitCount` 2 and the newer `lastVisitedAt`; title update; newest-first ordering; search matches title and URL case-insensitively; delete removes one row.
- [ ] `HistoryRulesTest`: `shouldRecordVisit` covers top-level http/https (true), non-top-level, redirect source, permanent redirect source, unrecoverable error, `about:`, `data:`, `moz-extension:` (false). `historyBucket` covers today, yesterday, 3 days ago, 30 days ago, and a visit just before midnight.
- [ ] Private sessions (`isIncognito = true`) never get a HistoryDelegate and never call the recorder (state where this is enforced).
- [ ] "History" is in the toolbar menu after "New tab"; the History screen lists, searches, deletes, and tapping a row loads it in the current tab.
- [ ] Existing unit tests unchanged and still expected to pass (orchestrator runs `:app:testGeckoviewDebugUnitTest`, baseline 98 tests).

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`. Note in `open_questions` anything you had to guess (e.g. GeckoView 162 HistoryDelegate signatures).
