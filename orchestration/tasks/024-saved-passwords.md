# Task: saved passwords (save, fill, manage) and Android autofill compatibility

## Goal
Zen has no login storage: every password is typed by hand. Add a local password manager on top of GeckoView's `Autocomplete` API (offer to save on login, fill on login forms, manage in Settings), stored encrypted, and make sure third-party Android autofill services (Bitwarden, Google Password Manager) can also fill pages.

## Context
- GeckoView 162: verify in the AAR in the Gradle cache (`D:/.gradle/caches/modules-2/files-2.1/org.mozilla.geckoview/geckoview/162.0.20261204170453/...`): `GeckoRuntime.setAutocompleteStorageDelegate(Autocomplete.StorageDelegate)` with `onLoginFetch(domain)`, `onLoginSave(LoginEntry)`, `onLoginUsed(LoginEntry, int)`; `GeckoSession.PromptDelegate.onLoginSave(session, AutocompleteRequest<LoginSaveOption>)` and `onLoginSelect(session, AutocompleteRequest<LoginSelectOption>)`; `Autocomplete.LoginEntry` builder (`guid`, `origin`, `formActionOrigin`, `httpRealm`, `username`, `password`); also check `GeckoRuntimeSettings.Builder.loginAutofillEnabled(...)` or the pref `signon.rememberSignons` / `signon.autofillForms`, and GeckoView's Android Autofill support (`GeckoView.setAutofillEnabled`, `GeckoSession.getAutofillSession()` / `Autofill.Delegate`).
- Runtime creation: `app/src/main/java/app/zen/browser/ZenBrowserApp.kt` (~:46-55), engine prefs `gecko/EngineSettings.kt`, `gecko/GeckoPrefs.kt`. Page prompts (where the PromptDelegate lives): `gecko/PagePrompts.kt`, UI `ui/main/PagePromptUi.kt`. Views: `gecko/ZenGeckoView.kt`.
- Room: `db/ZenDatabase.kt` (version 3, `exportSchema = true`, schemas in `app/schemas/.../1-3.json`; migrations follow the existing `MIGRATION_2_3` pattern; NO destructive fallback). DAO style: `db/BookmarkDao.kt`. Hilt module: `di/AppModule.kt`.
- Settings: `ui/settings/SettingsActivity.kt`, `SettingsViewModel.kt`. Privacy section has the private-tab passcode (`prefs/PrivatePasscode.kt`); clear-data screen exists in Settings.
- Backup: `backup/DbBackup.kt` exports the DB; passwords must NOT be readable from that export without the device key (see Design 2).
- No `androidx.biometric`/`androidx.security`. Use framework `KeyStore` (AndroidKeyStore, AES/GCM) and `KeyguardManager`/`BiometricPrompt` (framework, API 28+; `KeyguardManager.createConfirmDeviceCredentialIntent` for 26-27). No new dependencies.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design
1. Room entity `logins` (id/guid, origin, formActionOrigin, httpRealm, username, encryptedPassword (Base64 iv+ciphertext), timesUsed, timeCreated, timeLastUsed, timePasswordChanged), DB version 4 with `MIGRATION_3_4`, exported schema `4.json`.
2. Encryption: one AES-256-GCM key in AndroidKeyStore (no user-auth requirement on the key, so filling works without a prompt). Passwords never logged. The exported DB backup therefore holds only ciphertext; restoring on a reinstalled app cannot decrypt them: show those rows as "Can't decrypt" and let the user delete them, don't crash.
3. StorageDelegate: fetch by origin (scheme+host+port match, as Gecko expects), save/update/used bookkeeping. Private tabs: never save, but filling from saved logins is allowed.
4. Prompts: `onLoginSave` → a bottom sheet "Save password for example.com?" (Save / Never for this site / Not now); also handles "Update password?". "Never for this site" persists a per-origin exception list (DataStore or a small table; include it in the same migration if a table). `onLoginSelect` → a sheet listing usernames for the origin when there are several.
5. Settings > Privacy > "Passwords": toggle "Save passwords" (default on; off = never prompt, still fill existing), "Autofill saved logins" toggle, a list of saved logins with search, a detail view (site, username, password hidden with reveal/copy) and delete. Revealing or copying a password requires device authentication (BiometricPrompt with device credential on 30+, `createConfirmDeviceCredentialIntent` below). Also "Exceptions" (never-save sites) with remove. Clear-data screen gets a "Saved passwords" checkbox (off by default).
6. Android autofill: make sure GeckoView's Android Autofill integration is on so a system autofill service can fill login fields in pages (`setAutofillEnabled(true)` / whatever 162 exposes); don't break it with `importantForAutofill` on the view.
7. FLAG_SECURE on the password list/detail screens.

## Out of scope
Credit cards and addresses autofill, password generation, import from Firefox/CSV, sync, breach alerts.

## Constraints
- Sandbox: workspace-write. Files you may change: `app/src/main/java/app/zen/browser/**`, `app/src/main/AndroidManifest.xml` (only if needed for the auth activity/intents), `app/src/main/res/**`, `app/schemas/**`, `app/src/test/**`. New files allowed (MPL header).
- No dependency/version/plugin changes.
- Do NOT run Gradle; the orchestrator builds and resumes you with failures (Room schema export happens in that build; write `4.json` as Room would, the orchestrator will diff it against the generated one). Do not commit.

## Acceptance criteria
- [ ] Logging into a site (e.g. `https://the-internet.herokuapp.com/login`, tomsmith / SuperSecretPassword!) offers to save; after saving, a reload pre-fills the form; a changed password offers Update.
- [ ] "Never for this site" stops prompts for that origin; private tabs never prompt to save.
- [ ] Settings > Passwords lists the login; reveal/copy needs device auth; delete works; screens are FLAG_SECURE.
- [ ] DB v3 → v4 migration keeps tabs, history and bookmarks (Room `MigrationTestHelper`-style or Robolectric test if the project already has the pattern; otherwise a schema-level test).
- [ ] Unit tests: origin matching, encrypt/decrypt round trip (Robolectric or a JVM-testable crypto seam), undecryptable rows handled, never-save list.
- [ ] `:app:testGeckoviewDebugUnitTest` and `:app:assembleGeckoviewDebug` green when the orchestrator runs them.

## Output
Answer in the provided JSON schema. API-signature evidence (from the AAR) in `findings[].evidence`. Every modified file in `files_changed`.
