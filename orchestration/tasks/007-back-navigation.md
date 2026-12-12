# Task: System Back and always-visible back/forward (roadmap 1.2, F1)

> Status: DONE 2026-12-12 (Codex), phone check pending.
> - Codex run `20261212-182240-back-navigation` (thread `01a269c6-c0b9-7512-9657-e296f2e89459`, 215 s, status done) changed only the four allowed files.
> - The orchestrator reviewed `git diff`.
> - Verified: `build-20261212-182634.log:80`, BackNavigationTest 16/16, AddressInputTest 15/15, TabDaoTest 2/2; the old ArrowBack/ArrowForward deprecations are gone, no new warnings.
> - Installed via adb at 18:30:09.
> User decision 2026-12-12: system Back closes **overlays first**, then goes back in page history, then leaves the app. MVP F1's wording was updated to match.

## Goal
Make Android's system Back button and gesture behave as in a normal browser, and add back/forward buttons to the main screen. Back then goes:
1. it closes whatever is open on top: the glance preview, the tab context menu, or the expanded sidebar;
2. otherwise it goes back one page in the current tab's history;
3. otherwise it leaves the app (system default).

Back and forward buttons are always reachable whenever the toolbar shows, not only in the bottom bar. MVP F1 says "Back/forward buttons are always visible". Today the bottom bar, the only place with them, shows only with vertical tabs off.

## Context
- `BrowserScreen` in `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt`:
  - `:174-185`: state, including `currentTab`, `currentSession`, `glancePreview` (`:178`) and `tabContextMenu` (`:179`).
  - `:188-191`: `sidebarExpanded`, plus the only `BackHandler` today (`enabled = sidebarVisible && sidebarExpanded`). Keep it working.
  - `:196-205`: `ZenToolbar(...)`.
  - `:236-247`: `BottomToolbar`, shown only when `!sidebarVisible && !isCompactMode`. It has back/forward wired to `currentSession?.goBack()` / `goForward()` (`:240-241`) and its icons are always enabled (`:786-799`).
  - `:314-323`: the glance overlay, dismissed with `viewModel.dismissGlancePreview()`.
  - `:326-339`: the tab context menu overlay, dismissed with `viewModel.dismissTabContextMenu()`.
- `ZenToolbar` in `ui/main/ZenChrome.kt:187-256` is a row of [new tab `:217`] [address field] [settings `:243`], followed by the address hint.
- History state: `model/Tab.kt:23-24` has `canGoBack` / `canGoForward`. GeckoView keeps them current via `ZenGeckoSession.kt:102-110` → `MainViewModel.updateNavigationState` (`:283-284`, `:328-334`). `ZenGeckoSession.goBack()` / `goForward()` are at `:162-163`.
- Compose `BackHandler` rule: among enabled handlers, the one composed last wins. Disabled handlers pass Back on, and with none enabled, the activity finishes (leaves the app).
- Do NOT read: the root `*.txt`/`*.log` dumps, `app/build/`, `archive/`, `docs/archive/`.

## Constraints
- Sandbox: workspace-write. Files you may change or create:
  - NEW `app/src/main/java/app/zen/browser/ui/main/BackNavigation.kt`
  - NEW `app/src/test/java/app/zen/browser/ui/main/BackNavigationTest.kt`
  - `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt`: `BrowserScreen` and `BottomToolbar` only.
  - `app/src/main/java/app/zen/browser/ui/main/ZenChrome.kt`: `ZenToolbar` only.
- **Gradle: do NOT run Gradle or gradlew** (DECISIONS 2026-12-12, BUG-003).
- No dependency or version changes, and no Room or schema changes. Don't change the sidebar, the rail, the hint or the search logic. Don't fix unrelated warnings.
- Don't commit. Follow AGENTS.md. Search BUGLOG.md first. Use UTF-8-safe edits (BUG-004).

## Required design
1. **`BackNavigation.kt`, pure Kotlin with no `android.*` imports:**
   ```kotlin
   enum class BackAction { DISMISS_GLANCE, DISMISS_TAB_MENU, COLLAPSE_SIDEBAR, PAGE_BACK, EXIT }
   fun resolveBackAction(glanceOpen: Boolean, tabMenuOpen: Boolean, sidebarExpanded: Boolean, canGoBack: Boolean): BackAction
   ```
   Priority, highest first: glance → tab menu → sidebar → page back → exit.
2. **`BrowserScreen`:** replace the single sidebar `BackHandler` with one handler.
   - It is `enabled` when `resolveBackAction(...) != EXIT`, computed from `glancePreview != null`, `tabContextMenu != null`, `sidebarVisible && sidebarExpanded` and `currentTab?.canGoBack == true`.
   - It acts on the resolved action:
     - `dismissGlancePreview()`
     - `dismissTabContextMenu()`
     - `sidebarExpanded = false`
     - `currentSession?.goBack()`
   - When the action is `EXIT`, the handler is disabled and the system default leaves the app.
   - Keep the existing `LaunchedEffect(sidebarVisible) { ... }` (`:190`).
3. **`ZenToolbar`:**
   - Add parameters `canGoBack: Boolean`, `canGoForward: Boolean`, `onBack: () -> Unit` and `onForward: () -> Unit`.
   - Put a Back `IconButton` (`Icons.AutoMirrored.Filled.ArrowBack`) before the new-tab button. It is always shown and is `enabled = canGoBack`.
   - Put a Forward `IconButton` (`Icons.AutoMirrored.Filled.ArrowForward`) right after Back. It is shown only while `canGoForward`, inside an `AnimatedVisibility` that uses `ZenMotion.tab()` for enter and `ZenMotion.TabExitMs` for exit, as the hint does. This keeps room for the address field on narrow phones.
   - The content descriptions are "Back" and "Forward".
   - `BrowserScreen` passes `currentTab?.canGoBack == true`, `currentTab?.canGoForward == true`, `{ currentSession?.goBack() }` and `{ currentSession?.goForward() }`.
4. **`BottomToolbar`:** add `canGoBack` / `canGoForward` parameters. The Back and Forward `IconButton`s get `enabled = canGoBack` / `enabled = canGoForward`, and the icons move to their `Icons.AutoMirrored.Filled` versions. The rest is unchanged.
5. **`BackNavigationTest.kt`, JUnit4:** cover each priority level. Each overlay must win over `canGoBack`, and glance must win over the menu and the sidebar. All false gives `EXIT`; only `canGoBack` gives `PAGE_BACK`. Ideally test all 16 combinations against a reference ordering.

## Acceptance criteria
Checked by Codex:
- [ ] `git grep -n '^import android' -- app/src/main/java/app/zen/browser/ui/main/BackNavigation.kt` returns nothing.
- [ ] `git grep -c 'BackHandler' -- app/src/main/java/app/zen/browser/ui/main/MainActivity.kt` gives `1`.
- [ ] `files_changed` lists only allowed files.

Checked by the orchestrator:
- [ ] Assemble gives BUILD SUCCESSFUL, with no new `w:` warnings in the touched files; the two old `Icons.Filled.ArrowBack/ArrowForward` deprecations at `MainActivity.kt:788,795` are gone.
- [ ] Unit tests give BUILD SUCCESSFUL: BackNavigationTest passes, AddressInputTest 15/15, TabDaoTest 2/2.
- [ ] `git diff` review: only the allowed files and functions changed.
- [ ] On the phone (smoke step 4 plus the rest):
  - load `example.com`, then follow its link; system Back returns to example.com;
  - the toolbar Back is enabled on the second page, and Forward appears after going back and works;
  - with the sidebar expanded, Back collapses it and doesn't navigate;
  - with glance open, Back closes glance;
  - on a fresh tab with no history, Back leaves the app.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`. In `recommendations`, list anything you expect the first build to trip on.
