# Task: WebExtension support with one-tap uBlock Origin install

## Goal
Zen has no extension support, so there is no ad blocking. Add a small extension manager on top of GeckoView's `WebExtensionController` so the user can install uBlock Origin from Settings, turn it on/off, allow it in private tabs, open its dashboard, and remove it. Extensions must survive app restarts (Gecko persists them itself) and work in the release (R8) build.

## Context
- Runtime: created lazily in `app/src/main/java/app/zen/browser/ZenBrowserApp.kt:46` (`geckoRuntime`). `runtime.webExtensionController` is the API.
- GeckoView version: 162 (`gradle.properties` / `app/build.gradle.kts`). Verify every API signature against the GeckoView 162 AAR or its sources jar in the Gradle cache (search the Gradle user home for `geckoview*162*`); do not rely on memory. Notably: `WebExtensionController.install(uri, installMethod?)`, `list()`, `enable/disable(ext, EnableSource.USER)`, `uninstall(ext)`, `setAllowedInPrivateBrowsing(ext, bool)`, `update(ext)`, and the `PromptDelegate` install callback (in recent GeckoView it is `onInstallPromptRequest(extension, permissions, origins)` returning `GeckoResult<PermissionPromptResponse>`; older `onInstallPrompt` is deprecated). `WebExtension.metaData` has `name`, `version`, `enabled`, `allowedInPrivateBrowsing`, `optionsPageUrl`, `icon`.
- Settings UI: `app/src/main/java/app/zen/browser/ui/settings/SettingsActivity.kt` (+ `SettingsViewModel.kt`). Follow its existing section/row style.
- Opening a URL in a new tab from another activity: reuse the mechanism History/Bookmarks already use to open an entry in a new tab (`ui/history/HistoryActivity.kt`, `ui/main/MainActivity.kt` intent handling).
- `moz-extension:` is already a web scheme in `gecko/ExternalLinks.kt:13`. Check `gecko/HistoryRules.kt` and the address display so extension pages are not recorded in history and do not show as a search query.
- Page dialogs style to copy for the install prompt: `ui/main/PagePromptUi.kt`.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design (follow unless the API forces otherwise; say so in the result)
1. `gecko/Extensions.kt`: an app-scoped manager (Hilt singleton or held by `ZenBrowserApp`) exposing `StateFlow<List<ExtensionInfo>>` (id, name, version, enabled, allowedInPrivate, optionsPageUrl, isBusy/error) and suspend/callback ops: `installUblock()`, `setEnabled`, `setAllowedInPrivate`, `uninstall`, `refresh()`. Refresh the list at runtime start and after every op. Map `GeckoResult` with the project's existing coroutine style.
2. uBlock Origin URL: `https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi` (const). Identify it as installed by extension id `uBlock0@raymondhill.net`.
3. Install permission prompt: register a `WebExtensionController.PromptDelegate` once when the runtime is created. Expose the pending request as a StateFlow; show a Material 3 dialog ("Add uBlock Origin?", list of permissions/host origins in plain words, Add / Cancel) from whichever of SettingsActivity / MainActivity is in front. Cancel or no UI within the request = deny. Also accept the "allow in private browsing" choice there only if the API offers it; otherwise private stays off by default.
4. Updates: at most once per 24 h (timestamp in DataStore via the existing `PreferencesRepository`), call `update()` for each installed extension in the background after start. Failures are silent (log only).
5. Settings > new "Extensions" section (near Privacy):
   - If uBlock Origin is not installed: a row "uBlock Origin — Block ads and trackers" with an Install button and a progress indicator while installing; an error text if install fails (e.g. offline).
   - For every installed extension: name + version, an enable switch, "Allow in private tabs" switch, "Settings" (opens `optionsPageUrl` in a new normal tab in MainActivity; hidden if null), and "Remove" with a confirm dialog.
6. Extension pages (`moz-extension://…`) open and load in a tab; they are not added to history; the address bar shows the extension name or the URL, not a search.

## Out of scope
Browser-action popup / per-site toggle in the menu, `tabs.create` from extensions (TabDelegate), installing arbitrary .xpi from AMO pages, extension sync. Leave clear TODO-free code; mention these in `recommendations`.

## Constraints
- Sandbox: workspace-write. Files you may change: `app/src/main/java/app/zen/browser/**`, `app/src/main/res/values/strings.xml`, `app/src/test/**`. Create new files under those paths as needed.
- No dependency/version/plugin changes. No Room schema changes. Follow AGENTS.md (MPL header on new files like the existing ones).
- Gradle: do NOT run Gradle. The orchestrator builds and tests and will resume you with failures.
- Do not commit.

## Acceptance criteria
- [ ] Settings shows an Extensions section; Install installs uBlock Origin after the permission dialog is accepted; Cancel installs nothing.
- [ ] Installed list reflects enable/disable, private-tab allowance and removal, and survives an app kill.
- [ ] Settings opens uBO's dashboard in a new tab and it renders; it is absent from History.
- [ ] Ads on a test page (e.g. `https://d3ward.github.io/toolz/adblock`) are blocked with uBO on and not blocked with it disabled (orchestrator checks on the phone).
- [ ] Unit tests for the pure logic you add (state mapping, 24 h update gate, history exclusion of `moz-extension:`); `:app:testGeckoviewDebugUnitTest` and `:app:assembleGeckoviewDebug` green when the orchestrator runs them.

## Output
Answer in the provided JSON schema. Put API-signature evidence (class + method as found in the AAR) in `findings[].evidence`. List every file you modified in `files_changed`.
