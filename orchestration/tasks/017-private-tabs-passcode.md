# Task: Hide private tabs behind a passcode (keyword or digits)

## Goal
Private tabs are visible to anyone holding the phone. Add an optional passcode, set in Settings > Privacy and security directly under "Tell websites not to sell or share my data". When one is set, private tabs are **fully hidden**: there is no visible sign of them, and the only way back to them is typing the passcode into the address bar and pressing Go. The user chose this design ("Fully hidden").

## Context
- Privacy settings UI: `app/src/main/java/app/zen/browser/ui/settings/SettingsActivity.kt:352-387` (`PrivacySettings`; GPC `SwitchRow` at :380). Existing row/dialog helpers are in the same file (`SwitchRow`, `GroupLabel`, `Note`, `Divider`, AlertDialogs used by Data settings).
- Settings state: `ui/settings/SettingsViewModel.kt:66-70` (`state(...)`, `set(key, value)` at :87).
- Pref keys: `prefs/PrefKeys.kt:32-36`. Prefs API: `prefs/PreferencesRepository.kt` (`observe`, `get`, `update`; String values work). `MainViewModel.prefState(...)` at `ui/main/MainViewModel.kt:260`.
- Private tabs live only in `MainViewModel._privateTabs` (`MainViewModel.kt:147-149`); current tab `_currentTabId`; `selectTab`, `createNewTab(isPrivate=)`, `currentTab()`.
- Address bar submit: `ui/main/ZenChrome.kt:231-237` (`submit` → `resolveAddressInput` → `actions.onNavigate`). Actions class `ZenChrome.kt:~130-145`; wired in `MainActivity.kt:~385-400`.
- Overflow "New private tab": `ZenChrome.kt:498-502`.
- Link long-press "Open in private tab": `ui/main/LinkContextMenu.kt:51`, called from `MainActivity.kt:581`.
- History long-press "Open in private tab": `ui/history/HistoryActivity.kt:272`.
- Tab tray: `ui/main/TabTray.kt:186-199` (`privateMode` initial state), Tabs/Private segmented row `TabTray.kt:557-563`; tray shown from `MainActivity.kt:160` (`trayOpen`) and `:542`.
- Activity: `MainActivity.kt:103-130`. Application: `ZenBrowserApp.kt:21`.
- No `lifecycle-process` dependency; do not add one.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Required behaviour
1. **Storage.** New key `PrefKeys.PRIVATE_TABS_PASSCODE = "zen.privacy.private_tabs_passcode"` (String, `""` = off). Never store the passcode itself: store `"<saltHex>:<sha256Hex>"`, SHA-256 over salt bytes + UTF-8 passcode, 16-byte `SecureRandom` salt. Put pure helpers in a new file `app/src/main/java/app/zen/browser/prefs/PrivatePasscode.kt`: `hashPasscode(passcode: String): String`, `passcodeMatches(input: String, stored: String): Boolean` (constant-time compare via `MessageDigest.isEqual`; input trimmed; blank/malformed stored → false), `isValidPasscode(p: String)` = trimmed length >= 4. Letters, digits and symbols all allowed.
2. **Settings row** directly below the GPC switch: title "Hide private tabs with a passcode", summary "Off" or "On. Type the passcode in the address bar to show private tabs." Tap opens a dialog:
   - Off: two password fields (Passcode, Confirm), `KeyboardType.Password`, masked. Save enabled only when valid and equal. Save stores the hash.
   - On: one field "Current passcode", then buttons "Change" (then the same two-field step) and "Turn off". Both require the current passcode to match; a wrong one shows "Wrong passcode" error text. Turn off sets the pref to "".
   - Never log or put the passcode in saved instance state (use `remember`, not `rememberSaveable`, for the fields).
3. **Lock state** in `MainViewModel`: `privateLockEnabled` (pref non-empty), in-memory `privateUnlocked` (starts false), exposed `privateHidden: StateFlow<Boolean>` = enabled && !unlocked. `tryUnlockPrivate(input): Boolean`. `lockPrivate()`: no-op if not enabled; sets unlocked = false; if the current tab is private, select the most recently accessed normal tab, or show the normal new-tab page if there is none (same state as when no tab is selected). Private tabs stay open in memory.
   - When the pref goes from "" to set while the app is running, treat it as unlocked until the next lock (so setting it from a private tab doesn't yank the user away mid-flow).
4. **Unlock.** In `ZenChrome` submit, before `resolveAddressInput`: call a new action `onPrivatePasscode(text): Boolean`; if it returns true, clear the field, hide the keyboard, clear focus and do not navigate (nothing goes to history, search or suggestions). `MainActivity` implements it with `viewModel.tryUnlockPrivate` and on success opens the tab tray in Private mode (add a parameter to `TabTray` for the initial mode, e.g. `startPrivate: Boolean`).
5. **Hidden means hidden** (while `privateHidden`):
   - Tab tray: no Tabs/Private segmented control (leave the space for the other bar controls; a plain "Tabs" label or nothing is fine), and `privateMode` is forced false.
   - Overflow menu: no "New private tab".
   - Link context menu (normal tab): no "Open in private tab".
   - History long-press: no "Open in private tab" whenever a passcode is set at all (HistoryActivity reads the pref; it can't see the unlock state).
   - When unlocked, everything appears exactly as today.
6. **Relock** (`lockPrivate()`):
   - When the whole app goes to the background: register `ActivityLifecycleCallbacks` in `ZenBrowserApp` counting started activities (ignore `isChangingConfigurations`), exposing an app-level "went to background" signal (e.g. a `StateFlow`/listener) that `MainActivity`/`MainViewModel` uses. Opening Settings, History or Bookmarks must NOT relock.
   - When the tab tray closes while the selected tab is a normal tab.
7. **Recents screenshot.** While a passcode is set and private tabs are unlocked, set `WindowManager.LayoutParams.FLAG_SECURE` on `MainActivity`'s window; clear it otherwise.

## Constraints
- Sandbox: workspace-write. Files you may change: `prefs/PrefKeys.kt`, new `prefs/PrivatePasscode.kt`, `ui/settings/SettingsActivity.kt`, `ui/settings/SettingsViewModel.kt`, `ui/main/MainViewModel.kt`, `ui/main/MainActivity.kt`, `ui/main/ZenChrome.kt`, `ui/main/TabTray.kt`, `ui/main/LinkContextMenu.kt`, `ui/history/HistoryActivity.kt`, `ZenBrowserApp.kt`, new unit test `app/src/test/java/app/zen/browser/prefs/PrivatePasscodeTest.kt`. All paths under `app/src/main/java/app/zen/browser/` unless shown.
- No dependency/version changes. Follow AGENTS.md. Keep the existing code style and UI copy tone.
- Gradle: do NOT run Gradle; the orchestrator builds and tests.

## Acceptance criteria
- [ ] With no passcode set, behaviour is unchanged.
- [ ] Setting a passcode stores only salt:hash; `PrivatePasscodeTest` covers hash round-trip, wrong input, trimming, blank/malformed stored value, salts differ between two hashes of the same passcode, and `isValidPasscode`.
- [ ] Locked: no Private segment, no "New private tab", no "Open in private tab" (link menu, history); a selected private tab is replaced by a normal tab when locking.
- [ ] Typing the passcode in the address bar + Go opens the tray on private tabs and loads nothing; a wrong passcode behaves like normal input (search/navigate).
- [ ] Relocks on app background and on closing the tray with a normal tab selected; not when opening Settings/History/Bookmarks.
- [ ] FLAG_SECURE only while set and unlocked.

## Output
Answer in the provided JSON schema. List every file you modified in `files_changed`.
