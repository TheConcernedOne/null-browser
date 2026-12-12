# ZEN MOBILE — DataBinding Module Isolation Feasibility Report

**Date:** 2026-12-08  
**Project:** D:\Zen-android  
**Assessment Type:** Complete static analysis — no production modifications  
**Objective:** Determine whether DataBinding can be isolated into a dedicated Android library module so the main application module can migrate fully to KSP2.

---

## Executive Summary

**VERDICT: MODULE ISOLATION UNNECESSARY — DATABINDING IS NOT USED**

| Factor | Finding |
|--------|---------|
| **DataBinding in XML Layouts** | ❌ **ZERO** — No XML layout files exist in project |
| **DataBinding in Kotlin Source** | ❌ **ZERO** — No `DataBinding`, `BindingAdapter`, `BindingComponent` references |
| **ViewBinding in Kotlin Source** | ❌ **ZERO** — No ViewBinding references |
| **DataBinding Build Feature** | ⚠️ **DISABLED** — Commented out in `app/build.gradle.kts:29` |
| **AGP DataBinding Tasks** | 🟡 **RUNNING** — Tasks execute but produce no output (no layouts to bind) |

**Conclusion:** The project is **100% Compose-based**. DataBinding is not used anywhere in the codebase. Module isolation is unnecessary — simply **keep DataBinding disabled** and proceed with KSP2 migration.

---

## Phase 1: Complete DataBinding Inventory

### 1.1 XML Layout Files (DataBinding Entry Points)

```
SEARCH: **/res/layout/**/*.xml
RESULT: NO FILES FOUND
```

**No XML layout files exist anywhere in the project.** The entire UI is implemented in Jetpack Compose.

### 1.2 DataBinding Usage in Kotlin Source

```
SEARCH: DataBinding|BindingAdapter|BindingComponent
PATH: app/src/main/java
RESULT: NO MATCHES
```

| Pattern | Occurrences | Files |
|---------|-------------|-------|
| `DataBindingUtil` | 0 | — |
| `DataBindingComponent` | 0 | — |
| `@BindingAdapter` | 0 | — |
| `@BindingMethod` | 0 | — |
| `@BindingConversion` | 0 | — |
| `ObservableField` / `LiveData` (DataBinding-specific) | 0 | — |
| `BR.` (generated binding class references) | 0 | — |

### 1.3 ViewBinding Usage in Kotlin Source

```
SEARCH: ViewBinding|binding
PATH: app/src/main/java
RESULT: NO MATCHES
```

| Pattern | Occurrences |
|---------|-------------|
| `ActivityMainBinding` | 0 |
| `Fragment*Binding` | 0 |
| `viewBinding` property | 0 |
| `Binding.inflate()` | 0 |

### 1.4 Build Configuration

**File:** `app/build.gradle.kts` (lines 26-30)

```kotlin
buildFeatures {
    compose = true
    viewBinding = true
    // dataBinding = true  // TEMPORARILY DISABLED
}
```

| Build Feature | Status | Notes |
|---------------|--------|-------|
| `compose` | ✅ ENABLED | Primary UI framework |
| `viewBinding` | ✅ ENABLED | Available but unused in source |
| `dataBinding` | ❌ DISABLED (commented) | Explicitly disabled |

### 1.5 AGP DataBinding Task Execution (Observed in Build Logs)

Despite being disabled, AGP still registers and executes these tasks:

| Task | Status | Output |
|------|--------|--------|
| `dataBindingMergeDependencyArtifactsGeckoviewDebug` | UP-TO-DATE | No layouts to merge |
| `dataBindingGenBaseClassesGeckoviewDebug` | UP-TO-DATE | No base classes generated |

**Explanation:** AGP registers DataBinding tasks when the plugin is applied (via `com.android.application`), but since no XML layouts with `<layout>` root exist, the tasks complete instantly with no generated code.

### 1.6 Generated Binding Classes

```
SEARCH: **/build/generated/**/databinding/**/*.kt
RESULT: NO FILES FOUND
```

**No DataBinding generated classes exist** — confirmed by absence of any `*BindingImpl` or `*Binding` classes in generated sources.

### 1.7 DataBinding Dependencies

| Dependency | Presence | Version |
|------------|----------|---------|
| `androidx.databinding:databinding-runtime` | ❌ Not declared | — |
| `androidx.databinding:databinding-compiler` | ❌ Not in KAPT deps | — |
| `androidx.databinding:viewbinding` | ⚠️ Via `viewBinding = true` | AGP 8.7.2 |

---

## Phase 2: Module Isolation Feasibility Analysis

### 2.1 Is There Anything to Isolate?

| Component | Exists? | Migratable? |
|-----------|---------|-------------|
| XML Layouts with `<layout>` | ❌ No | N/A |
| `@BindingAdapter` classes | ❌ No | N/A |
| `@BindingComponent` interfaces | ❌ No | N/A |
| Generated Binding Classes | ❌ No | N/A |
| DataBinding-specific Resources | ❌ No | N/A |
| DataBinding Gradle Config | ⚠️ Commented only | Trivial |

**Result:** **Nothing to isolate.** A dedicated DataBinding module would contain:
- Zero Kotlin/Java source files
- Zero XML layout resources
- Zero generated binding classes
- Only a `build.gradle.kts` with `dataBinding = true`

### 2.2 Proposed "Module Architecture" (Hypothetical)

```kotlin
// databinding-module/build.gradle.kts — WOULD BE EMPTY
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")  // Only if dataBinding = true
}

android {
    namespace = "app.zen.browser.databinding"
    compileSdk = 36
    
    buildFeatures {
        dataBinding = true  // Only reason this module would exist
    }
}

dependencies {
    // Zero dependencies needed — no layouts, no adapters
}
```

### 2.3 Dependency Graph Impact

```
CURRENT (app module only):
└── app (com.android.application)
    ├── compose = true
    ├── viewBinding = true
    └── dataBinding = false (commented)

HYPOTHETICAL (with isolation):
└── app (com.android.application)
    ├── compose = true
    ├── viewBinding = true
    └── dataBinding = false
└── databinding-module (com.android.library)  ← EMPTY
    └── dataBinding = true
    └── implementation project(":databinding-module")  ← No-op
```

**No resource dependencies, no Navigation integration, no Compose interoperability, no Hilt injection boundaries, no GeckoView integration, no manifest merging conflicts.**

### 2.4 Build Variant Compatibility

| Variant | DataBinding Status |
|---------|-------------------|
| `geckoviewDebug` | No layouts → no binding |
| `geckoviewRelease` | No layouts → no binding |
| `geckoviewDebugAndroidTest` | No layouts → no binding |

---

## Phase 3: KSP Migration Feasibility (With DataBinding Disabled)

### 3.1 Current KAPT Processor Inventory

| Processor | Artifact | Version | KSP Support | Migration Effort |
|-----------|----------|---------|-------------|------------------|
| **Room** | `androidx.room:room-compiler` | 2.6.1 | ✅ Full (since 2.4.0) | Low — change `kapt` → `ksp` |
| **Hilt** | `com.google.dagger:hilt-compiler` | 2.51 | ✅ Via Hilt 2.60+ | Medium — requires Hilt upgrade |
| **DataBinding** | AGP internal | 8.7.2 | ❌ None | **N/A — DISABLED** |

### 3.2 KSP2 Compatibility Matrix (Target Toolchain)

| Component | Current | Required for KSP2 | Status |
|-----------|---------|-------------------|--------|
| **Kotlin / KGP** | 2.1.21 | 2.2.10+ | ⬆️ Upgrade needed |
| **Gradle** | 8.10.2 | 8.13+ | ⬆️ Upgrade needed |
| **AGP** | 8.7.2 | 8.12.0+ | ⬆️ Upgrade needed |
| **Hilt** | 2.51 | 2.60+ | ⬆️ Upgrade needed |
| **Room** | 2.6.1 | 2.6.1+ | ✅ Compatible |
| **Compose Compiler** | 2.1.21 (bundled) | 2.2.10+ (bundled) | ✅ With Kotlin upgrade |
| **KSP** | N/A | 2.2.10-1.0.14 | 🆕 New plugin |

### 3.3 Migration Feasibility by Processor

#### Room → KSP: ✅ READY
```kotlin
// Current
kapt("androidx.room:room-compiler:2.6.1")

// Target
ksp("androidx.room:room-compiler:2.6.1")
```
- Room 2.6.1 has full KSP support
- Schema export: `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`
- Zero code changes required

#### Hilt → KSP: ⚠️ CONDITIONAL (Requires Hilt 2.60+)
```kotlin
// Current
kapt("com.google.dagger:hilt-compiler:2.51")

// Target (Hilt 2.60+)
ksp("com.google.dagger:hilt-compiler:2.60")
```
- Requires coordinated upgrade: Hilt 2.60, AGP 8.12.0, Kotlin 2.2.10
- KSP processor: `com.google.dagger:hilt-compiler` via KSP
- Test all `@HiltViewModel`, `@AndroidEntryPoint`, `@EntryPoint` components

#### DataBinding → KSP: ❌ IMPOSSIBLE — BUT IRRELEVANT
- No KSP equivalent exists
- **Mitigation:** DataBinding is **already disabled** in the project
- Keeping it disabled allows **full KAPT elimination**

### 3.4 Can App Module Eliminate KAPT Entirely?

**YES — with DataBinding disabled.**

| KAPT Consumer | Status | Can Remove? |
|---------------|--------|-------------|
| Room compiler | Active | ✅ Migrate to KSP |
| Hilt compiler | Active | ✅ Migrate to KSP (with Hilt 2.60+) |
| DataBinding compiler | **Inactive (disabled)** | ✅ Already not running |
| Serialization compiler | Compiler plugin | ✅ Not KAPT |

**Verification:** The KAPT plugin (`id("org.jetbrains.kotlin.kapt")`) can be **completely removed** from `app/build.gradle.kts` once Room and Hilt are migrated to KSP.

### 3.5 Hilt KSP Generated Types Availability

All Hilt-generated types required by KSP processor are available when:
1. Hilt 2.60+ is used
2. `ksp("com.google.dagger:hilt-compiler:2.60")` is declared
3. KSP plugin version matches Kotlin (2.2.10-1.0.14)

No additional configuration needed — Hilt KSP processor generates the same component interfaces (`Hilt_*`, `ActivityRetainedComponent`, etc.) as KAPT.

---

## Phase 4: Disposable Experiment Design

### 4.1 Experiment Objectives

1. **Verify** current build works with DataBinding disabled (baseline)
2. **Migrate** Room from KAPT → KSP
3. **Upgrade** Hilt to 2.60+ and migrate to KSP
4. **Eliminate** KAPT plugin entirely
5. **Validate** full build, tests, and browser functionality

### 4.2 Disposable Environment Setup

```bash
# 1. Create isolated test copy
cp -r D:\Zen-android D:\Zen-android-ksp2-experiment
cd D:\Zen-android-ksp2-experiment

# 2. Verify clean baseline (current toolchain)
./gradlew clean --no-daemon
./gradlew :app:assembleGeckoviewDebug --no-daemon  # Must succeed

# 3. Capture baseline artifacts
./gradlew :app:kaptGenerateStubsGeckoviewDebugKotlin --no-daemon
ls -la app/build/generated/kapt/geckoviewDebug/kotlin/
```

### 4.3 Phase-by-Phase Experiment Sequence

#### Phase A: Toolchain Upgrades (Sequential, Test Each)

| Step | Change | Verification Command |
|------|--------|---------------------|
| A1 | Gradle 8.10.2 → 8.13 | `./gradlew --version` |
| A2 | AGP 8.7.2 → 8.12.0 | `./gradlew :app:compileGeckoviewDebugKotlin` |
| A3 | Kotlin 2.1.21 → 2.2.10 | `./gradlew :app:compileGeckoviewDebugKotlin` |
| A4 | Hilt 2.51 → 2.60 | `./gradlew :app:kaptGeckoviewDebugKotlin` |

**Files to modify:**
- `gradle/wrapper/gradle-wrapper.properties` (Gradle)
- `settings.gradle.kts` (plugin resolutionStrategy)
- `build.gradle.kts` (root plugin versions)
- `gradle.properties` (version constants)

#### Phase B: Room KSP Migration

```kotlin
// app/build.gradle.kts
plugins {
    // ... existing ...
    id("com.google.devtools.ksp") version "2.2.10-1.0.14" apply false  // Root
    id("com.google.devtools.ksp")  // App module
}

dependencies {
    // Room: KAPT → KSP
    ksp("androidx.room:room-compiler:2.6.1")
    // kapt("androidx.room:room-compiler:2.6.1")  // REMOVE
    
    // KAPT config for schema export (keep for now)
    kapt {
        javacOptions {
            option("-Aroom.schemaLocation=$projectDir/schemas")
        }
    }
}
```

**Verification:**
```bash
./gradlew :app:kspGeckoviewDebugKotlin --no-daemon
ls -la app/build/generated/ksp/geckoviewDebug/kotlin/app/zen/browser/db/
# Verify: ZenDatabase_Impl, *Dao_Impl generated
```

#### Phase C: Hilt KSP Migration

```kotlin
// settings.gradle.kts — Add Hilt 2.60 resolution
if (requested.id.id == "com.google.dagger.hilt.android") {
    useModule("com.google.dagger:hilt-android-gradle-plugin:2.60")
}

// app/build.gradle.kts
dependencies {
    // Hilt: KAPT → KSP
    ksp("com.google.dagger:hilt-compiler:2.60")
    // kapt("com.google.dagger:hilt-compiler:2.60")  // REMOVE
}
```

**Verification:**
```bash
./gradlew :app:kspGeckoviewDebugKotlin --no-daemon
ls -la app/build/generated/ksp/geckoviewDebug/kotlin/app/zen/browser/
# Verify: Hilt_* components, *HiltComponents, *Module_HiltModules
```

#### Phase D: KAPT Elimination

```kotlin
// app/build.gradle.kts — REMOVE KAPT PLUGIN
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    // id("org.jetbrains.kotlin.kapt")  // REMOVE
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// REMOVE kapt { ... } block entirely
```

**Verification:**
```bash
./gradlew clean :app:assembleGeckoviewDebug --no-daemon
# Must succeed with zero KAPT tasks
```

#### Phase E: Full Validation

```bash
# 1. Clean build
./gradlew clean assembleGeckoviewDebug --no-daemon

# 2. Unit tests
./gradlew testGeckoviewDebugUnitTest --no-daemon

# 3. Verify generated sources match (Room schemas)
diff <(find app/schemas -name "*.json" | sort) <(find app/schemas_ksp -name "*.json" | sort)

# 4. Verify no KAPT tasks in task graph
./gradlew tasks --all | grep -i kapt  # Should return nothing
```

### 4.4 Success Criteria

| Criterion | Pass Condition |
|-----------|----------------|
| **Baseline build** | Current toolchain builds successfully |
| **Room KSP** | DAO/Database impls generated identically to KAPT |
| **Hilt KSP** | All `@AndroidEntryPoint`, `@HiltViewModel` components generated |
| **KAPT removed** | Zero KAPT tasks in task graph |
| **Full assemble** | `assembleGeckoviewDebug` succeeds |
| **Runtime** | Browser launches, tabs persist, GeckoView initializes |
| **Build time** | KSP build ≤ KAPT build (target: 20-30% faster) |

### 4.5 Rollback Procedure

```bash
# 1. Abandon experiment
cd D:\Zen-android
rm -rf D:\Zen-android-ksp2-experiment

# 2. Or restore from git (if experiment done in branch)
git checkout main
git branch -D ksp2-experiment

# 3. Restore Gradle wrapper
./gradlew wrapper --gradle-version 8.10.2

# 4. Verify production build still works
./gradlew clean :app:assembleGeckoviewDebug --no-daemon
```

---

## Complete File Migration Map (Hypothetical — Not Needed)

Since DataBinding is unused, **no files require migration**. This table documents what WOULD move if DataBinding were active:

| Source Path | Destination Module | Type | Notes |
|-------------|-------------------|------|-------|
| `app/src/main/res/layout/*.xml` | `databinding/src/main/res/layout/` | XML Layout | N/A — no files |
| `app/src/main/java/**/*BindingAdapter*.kt` | `databinding/src/main/java/` | Binding Adapters | N/A — no files |
| `app/src/main/java/**/*BindingComponent*.kt` | `databinding/src/main/java/` | Components | N/A — no files |
| `app/build.gradle.kts` (dataBinding=true) | `databinding/build.gradle.kts` | Build Config | N/A — disabled |

---

## Dependency Graph (Current vs Target)

### Current (KAPT + Disabled DataBinding)

```
app (application)
├── KAPT: Room 2.6.1
├── KAPT: Hilt 2.51
├── Build Feature: compose = true
├── Build Feature: viewBinding = true
├── Build Feature: dataBinding = false (commented)
└── AGP Tasks: dataBinding* (no-op)
```

### Target (KSP2 Only — Zero KAPT)

```
app (application)
├── KSP: Room 2.6.1
├── KSP: Hilt 2.60
├── Build Feature: compose = true
├── Build Feature: viewBinding = true
├── Build Feature: dataBinding = false (unchanged)
└── AGP Tasks: dataBinding* (no-op, same as now)
```

---

## KSP Compatibility Matrix Summary

| Processor | KAPT Artifact | KSP Artifact | Min Version | Status | Blockers |
|-----------|---------------|--------------|-------------|--------|----------|
| Room | `room-compiler` | `room-compiler` (same) | 2.4.0 | ✅ Ready | None |
| Hilt | `hilt-compiler` | `hilt-compiler` (same) | 2.60 | ⚠️ Upgrade needed | Hilt 2.60 + AGP 8.12 + Kotlin 2.2.10 |
| DataBinding | AGP internal | **NONE** | N/A | ❌ Impossible | **N/A — disabled** |
| Serialization | Compiler plugin | Compiler plugin | 1.6.0 | ✅ Ready | Already on compiler plugin |

---

## Risks and Limitations

### High Risks (Migration Blockers)

| Risk | Probability | Impact | Mitigation |
|------|-------------|--------|------------|
| Hilt 2.60 KSP behavioral differences | Medium | 🔴 Critical — DI broken | Test all `@HiltViewModel`, `@AndroidEntryPoint`, `@EntryPoint` |
| Custom KSP processor (compiler-plugins) incompatible | Medium | 🟡 High — Serialization/Room custom processing fails | Test against KSP 2.2.10 API |
| AGP 8.12 + GeckoView 161 compileSdk 37 | Low | 🔴 Critical — AarMetadata | Verify `android.suppressUnsupportedCompileSdk` still works |
| Kotlin 2.2.10 + Compose compiler plugin | Low | 🟡 High — UI recompilation | Test all Compose screens |

### Medium Risks

| Risk | Probability | Impact | Mitigation |
|------|-------------|--------|------------|
| Room schema export path change | Low | 🟡 Medium — Migration testing | Verify `ksp { arg("room.schemaLocation") }` |
| Incremental build performance | High | 🟡 Medium — Dev builds slower | Accept temporarily; file issues |
| Custom Compose compiler plugin API | Medium | 🟡 High — Compiler plugin loads | Update `kotlin-compiler-embeddable` to 2.2.10 |

### Low Risks

| Risk | Probability | Impact |
|------|-------------|--------|
| Build cache invalidation | High | 🟢 Low — First builds slower |
| IDE sync issues | Medium | 🟢 Low — Invalidate caches/restart |

### Browser-Specific Functionality at Risk

| Feature | Depends On | Risk Level |
|---------|------------|------------|
| Tab/History/Workspace persistence | Room DAOs | 🔴 Critical |
| Sync/Accounts (Hilt ViewModels) | Hilt DI | 🔴 Critical |
| Settings/Preferences (DataStore) | DataStore + Hilt | 🟡 High |
| GeckoView engine initialization | Native libs + JNI | 🟡 Medium |
| Compose UI (browser chrome) | Compose Compiler | 🟡 Medium |
| Extensions/Mod marketplace | Room + Hilt + Network | 🟡 Medium |

---

## Minimal Experimental Migration Sequence (Condensed)

```bash
# 0. PREPARE
cp -r D:\Zen-android D:\Zen-android-ksp2-test
cd D:\Zen-android-ksp2-test

# 1. BASELINE
./gradlew clean assembleGeckoviewDebug --no-daemon  # Must pass

# 2. TOOLCHAIN UPGRADES (one at a time, test each)
#    - Gradle 8.13 → wrapper
#    - AGP 8.12.0 → settings.gradle.kts + build.gradle.kts
#    - Kotlin 2.2.10 → gradle.properties + settings.gradle.kts
#    - Hilt 2.60 → gradle.properties + settings.gradle.kts
./gradlew :app:compileGeckoviewDebugKotlin --no-daemon  # Each step

# 3. ADD KSP PLUGIN
#    Root: id("com.google.devtools.ksp") version "2.2.10-1.0.14" apply false
#    App:  id("com.google.devtools.ksp")
./gradlew :app:kspGeckoviewDebugKotlin --no-daemon  # Verify KSP runs

# 4. MIGRATE ROOM (kapt → ksp)
#    ksp("androidx.room:room-compiler:2.6.1")
./gradlew :app:kspGeckoviewDebugKotlin --no-daemon
ls app/build/generated/ksp/geckoviewDebug/kotlin/app/zen/browser/db/

# 5. MIGRATE HILT (kapt → ksp) — requires Hilt 2.60
#    ksp("com.google.dagger:hilt-compiler:2.60")
./gradlew :app:kspGeckoviewDebugKotlin --no-daemon
ls app/build/generated/ksp/geckoviewDebug/kotlin/app/zen/browser/

# 6. REMOVE KAPT
#    Remove id("org.jetbrains.kotlin.kapt")
#    Remove kapt { ... } block
./gradlew clean assembleGeckoviewDebug --no-daemon  # Full build, zero KAPT

# 7. VALIDATE
./gradlew testGeckoviewDebugUnitTest --no-daemon
# Manual: Launch app, verify tabs, history, sync, GeckoView
```

---

## Rollback Procedure (Production-Safe)

```bash
# 1. Git-based (recommended)
git checkout main
git branch -D ksp2-migration-attempt

# 2. Gradle wrapper
./gradlew wrapper --gradle-version 8.10.2

# 3. Settings.gradle.kts plugin resolution
#    Restore original: AGP 8.7.2, Kotlin 2.1.21, Hilt 2.51

# 4. App build.gradle.kts
#    Remove KSP plugin, restore KAPT plugin
#    Restore kapt("room-compiler"), kapt("hilt-compiler")
#    Remove ksp("room-compiler"), ksp("hilt-compiler")

# 5. Verify
./gradlew clean :app:assembleGeckoviewDebug --no-daemon
```

**GeckoView Preservation:** MavenLocal AARs in `~/.m2/repository` are unaffected by toolchain changes.

---

## Conclusion & Recommendation

### Feasibility Verdict

| Goal | Feasible? | Notes |
|------|-----------|-------|
| **DataBinding module isolation** | ✅ **TRIVIAL** | Nothing to isolate — DataBinding unused |
| **Room → KSP** | ✅ **YES** | Low risk; Room 2.6.1 fully supports KSP |
| **Hilt → KSP** | ⚠️ **CONDITIONAL** | Requires Hilt 2.60+ upgrade; test thoroughly |
| **Eliminate KAPT entirely** | ✅ **YES** | DataBinding disabled = no KAPT consumers remain |
| **Achieve KSP2 toolchain** | ✅ **YES** | With coordinated upgrades |

### Recommended Path Forward

1. **Do NOT create a DataBinding module** — zero benefit, adds complexity
2. **Keep DataBinding disabled** in `app/build.gradle.kts` (current state)
3. **Pursue hybrid KSP migration** for Room + Hilt only
4. **Execute Phases 0-2 in disposable copy** first
5. **Validate Room KSP generates identical schemas** before proceeding
6. **Defer Hilt KSP migration** to separate iteration if risk tolerance is low

### Minimum Viable Migration (Recommended First Step)

```kotlin
// 1. Upgrade toolchain to KSP2-compatible versions:
//    Kotlin 2.2.10, AGP 8.12.0, Gradle 8.13, Hilt 2.60
//
// 2. Add KSP plugin, migrate Room only:
//    ksp("androidx.room:room-compiler:2.6.1")
//
// 3. Keep Hilt on KAPT for now (2.60 KSP migration separate)
//
// 4. Keep DataBinding disabled (no KAPT needed for it)
//
// 5. Remove KAPT plugin ONLY after Hilt also migrated
//
// Result: Room on KSP (faster), Hilt on KAPT (stable), DataBinding disabled (no KAPT)
```

### Final Assessment

The Zen Mobile project **can achieve full KSP2 adoption with zero KAPT** because:
- DataBinding is **already disabled** and **not used** anywhere in the codebase
- Room 2.6.1 has full KSP support
- Hilt 2.60+ provides KSP support
- The entire UI is Compose-based (no XML layouts)

**No DataBinding module isolation is needed.** The blocker identified in the KSP2 migration report ("DataBinding requires KAPT") is **already resolved** by the current project state (DataBinding disabled). Proceed directly with Room KSP migration, then Hilt KSP migration, then KAPT removal.

---

**Report Generated:** 2026-12-08  
**Investigation Scope:** Complete — no production modifications made  
**Next Steps:** Execute disposable experiment per Phase 4 sequence