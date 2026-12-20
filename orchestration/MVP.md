# Null Browser: MVP (v0.1)

_Settled 2026-12-12 in an interview with the user. Decisions are logged in `DECISIONS.md`. Roadmap progress is tracked in `STATE.md`._

## Goal
A **personal daily-driver** Gecko browser for Android: a solid basic browser plus **one** signature Zen feature, **Workspaces with containers**. Done means the user browses with it every day on their phone without switching back to another browser.

## Audience
- The user is the first and only user. Distribution is a sideloaded debug/release APK.
- No Play Store, F-Droid or public release in v0.1. Zen's FAQ says there are no official mobile plans, so going public later would also need a rename (see Risks).
- Device: one modern phone on Android 13+. `minSdk` stays 26, GeckoView's floor.
- Time budget: under 5 h/week, no deadline. Every task leaves a working APK.

## Starting point (scouted 2026-12-12)
- **Works:** URL loading (http/https only), multiple persisted tabs, one GeckoSession per tab.
- **Partly built:**
  - The vertical sidebar, which overlays the page.
  - Compact mode.
  - Glance, which is only a screenshot.
  - Workspaces: Room tables and ViewModel methods exist, but there is no UI.
  - Privacy: strict ETP is hard-coded.
  - Downloads: the service exists, but no Gecko listener is wired.
- **Stubbed:** split view, mods, boosts, space routing, live folders, extensions (browse-only), theming.
- **Absent:** sync, search fallback, system back, tests. About 40 prefs are written; 3 are read.
- **Build:** BUG-001 (Room KAPT metadata) is unconfirmed under the current pins. AGP 8.7.2 / compileSdk 36 runs with the AAR checks disabled, while GeckoView 161 wants 37.

## In scope: features and acceptance criteria

| # | Feature | Acceptance criteria (all must hold on the user's phone) |
|---|---|---|
| F1 | **Search + navigation** | Non-URL input searches with the selected engine (DuckDuckGo default; list: DDG, Google, Startpage, Brave, plus a custom `%s` template). Bare domains (`example.com`) load as URLs. System back closes open sheets/menus/sidebar → goes back in page history → leaves the app (order settled with the user, 2026-12-12). Back/forward buttons are always visible. |
| F2 | **Downloads** | Tapping a download link asks first, then saves the file through `DownloadService` to Downloads (streamed from Gecko, not re-fetched). A notification appears on completion, and the file opens from it. |
| F3 | **Workspaces** | A default workspace exists on first run, and existing tabs are migrated into it. The user can create, rename and delete workspaces (name plus emoji/color). Switching shows only that workspace's tabs. The active workspace and its tabs survive killing the app. A tab can be moved to another workspace from its long-press menu. |
| F4 | **Containers** (DROPPED for v0.1, user 2026-12-14) | Each workspace has its own Gecko `contextId`. Logging into a site in workspace A leaves it logged out in workspace B. Moving a tab reloads it in the target container. |
| F5 | **History** | Visits in normal tabs are recorded via `HistoryDelegate` into Room. A history screen lists them newest first, with search, open and delete-entry. Private tabs record nothing. |
| F6 | **Private tabs + clear data** | A private tab can be opened, is visibly marked, and is never persisted (gone after the app is killed). A clear-data screen clears cookies, cache and history, globally or per workspace, via `StorageController`. |
| F7 | **Honest UI** | Unfinished entry points and dead prefs are hidden unless a dev flag (BuildConfig field) is on. |
| F8 | **Theme** | Material 3 with working light/dark (system or pref) and dynamic color on Android 12+. |

**Non-functional:**
- Cold start to a usable address bar in ≤2 s.
- 30 tabs across workspaces without OOM, by suspending inactive GeckoSessions.
- No visible jank in tab or workspace switching (informal check).

## Out of scope for v0.1
- **Planned for v0.2:** bookmarks.
- **Not planned:** split view, glance link preview, compact-mode polish, mods, boosts, space routing, live folders, extension install, Firefox Sync, desktop profile import, foldable layouts (a tablet tab strip was added 2026-12-14 at the user's request), CI and a git remote, public release, instrumented UI tests.
- The code for these stays in the repo but is hidden (F7).

## Technical decisions
- **Engine:** GeckoView, release channel. Stay on 161 through Phase 0a, move to the latest release in Phase 0b, then bump roughly monthly.
- **Annotation processing:** move Room and Hilt from KAPT to **KSP**. The DataBinding blocker from the KSP2 report is gone, since DataBinding is disabled at `app/build.gradle.kts:29`.
- **Toolchain:** go green first on AGP 8.7.2 / compileSdk 36. Then upgrade to AGP 9.x, Gradle 9.x, a matching Kotlin/KSP pair and compileSdk/targetSdk 37, and re-enable `check*AarMetadata`.
- **Version/plugin changes** are approved only for those Phase 0 steps. Any other change still needs approval (AGENTS.md rule 3).
- **Stack kept:** Compose, Hilt, Room, DataStore. Room schema changes use real migrations; `fallbackToDestructiveMigration` is not used. This is an engineering default; the user set no extra off-limits rules.
- **Design:** Material 3 plus dynamic color. Zen flavour comes from workspace colors and emoji, not a copy of Zen desktop's look.
- **Quality gate:**
  - Per task: `verify-build.ps1` (assemble) and `-Tasks ':app:testGeckoviewDebugUnitTest'` are green, and new ViewModel/DAO logic has unit tests.
  - Per phase: the manual smoke checklist, run on the phone.
- **Git:** after reviewing and verifying each task, the orchestrator makes one local commit. Codex never commits.

## Smoke checklist (≤10 steps; grows per phase)
1. Install the APK, cold start, and see the address bar in ≤2 s. (P0)
2. Load `https://example.com`. (P0)
3. Search `zen browser` and see DuckDuckGo results. (P1)
4. System back returns to the previous page. (P1)
5. Download a PDF, then open it from the notification. (P1)
6. Create a tab group, add two tabs, collapse and reopen it. (P2)
7. Close a tab with a swipe, then Undo; the tab and its page come back. (P2)
8. Open a private tab, kill the app, reopen, and confirm it is gone. (P3)
9. History shows the pages visited in steps 2–7 but not step 8. (P3)
10. Settings > Browsing data: delete cookies and site data, then confirm a site that had set cookies is logged out; tabs and history unchanged. (P3)

_Steps 6, 7 and 10 replaced 2026-12-15 (user): workspaces and containers are not in v0.1._

## Open risks
- **AGP 9 built-in Kotlin:** AGP 9 changes how the Kotlin Android plugin is applied. The Phase 0b upgrade may touch every build file, so it is kept as its own step.
- **KSP/Kotlin pairing:** KSP must match Kotlin 2.1.21 exactly. Hilt 2.55 / Room 2.7.2 KSP support is assumed from the scouting, not verified.
- **APK size:** the debug APK is 563 MB, probably because it bundles every GeckoView ABI (inference). An `abiFilters "arm64-v8a"` setting for the user's phone would cut it sharply; that is a small task to slot into Phase 1.
- **GeckoView churn:** monthly releases can raise compileSdk or AGP requirements again.
- **(Moot: F4 dropped for v0.1.) Containers vs existing tabs:** tabs persisted before F4 have no contextId. The migration must assign them to the default workspace's container.
- **Memory:** many live GeckoSessions risk OOM. Task 4.1 (session suspension) addresses it.
- **Trademark:** the name "Zen" is a problem only if the app ever goes public.
- **Bus factor / time:** at under 5 h/week, a long toolchain fight can stall everything. Each task is sized to fit one sitting.

## Roadmap
Each task is one Codex implementation brief unless marked **[Claude]**. A phase is done when all its tasks are verified and committed and its smoke steps pass.

### Phase 0a: green build
- **0.1 [Claude] DONE 2026-12-12.** KAPT and `assembleGeckoviewDebug` are already green on Room 2.7.2 / Hilt 2.55, so BUG-001 was stale. Fixed the wrapper (BUG-002). The Phase 0a "green build" goal is met; 0.2 becomes tech debt rather than a blocker.
- **0.2 FOLDED into 0.5** (user decision, 2026-12-12). The KSP migration rides along with the AGP 9 upgrade; `tasks/001-ksp-migration.md` is kept as input for that brief.
- **0.3 DONE 2026-12-12 (`tasks/002-unit-test-scaffold.md`)** Add a unit-test scaffold (JUnit4, kotlinx-coroutines-test; Robolectric/Room-testing only if needed) and one sample DAO or ViewModel test. `testGeckoviewDebugUnitTest` must be green.
- **0.4 [Claude] DONE 2026-12-12.** Repo hygiene. The user approves the exact list first.
  - Delete the untracked dumps, `temp_jar/`, `org/`, `classes.jar` and the Gradle zip.
  - Move the reports to `docs/archive/kapt-investigation/`.
  - Move `KaptRescue/` and `compiler-plugins/` to `archive/`.
  - Delete the user's `.bak`, `.diff` and `_fixed.kt` files. Before that, skim `ImportProfileActivity_fixed.kt` for anything worth keeping.

### Phase 0b: toolchain
- **0.5 DONE 2026-12-12 (`tasks/003-toolchain-agp9-ksp.md`; Kotlin 2.4.21, see BUG-005)** Upgrade the Gradle wrapper to 9.x, AGP to 9.x and Kotlin/KSP to a matching pair, handling AGP 9's built-in Kotlin. Build must stay green.
  - Also migrate Room and Hilt from KAPT to KSP and remove KAPT (reuse `tasks/001-ksp-migration.md`).
  - Regenerate the wrapper scripts, which fixes `gradlew.bat` always exiting 1 (BUG-002).
  - If the combined step proves too big for one brief, split it as 0.5a (KSP on the current toolchain) and 0.5b (AGP/Gradle).
- **0.6 DONE 2026-12-12, smoke steps 1–2 passed (`tasks/004-sdk37-geckoview162.md`, done by Claude; compileSdk 37.2, BUG-006)** Bump Robolectric to 4.18.1 (needed for SDK 37). Set compileSdk/targetSdk to 37, re-enable `check*AarMetadata`, and remove the obsolete suppress flags, Jetifier, `mavenLocal()` and the duplicate or dead repos. Bump GeckoView to 162.0.20261204170453. Build must stay green.
- **0.6b DONE 2026-12-12, smoke passed (`tasks/005-compose-bom-2026-12.md`; also Java 17, user approved)** Compose BOM 2026.12.00. The compileSdk 37.1 requirement is already met by 0.6's 37.2; fix the material3 1.5 compile breaks. Split out of 0.6 (user decision, 2026-12-12).

### Phase 1: basics
- **1.1 DONE 2026-12-12 (`tasks/006-search-fallback.md`, done by Codex; phone checks passed)** Address-bar search fallback and the search-engine pref (F1). Custom templates must be `https://` and contain `%s` (user decision).
- **1.2 DONE 2026-12-12, phone check pending (`tasks/007-back-navigation.md`, done by Codex)** System back via `BackHandler` and always-visible back/forward (F1).
- **1.3 COVERED 2026-12-13 (V1 overhaul)** Instead of a dev flag, the stub entry points (split view, glance, folders, mods, extensions, sync, import) were removed from reach; their code stays in the tree (DECISIONS 2026-12-13) (F7).
- **1.4 DONE 2026-12-13 (V1 overhaul)** Material 3 theme with light/dark/system and dynamic color on Android 12+ (`ui/theme/ZenTheme.kt:246`) (F8).
- **1.5 DONE 2026-12-14 (`tasks/HANDOFF-1.5-downloads.md`, branch `feat/downloads`; phone-checked)** Save Gecko downloads to the Downloads folder with progress and completion notifications; open the file from the notification (F2).

### Phase 2: workspaces → tab groups (re-planned 2026-12-13/14)
- **SUPERSEDED.** The user replaced workspaces with Firefox-style tab groups and the sidebar with a full-screen tab manager (DECISIONS 2026-12-13, 2026-12-14). Done in git batches 1–4: tab manager (grid/list, swipe close + Undo, multi-select, drag reorder), tab groups (9 colours, Edit/Ungroup/Delete, workspaces converted), tablet tab strip.
- **2.5 DROPPED for v0.1 (user, 2026-12-14).** Was:  Containers (F4) were per workspace. Workspaces are gone and Firefox for Android has no containers: decide whether tab groups get their own `contextId` or F4 is dropped.

### Phase 3: privacy and history
- **3.1 DONE 2026-12-14 (`tasks/010-private-tabs.md`, Codex; phone-checked)** Private-tab toggle and indicator; private tabs are never persisted (F6).
- **3.2 DONE 2026-12-15 (`tasks/011-clear-data.md`, Codex; phone-checked)** Clear-data screen, global (per-workspace clearing went with workspaces and containers) (F6).
- **3.3 DONE 2026-12-14 (`tasks/009-history.md`, Codex + Claude; phone-checked)** History capture through `HistoryDelegate` into Room, with a migration (F5).
- **3.4 DONE 2026-12-14 (same brief; phone-checked)** History screen with search, open and delete (F5).

### Phase 4: v0.1 hardening
- **4.1** Suspend inactive GeckoSessions (keep N live) to reach the 30-tab target.
- **4.2 [Claude]** Measure cold start, run the full smoke checklist, and tag `v0.1` locally.
