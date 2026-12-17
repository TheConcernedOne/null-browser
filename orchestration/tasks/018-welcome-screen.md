# Task: Welcome / Welcome back screen with a marker that survives uninstall

## Goal
New users get a one-time Welcome screen on first launch. Zen leaves a small marker file on the device
that stays after Zen is uninstalled. After a reinstall, Zen shows "Welcome back" instead when it finds
that marker. User decision (2026-12-17): "Backup + file picker". Android 11+ keeps a reinstalled app from
reading files its earlier install left in shared storage, so detection has two paths:
1. Automatic: the marker is also in Android's key/value backup, so a reinstall that restores the backup
   finds it in internal storage on the first launch.
2. Manual: the Welcome screen has an "I've used Zen before" button. It opens the system file picker
   (SAF `ACTION_OPEN_DOCUMENT`) at the shared marker, and a valid pick switches to Welcome back.

## Context
- Entry point: `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt:110-122` (`setContent { ZenTheme { BrowserScreen(viewModel) } }`).
- Preferences: `prefs/PrefKeys.kt`, `prefs/ZenPrefs.kt`, `prefs/PreferencesRepository*.kt` (DataStore `zen_preferences`).
- Backup agent: `backup/ZenBackupAgent.kt` (key/value `BackupAgentHelper`, set as `android:backupAgent` in `AndroidManifest.xml:37`). `FileBackupHelper` paths are relative to `filesDir`.
- MediaStore usage to copy for style: `service/DownloadList.kt:37-60`.
- Theme / look: `ui/theme/ZenTheme.kt`; reuse its colours and typography, no new design system.
- Tab count for the existing-user check: `db/TabDao.kt` (add a plain `SELECT COUNT(*) FROM tabs` query if none fits).
- minSdk 26, targetSdk 37. The manifest asks for no storage permission (`AndroidManifest.xml:12`); keep it that way.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design (follow it; ask via needs_input if something blocks it)
- New package `app.zen.browser.onboarding`:
  - `ZenMarker` data class: `app = "zen-android"`, `version = 1`, `firstUsedAt: Long` (epoch ms), `lastSeenAt: Long`. JSON via `org.json` (no new dependency). `toJson()` and `parse(text): ZenMarker?` (null for anything that isn't a valid Zen marker, never throws). Note `org.json` is stubbed in plain unit tests: keep the pure parts testable (e.g. Robolectric if already used, or parse with a tiny hand-written parser / kotlinx if already a dependency; check `app/build.gradle.kts`).
  - `MarkerStore`: internal copy at `filesDir/zen_identity.json`; shared copy `Documents/Zen/zen-identity.json` written through MediaStore (`MediaStore.Files` / `RELATIVE_PATH = Documents/Zen/`, mime `application/json`) on API 29+ only. On API 26-28 write only the internal copy (no permission). If the shared insert creates a duplicate name or fails, log and carry on; never crash. Use `Dispatchers.IO`.
  - `readPicked(uri)`: reads a picked document, returns `ZenMarker?`. After a valid pick, try to overwrite that same document (`"wt"`) with the updated marker; on failure insert a new shared copy.
  - Pure decision function (unit-testable, no Android types): `decideOnboarding(onboardingDone: Boolean, internalMarker: ZenMarker?, existingTabs: Int): OnboardingState` with `NONE`, `WELCOME`, `WELCOME_BACK(marker)`. Rules: done -> NONE; internal marker present -> WELCOME_BACK; no marker but tabs > 0 (user who updated from an older build) -> NONE, and the caller silently writes both markers and sets done; else WELCOME.
- New DataStore boolean pref `zen.onboarding.done` (default false), declared like the existing keys.
- `ZenBackupAgent`: add a `FileBackupHelper(this, "zen_identity.json")` under a new key. Don't touch the existing helpers.
- UI `ui/onboarding/WelcomeScreen.kt` (Compose), shown full-screen over `BrowserScreen` while state is not NONE:
  - Welcome: title "Welcome to Zen", one short line about the app, primary button "Get started", text button "I've used Zen before". Small note that Zen keeps a small file in Documents/Zen so it can recognise you after a reinstall.
  - Welcome back: title "Welcome back", line "First used Zen on <date>" (from `firstUsedAt`, local date format), button "Continue".
  - A picked file that isn't a Zen marker: show a short inline message ("That isn't a Zen file") and stay on Welcome.
  - Finishing either screen: set `zen.onboarding.done`, write both marker copies (keep `firstUsedAt` from an existing marker, update `lastSeenAt`), hide the screen.
  - System back on the screen behaves like the primary button.
  - The picker: `rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument())` with `arrayOf("application/json", "application/octet-stream", "text/plain")`. Setting an initial folder is optional.
- State lives in a small `OnboardingViewModel` (Hilt) or in `MainViewModel`; your choice, keep MainActivity changes minimal. Don't block the first frame on IO: show nothing extra until the decision is loaded.

## Constraints
- Sandbox: workspace-write. Files you may change: the new files above, `MainActivity.kt` (wiring only), `PrefKeys.kt`/`ZenPrefs.kt` (one key), `ZenBackupAgent.kt` (one helper), `TabDao.kt` (one count query if needed), `res/values/strings.xml` (new strings), new tests under `app/src/test/java/app/zen/browser/onboarding/`.
- MPL 2.0 header on every new source file (copy it from an existing file).
- No dependency/version/manifest-permission changes. Follow AGENTS.md.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).

## Acceptance criteria
- [ ] Unit tests for `ZenMarker` round-trip, `parse` rejecting garbage / wrong `app` / missing fields, and every branch of `decideOnboarding`.
- [ ] Fresh install shows Welcome; Get started hides it for good; `filesDir/zen_identity.json` and (API 29+) `Documents/Zen/zen-identity.json` exist afterwards.
- [ ] With `filesDir/zen_identity.json` present and the pref unset, launch shows Welcome back with the first-use date.
- [ ] Picking the shared marker from the Welcome screen switches to Welcome back; picking another file shows the inline error.
- [ ] Existing installs with tabs don't see the screen.
- [ ] Strings in `strings.xml`, none hard-coded in Compose.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`.
