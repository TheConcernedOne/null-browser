# Task: Migrate Room and Hilt annotation processing from KAPT to KSP (roadmap 0.2)

> Status: **SUPERSEDED by `003-toolchain-agp9-ksp.md`** (roadmap 0.5). Folded in by user decision, 2026-12-12. It won't run on its own. When the 0.5 brief (AGP 9 / Gradle 9 / Kotlin + KSP) is written, reuse this brief's context, constraints and acceptance criteria, and re-check the line numbers against the current files.
> Update 2026-12-12 (task 0.1): KAPT and assemble are already green (BUG-001 is stale). This brief is now tech-debt cleanup, not a blocker fix, and it may be folded into roadmap 0.5. If it runs, the baseline is green: the assemble must STAY green, and the "fallout" source edits should be zero.

## Goal
`:app:assembleGeckoviewDebug` is blocked in KAPT (BUG-001). Under the current pins (Kotlin 2.1.21, Room 2.7.2, Hilt 2.55, AGP 8.7.2), replace KAPT with KSP for both Room and Hilt. Remove the `kapt` plugin and its configuration entirely. The goal is a green debug build without changing Kotlin, AGP, Gradle or compileSdk. Those are upgraded later, in roadmap 0.5/0.6.

## Context
- Relevant files:
  - `build.gradle.kts:6,8`: Hilt plugin 2.55 and the `org.jetbrains.kotlin.kapt` plugin 2.1.21, both `apply false`.
  - `settings.gradle.kts:11-31`: the `eachPlugin` pins. The kapt mapping is at lines 22-24; add a KSP plugin pin in the same style.
  - `gradle.properties:12-13`: `kapt.use.worker.api=false`. Also `:33` (Kotlin 2.1.21), `:47` (roomVersion 2.7.2) and `:50` (hiltVersion 2.55).
  - `app/build.gradle.kts`:
    - `:6` applies kapt.
    - `:148` and `:156` are the `kapt(...)` dependencies.
    - `:214-219` is the `kapt {}` block, with `room.schemaLocation`.
    - `:221-229` forces kotlin-stdlib/reflect to 2.1.21.
    - `:29` disables DataBinding.
  - `app/src/main/java/app/zen/browser/db/ZenDatabase.kt:37` sets `exportSchema = true`, so a schema location is required.
- Known facts:
  - BUG-001 (`orchestration/BUGLOG.md`): the reported error is that Room's KAPT processor rejects Kotlin metadata 2.1.0. The `@HiltViewModel` "cannot find symbol" errors cascade from it.
  - `docs/archive/kapt-investigation/ZEN_MOBILE_KSP2_MIGRATION_FEASIBILITY_REPORT.md:12` called KSP blocked by DataBinding. That blocker is gone: DataBinding is disabled (`app/build.gradle.kts:29`) and unused (`docs/archive/kapt-investigation/ZEN_MOBILE_DATABINDING_MODULE_ISOLATION_REPORT.md:12`).
  - The code has no `@HiltWorker`/`@AssistedInject` usages (grep), so no `androidx.hilt:hilt-compiler` processor is needed.
  - Room 2.7.x and Hilt 2.55 support KSP. This is inferred from scouting; confirm it by building.
- Do NOT read: the root `*.txt`/`*.log` dumps, `app/build/`, `archive/`.

## Constraints
- Sandbox: workspace-write. Files you may change:
  - `build.gradle.kts`
  - `settings.gradle.kts`
  - `gradle.properties` (remove kapt-only properties)
  - `app/build.gradle.kts`
  - `app/schemas/**` (generated)
  - Kotlin sources, ONLY for fallout of the processor switch, and each such change must be justified in findings.
- Approved version change: ADD the KSP plugin (`com.google.devtools.ksp`) at the version matching Kotlin 2.1.21 (the `2.1.21-x.y.z` line). Keep Room 2.7.2 and Hilt 2.55. If KSP truly requires a patch bump of either, stop and return `needs_input` with evidence.
- Do NOT change Kotlin, AGP, Gradle, compileSdk/targetSdk, GeckoView or Compose versions. Don't add or remove other dependencies. Don't touch the `*.bak`, `*_fixed.kt` or `*.diff` files.
- Set the Room schema location via `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`, or via the Room Gradle plugin only if it adds no new plugin beyond KSP. Prefer `ksp { arg(...) }`.
- Leave the `configurations.all { force(...) }` block (`app/build.gradle.kts:221-229`) in place unless it breaks KSP. If you remove it, say why.
- Don't commit. Follow AGENTS.md. Search BUGLOG.md before starting and append an entry when done.

## Acceptance criteria
- [ ] No `kapt` plugin, `kapt(...)` dependency, `kapt {}` block or `kapt.*` property remains: `git grep -n -i kapt -- '*.kts' gradle.properties` returns nothing.
- [ ] `.\orchestration\bin\verify-build.ps1 -Tasks ':app:kspGeckoviewDebugKotlin'` succeeds, and its summary is quoted.
- [ ] `.\orchestration\bin\verify-build.ps1` (`:app:assembleGeckoviewDebug`) succeeds, its summary is quoted, and the APK path is reported.
- [ ] The Room schema JSON is generated under `app/schemas/`.
- [ ] Both `ksp("androidx.room:room-compiler:$room")` and `ksp("com.google.dagger:hilt-compiler:$hilt")` are present.
- [ ] A BUGLOG.md entry is appended: it updates BUG-001 (fixed by the KSP migration) or adds a new BUG entry for any new failure. Include what did not work.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`.
