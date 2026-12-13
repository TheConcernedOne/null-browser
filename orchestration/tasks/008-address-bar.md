# Task: Compact address bar with host display, load progress, reload/stop and an overflow menu

## Goal
The top bar is cluttered and unhelpful (UI audit, 2026-12-12): the address field is a 56dp+ Material `TextField` that shows a raw clipped URL, there is no lock indicator, no load progress, no reload/stop, and the hamburger icon opens Settings. Replace it with a compact pill that shows the site host when idle, the full URL when focused, a progress bar while loading, reload/stop, and a real overflow menu. UI only; no Room schema change.

## Context
- Relevant files: `app/src/main/java/app/zen/browser/ui/main/ZenChrome.kt` (`ZenToolbar`, lines ~188-276; `AddressHint` stays as is), `ui/main/MainActivity.kt` (call site, lines ~215-228), `ui/main/MainViewModel.kt` (`progressListener` at ~298 is an empty stub; `onPageStart`/`onPageStop` at ~275-281 already set `Tab.isLoading`), `gecko/ZenGeckoSession.kt:71-73` (`onProgressChange` forwards 0..100 as a Float to `progressListener.onProgress`), `ui/main/AddressInput.kt` (existing helpers; keep them unchanged).
- Do NOT touch `ZenGeckoSession.kt` (it has the orchestrator's uncommitted edits).
- Current look: Back, animated Forward, "+" New Tab, TextField (24dp pill, search icon, placeholder "Search <engine> or enter address"), hamburger → Settings. The live SEARCH/OPEN hint below the bar stays.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Requirements
1. **New pure helpers** in `ui/main/AddressDisplay.kt` (no Android imports, so they unit-test without Robolectric):
   - `fun displayHost(url: String): String`: for `http`/`https` URLs return the host without a leading `www.` and without port/path/query/fragment/userinfo (`https://www.iana.org/domains/example?x=1` -> `iana.org`; `http://localhost:8080/a` -> `localhost`). For an empty string or `about:blank` return `""`. For any other scheme (`about:`, `file:`, `data:` ...) return the input unchanged. Reuse the private `authority()` idea from `AddressInput.kt`, but do not make those private functions public; duplicate the small logic or add a new internal helper.
   - `fun isSecureUrl(url: String): Boolean`: true only when the scheme is `https` (case-insensitive).
2. **ViewModel**: expose `val loadProgress: LiveData<Map<String, Int>>` (tab id -> 0..100). Update it from the existing `progressListener.onProgress` stub (clamp to 0..100, `Float.toInt()`), set it to 0 in `onPageStart`, and remove the tab's entry in `onPageStop`. Also remove the entry in `closeTab`. Keep the state in memory only (no DB).
3. **`ZenToolbar`** (`ZenChrome.kt`):
   - New parameters: `isLoading: Boolean`, `progress: Int`, `onReload: () -> Unit`, `onStop: () -> Unit`. `onNewTab` stays (it moves into the overflow menu).
   - Layout, left to right: Back, animated Forward (keep both exactly as now), the address pill (`weight(1f)`), then ONE trailing button for the bar: the overflow button (`Icons.Default.MoreVert`, `contentDescription = "Menu"`). Remove the "+" icon button from the row.
   - Address pill: use `BasicTextField` inside a `Surface`/`Row` with `RoundedCornerShape(20.dp)`, height 40dp, `surfaceContainerHighest` background (keep the `surfaceContainerLow` bar). Single line, `ImeAction.Go`, same `KeyboardActions` as today (`resolveAddressInput`, hide keyboard, `onUrlClick`). Text style `bodyLarge`, color `onSurface`, cursor `primary`.
   - Idle (not focused, and the text equals the loaded page URL, or the field is empty): show `displayHost(pageUrl)` instead of the raw text (do this in `decorationBox`; the underlying value stays the full URL). If the host is empty show the placeholder "Search <engine> or enter address". Leading icon: `Icons.Default.Lock` when `isSecureUrl(pageUrl)`, `Icons.Default.Search` for an empty field, and `Icons.Default.Info` (non-secure page) otherwise. Icons 18dp, tint `onSurfaceVariant`; the lock uses `primary`.
   - Focused: show the full URL text, and select all text when the field gains focus (use `TextFieldValue` state; seed it from the same `remember(currentTab?.id, currentTab?.url)` key as today). Show a clear (X) `IconButton` (36dp) while focused and the text is non-empty, which sets the text to "".
   - Not focused: show a 36dp reload button (`Icons.Default.Refresh`, "Reload") that becomes a Stop button (`Icons.Default.Close`, "Stop loading") while `isLoading`. Hidden when there is no page URL.
   - Progress: below the pill row, inside the toolbar Surface, an `AnimatedVisibility(isLoading)` containing `LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().height(2.dp))` with `ZenMotion` fades. Material3 1.5 uses the lambda `progress` overload.
   - Overflow menu: a `DropdownMenu` anchored to the overflow button with exactly two items: "New tab" (`onNewTab`) and "Settings" (existing `startActivity(SettingsActivity)`), each with a leading icon. No other items (no dead entries).
   - Keep `AddressHint`, `classifyAddressInput`, `focused`/`editing`/`lastIntent` behaviour and the `statusBarsPadding()` wrapper working as they do now.
   - All touch targets >= 48dp except the two 36dp inline buttons inside the pill (they sit inside a 40dp pill, which is acceptable here).
4. **Call site** (`MainActivity.kt`, `BrowserScreen`): collect `viewModel.loadProgress.observeAsState(emptyMap())`; pass `isLoading = currentTab?.isLoading == true`, `progress = progressMap[currentTab?.id] ?: 0`, `onReload = { currentSession?.reload() }`, `onStop = { currentSession?.stopLoading() }` (check `ZenGeckoSession` for an existing stop/reload method with a name; if there is no stop method, report it in `open_questions` and use `onStop = {}` rather than editing `ZenGeckoSession.kt`). Change only that call and its imports.

## Constraints
- Sandbox: workspace-write. Files you may change: `ui/main/ZenChrome.kt`, `ui/main/MainActivity.kt` (the `ZenToolbar` call and imports only), `ui/main/MainViewModel.kt`, plus NEW `ui/main/AddressDisplay.kt` and `app/src/test/java/app/zen/browser/ui/main/AddressDisplayTest.kt`.
- No dependency, plugin or version changes. No new Material icons dependency (`material-icons-extended` is already used: `Lock`, `Info`, `MoreVert`, `Refresh`, `Close` are all available, `Info` and `Close` are already imported elsewhere).
- Gradle: do NOT run Gradle (the orchestrator builds and tests).
- No hard-coded colors; use `MaterialTheme.colorScheme`. Hard-coded English strings are acceptable here (strings.xml migration is a later task).

## Acceptance criteria
- [ ] `AddressDisplayTest` covers: `https://www.iana.org/domains/example?x=1` -> `iana.org`; `http://localhost:8080/a` -> `localhost`; `https://user:pw@www.example.com:8443/x` -> `example.com`; `HTTPS://Example.COM` -> `Example.COM` or lowercase (state which you chose and be consistent); empty and `about:blank` -> `""`; `about:config` and `file:///sdcard/a.html` unchanged; `isSecureUrl` for https, http, `HTTPS://x`, `about:blank`.
- [ ] Existing `AddressInputTest`, `BackNavigationTest` and `TabDaoTest` still compile and pass (the orchestrator will run them).
- [ ] `ZenToolbar` has no "+" button in the row; the overflow menu has exactly "New tab" and "Settings".
- [ ] No change to `ZenGeckoSession.kt`, the Room schema, `build.gradle.kts` or any version.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`. Any open point goes in `open_questions`.
