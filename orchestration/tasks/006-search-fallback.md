# Task: Address-bar search fallback and search-engine setting (roadmap 1.1, F1)

> Status: DONE 2026-12-12.
> - Codex run `20261212-173115-search-fallback` (thread `01a26997-af00-7de3-bb9d-074546789e78`, 279 s, status done) changed only the six allowed files.
> - The orchestrator reviewed `git diff`; the resolver edge cases were checked by hand.
> - Verified: assemble and unit tests BUILD SUCCESSFUL (`build-20261212-173623.log:86`), AddressInputTest 12/12 and TabDaoTest 2/2, no new warnings.
> - Phone checks 1–5 passed (user), on the 17:46 install with Codex's code only.
> - Committed together with a separate later "UI pass" from another session (user decision); see STATE. Intended for Codex (`-Sandbox workspace-write`), run after the user's Codex quota resets. The orchestrator builds, tests and installs.
> User decision 2026-12-12: a custom engine template must start with `https://` and contain `%s`.

## Goal
Make the address bar act like a normal browser's.
- Input that is a web address loads, including bare domains such as `example.com`.
- Anything else is searched with the engine the user picked: DuckDuckGo (default), Google, Startpage, Brave, or a custom `%s` template.
- Settings gets a working search-engine picker.

This covers the first half of F1 in `orchestration/MVP.md`. System back and the back/forward buttons are 1.2, out of scope here.

## Context
- The address bar is `BrowserToolbar` in `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt:270-303`. Its `onGo` handler (`:293-302`) currently:
  - ignores any input with whitespace, so `zen browser` does nothing;
  - prefixes `https://` when there is no `://`, so `foo` goes to `https://foo`;
  - accepts only http/https with a host.

  It calls `onUrlClick(url)`. The caller (`:176-179`) loads the URL in the current session, or opens a new tab when there is none. `BrowserToolbar` already receives `viewModel: MainViewModel`.
- Preferences are string-keyed through `prefs/PreferencesRepository.kt`: `observe(key, default): LiveData<T>` and `suspend update(key, value)`.
  - The search-engine key already exists: `"zen.general.search_engine"`, default `"duckduckgo"`. It is read in `ui/settings/SettingsViewModel.kt:20` and written by `setSearchEngine` (`:86`), and it is also listed in `prefs/PreferenceKeys.java:18`.
  - Nothing reads it in the main screen. `MainViewModel` (`ui/main/MainViewModel.kt:29-31`) injects `prefsRepository` and observes other keys the same way (`:113`, `:123`).
- Settings has a "Search Engine" row whose `onClick` is empty: `ui/settings/SettingsActivity.kt:207-212`, inside `SettingsList(viewModel)`, called at `:125`.
- Toolchain: Compose BOM 2026.12.00 (material3 1.5.0), `runtime-livedata` is on the classpath, Kotlin 2.4.21, Java 17. Unit tests use JUnit4. Robolectric 4.18.1 is available but isn't needed for the pure logic here. The existing test is `app/src/test/java/app/zen/browser/db/TabDaoTest.kt`.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`, `archive/`, `docs/archive/`.

## Constraints
- Sandbox: workspace-write. Files you may change or create:
  - NEW `app/src/main/java/app/zen/browser/ui/main/AddressInput.kt`
  - NEW `app/src/test/java/app/zen/browser/ui/main/AddressInputTest.kt`
  - `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt` (only the `onGo` handler in `BrowserToolbar` and whatever state it reads)
  - `app/src/main/java/app/zen/browser/ui/main/MainViewModel.kt` (expose the two prefs)
  - `app/src/main/java/app/zen/browser/ui/settings/SettingsActivity.kt` (the picker dialog)
  - `app/src/main/java/app/zen/browser/ui/settings/SettingsViewModel.kt` (custom-template pref)
- **Gradle: do NOT run Gradle or gradlew** (DECISIONS 2026-12-12, BUG-003). The orchestrator builds and returns errors via `-Resume`.
- No dependency, plugin or version changes. No Room or schema changes. Don't touch other screens, other prefs or other `MainActivity` code. Don't fix unrelated warnings.
- Don't commit. Follow AGENTS.md. Search `orchestration/BUGLOG.md` first. Use UTF-8-safe edits (BUG-004).

## Required design
1. **`AddressInput.kt`, pure Kotlin:** no `android.*` imports, so it unit-tests on the JVM. Use `java.net.URLEncoder` for encoding.
   - `enum class SearchEngine(val prefValue: String, val label: String, val template: String)` with these values:

     | Value | prefValue | label | template |
     |---|---|---|---|
     | `DUCKDUCKGO` | `"duckduckgo"` | "DuckDuckGo" | `https://duckduckgo.com/?q=%s` |
     | `GOOGLE` | `"google"` | "Google" | `https://www.google.com/search?q=%s` |
     | `STARTPAGE` | `"startpage"` | "Startpage" | `https://www.startpage.com/do/search?query=%s` |
     | `BRAVE` | `"brave"` | "Brave" | `https://search.brave.com/search?q=%s` |
     | `CUSTOM` | `"custom"` | "Custom" | template `""` |

     Add `companion fun fromPref(value: String?): SearchEngine`. Unknown or null values give `DUCKDUCKGO`.
   - `fun isValidCustomTemplate(t: String): Boolean`: true when the trimmed `t` starts with `https://` (case-insensitive), contains `%s`, and has a non-empty host before the first `/`, `?` or `#` after the scheme.
   - `fun searchUrl(query: String, engine: SearchEngine, customTemplate: String?): String`
     - It uses `customTemplate` when `engine == CUSTOM` and the template is valid; otherwise it falls back to DuckDuckGo.
     - It replaces every `%s` with `URLEncoder.encode(query, "UTF-8")`.
   - `fun resolveAddressInput(raw: String, engine: SearchEngine, customTemplate: String?): String?`. Rules, in order:
     1. Trim. Blank input gives `null` (do nothing).
     2. If it contains whitespace, search.
     3. If it starts with `http://` or `https://` (case-insensitive) and the part after the scheme has a non-empty host, return it unchanged. With an empty host (e.g. `https://`), search.
     4. If it contains `://` with any other scheme, search. The app is http/https only.
     5. Take the host candidate: the text up to the first `/`, `?` or `#`, minus a trailing `:<digits>` port. It counts as an address when:
        - it is `localhost` (case-insensitive); or
        - it is a dotted IPv4 address (4 parts, each 0–255); or
        - it contains a dot, every dot-separated label is non-empty, matches `[A-Za-z0-9-]+` and neither starts nor ends with `-`, and the last label is at least 2 ASCII letters.

        For an address, return `"https://" + input`.
     6. Otherwise, search.

     Internationalized domain names typed in Unicode are searched. Note this as a known limitation; don't handle it.
2. **`MainViewModel`:** expose `val searchEngine: LiveData<String>` (key `"zen.general.search_engine"`, default `"duckduckgo"`) and `val searchCustomTemplate: LiveData<String>` (key `"zen.general.search_custom_template"`, default `""`). Use `prefsRepository.observe`, as the existing code does.
3. **`BrowserToolbar` `onGo`:**
   - Observe both prefs with `observeAsState`.
   - Call `resolveAddressInput(address, SearchEngine.fromPref(engine), template)`. When it isn't null, hide the keyboard and call `onUrlClick(result)`.
   - Keep the rest of the toolbar unchanged. Change the placeholder to "Search or enter address".
4. **`SettingsViewModel`:** add `val searchCustomTemplate: LiveData<String>` (same key and default) and `fun setSearchCustomTemplate(value: String)`, following the `setSearchEngine` pattern at `:86`.
5. **Settings picker (`SettingsActivity.kt:207-212`):**
   - The row's subtitle shows the current engine's label. For Custom, show "Custom".
   - Tapping the row opens a material3 `AlertDialog` with one radio row for each `SearchEngine`.
   - When Custom is selected, show a single-line `OutlinedTextField` for the template, pre-filled with the saved one, with the hint `https://example.com/search?q=%s`.
   - **Save:** for Custom with an invalid template, show the error text "Must start with https:// and contain %s", keep the dialog open and save nothing. Otherwise call `setSearchEngine(engine.prefValue)`, call `setSearchCustomTemplate` too when Custom was chosen, and close the dialog.
   - **Cancel** closes the dialog without saving.
   - Don't use the deprecated `ListItem(headlineContent = …)` overload in new code.
6. **`AddressInputTest.kt`, JUnit4, no Robolectric.** It covers at least:
   - `example.com` → `https://example.com`
   - `Example.COM/path?q=1` → `https://Example.COM/path?q=1`
   - `https://example.com` and `http://example.com/x` → unchanged
   - `localhost:8080` → `https://localhost:8080`
   - `192.168.1.1` → `https://192.168.1.1`
   - `zen browser` → `https://duckduckgo.com/?q=zen+browser`
   - `kotlin` → DuckDuckGo search
   - `a.b` → search (last label shorter than 2 letters)
   - `999.1.1.1` → search
   - `file:///etc/hosts` and `javascript:alert(1)` → search
   - `   ` → `null`
   - `c++ & go` encodes as `c%2B%2B+%26+go`
   - Google, Startpage and Brave templates are used when selected
   - a valid custom template is used, an invalid one falls back to DuckDuckGo, and `isValidCustomTemplate` returns false for `http://x?q=%s`, `https://x?q=` and `https://?q=%s`
   - `fromPref("nope")` → `DUCKDUCKGO`

## Acceptance criteria
Checked by Codex:
- [ ] `git grep -n '^import android' -- app/src/main/java/app/zen/browser/ui/main/AddressInput.kt` returns nothing.
- [ ] `git grep -n 'zen.general.search_custom_template' -- app/src/main` matches in MainViewModel and SettingsViewModel.
- [ ] `files_changed` lists only files from the allowed list.

Checked by the orchestrator (Codex: don't attempt these):
- [ ] `.\orchestration\bin\verify-build.ps1` gives BUILD SUCCESSFUL, with no new `w:` warnings in the touched files.
- [ ] `.\orchestration\bin\verify-build.ps1 -Tasks ':app:testGeckoviewDebugUnitTest'` gives BUILD SUCCESSFUL: AddressInputTest all passing, TabDaoTest 2/2.
- [ ] `git diff` review: only the allowed files changed; `MainActivity.kt` changes are confined to `BrowserToolbar`.
- [ ] On the phone, installed via `adb install -r`:
  - smoke step 2 (`https://example.com` loads) and step 3 (`zen browser` shows DuckDuckGo results)
  - `example.com` typed bare loads
  - after switching to Google in Settings, `kotlin` shows Google results
  - an invalid custom template shows the error and isn't saved

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`. In `recommendations`, list anything you expect the first build to trip on.
