# Hygiene audit, 2026-12-20 (ahead of public v1)

Report only. No app code changed, no history rewritten, no secrets printed (addresses and identifiers are redacted).
Scope: `master` at `58e844e` (v0.6.1 + 8 commits). Method: five read-only research digests, then my own spot-checks.
Sizes: **S** under 1 h or ~50 lines, **M** 1-3 h, **L** more or needs an owner decision first.
Gradle did not run. "Verified" means I read the line or ran the command; "digest" means a research agent read it and I did not re-check; "inference" is labelled.

**Verified by me:** `gradlew` mode 100644; `gradle-wrapper.jar` ignored and untracked (`.gitignore:10`); backup rules include the preferences file (`backup_rules.xml:5`, `data_extraction_rules.xml:7,13`); `versionName`/`RELEASE_TAG` values (`app/build.gradle.kts:21-22`); release notes text (`gh release view v0.6.1`); README download text (`README.md:43-46`); remote author emails per ref; `PrivatePasscode.kt:8-32`; `PreferencesRepositoryImpl.kt:34-40`; `MainViewModel.kt:162`; `file_paths.xml:6`; `FirefoxImporter.kt:45-47`; `ZenPrefs.kt` has no references; debug `Log.d` with URLs (`ZenGeckoSession.kt:193,237`); `IncomingIntent.kt:17,34`.

## Summary

| Rank | Count | Headline |
|---|---|---|
| Blocker for v1 | 8 | Release notes contradict the README; debug-key signing; version drift; unbuildable `./gradlew` on a fresh clone; no privacy policy and unverified "no usage data" claim; private vulnerability reporting off; personal email in pushed PR branches (repo is already public); licence notices incomplete |
| Should fix | 14 | Cloud backup of passcode hash and logins, weak passcode hash, private lock fails open (low impact), import size cap, URL logging, secret rotation and cert check, PII in HEAD docs, dead code and deps, 32 compiler warnings, week-5 follow-ups |
| Later | 9 | Test gaps, archive trimming, CI hardening, asset licences |

No credentials, keystores or tokens were found in the tree or in git history (digest: grep of `ghp_`, `github_pat_`, `AIza`, `BEGIN PRIVATE KEY`, keystore file names across all refs).

---

## 1. Blockers for v1

### B1. Release notes say "not for public distribution"; README tells the public to download it
- Evidence: `gh release view v0.6.1` body: "It isn't for public distribution." and "signed with the local debug key". `README.md:10` ("Download" button) and `README.md:43-46` ("Download `zen-browser-v0.6.1.apk` ... from Releases") send everyone to that APK. `SECURITY.md:19` says releases are debug-signed.
- Why: a public user is told by the project itself that the file is not meant for them; it also reads as a mistake to anyone vetting the project.
- Fix PR: edit the v1 release notes (no "not for public distribution"; say what the debug-key signature means for updates), keep the README Install section in step, and add one line to `docs/WORKFLOW.md` "Versions" so every release uses the same notes template. **S**

### B2. Release signing uses the local debug key
- Evidence: `app/build.gradle.kts:73` (`signingConfig = signingConfigs.getByName("debug")`), decision comment `:70-72`; no `signingConfigs` block. `ci.yml` has no release job and no secrets. Release workflow and key were dropped on 2026-12-19 (`orchestration/STATE.md:15`, DECISIONS 2026-12-19).
- Why: the debug keystore belongs to whichever PC builds. (Inference) Building on another machine produces a different signature, so nobody can update in place, and no store or F-Droid-style channel accepts it. The README discloses this (`README.md:46`), so it is a documented trade-off, not a surprise.
- Fix: owner decision first: keep debug signing for v1 and state it plainly, or create one release key kept off the repo and CI (back it up; losing it ends updates). If a key is created, the signing config reads `keystore.properties`/env, never committed. **L** (decision) then **M**
- Related: the old `ZEN_*` Actions secrets and variables (see S5).

### B3. Version drift: `versionName` 1.0.0-alpha vs `RELEASE_TAG` v0.6.1 vs tag vs README
- Evidence: `app/build.gradle.kts:20-22` (`versionCode = 1`, `versionName = "1.0.0-alpha"`, `RELEASE_TAG "v0.6.1"`). Tag `v0.6.1` is at `166224d`; `master` is 8 commits ahead. `README.md:19` chip and `:43` filename say v0.6.1 (static SVG chips, they go stale each release). Settings > About shows `versionName` (`SettingsActivity.kt:854-859`), so users see "Version 1.0.0-alpha"; `SECURITY.md:7` asks bug reporters for the version from About. The update check compares `RELEASE_TAG` (`ReleaseUpdates.kt:60,70`).
- Why: three sources of truth, hand-edited. About and the update check disagree; `versionCode` has never changed, which breaks any tool that orders installs by it.
- Fix PR: one source in `app/build.gradle.kts` (e.g. `val releaseTag = "v1.0.0"`, `versionName = releaseTag.removePrefix("v")`, `versionCode` derived), About shows the same string, a line in the release checklist to bump README chip and filename together. Choose the v1 number first (owner). This supersedes `orchestration/DECISIONS.md:116` ("`versionName`/`versionCode` stay placeholders", tag = `RELEASE_TAG`), so record a new decision; the derived `versionCode` must stay above 1. **S-M**

### B4. `./gradlew` does not work on a fresh clone
- Evidence: `git ls-files -s gradlew` is `100644` (no executable bit). `gradle/wrapper/gradle-wrapper.jar` is ignored (`.gitignore:10`) and not tracked; only the properties file is. `README.md:54` tells contributors to run `./gradlew`. `gradle-wrapper.properties:5` has `validateDistributionUrl=true` but no `distributionSha256Sum`. CI never uses the wrapper (`ci.yml` runs `gradle`).
- Why: the first thing a contributor tries fails, twice (permission denied, then missing jar). This is the task's named item.
- Fix PR: `git update-index --chmod=+x gradlew`; remove the jar ignore line (`.gitignore:10`) and commit the jar, generated from the owner's terminal (Claude shells cannot run Gradle) with `gradle wrapper --gradle-version 9.8.1 --gradle-distribution-sha256-sum <sum>`; `gradlew.bat` needs the same jar. Update `ci.yml:28` (its comment says the jar is excluded on purpose) to use `./gradlew` plus `gradle/actions/wrapper-validation`. If the owner prefers not to track a jar, change README to say "run `gradle wrapper` once". **S**

### B5. No privacy policy, and the "no usage data" claim rests on unverified GeckoView defaults
- Evidence: no `PRIVACY*`/policy file in `git ls-files`. Claims: `README.md:28` ("No account, no usage data", inside an SVG `alt`) and the same claim in the app (`SettingsActivity.kt:878`), `README.md:31` (only calls out for update check, add-on downloads, translation models). Code that matches: update check `ReleasePolicy.kt:10,12` (daily GET to `api.github.com`), opt-out `SettingsActivity.kt:865-866`, AMO-only installs `Extensions.kt:306-307`. Digest: no telemetry/Glean/crash/analytics references in app code and `GeckoPrefs.kt` sets none; so GeckoView's own defaults decide what Gecko sends (Safe Browsing, Remote Settings, captive portal, connectivity checks, etc.). Nobody has captured traffic. Manifest declares `INTERNET`, location, `CAMERA`, `RECORD_AUDIO`, `USE_BIOMETRIC`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS` (`AndroidManifest.xml:6,15-23`).
- Why: a browser that says "no usage data" must be able to back it up; stores and reviewers ask for a policy URL.
- Fix PRs: (a) one-hour traffic capture of a cold start plus a few page loads (proxy or `adb` `tcpdump`; owner's device), list every non-page host. **M**. (b) `PRIVACY.md` (what is stored locally, what leaves the device: GitHub update check, AMO, Mozilla translation models, backup to Google if enabled), linked from README and About; reword README:28 and `SettingsActivity.kt:878` if Gecko contacts Mozilla by default. **S** once (a) is done.

### B6. Private vulnerability reporting is switched off
- Evidence (verified): `SECURITY.md:7` tells reporters to use the Security tab > "Report a vulnerability"; `gh api repos/TheConcernedOne/zen-android-unofficial/private-vulnerability-reporting` returns `{"enabled":false}`.
- Why: the documented channel does not exist, so a reporter either opens a public issue or gives up.
- Fix: owner turns it on in Settings > Code security (about 1 minute); no PR. **S** (owner)

### B7. A personal email is in commits on 11 pushed branches (the repo is already public, so do this first)
- Evidence (verified): `git log origin/master` has only the public gmail handle identity (162 commits) and GitHub noreply (9): master is clean. These origin refs carry commits authored/committed with the owner's personal address: `claude/wave2-search-speed-3e0ecb`, `docs-mock-first-and-build-tips`, `qol-backup-fix`, `qol-share-search`, `qol-tabswipe-mock`, `wave0-workflow`, `wave1-qol-research`, `wave1-readme`, `wave2-memory`, `wave2-readme-c2`, `wave2-readme-mock` (1-4 commits each). Their PRs (#1-#3, #5-#10) are merged. (Inference) GitHub also keeps `refs/pull/N/head`, so deleting the branches does not remove the commits from the PR pages. Local `git log --all` shows 23 such commits.
- Why: the address was deliberately removed from master history on 2026-12-16 (`orchestration/STATE.md:28`); agent sessions reintroduced it.
- Fix: (a) set `user.email` to the noreply address in every session and worktree (one line in `docs/WORKFLOW.md` and `AGENTS.md` rule 6); (b) delete the merged remote branches (owner or `gh api -X DELETE`; I did not); (c) decide whether the PR refs matter. Removing them needs a GitHub Support request; no history rewrite of master is needed. **S**

### B8. Third-party notices are incomplete and nothing is shown in the app (cheap; arguable as a blocker unless a store listing is planned)
- Evidence (digest): `NOTICE.md:17-28` lists AndroidX, Compose, Material, Dagger/Hilt, Kotlin, OkHttp, Gson, Coil and test libraries. Missing: `Readability*.js` bundled in `app/src/main/assets/extensions/reader/` (Apache-2.0 header at `Readability-readerable.js:7-9`), RxJava3 via `app/build.gradle.kts:188` (also unused, see S8), (uBlock Origin is downloaded from AMO at run time, `ExtensionState.kt:10`, not bundled, so it adds no NOTICE obligation.) In-app: only "Open source under the Mozilla Public License 2.0." (`SettingsActivity.kt:879`) and an About row; nothing displays NOTICE.md. `LICENSE` is the MPL 2.0 text.
- Why: Apache-2.0 requires the licence text to ship with binaries; a public APK without it is non-compliant.
- Fix PR: add the missing rows to `NOTICE.md`, bundle `NOTICE.md` as an asset and show it from About ("Open-source licences"). No new dependency needed. Needs a mock (UI rule). **S-M**

---

## 2. Should fix

### S0. Cloud backup carries the private-tab passcode hash and the logins table (high; demoted from blocker after review)
- Evidence: `backup_rules.xml:4-6` and `data_extraction_rules.xml:5-8,12-15` include `zen_browser.db`, `datastore/zen_preferences.preferences_pb` and `zen_identity.json`, in both cloud-backup and device-transfer. The passcode hash lives in that DataStore (`PrefKeys.kt:46-47`, digest). The DB holds `logins` with plaintext origin and username plus AES-GCM ciphertext (`ZenDatabase.kt:83-86`, `SavedLogin.kt:11`, digest); the key is a non-exportable Keystore key (`PasswordCipher.kt:17`, digest), so restored rows cannot be decrypted (digest: `PasswordCipher.kt:26-27`). `README.md:27` says passwords are "encrypted on the device"; nothing mentions Google backup. `BackupRulesTest.kt:42-70` checks names and flags only.
- Why: the hash is a single salted SHA-256 with a 4-character minimum (`PrivatePasscode.kt:8-10,26-30`), so a 4-digit code falls to offline brute force by anyone with the backup. Restored logins appear but never work. Landed this week (BUG-021).
- Why it is not a blocker (reviewer, platform knowledge, not checked on a device): Android 9+ cloud backups are end-to-end encrypted with the lock-screen secret; the passcode only hides private tabs, which live in memory and are never backed up (`MainViewModel.kt:157`, `SECURITY.md:18`); restored logins decrypt to null by design, so it is a broken-feature bug plus plain-text origins and usernames, not a password leak.
- Fix PR: move the passcode into its own DataStore file that the include-only rules leave out (works per file); XML rules cannot exclude one table, so for `logins` either wipe the table after restore (`ZenBackupAgent.onRestoreFile` or first start) or move logins to their own DB file; add a `BackupRulesTest` assertion; document backup in README/PRIVACY. **M**. Owner call: what restore should do with passcode and logins.

### S1. Private-tab passcode: weak hash, 4-character minimum
`PrivatePasscode.kt:8-10,26-30`: one SHA-256 pass, salted, no work factor. Fix: PBKDF2 (JDK built-in) with a stored iteration count and minimum 6, keep verifying old hashes and re-hash on next unlock. Test the legacy path. **M**

### S2. A preferences read error turns the private-tab lock off
`PreferencesRepositoryImpl.kt:36-40` (BUG-025 fallback) emits empty preferences on `IOException`; `MainViewModel.kt:162` reads the passcode once with `runBlocking`, so a failed read gives `""` and the lock is disabled for the session (fails open). The flow then completes, so the later `observe` at `MainViewModel.kt:362` never delivers the real value. Impact is low: a cold start has no private tabs yet, so only tabs opened later in that session are unprotected. `PreferencesRepositoryImplTest` covers the generic fallback, not the passcode readers. Fix: treat a read failure as "locked if a passcode may exist" (keep private controls hidden until a successful read), plus one test. **S**

### S3. Firefox import copies the PLACES file with no size cap
`FirefoxImporter.kt:45-47` copies the chosen file into `cacheDir`; the 32 MB limit only guards text imports (digest `:102`). A huge file fills storage. Fix: stop the copy at a limit and delete on failure; test. **S**

### S4. File provider cache root is broader than needed (hygiene; provider is `exported=false` and grants per URI)
`file_paths.xml:6` (`<cache-path path=".">`). Other roots are subfolders. Fix: narrow to a dedicated subdirectory (e.g. `shared/`) and update the code that writes there. `ZenFileProvider.kt` is an empty subclass with unused imports (digest). **S**

### S5. Owner action: leaked release-key secrets and personal data in HEAD docs
- Delete or rotate the four `ZEN_*` Actions secrets and four `ZEN_*` variables (the values were printed into transcripts; `orchestration/STATE.md:15`). The `.jks` path is in `STATE.md:15`. The key is unused. **owner, 5 min**
- Check the certificate of every published APK: DECISIONS:120 says earlier release keys held the owner's real name in the certificate DN. Run `apksigner verify --print-certs` on each release asset and delete any asset signed with those keys. **owner, 10 min**
- Scrub from HEAD (no history rewrite; the content is low risk): a home-folder path with the Windows user name in `orchestration/STATE.md:15`; the user-profile folder in `AGENTS.md:14`; the phone's adb serial in `orchestration/tasks/HANDOFF-1.5-downloads.md:37`, `HANDOFF-BUG-014-pdf-black.md`, `HANDOFF-phase4-hardening.md:75`, `HANDOFF-ux-batches.md:20` (also a wireless-adb service name); the wireless-debug port in `STATE.md:15`; `D:\` build paths in `orchestration/BUGLOG.md:51`, `DECISIONS.md:16`, `orchestration/tasks/` and `docs/archive/kapt-investigation/`. History rewrite is **not** needed for any of these: they are layout details, not credentials. Serial and username stay in four old commits unless the owner wants a rewrite (it would change every hash and break PR links). **S**
- Not opened: `docs/ux-audit-2026-12-15/` holds 12 PNGs plus `REPORT.md`; the reviewer opened 2 (a public test site, no personal data); the other 10 are unchecked. **S**

### S6. Debug logging of page URLs ships in release
`ZenGeckoSession.kt:193,237` log the first 80 characters of every URL with `Log.d` (`:205` logs only success flags); 49 `Log.` calls in main (digest). `proguard-rules.pro` does not strip them (not read in full). Fix: R8 `-assumenosideeffects` for `Log.d/v`, or gate on a debug flag. **S**

### S7. Shared text that is a long URL opens truncated
`IncomingIntent.kt:17,34`: `take(INCOMING_TEXT_LIMIT)` (2000) runs before URL detection, so a longer URL is cut and opened as-is (inference from the order of calls; `IncomingIntentTest.kt:73` covers huge text being searched, not a cut URL). Fix: detect first, cap after, or treat over-limit as search text. **S**

### S8. Dead code, unused dependencies, unused resources (one cleanup PR, lead runs the assemble)
- `prefs/ZenPrefs.kt` (229 lines, verified: only the string `"ZenPrefs"` as a log tag elsewhere). `GlancePreview` (`model/Tab.kt:88`), `ZenElevation` (`ui/theme/ZenTheme.kt:66`) have zero references (digest).
- Zero-import dependencies (digest, confirm with a build): `gson` (`app/build.gradle.kts:162`), `coil-compose` (`:165`), `runtime-rxjava3` (`:188`), `kotlinx-coroutines-play-services` (`:146`), `navigation-fragment-ktx` (`:137`), okhttp `logging-interceptor` (`:161`); `kotlinx-coroutines-play-services` also pulls the proprietary Play Services Tasks library into the APK (matters for F-Droid and "no Google" expectations), so remove it first; test-only `espresso-core`/`ui-test-junit4` (`:197-198`) with no `androidTest` source set. Removing them shrinks the APK and removes NOTICE rows.
- About 53 of 67 `strings.xml` entries unreferenced (digest; dynamic lookups not searched).
- Five unused DAO accessors (`ZenDatabase.kt:54-58`: mod, boost, spaceRouting, liveFolder, extension) with tables defined in `model/Tab.kt:97-153`: dropping them changes the Room schema, so needs a migration decision; leave for later unless the owner wants it.
- Commented-out Sync deps `app/build.gradle.kts:174-176`.
Size **M**.

### S9. 32 compiler warnings and one manifest warning (latest green master CI run 50524550649)
`gecko/Extensions.kt` 11 unnecessary safe calls (`:104,108,234,235,249,272,426-427`); `ui/main/ZenChrome.kt` 5 deprecations (`:309,423,513,555,573`); `ZenDatabase.kt:81,94,104` Migration parameter name; `LinkContextMenu.kt` 2; `PagePromptUi.kt:291` 2; `WelcomeScreen.kt:188,199` 2; `SettingsActivity.kt:663,814` 2; one each in `ExtensionPopupUi.kt:73`, `TranslationUi.kt:109`, `LoginRepository.kt:85`, `FirefoxBookmarksJson.kt:49`, `ImportData.kt:27`. Manifest warning at `AndroidManifest.xml:135-137` (WorkManager initializer removal, text not captured). CI only runs `testGeckoviewDebugUnitTest`, so lint was never run. Fix: warnings PR, then turn on `allWarningsAsErrors` later. **M**

### S10. Week-5 follow-ups (see section 5): thumbnail bitmap ownership, session teardown at low-memory, README trademark wording, search benchmarks are opt-in only. **M** combined.

### S11. Name, icon and trademark wording
The app is called "Zen Android (unofficial)" (`SettingsActivity.kt:859`) and uses `docs/readme/app-icon.svg`; `NOTICE.md:5,32` disclaims affiliation and says no Zen logo is used. The disclaimer is fine; whether the icon and name are acceptable to the Zen team is not something code can answer. Owner decision before a store listing. **S** (owner)

### S12. Missing `SECURITY.md` / About version link and contact details
`SECURITY.md:7` asks for the version from About, which is wrong until B3 is fixed. Check that the reporting channel in `SECURITY.md` is one the owner reads. **S** (folds into B3)

### S13. Stale docs
`docs/qol-research-2026-12-19.md:3` says "Repo state: v0.5.2"; `orchestration/tasks/HANDOFF-mvp-direction.md:14` names a removed `build.yml`; `orchestration/STATE.md:23` points at `docs/fxa-client-request.md` (lives on an unmerged branch); `archive/KaptRescue/README.md:143` links to a missing `docs/USAGE.md`; `README.md:43,73` use `../../releases` links that only resolve on GitHub. **S**

---

## 3. Later

- **L1 Test gaps (risky code):** Room migration tests do not use `MigrationTestHelper` or the exported schema JSON (`HistoryMigrationTest.kt:28` says it cannot run on Windows Robolectric); no tests for `DownloadService`, `ZenBackupAgent`, `DbBackupReceiver`, `MainActivity.openFromIntent/openSharedText` (`MainActivity.kt:252-296`), `Translations.kt`, release-check network path (`ReleaseUpdates.kt:53-127`), or the real Keystore path (`PasswordCipher.kt:40-55`). No `androidTest` directory. `HistorySuggestBenchmarkTest.kt:23` and `AddressSuggestionsRankingTest.kt:55` are opt-in and only print. Mime lookup in production (`MimeTypeMap`) differs from what tests use (`DownloadNaming.kt:14-18`).
- **L2 CI:** unit tests only, no assemble or lint; actions pinned by major tag, not commit SHA; `setup-java@v4` deprecation notice. Keep unit-test-only for speed, add a weekly lint/assemble job. Permissions are already `contents: read`, `persist-credentials: false`.
- **L3 Debug-only/remote-debugging toggle** is user-visible in release (`EngineSettings.kt:52,105,123,158`, `SettingsActivity.kt:886`), default off. Fine; document it in PRIVACY.
- **L4 Archive weight:** `archive/` (76 files, 2 wrapper jars, not built, `settings.gradle.kts:38` only includes `:app`) and `docs/archive/` (31 files, includes `ImportProfileActivity_fixed.kt`, the owner's file, report only). Consider moving the archives to a separate repo before v1 so the public tree is smaller.
- **L5 Headers:** `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts` and two `scripts/*.ps1` have no MPL header. Source files, including the nine added in the last ten commits, all have one. Decide a policy (build scripts exempt) and write it in `CONTRIBUTING.md`.
- **L6 Assets:** `docs/readme/*.svg`/`app-icon-512.png` have no stated licence (`NOTICE.md` covers GeckoView only).
- **L7 Permissions:** `CAMERA`, `RECORD_AUDIO`, fine/coarse location, `RECEIVE_BOOT_COMPLETED` are broad for a browser; confirm each is requested only on page demand and list them in PRIVACY.
- **L8 Proguard:** `proguard-rules.pro:15` keeps all of `app.zen.browser.ui.**` (disables shrinking for UI); tighten with a release build to compare size.
- **L10 Community files:** no `CODE_OF_CONDUCT`, no issue templates. Agent tooling (`.claude/skills/`, `.impeccable/`, `orchestration/`, `CLAUDE.md`) is tracked in the public tree; it is the source of the PII in S5, so decide it belongs there or keep scrubbing.
- **L9 `fission.autostart=false`** (`GeckoPrefs.kt:19-21`) disables site isolation; disclosed in DECISIONS, mention in SECURITY.md.

---

## 4. Verified OK
- No secrets or keystores tracked or in history; `.gitignore` covers `local.properties`, `*.jks`, `*.keystore`, `keystore.properties`, `/orchestration/runs/`.
- `usesCleartextTraffic="false"` (`AndroidManifest.xml:48`); only `MainActivity` and the DUMP-guarded `DbBackupReceiver` are exported (`:61,141-144`); `ZenFileProvider` is `exported=false`.
- Intent handling opens only http(s) (`IncomingIntent.kt` and `MainActivity.kt:268-273`, `ExternalLinksTest` for `intent:` clean-up).
- Update check is hardened (own client, no redirects, tag regex) (`ReleaseUpdates.kt:40-45,98`).
- Migrations 1->4 registered, no destructive fallback (`ZenDatabase.kt:73`).
- CI is green on master; permissions are least-privilege. Contradiction to fix: `AGENTS.md:23` still says "No CI workflows (removed on purpose, DECISIONS 2026-12-16)" while `ci.yml` is tracked and DECISIONS 2026-12-19 (`:120`) keeps it.
- Verified by the reviewer: no APK, keystore or large binary is tracked (443 files, largest a 178 KB PNG; only jars are two wrapper jars under `archive/`); minSdk 26 / targetSdk 37; GeckoView 162.0.20261214.

## 5. This week's five areas

| Area (PR / commit) | Follow-up risks | Test coverage |
|---|---|---|
| Search speed (#5, `ad22780`) | `privatePasscode` is a plain `var` read on another thread (`MainViewModel.kt:162,302-305`); per-keystroke `instr` scan unchanged, benchmarks opt-in; no network suggestion calls (good) | Ranking covered (`AddressSuggestionsRankingTest.kt:39`); no regression gate |
| Memory (#6, `d4a5660`) | `page.recycle()` inside `ThumbnailStore.save()` (`:47`) relies on the caller not reusing the bitmap; failed compress still keeps the image in memory and vanishes at the next trim; `closeSessions` at RUNNING_LOW while visible can lose page state when `saveState()` is null (`TrimMemory.kt:19-23`, `MainViewModel.kt:1081-1090`); `deleted` set never shrinks (`ThumbnailStore.kt:33,75`) | `TrimMemoryTest` tests the level mapping only; `ThumbnailDeletionTest` delete only |
| Backup (#9, `6fb4000`) | S0 above; the checkpoint is best-effort (`DbBackup.kt:90-101`) and the copy can race with writes (`ZenBackupAgent.kt:31-34`); `DbBackupReceiver` copies DB + prefs in plain text to external app dir, DUMP-guarded | `DbCheckpointTest`, `BackupRulesTest` (names and flags only) |
| Share sheet (#10, `58e844e`) | S7 truncated URL; a shared text equal to the passcode is silently dropped (`MainViewModel.kt:472-474`); any app can open a tab (`exported=true`, no throttle) | `IncomingIntentTest` (10 cases, pure function); Activity path, replay flag and manifest filters untested |
| README (#8, `c1d4943`) | B1, B5, S0 claims; static version chips go stale (`README.md:14-19`); screenshots are placeholders; website link not checked (no network); trademark S11 | none (docs) |

---

## 6. Proposed fix PRs

| # | PR | Covers | Size | Needs |
|---|---|---|---|---|
| 1 | `chore: make gradlew work on a fresh clone` | B4 | S | none |
| 2 | `docs: v1 release notes, README install, SECURITY` | B1, S12, S13 | S | owner picks v1 wording |
| 3 | `build: single version source` | B3 | S-M | owner picks v1 number |
| 4 | `fix(backup): keep passcode and logins out of cloud backup` | S0 (+S2 related) | M | owner call on restore behaviour |
| 5 | `docs: PRIVACY.md and network capture` | B5 | M | owner's device capture |
| 6 | `feat(about): open-source licences screen + NOTICE rows` | B8 | S-M | mock first (UI rule) |
| 0 | Owner, now: delete the 11 merged branches, enable private vulnerability reporting, delete old `ZEN_*` secrets, check release-asset certificates | B7, B6, S5 | S | owner |
| 7 | `chore: git identity for sessions, HEAD scrub` | B7, S5 | S | none |
| 8 | `fix(security): passcode KDF, fail-closed lock, import cap, file provider scope, strip URL logs` | S1-S4, S6, S7 | M | none |
| 9 | `chore: remove dead code and unused deps` | S8 | M | lead runs assemble |
| 10 | `chore: fix compiler warnings` | S9 | M | none |
| 11 | Signing decision | B2 | L | owner |
| 12 | `perf: thumbnail bitmap ownership and low-memory teardown` | S10 | M | none |

Suggested order: 0 (today, the repo is public), 1, 2+3 together, 4, 7, 8, 5, 6, then 9-10 (cleanup, one wave), then the v1 release.

## 7. Not verified
- No Gradle build, lint or test run; warning counts come from the latest green CI log via a digest, not from a local build.
- No network traffic capture (B5), no device check of Auto Backup or restore, no check of the website (`README.md:10,73`) or of the release APK checksum.
- 10 of the 12 `docs/ux-audit-2026-12-15/` screenshots, `orchestration/RUNS.md` line by line, `orchestration/archive/` and `archive/` contents were not read.
- Dead-code results come from grep and can miss reflection, Hilt wiring and Compose previews; unused-dependency claims need a build.
- Resolved dependency licences were not checked.
- `android.permission.DUMP` protection level not confirmed.
- Whether `createNewTab(url)` can open into a locked private workspace was not confirmed.
- `refs/pull/*` retention on GitHub is inference from how GitHub works.
