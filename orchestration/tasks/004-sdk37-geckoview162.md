# Task: compileSdk/targetSdk 37, GeckoView 162, Robolectric 4.18.1, AAR checks, Jetifier off, repo cleanup (roadmap 0.6)

> Status: DONE 2026-12-12 (Claude). The on-device smoke test, steps 1–2, passed (user, 2026-12-12). **Deviation:** compileSdk is **37.2**, not 37.0. GeckoView 162's own AAR metadata requires it (BUG-006). `platforms;android-37.2` was installed with user approval. Verified: assemble `build-20261212-160446.log:144` (AAR check executed, L27); unit tests `build-20261212-162637.log:58`, TabDaoTest 2/2. To be done by Claude, not Codex (the user's Codex quota is still low; their rule is that the orchestrator does the work when a Codex run would use up the limit). The brief keeps the Codex-style constraints so it can still be handed to Codex later.
> Decisions (user, 2026-12-12): D1 = B (Compose BOM deferred to 0.6b), D2 = remove Jetifier, D3 = Java 8 stays. Everything marked "D1 = A" below does not apply.

## Goal
Move the app to API 37 and the current GeckoView release, re-enable the AAR metadata checks that were switched off to hide the compileSdk mismatch, and clean up the repositories in `settings.gradle.kts`. The goal is a green debug build and green unit tests with the checks back on, and no change in app behaviour.

## Target versions
Re-verified by a research subagent on 2026-12-12. Sources: maven.mozilla.org geckoview `maven-metadata.xml` and the 162 POM; the dl.google.com AAR `aar-metadata.properties`; github.com/robolectric/robolectric/releases; github.com/google/dagger/releases; the AGP release notes.

| Item | From → To | Note |
|---|---|---|
| compileSdk | 36 → **37** (37.1 if D1 = A) | AGP 9.5.3 supports API 37 natively. Build Tools 36.0.0 is enough. `platforms;android-37.0` is installed locally, `android-37.1` is not. |
| targetSdk | 36 → **37** | Behaviour changes for API 37 apply on API 37 devices only. Covered by the smoke test. |
| GeckoView | 161.0.20261130185826 → **162.0.20261204170453** | Latest release channel. POM: kotlin-stdlib 2.4.21, androidx.core 1.19.1 (**minCompileSdk 37**, min AGP 9.1.0), lifecycle 2.11.0, collection 1.7.0, annotation 1.11.0, media3 1.11.1 (minCompileSdk 36), play-services-fido 21.3.1, snakeyaml 2.2. Nothing needs AGP newer than 9.5.3. |
| Robolectric | 4.16.1 → **4.18.1** | 4.17 is the first with SDK 37. 4.18 drops SDK 23 (minSdk is 26). The removed APIs (`AndroidVersions`, `@TextLayoutMode`, `shadows-httpclient`, `ShadowRemoteCallbackList`) are not used by `TabDaoTest`. |
| Compose BOM | **unchanged 2024.08.00** (D1 = B; bump in 0.6b) | 2026.12.00 maps to material3 1.5.0 and ui/foundation/runtime 1.13.1. **ui and foundation 1.13.1 need compileSdk 37.1** (`minCompileMinorSdk=1`). material3 1.5.0 needs 37.0. |
| Kotlin / Hilt | unchanged (2.4.21 / 2.61) | Hilt 2.61 is still the latest Dagger release, so Kotlin stays on 2.4.21 (BUG-005). |

## Decisions (user, 2026-12-12; options kept for the record)
- **D1, Compose BOM.**
  - **A:** BOM 2026.12.00 with compileSdk 37.1. This needs `platforms;android-37.1` installed (a download, done by the user or with their approval) and the AGP minor-API DSL for compileSdk. The exact DSL is unverified; the expected form is `compileSdk { version = release(37) { minorApiLevel = 1 } }`, which the orchestrator checks against the AGP 9.5 DSL docs before editing.
  - **B:** keep BOM 2024.08.00 in 0.6 and do the BOM bump as its own task (0.6b). 0.6 then needs only the installed `android-37.0`.
  - Recommendation: **B**. It keeps one variable per build and avoids the Compose 1.13 / material3 1.5 source breaks landing together with the SDK and engine bump.
- **D2, `android.enableJetifier=true`** (deprecated). No `android.support` imports in `app/src`; the only hit is the `android.support.FILE_PROVIDER_PATHS` meta-data name in `AndroidManifest.xml:145`, a string key that Jetifier doesn't need. Recommendation: **remove it in 0.6.** If a transitive dep still needs it, the build fails clearly and the line goes back.
- **D3, Java 8 source/target** (`app/build.gradle.kts:46-47`, "obsolete" warning, `build-20261212-144726.log:71-80`). Moving to 17 also moves the Kotlin `jvmTarget` (it follows `targetCompatibility` under built-in Kotlin). Recommendation: **leave it out of 0.6.** It is unrelated to the SDK/engine bump; it can be a 5-minute task later.

## Context
- Relevant files, line numbers re-checked 2026-12-12:
  - `gradle.properties`:
    - `:13`: `android.enableJetifier=true` (D2)
    - `:25`, `:27`: `compileSdk=36`, `targetSdk=36` (extras; the module hard-codes its own values, see below)
    - `:29-30`: GeckoView comment and `geckoviewVersion=161.0.20261130185826`
    - `:32-33`: the comment and `android.suppressUnsupportedCompileSdk=37,36`
    - `:47`: `composeBomVersion=2024.08.00` (D1)
  - `app/build.gradle.kts`:
    - `:11`: `compileSdk = 36`; `:16`: `targetSdk = 36`
    - `:46-47`: Java 1.8 (D3; leave unless D3 says otherwise)
    - `:50-55`: the `afterEvaluate` block that disables `check*AarMetadata`
    - `:104-105`: GeckoView comment ("downloaded to mavenLocal") and `geckoview_version`
    - `:158`: `implementation("org.mozilla.geckoview:geckoview:$geckoview_version")`
    - `:169`: `platform("androidx.compose:compose-bom:$compose_bom")`
    - `:185`: `testImplementation("org.robolectric:robolectric:4.16.1")`
  - `settings.gradle.kts`:
    - `:6`: `maven("https://maven.mozilla.org/maven2/")` in `pluginManagement`. No plugin comes from Mozilla, so this is unneeded.
    - `:32`: `mavenLocal()  // Local GeckoView AARs`
    - `:35`: maven.mozilla.org (keep this one)
    - `:36`: `maven("https://github.com/zen-browser/maven-repo/raw/main/")`
    - `:37-38`: the "Fenix nightly" comment and a second maven.mozilla.org
- Known facts:
  - Today GeckoView 161 resolves **only from `mavenLocal()`**: `~/.m2/repository/org/mozilla/geckoview/geckoview/161.0.20261130185826` exists, and there is no `org.mozilla.geckoview` entry in `D:\.gradle\caches\modules-2\files-2.1` (checked 2026-12-12). Version 162 isn't in `~/.m2`, so after the bump it must resolve from maven.mozilla.org. That is the evidence that `mavenLocal()` can go.
  - `github.com/zen-browser/maven-repo` returns 404 (GitHub API and raw URL; research 2026-12-12). It hosts nothing, so it is removed.
  - The `afterEvaluate` comment says the check was disabled because GeckoView 161 "requires compileSdk 37". At compileSdk 37 the checks should pass; with D1 = A they need 37.1.
  - `gradle.properties` still pins `coreKtxVersion=1.15.0` and `lifecycleVersion=2.8.2`. GeckoView 162 pulls core 1.19.1 and lifecycle 2.11.0 transitively; Gradle picks the higher version. Leave the pins alone in 0.6 (inference: no compile impact; check the dependency report if the build complains).
  - The build is green on 0.5 (`build-20261212-144726.log:160`, `build-20261212-151106.log:65`), and the user's smoke steps 1–2 passed on 2026-12-12.
- Do NOT read: the root `*.txt`/`*.log` dumps, `app/build/`, `archive/`, `docs/archive/`.

## Constraints
- Sandbox: workspace-write. Files you may change:
  - `gradle.properties`
  - `app/build.gradle.kts`
  - `settings.gradle.kts`
  - Kotlin sources under `app/src/main` or `app/src/test`, ONLY for compile fallout that the orchestrator reports back, with each edit justified (expected only if D1 = A).
- **Gradle: do NOT run Gradle or gradlew** (DECISIONS 2026-12-12, BUG-003). The orchestrator builds and returns any errors via `-Resume`.
- Approved changes: exactly the ones below, after the user decides D1–D3. Kotlin, Hilt, KSP, Room, AGP, Gradle and every other dependency stay as they are. If something else seems to need changing, list it in `open_questions` rather than changing it.
- Required edits:
  1. `app/build.gradle.kts`:
     - `:11` compileSdk → 37 (D1 = A: 37 with minor API level 1, in the DSL the orchestrator confirms). `:16` targetSdk → 37.
     - Delete the `afterEvaluate { ... AarMetadata ... }` block and its comment (`:50-55`).
     - `:104` comment: drop "(downloaded to mavenLocal)"; say it comes from maven.mozilla.org.
     - `:185` Robolectric → `4.18.1`.
  2. `gradle.properties`:
     - `:25`, `:27` → 37 (keep the extras in step with the module).
     - `:29-30` → `geckoviewVersion=162.0.20261204170453`, with the comment updated (no "matching Zen Desktop Firefox 161").
     - Delete `:32-33` (`android.suppressUnsupportedCompileSdk` and its comment).
     - `:47` → `2026.12.00` only if D1 = A.
     - `:13` delete (`android.enableJetifier=true`, D2).
  3. `settings.gradle.kts`:
     - Remove `:6` (maven.mozilla.org in `pluginManagement`).
     - Remove `:32` `mavenLocal()`, `:36` the zen-browser repo, and `:37-38` the duplicate maven.mozilla.org with its comment.
     - Keep `google()`, `mavenCentral()` and one `maven("https://maven.mozilla.org/maven2/")` in `dependencyResolutionManagement`. Leave the other `pluginManagement` entries alone.
  4. If D1 = A: fix only the compile errors the orchestrator reports from the Compose 1.13 / material3 1.5 upgrade. Don't migrate deprecation warnings.
- Don't commit. Follow AGENTS.md. Search BUGLOG.md first (BUG-001 to BUG-005). Use the Edit tool or UTF-8-safe writes for all text files (BUG-004).

## Acceptance criteria
Checked by Codex (or by Claude before building):
- [ ] `git grep -n -E 'mavenLocal|zen-browser/maven-repo|suppressUnsupportedCompileSdk|AarMetadata|4\.16\.1|161\.0\.' -- '*.kts' gradle.properties` returns nothing.
- [ ] `git grep -c 'maven.mozilla.org' -- settings.gradle.kts` gives `1`.
- [ ] `compileSdk = 37` (or the 37.1 form) and `targetSdk = 37` are in `app/build.gradle.kts`; `geckoviewVersion=162.0.20261204170453` is in `gradle.properties`.
- [ ] `files_changed` lists only files from the allowed list.

Checked by the orchestrator (Codex: don't attempt these):
- [ ] Before building: if D1 = A, `platforms;android-37.1` is installed.
- [ ] `.\orchestration\bin\verify-build.ps1` (`:app:assembleGeckoviewDebug`) gives BUILD SUCCESSFUL, and the log shows `checkGeckoviewDebugAarMetadata` **executed** (not SKIPPED or disabled) and passing.
- [ ] The log shows GeckoView 162 downloaded from maven.mozilla.org (or `:app:dependencies --configuration geckoviewDebugRuntimeClasspath` resolves `org.mozilla.geckoview:geckoview:162.0.20261204170453`).
- [ ] `.\orchestration\bin\verify-build.ps1 -Tasks ':app:testGeckoviewDebugUnitTest'` gives BUILD SUCCESSFUL, with TabDaoTest 2/2 on Robolectric 4.18.1.
- [ ] No new `w:` warnings beyond the deprecations already listed in BUG-005 / STATE (D1 = B); with D1 = A, new deprecations are listed in STATE, not fixed.
- [ ] On the user's phone: the APK installs, cold start reaches the address bar, and `https://example.com` loads (smoke steps 1–2 in `MVP.md`), now on GeckoView 162.

## Risks
- **AndroidX transitive bumps from GeckoView 162:** core 1.19.1, lifecycle 2.11.0, collection 1.7.0 and annotation 1.11.0 replace the app's lower pins at runtime. They may raise new deprecation warnings, or a behaviour change (lifecycle) could show up. The project's own `lifecycle-*` 2.8.2 artifacts get bumped to 2.11.0 by lifecycle's group constraints (inference).
- **Compose BOM (D1 = A):** material3 1.5 has source breaks: Slider/RangeSlider signatures, `TopAppBarDefaults.*ScrollBehavior` taking `ScrollableState`, `ExposedDropdownMenu` as a scope extension, and ModalBottomSheet PartiallyExpanded behaviour. There are older deprecations too (`Divider`, `menuAnchor()`, `rememberRipple`, `ClickableText`; unverified against the release notes). `SettingsActivity.kt` and `MainActivity.kt` are the heaviest Compose users. The project also needs compileSdk 37.1 and a minor-API DSL that hasn't been verified yet.
- **targetSdk 37 behaviour changes** (edge-to-edge, background limits and similar) can change UI at runtime without a compile error. Only the smoke test catches them.
- **Cold resolve:** GeckoView 162 (large AARs) and Robolectric's `android-all` for SDK 37 are new downloads, so the first build will be slow.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`. In `recommendations`, list anything you expect the first build to trip on.
