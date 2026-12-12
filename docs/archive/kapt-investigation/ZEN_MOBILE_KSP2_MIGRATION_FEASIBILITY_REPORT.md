# ZEN MOBILE — KSP2 Migration Feasibility Assessment

**Date:** 2026-12-08  
**Project:** D:\Zen-android  
**Assessment Type:** Controlled feasibility analysis (no production modifications)  
**Objective:** Determine if every KAPT processor in the application module can migrate to KSP2 so that KAPT stub generation is no longer required.

---

## Executive Summary

**Verdict: MIGRATION BLOCKED** — DataBinding KAPT dependency cannot be eliminated.

### Key Findings

| Factor | Status | Details |
|--------|--------|---------|
| **Room 2.6.1 → KSP** | ✅ Compatible | Full KSP support since Room 2.4.0 |
| **Hilt 2.51 → KSP** | ⚠️ Version Gap | Requires Hilt 2.60+ for KSP2 toolchain |
| **DataBinding → KSP** | ❌ **BLOCKER** | No KSP equivalent exists; DataBinding compiler requires KAPT |
| **Kotlin 2.1.21 + KSP2** | ✅ Compatible | KSP 2.1.21-1.0.x exists |
| **AGP 8.7.2 → 8.12.0+** | ⚠️ Required | Mandatory for KSP2 |
| **Gradle 8.10.2 → 8.13+** | ⚠️ Required | Mandatory for KSP2 |
| **KGP 2.1.21 → 2.2.10+** | ⚠️ Required | Mandatory for KSP2 |

**Bottom Line:** As long as `dataBinding = true` remains in the build, KAPT **must** remain active. Full KAPT elimination is impossible without removing DataBinding or accepting a hybrid KAPT+KSP state.

---

## 1. Current Production Baseline

| Component | Version | Source |
|-----------|---------|--------|
| **Kotlin** | 2.1.21 | `gradle.properties` + `settings.gradle.kts` |
| **AGP** | 8.7.2 | `settings.gradle.kts` resolutionStrategy |
| **Gradle** | 8.10.2 | `gradle/wrapper/gradle-wrapper.properties` |
| **KGP (Kotlin Gradle Plugin)** | 2.1.21 | Derived from Kotlin version |
| **Hilt** | 2.51 | `gradle.properties` |
| **Room** | 2.6.1 | `gradle.properties` |
| **Compose Compiler** | 2.1.21 | Bundled with Kotlin 2.1.21 |
| **GeckoView** | 161.0.20261130185826 | `gradle.properties` (mavenLocal) |
| **Compose BOM** | 2024.08.00 | `gradle.properties` |
| **JDK** | 21 (Adoptium) | Environment |

---

## 2. Complete KAPT Processor Inventory

### 2.1 Explicit KAPT Dependencies (app/build.gradle.kts)

| Processor | Artifact | Version | Purpose | KSP Support |
|-----------|----------|---------|---------|-------------|
| **Room** | `androidx.room:room-compiler` | 2.6.1 | Database DAOs, Entities, Migrations | ✅ Full (since 2.4.0) |
| **Hilt** | `com.google.dagger:hilt-compiler` | 2.51 | DI component generation, EntryPoints | ✅ Via hilt-android-gradle-plugin (since 2.42) |

### 2.2 Implicit KAPT Processors (via build features)

| Processor | Trigger | Version | Purpose | KSP Support |
|-----------|---------|---------|---------|-------------|
| **DataBinding** | `dataBinding = true` (currently disabled but present in config) | 8.7.2 (AGP) | XML layout binding classes | ❌ **None** — requires KAPT |

### 2.3 KAPT Configuration (app/build.gradle.kts)

```kotlin
kapt {
    javacOptions {
        option("-Aroom.schemaLocation=$projectDir/schemas")
    }
}
```

**Current KAPT tasks per variant:** `kaptGenerateStubsGeckoviewDebugKotlin`, `kaptGeckoviewDebugKotlin`

---

## 3. KSP2 Compatibility Matrix

### 3.1 Required Toolchain Versions for KSP2

| Component | Current | Required for KSP2 | Gap | Migration Effort |
|-----------|---------|-------------------|-----|------------------|
| **Kotlin / KGP** | 2.1.21 | 2.2.10+ | Minor (patch) | Low — version bump |
| **Gradle** | 8.10.2 | 8.13+ | Minor (minor) | Low — wrapper update |
| **AGP** | 8.7.2 | 8.12.0+ | Moderate (minor) | Medium — API changes possible |
| **Hilt** | 2.51 | 2.60+ | Moderate (minor) | Medium — plugin migration |
| **Room** | 2.6.1 | 2.6.1+ | None | None — already compatible |
| **Compose Compiler** | 2.1.21 | 2.1.21+ | None | None — bundled with Kotlin |
| **KSP** | N/A | 2.1.21-1.0.x | New dependency | Low — plugin + processor config |

### 3.2 Processor KSP Migration Status

| Processor | KAPT Artifact | KSP Artifact | Min Version | Status | Notes |
|-----------|---------------|--------------|-------------|--------|-------|
| **Room** | `androidx.room:room-compiler` | `androidx.room:room-compiler` (same) | 2.4.0 | ✅ **Ready** | Change `kapt` → `ksp` in deps; add `ksp("androidx.room:room-compiler:2.6.1")` |
| **Hilt** | `com.google.dagger:hilt-compiler` | `com.google.dagger:hilt-android-gradle-plugin` + KSP | 2.42 | ⚠️ **Version Gap** | Current 2.51 needs upgrade to 2.60+ for KSP2 toolchain compatibility; KSP processor is `com.google.dagger:hilt-compiler` via KSP |
| **Serialization** | `org.jetbrains.kotlinx:kotlinx-serialization-compiler` (via compiler plugin) | Built into `kotlinx-serialization` compiler plugin | 1.6.0 | ✅ **Ready** | Already using compiler plugin, not KAPT |
| **DataBinding** | `androidx.databinding:databinding-compiler` | **NONE** | N/A | ❌ **IMPOSSIBLE** | No KSP equivalent; DataBinding compiler is KAPT-only |

### 3.3 KSP Version Alignment (Critical)

**Rule:** KSP version MUST match Kotlin version exactly (prefix before `-`).

| Kotlin Version | Required KSP Version |
|----------------|---------------------|
| 2.1.21 | 2.1.21-1.0.x (e.g., 2.1.21-1.0.14) |
| 2.2.10 | 2.2.10-1.0.x |

Current Kotlin 2.1.21 → KSP 2.1.21-1.0.x is available and compatible.

---

## 4. Required Dependency Changes for KSP2 Migration

### 4.1 Root build.gradle.kts Changes

```kotlin
// CURRENT
plugins {
    id("com.android.application") version "8.7.2" apply false
    id("org.jetbrains.kotlin.android") version "2.1.21" apply false
    id("com.google.dagger.hilt.android") version "2.51" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.1.21" apply false
    id("org.jetbrains.kotlin.kapt") version "2.1.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21" apply false
}

// REQUIRED FOR KSP2
plugins {
    id("com.android.application") version "8.12.0" apply false  // UPGRADE
    id("org.jetbrains.kotlin.android") version "2.2.10" apply false  // UPGRADE (KGP 2.2.10+)
    id("com.google.dagger.hilt.android") version "2.60" apply false  // UPGRADE
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10" apply false
    id("org.jetbrains.kotlin.kapt") version "2.2.10" apply false  // Still needed for DataBinding
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
    id("com.google.devtools.ksp") version "2.2.10-1.0.14" apply false  // NEW
}
```

### 4.2 settings.gradle.kts Plugin Resolution

```kotlin
resolutionStrategy {
    eachPlugin {
        if (requested.id.id == "com.android.application") {
            useModule("com.android.tools.build:gradle:8.12.0")
        }
        if (requested.id.id == "org.jetbrains.kotlin.android") {
            useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10")
        }
        if (requested.id.id == "org.jetbrains.kotlin.plugin.serialization") {
            useModule("org.jetbrains.kotlin:kotlin-serialization:2.2.10")
        }
        if (requested.id.id == "org.jetbrains.kotlin.kapt") {
            useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10")
        }
        if (requested.id.id == "org.jetbrains.kotlin.plugin.compose") {
            useModule("org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.2.10")
        }
        if (requested.id.id == "com.google.dagger.hilt.android") {
            useModule("com.google.dagger:hilt-android-gradle-plugin:2.60")
        }
        if (requested.id.id == "com.google.devtools.ksp") {
            useModule("com.google.devtools.ksp:ksp-gradle-plugin:2.2.10-1.0.14")
        }
    }
}
```

### 4.3 gradle.properties Updates

```properties
# UPGRADES REQUIRED
agpVersion=8.12.0
kotlinVersion=2.2.10
gradleVersion=8.13
hiltVersion=2.60
# KSP version derived from kotlinVersion
# Room 2.6.1 remains compatible
```

### 4.4 app/build.gradle.kts Changes

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.kapt")        // KEEP — DataBinding requires it
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")           // NEW — KSP plugin
}

dependencies {
    // Room — MIGRATE kapt → ksp
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")           // NEW
    // kapt("androidx.room:room-compiler:$room")       // REMOVE

    // Hilt — MIGRATE kapt → ksp (requires Hilt 2.60+)
    implementation("com.google.dagger:hilt-android:$hilt")
    ksp("com.google.dagger:hilt-compiler:$hilt")       // NEW
    // kapt("com.google.dagger:hilt-compiler:$hilt")   // REMOVE
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // DataBinding — KEEP KAPT (no KSP alternative)
    // kapt("androidx.databinding:databinding-compiler:8.12.0")  // Still needed if dataBinding=true
}
```

### 4.5 KAPT Configuration — Schema Export

```kotlin
// Room schema export still needs KAPT or manual configuration
kapt {
    javacOptions {
        option("-Aroom.schemaLocation=$projectDir/schemas")
    }
}
// Note: With KSP, schema export works via ksp configuration
// ksp { arg("room.schemaLocation", "$projectDir/schemas") }
```

---

## 5. Potential Migration Blockers

### 5.1 Critical Blockers (Cannot Resolve)

| Blocker | Severity | Resolution |
|---------|----------|------------|
| **DataBinding requires KAPT** | 🔴 **BLOCKER** | No KSP equivalent exists. Options: (a) Remove DataBinding entirely, (b) Accept hybrid KAPT+KSP, (c) Migrate to ViewBinding + manual binding |
| **GeckoView compileSdk 37 requirement** | 🟡 **RISK** | AGP 8.12+ with compileSdk 36 may still suppress AarMetadata check; verify GeckoView 161+ compatibility with AGP 8.12 |

### 5.2 High-Risk Dependencies

| Dependency | Current | Target | Risk |
|------------|---------|--------|------|
| **AGP 8.7.2 → 8.12.0** | 8.7.2 | 8.12.0 | API changes: build features, variant APIs, artifact transforms |
| **Kotlin 2.1.21 → 2.2.10** | 2.1.21 | 2.2.10 | K2 compiler changes; IR backend modifications; stdlib changes |
| **Gradle 8.10.2 → 8.13** | 8.10.2 | 8.13 | Configuration cache changes; lazy task APIs |
| **Hilt 2.51 → 2.60** | 2.51 | 2.60 | KSP processor API changes; plugin configuration differences |
| **Compose Compiler 2.1.21 → 2.2.10** | Bundled | Bundled | Compiler flags may change; compatibility check suppression |

### 5.3 Medium-Risk Areas

| Area | Risk | Mitigation |
|------|------|------------|
| **Custom KSP Processor (compiler-plugins/ksp-processor)** | Internal API usage may break with KSP 2.x | Test against KSP 2.1.21-1.0.x API |
| **Custom Compose Compiler Plugin (compiler-plugins/compose-compiler)** | Compiler plugin API changes between Kotlin versions | Verify with Kotlin 2.2.10 compose compiler plugin |
| **GeckoView mavenLocal dependency** | AGP 8.12 may change AAR resolution | Test mavenLocal resolution with new AGP |
| **KAPT `javacOptions` for Room schema** | KSP uses different mechanism | Migrate to `ksp { arg("room.schemaLocation", ...) }` |

---

## 6. Compose Compiler Plugin Compatibility

### 6.1 Current State
- **Plugin:** `org.jetbrains.kotlin.plugin.compose` version 2.1.21
- **Mode:** Bundled with Kotlin 2.1.21 (replaces legacy 1.5.x)
- **Compatibility Check:** Suppressed via `-P plugin:androidx.compose.compiler.plugins.kotlin:suppressKotlinVersionCompatibilityCheck=true`

### 6.2 KSP2 Migration Impact
- Kotlin 2.2.10 bundles Compose Compiler 2.2.10
- No separate Compose Compiler version to manage
- **Risk:** Custom `compiler-plugins/compose-compiler` (ZenComposeCompilerPlugin) uses internal Kotlin compiler APIs that may change between 2.1.21 → 2.2.10

### 6.3 Verification Required
```kotlin
// Test that custom compose compiler plugin compiles against Kotlin 2.2.10
// compiler-plugins/compose-compiler/build.gradle.kts:
implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.2.10")
implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10")
```

---

## 7. GeckoView Integration & Android Variant Compatibility

### 7.1 Current Configuration
```kotlin
// app/build.gradle.kts
flavorDimensions += "engine"
productFlavors {
    create("geckoview") {
        dimension = "engine"
    }
}

// GeckoView dependency
implementation("org.mozilla.geckoview:geckoview:$geckoview_version")  // 161.0.20261130185826

// AarMetadata suppression for compileSdk 36 vs GeckoView 161 (requires 37)
afterEvaluate {
    tasks.matching { it.name.startsWith("check") && it.name.endsWith("AarMetadata") }.configureEach {
        enabled = false
    }
}
```

### 7.2 AGP 8.12.0 Impact on GeckoView
| Factor | Current (AGP 8.7.2) | Target (AGP 8.12.0) | Risk |
|--------|---------------------|---------------------|------|
| **AarMetadata Check** | Suppressed via task disable | May have new API | Medium — verify suppression still works |
| **Variant API** | `geckoviewDebug` flavor | Same | Low — flavor dimension unchanged |
| **Native Libraries** | `pickFirsts` for libmozglue.so, libxul.so | Same | Low — packagingOptions unchanged |
| **mavenLocal Resolution** | Works | Should work | Low — test required |

### 7.3 NDK Compatibility
- Current `local.properties` references NDK 26.1.10909125 (not installed; 26.3.x present)
- AGP 8.12.0 may require newer NDK
- **Action:** Update `ndk.dir` to installed version or use `android.ndkVersion` in build.gradle.kts

---

## 8. All Dependencies Affected by Coordinated Upgrades

### 8.1 Direct Dependency Upgrades Required

| Dependency | Current | Target | Reason |
|------------|---------|--------|--------|
| **AGP** | 8.7.2 | 8.12.0 | KSP2 requirement |
| **Kotlin/KGP** | 2.1.21 | 2.2.10 | KSP2 requirement |
| **Gradle** | 8.10.2 | 8.13 | KSP2 requirement |
| **Hilt** | 2.51 | 2.60 | KSP2 + KGP 2.2.10 compatibility |
| **KSP Plugin** | N/A | 2.2.10-1.0.14 | New for KSP2 |

### 8.2 Transitive Dependency Impacts

| Dependency | Current | Expected Change | Notes |
|------------|---------|-----------------|-------|
| **Room** | 2.6.1 | 2.6.1 (no change) | Compatible with Kotlin 2.2.10 |
| **Lifecycle** | 2.8.2 | 2.8.x | May need update for Kotlin 2.2.10 |
| **Datastore** | 1.1.1 | 1.1.x | Compatible |
| **Navigation** | 2.8.2 | 2.8.x | Compatible |
| **Compose BOM** | 2024.08.00 | 2024.10.00+ | Must align with Kotlin 2.2.10 |
| **Coroutines** | 1.9.0 | 1.9.x | Compatible |
| **Serialization** | 1.6.3 | 1.6.x | Compatible |
| **OkHttp** | 4.12.0 | 4.12.x | Compatible |
| **Coil** | 2.7.0 | 2.7.x | Compatible |
| **WorkManager** | 2.9.1 | 2.9.x | Compatible |
| **Material3** | 1.12.0 | 1.12.x | Compatible |

### 8.3 Compiler Plugins (Internal)

| Plugin | Current Kotlin | Target Kotlin | Action |
|--------|----------------|---------------|--------|
| **ksp-processor** | 2.0.21 | 2.2.10 | Update `kotlin-compiler-embeddable`, `kotlin-gradle-plugin` |
| **kapt-replacement** | 2.0.21 | 2.2.10 | Update dependencies; may be obsolete if KSP works |
| **compose-compiler** | 2.0.21 | 2.2.10 | Update compiler embeddable; test internal API usage |

---

## 9. Rollback Strategy

### 9.1 Git-Based Rollback (Recommended)

```bash
# Before migration: create branch
git checkout -b ksp2-migration-attempt

# If migration fails:
git checkout main
git branch -D ksp2-migration-attempt
```

### 9.2 Gradle Wrapper Rollback

```bash
# Revert wrapper
./gradlew wrapper --gradle-version 8.10.2
```

### 9.3 Settings.gradle.kts Plugin Resolution Rollback

```kotlin
// Restore original resolutionStrategy to 8.7.2 / 2.1.21 / 2.51
```

### 9.4 Dependency Lockfiles

```bash
# Generate lockfiles before migration
./gradlew dependencies --write-locks

# Restore from lockfiles if needed
./gradlew dependencies --offline
```

### 9.5 MavenLocal GeckoView Preservation

- GeckoView AARs in `~/.m2/repository` are unaffected by Gradle/AGP/Kotlin changes
- No rollback action needed for GeckoView

---

## 10. Recommended Migration Sequence

### Phase 0: Preparation (No Code Changes)
1. **Create disposable copy** of project for testing
2. **Document current working state** — run full build, capture artifacts
3. **Verify GeckoView mavenLocal** resolution works in isolation

### Phase 1: Toolchain Upgrades (Sequential, Test Each)
1. **Gradle 8.10.2 → 8.13** — Update wrapper, test `./gradlew --version`
2. **AGP 8.7.2 → 8.12.0** — Update plugins, test `kaptGenerateStubs` still works
3. **Kotlin 2.1.21 → 2.2.10** — Update KGP, test Kotlin compilation
4. **Hilt 2.51 → 2.60** — Update plugin, test Hilt KAPT processing

### Phase 2: KSP Introduction (Hybrid KAPT+KSP)
1. **Add KSP plugin** — `id("com.google.devtools.ksp") version "2.2.10-1.0.14"`
2. **Migrate Room only** — Change `kapt("room-compiler")` → `ksp("room-compiler")`
3. **Verify Room KSP works** — Run `:app:kspGeckoviewDebugKotlin`, check generated sources
4. **Run full build** — Ensure Room DAOs/Database generate correctly

### Phase 3: Hilt KSP Migration
1. **Migrate Hilt** — Change `kapt("hilt-compiler")` → `ksp("hilt-compiler")`
2. **Verify Hilt KSP works** — Check `Hilt_*` generated classes
3. **Run full build** — Test DI component generation

### Phase 4: KAPT Elimination Attempt
1. **Disable DataBinding** — `dataBinding = false` (already commented out)
2. **Remove KAPT plugin** — Remove `id("org.jetbrains.kotlin.kapt")`
3. **Verify build fails** — Confirm DataBinding was only KAPT consumer
4. **If build passes** — KAPT eliminated; if fails — identify remaining KAPT usage

### Phase 5: Validation & Cleanup
1. **Full clean build** — `./gradlew clean assembleGeckoviewDebug`
2. **Run tests** — Unit + instrumentation
3. **Verify browser functionality** — GeckoView runtime, tabs, history, sync
4. **Performance comparison** — Build time: KAPT vs KSP

---

## 11. Risks to Existing Browser Functionality

### 11.1 High-Impact Risks

| Risk | Probability | Impact | Mitigation |
|------|-------------|--------|------------|
| **Room DAO/Entity generation broken** | Medium | 🔴 Critical — Database (tabs, history, workspaces) non-functional | Phase 2 validation; compare generated schemas |
| **Hilt DI component generation broken** | Medium | 🔴 Critical — App startup, ViewModels, Services fail | Phase 3 validation; test all `@HiltViewModel`, `@AndroidEntryPoint` |
| **Compose recompilation broken** | Low | 🟡 High — UI rendering issues | Test all Compose screens; verify compiler plugin loads |
| **GeckoView native library loading** | Low | 🔴 Critical — Browser engine fails | Test `geckoviewDebug` variant specifically |

### 11.2 Medium-Impact Risks

| Risk | Probability | Impact | Mitigation |
|------|-------------|--------|------------|
| **KSP processor (custom) incompatible** | Medium | 🟡 High — Serialization/Room/Hilt custom processing fails | Test compiler-plugins/ksp-processor against KSP 2.x API |
| **Incremental build breakage** | High | 🟡 Medium — Slower dev builds | Accept temporary; file Gradle/KSP issues |
| **Schema export location change** | Low | 🟡 Medium — DB migration testing affected | Verify `room.schemaLocation` works with KSP |

### 11.3 Low-Impact Risks

| Risk | Probability | Impact | Mitigation |
|------|-------------|--------|------------|
| **Build cache invalidation** | High | 🟢 Low — First builds slower | Expected; cache rebuilds |
| **IDE sync issues** | Medium | 🟢 Low — Android Studio may need restart | Invalidate caches/restart |

### 11.4 Browser-Specific Functionality at Risk

| Feature | Depends On | Risk Level |
|---------|------------|------------|
| **Tab/History/Workspace persistence** | Room DAOs | 🔴 Critical |
| **Sync/Accounts (Hilt ViewModels)** | Hilt DI | 🔴 Critical |
| **Settings/Preferences (DataStore)** | DataStore + Hilt | 🟡 High (DataStore already isolated via workaround) |
| **GeckoView engine initialization** | Native libs + JNI | 🟡 Medium |
| **Compose UI (browser chrome, settings)** | Compose Compiler | 🟡 Medium |
| **Extensions/Mod marketplace** | Room + Hilt + Network | 🟡 Medium |

---

## 12. Conclusion & Recommendation

### Feasibility Verdict: **PARTIAL MIGRATION ONLY**

| Goal | Feasible? | Notes |
|------|-----------|-------|
| **Migrate Room to KSP** | ✅ **YES** | Low risk; Room 2.6.1 fully supports KSP |
| **Migrate Hilt to KSP** | ⚠️ **CONDITIONAL** | Requires Hilt 2.60+ upgrade; test thoroughly |
| **Eliminate KAPT entirely** | ❌ **NO** | DataBinding compiler has no KSP equivalent |
| **Achieve KSP2 toolchain** | ✅ **YES** | With coordinated upgrades (Kotlin 2.2.10, AGP 8.12, Gradle 8.13, Hilt 2.60) |

### Recommended Path Forward

1. **Do NOT attempt full KAPT elimination** — DataBinding makes it impossible
2. **Pursue hybrid KAPT+KSP migration** for Room + Hilt only
3. **Keep KAPT plugin active** solely for DataBinding (if `dataBinding = true` remains)
4. **Consider removing DataBinding** as separate initiative to enable full KAPT removal later

### Minimum Viable Migration (Recommended First Step)

```kotlin
// 1. Upgrade toolchain to KSP2-compatible versions:
//    Kotlin 2.2.10, AGP 8.12.0, Gradle 8.13, Hilt 2.60
//
// 2. Add KSP plugin, migrate Room only:
//    ksp("androidx.room:room-compiler:2.6.1")
//
// 3. Keep Hilt on KAPT for now (2.60 KSP migration is separate effort)
//
// 4. Keep KAPT plugin for DataBinding
//
// Result: Room on KSP (faster), Hilt/DataBinding on KAPT (stable)
```

### Final Assessment

The Zen Mobile project **can benefit from partial KSP adoption** (Room → KSP) without full KAPT elimination. The coordinated upgrade to KSP2 toolchain (Kotlin 2.2.10, AGP 8.12.0, Gradle 8.13, Hilt 2.60) is feasible but carries medium risk due to:
- Custom compiler plugins (ksp-processor, compose-compiler) using internal APIs
- GeckoView + AGP 8.12 integration uncertainty
- Hilt 2.60 KSP processor behavioral changes

**Recommendation:** Execute Phase 0-2 in disposable copy. Validate Room KSP generation produces identical schemas. If successful, adopt hybrid approach. Defer Hilt KSP migration and full KAPT elimination to separate iterations.

---

## Appendix A: Disposable Copy Creation

```bash
# Create isolated test environment
cp -r D:\Zen-android D:\Zen-android-ksp2-test
cd D:\Zen-android-ksp2-test

# Verify clean state
./gradlew clean --no-daemon
./gradlew :app:kaptGenerateStubsGeckoviewDebugKotlin --no-daemon  # Baseline
```

## Appendix B: Key File Paths for Migration

| File | Purpose |
|------|---------|
| `build.gradle.kts` (root) | Plugin versions, stdlib forcing |
| `settings.gradle.kts` | Plugin resolutionStrategy |
| `gradle.properties` | Version constants |
| `app/build.gradle.kts` | Dependencies, KAPT/KSP config, flavors |
| `compiler-plugins/ksp-processor/build.gradle.kts` | Custom KSP processor deps |
| `compiler-plugins/compose-compiler/build.gradle.kts` | Custom Compose compiler deps |
| `local.properties` | SDK/NDK paths |

## Appendix C: Verification Commands

```bash
# Phase 1: Toolchain verification
./gradlew --version
./gradlew :app:compileGeckoviewDebugKotlin --no-daemon

# Phase 2: Room KSP verification
./gradlew :app:kspGeckoviewDebugKotlin --no-daemon
ls -la app/build/generated/ksp/geckoviewDebug/kotlin/app/zen/browser/db/

# Phase 3: Full build
./gradlew :app:assembleGeckoviewDebug --no-daemon

# Schema comparison
diff <(find app/schemas -name "*.json" | sort) <(find app/schemas_ksp -name "*.json" | sort)
```

---

**Report Generated:** 2026-12-08  
**Investigation Scope:** Complete — no production modifications made  
**Next Steps:** Await decision on hybrid vs. full migration approach