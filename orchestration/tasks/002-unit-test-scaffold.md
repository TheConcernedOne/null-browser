# Task: Unit-test scaffold and first Room DAO test (roadmap 0.3)

> Status: APPROVED 2026-12-12 by the user, including the four testImplementation libraries listed under Constraints.

## Goal
The project has zero tests. `app/src/test` and `app/src/androidTest` don't exist (scouted 2026-12-12). The MVP quality gate (`orchestration/MVP.md`, "Technical decisions") needs `:app:testGeckoviewDebugUnitTest` green on every task. Phase 2 (workspaces, Room migrations) will lean on DAO tests. Add a minimal JVM unit-test setup and one real test of `TabDao` workspace filtering against an in-memory Room database.

## Context
- Relevant files:
  - `app/build.gradle.kts`:
    - `:205-211` is the existing test deps; `junit:junit:4.13.2` is already present at `:206`.
    - `:99-103` holds the version vals (`room`, `kotlinx_coroutines`).
    - The `android {}` block is where `testOptions` goes.
  - `gradle.properties:47` (`roomVersion=2.7.2`) and `:51` (`coroutinesVersion=1.9.0`).
  - `app/src/main/java/app/zen/browser/db/TabDao.kt:39-40`: `getTabsByWorkspace(workspaceId): Flow<List<Tab>>`, ordered by `sortOrder ASC, lastAccessed DESC`. Also `:18-19` (`insertTab`) and `:33-34` (`deleteTabsByWorkspace`).
  - `app/src/main/java/app/zen/browser/db/ZenDatabase.kt` (the `@Database` class) and `app/src/main/java/app/zen/browser/model/Tab.kt` (the `Tab` entity).
- Known facts:
  - The build is green on KAPT. KAPT and assemble passed on 2026-12-12; see BUG-001 in `orchestration/BUGLOG.md`.
  - The manifest application is a Hilt app (`ZenBrowserApp.kt`) that sets up GeckoRuntime. Robolectric must not boot it: use `@Config(application = android.app.Application::class)`, or an equivalent setup that avoids Hilt/Gecko initialization.
  - `verify-build.ps1` judges pass/fail by Gradle's BUILD line, because `gradlew.bat` always exits 1 (BUG-002).
- Do NOT read: the root `*.txt`/`*.log` dumps, `app/build/`, `KaptRescue/`, `compiler-plugins/`.

## Constraints
- Sandbox: workspace-write. Files you may change or create:
  - `app/build.gradle.kts` (test dependencies and `testOptions` only)
  - new files under `app/src/test/java/app/zen/browser/**`
- Approved dependency additions, as `testImplementation` only:
  - `org.jetbrains.kotlinx:kotlinx-coroutines-test:$kotlinx_coroutines`
  - `androidx.room:room-testing:$room`
  - `androidx.test:core` (a current 1.6.x release)
  - `org.robolectric:robolectric` (a current 4.x release that works with AGP 8.7.2 / JDK 21 / compileSdk 36; pin the Robolectric SDK with `@Config(sdk = [...])` if needed)

  Nothing else. No version changes to existing dependencies or plugins.
- You may set `testOptions { unitTests.isIncludeAndroidResources = true }` if Robolectric needs it.
- Do not change any `app/src/main` code. If a DAO bug turns up, record it in findings and leave it unfixed.
- Don't commit. Follow AGENTS.md. Search BUGLOG.md before fixing any failure, and append an entry if something needed 3 or more attempts.

## Acceptance criteria
- [ ] `app/src/test/java/app/zen/browser/db/TabDaoTest.kt` exists. It uses `Room.inMemoryDatabaseBuilder(..., ZenDatabase::class.java)` with `allowMainThreadQueries()`, opens the database in `@Before` and closes it in `@After`, and has at least these tests:
  - (a) Insert tabs in workspaces A and B. `getTabsByWorkspace("A").first()` returns only A's tabs, in `sortOrder` order.
  - (b) `deleteTabsByWorkspace("A")` removes A's tabs and leaves B's.
- [ ] Tests use `runTest` from kotlinx-coroutines-test. No `Thread.sleep`.
- [ ] `.\orchestration\bin\verify-build.ps1 -Tasks ':app:testGeckoviewDebugUnitTest'` gives BUILD SUCCESSFUL. Quote the summary and the test count from `app/build/test-results/testGeckoviewDebugUnitTest/*.xml`, or from the log.
- [ ] `.\orchestration\bin\verify-build.ps1` (`:app:assembleGeckoviewDebug`) still gives BUILD SUCCESSFUL. Quote it.
- [ ] `files_changed` lists only `app/build.gradle.kts` and the new test files.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`.
