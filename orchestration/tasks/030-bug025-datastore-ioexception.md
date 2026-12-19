# Task: BUG-025: don't crash when the preferences DataStore file can't be read

## Goal
v0.6 crashed once on an early launch after a fresh install with
`java.io.FileNotFoundException: .../files/datastore/zen_preferences.preferences_pb: open failed: ENOENT`
thrown from `androidx.datastore.core.okio.OkioReadScope.readData` on the main thread (full entry: `orchestration/BUGLOG.md` BUG-025).
Reads of the preferences DataStore never catch errors. Make them fall back to defaults on `IOException`
(the pattern in Android's DataStore docs: `.catch { if (it is IOException) emit(emptyPreferences()) else throw it }`),
and report whether DataStore can be opened outside the main process.

## Context
- `app/src/main/java/app/zen/browser/prefs/PreferencesRepositoryImpl.kt` (53 lines): `:22` `preferencesDataStore("zen_preferences")`,
  `:29` `dataStore.data.map { ... }`, `:36` `dataStore.edit { ... }`, `:40` `dataStore.data.first()[...]`.
- `app/src/main/java/app/zen/browser/ZenBrowserApp.kt:48-60`: `runBlocking { EngineConfig.load(preferencesRepository) }` at Gecko start;
  `:62-66` Hilt injects in every process (Gecko child and crashhelper processes run `Application.onCreate`).
- Backup code also touches the file: `backup/DbBackup.kt:43-82`, `backup/ZenBackupAgent.kt:21`.
- Existing unit tests: `app/src/test/java/app/zen/browser/` (e.g. `prefs/PrivatePasscodeTest.kt`).
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`, `local.properties`, `keystore.properties`, any keystore.

## Changes
1. In `PreferencesRepositoryImpl`, every read path (the `data.map` flow and the `data.first()` read) recovers from
   `IOException` by using empty preferences (so callers get their defaults) and logs one warning (`Log.w`, tag `ZenPrefs`).
   Other exceptions still propagate. Keep the public interface unchanged.
2. Writes (`edit`): catch `IOException`, log a warning, don't crash. Do not swallow other exceptions.
3. Add a unit test that drives the repository with a DataStore whose `data` throws `IOException` and asserts defaults
   come back for both read paths, and that a non-IO exception still propagates. If the repository's constructor makes
   this hard, add a minimal internal constructor/seam taking a `DataStore<Preferences>`; don't restructure Hilt wiring.
4. Investigation only (no change unless it is a one-line guard): list which classes injected into `ZenBrowserApp`
   read or write `PreferencesRepository` from their constructor/`init`, i.e. would open the DataStore in a Gecko child
   process. Put file:line evidence in `findings`.

## Constraints
- Sandbox: workspace-write. Files you may change: `app/src/main/java/app/zen/browser/prefs/PreferencesRepositoryImpl.kt`,
  new test file(s) under `app/src/test/java/app/zen/browser/prefs/`.
- No dependency or version changes. Follow AGENTS.md.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).

## Acceptance criteria
- [ ] A read that throws `IOException` returns defaults instead of crashing; other exceptions still throw.
- [ ] A failing `edit` with `IOException` logs and returns without crashing.
- [ ] New unit test(s) cover both read paths and the non-IO case; `:app:testGeckoviewDebugUnitTest` passes (orchestrator runs it).
- [ ] `findings` lists child-process DataStore openers with file:line, or says there are none.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`.
