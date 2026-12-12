# Task: Toolchain upgrade (AGP 9.5 / Gradle 9.8 / Kotlin 2.5) and KAPT to KSP (roadmap 0.5)

> Status: DONE 2026-12-12. Done by Claude, not Codex (the user's Codex quota was at 3%). Kotlin is 2.4.21, not 2.5.0 (BUG-005, user approved); every other version is as in the table.
> Supersedes `001-ksp-migration.md`, which was folded in here.

## Goal
Move the build to the current Android toolchain and replace KAPT with KSP, in one coupled step. The two can't be separated:
- AGP 9 forces Kotlin ≥2.2.10.
- AGP 9 enables built-in Kotlin, and KAPT doesn't work with built-in Kotlin.
- Hilt needs ≥2.59.1 to work with AGP 9.

compileSdk 36, GeckoView 161, the Compose BOM and Robolectric stay as they are; they move in roadmap 0.6. The goal is a green debug build and green unit tests on the new toolchain, with no app-behaviour changes.

## Target versions
From the research scout, 2026-12-12; the sources are summarized in the session record.

| Item | From → To | Note |
|---|---|---|
| Gradle wrapper | 8.10.2 → **9.8.1** | AGP 9.5 needs at least Gradle 9.6. 9.8.1 is the highest Gradle in KGP 2.5.0's tested range. |
| AGP (`com.android.application`) | 8.7.2 → **9.5.3** | Latest stable; Firefox `main` uses it with KGP 2.5.0. |
| Kotlin (compose + serialization plugins, KGP) | 2.1.21 → **2.5.0** | Required by GeckoView 162's stdlib 2.4.21 in 0.6 (inference). AGP 9 would otherwise force 2.2.10. |
| KSP (`com.google.devtools.ksp`) | (new) → **2.3.15** | From 2.3.x, KSP versions are independent of Kotlin; KSP2 is the default. |
| Hilt / Dagger | 2.55 → **2.61** | Minimum for AGP 9 is 2.59.1. Dagger KSP is stable from 2.60. |
| Room | 2.7.2 → **2.8.5** | minSdk 23 (we're at 26); KSP generates Kotlin. |
| kotlinx-serialization-json | 1.6.3 → **1.13.0** | Keeps the runtime in step with the 2.5.0 serialization compiler plugin. |

## Context
- Relevant files, each reviewed 2026-12-12:
  - `gradle/wrapper/gradle-wrapper.properties:3` (`gradle-8.10.2-all.zip`).
  - `build.gradle.kts:3-10`: root `plugins {}` with all versions. `:12-23` is an `allprojects` block that force-pins kotlin-stdlib/reflect to 2.1.21.
  - `settings.gradle.kts:11-31`: the `eachPlugin` `useModule` pins for AGP, kotlin-android, serialization, kapt, compose and Hilt.
  - `app/build.gradle.kts`:
    - `:1-8`: plugins, including `org.jetbrains.kotlin.android` and `org.jetbrains.kotlin.kapt`.
    - `:36-46`: `kotlinOptions {}`, with jvmTarget 1.8, opt-ins, the obsolete `suppressKotlinVersionCompatibilityCheck` and `-verbose`.
    - `:58-61`: compileOptions 1.8.
    - `:121-134`: `constraints {}` pinning stdlib 2.1.21.
    - `:152` and `:160`: `kapt(...)`.
    - The `kapt {}` block with `room.schemaLocation`, the `configurations.all { force(... 2.1.21) }` block and the `printArtifactPaths` debug task follow the dependencies block (around `:218-260`; re-check the lines).
  - `gradle.properties`:
    - `:10`: `kotlin.compiler.execution.strategy=in-process`
    - `:13`: `kapt.use.worker.api=false`
    - `:16`: `kotlin.verbose=true`
    - `:32-33`: the agp/kotlin version extras
    - `:47`, `:50`, `:52`: room, hilt and serialization versions
    - `:4`: jvmargs carrying the many `--add-exports jdk.compiler/...` flags added for KAPT
- Known facts:
  - The build is green today on AGP 8.7.2 / KAPT (BUG-001, `orchestration/runs/build-20261212-131233.log:67`).
  - No `@HiltWorker` / `@AssistedInject` usages (grep), so no `androidx.hilt:hilt-compiler` is needed. `androidx.hilt:hilt-navigation-compose` / `hilt-work` 1.2.0 are runtime-only.
  - No `R.*` constants in `when` branches, no `applicationVariants` / `variantFilter`, and no `kotlin.sourceSets` (grep). So AGP 9's non-const R and new-DSL defaults should not bite.
  - `ZenDatabase.kt:37` sets `exportSchema = true`, so a schema location is required.
- AGP 9 migration rules (developer.android.com/build/migrate-to-built-in-kotlin, AGP 9.0 release notes):
  - Built-in Kotlin is ON: remove `org.jetbrains.kotlin.android` from the root and module builds and from the `settings.gradle.kts` pins.
  - Replace `android { kotlinOptions {} }` with a top-level `kotlin { compilerOptions { ... } }`. `jvmTarget` now defaults to `compileOptions.targetCompatibility`.
  - KGP is aligned by declaring `org.jetbrains.kotlin.plugin.compose` / `.plugin.serialization` at 2.5.0 in the root `plugins {}`.
  - Don't use the `android.builtInKotlin=false` / `android.newDsl=false` opt-outs.
- Do NOT read: the root `*.txt`/`*.log` dumps, `app/build/`, `archive/`, `docs/archive/`.

## Constraints
- Sandbox: workspace-write. Files you may change:
  - `gradle/wrapper/gradle-wrapper.properties`
  - `build.gradle.kts`
  - `settings.gradle.kts`
  - `gradle.properties`
  - `app/build.gradle.kts`
  - Kotlin sources under `app/src/main` or `app/src/test`, ONLY for compile fallout that the orchestrator reports back to you, with each edit justified.
- **Gradle: do NOT run Gradle or gradlew** (DECISIONS 2026-12-12, BUG-003). The orchestrator builds and returns any errors via `-Resume`. Don't regenerate `gradlew`/`gradlew.bat`/`gradle-wrapper.jar`; the orchestrator does that after the first green build.
- Approved changes: exactly the versions in the table above, plus adding the KSP plugin.
  - Nothing else: Compose BOM 2024.08.00, Robolectric 4.16.1, GeckoView 161, coroutines 1.9.0, compileSdk/targetSdk 36 and all other dependencies stay as they are.
  - If something else seems to need changing, list it in `open_questions` rather than changing it.
- Required edits:
  1. Set the wrapper `distributionUrl` to `gradle-9.8.1-bin.zip`.
  2. Root `build.gradle.kts`:
     - Set AGP 9.5.3, Hilt 2.61, serialization and compose 2.5.0, and add KSP 2.3.15 (all `apply false`).
     - Remove `kotlin.android` and `kapt`.
     - Delete the `allprojects { ... force(2.1.21) }` block.
  3. `settings.gradle.kts`: update the `eachPlugin` pins to match. Remove the kotlin-android and kapt mappings, and add a KSP mapping only if one is needed. Leave the repositories alone; they are 0.6 scope.
  4. `app/build.gradle.kts`:
     - Plugins: remove `kotlin.android` and `kapt`; add `com.google.devtools.ksp`.
     - Replace `kotlinOptions` with a `kotlin { compilerOptions { } }` block. Keep the four `-opt-in` flags and drop `suppressKotlinVersionCompatibilityCheck` and `-verbose`. Keep the Java/JVM target at 1.8 unless the orchestrator reports it is rejected.
     - Change `kapt(...)` to `ksp(...)` for room-compiler and hilt-compiler.
     - Replace the `kapt {}` block with `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`.
     - Delete the stdlib `constraints {}`, the `configurations.all { force }` block, the `printArtifactPaths` task and the trailing "EXPERIMENT" comment block.
  5. `gradle.properties`:
     - Update the version extras.
     - Remove `kapt.use.worker.api`, `kotlin.verbose` and `kotlin.compiler.execution.strategy=in-process`.
     - Remove the `--add-exports/--add-opens jdk.compiler/...` entries from `org.gradle.jvmargs`, but keep `-Xmx4g -Dfile.encoding=UTF-8` and the kotlin daemon `-Xmx2g`.
     - Leave `android.suppressUnsupportedCompileSdk` and `android.enableJetifier` (0.6 scope) unless AGP 9 rejects them; in that case say so.
- Don't commit. Follow AGENTS.md. Search BUGLOG.md first (BUG-001, -002, -003). Use the Edit tool or UTF-8-safe writes for all text files (BUG-004).

## Acceptance criteria
Checked by Codex:
- [ ] `git grep -n -i -E 'kapt|kotlin\.android|kotlinOptions|2\.1\.21' -- '*.kts' gradle.properties` returns nothing.
- [ ] `ksp("androidx.room:room-compiler:$room")`, `ksp("com.google.dagger:hilt-compiler:$hilt")` and `ksp { arg("room.schemaLocation", ...) }` are present.
- [ ] `files_changed` lists only files from the allowed list.

Checked by the orchestrator after the run (Codex: don't attempt these):
- [ ] `.\orchestration\bin\verify-build.ps1` (`:app:assembleGeckoviewDebug`) gives BUILD SUCCESSFUL on Gradle 9.8.1 / AGP 9.5.3.
- [ ] `.\orchestration\bin\verify-build.ps1 -Tasks ':app:testGeckoviewDebugUnitTest'` gives BUILD SUCCESSFUL, with TabDaoTest 2/2.
- [ ] The Room schema JSON is generated under `app/schemas/`.
- [ ] Wrapper scripts are regenerated (`gradlew wrapper --gradle-version 9.8.1`); afterwards `gradlew.bat` exits 0 on success (closes BUG-002 part 2).
- [ ] The APK installs and the app opens on the user's phone: smoke steps 1–2 in `MVP.md`.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`. In `recommendations`, list anything you expect the first build to trip on.
