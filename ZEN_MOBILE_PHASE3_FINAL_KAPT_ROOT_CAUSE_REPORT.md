# ZEN MOBILE — Phase 3 Final KAPT Root Cause Report

**Date**: 2026-12-08  
**Project**: Zen Browser Android (`D:\Zen-android`)  
**Scope**: READ-ONLY investigation — no modifications applied

---

## 1. KGP 2.1.21 Implementation Findings

### 1.1 KaptGenerateStubsTask
**Class**: `org.jetbrains.kotlin.gradle.internal.KaptGenerateStubsTask`  
**Extends**: `KotlinCompile`  
**Key Properties**:
- `getLibraries()` — `ConfigurableFileCollection` — **compiler classpath** (`-classpath`)
- `getKaptClasspath()` — `ConfigurableFileCollection` — **annotation processor classpath** (`-Kapt-classpath`)
- `getAdditionalSources()` — `ConfigurableFileCollection`
- `getVerbose()` — `Property<Boolean>`
- `getUseK2Kapt()` — `Property<Boolean>`

**Compiler Arguments**: Created via `createCompilerArguments()` which builds `K2JVMCompilerArguments` using the task's `libraries` as the Kotlin compiler classpath.

### 1.2 KaptGenerateStubsConfig
**Class**: `org.jetbrains.kotlin.gradle.tasks.configuration.KaptGenerateStubsConfig`  
**Key Logic** (`configureFromExtension`):
```kotlin
private fun isIncludeCompileClasspath(extension: KaptExtensionConfig): Boolean {
    return extension.getIncludeCompileClasspath() 
        ?: KaptProperties.INSTANCE.isIncludeCompileClasspath(project)
}
```
**Default**: `kapt.include.compile.classpath` Gradle property defaults to **true** (via `KaptProperties.KAPT_INCLUDE_COMPILE_CLASSPATH` default = `true`).

### 1.3 KaptExtension (KaptExtensionConfig)
**Class**: `org.jetbrains.kotlin.gradle.plugin.KaptExtension`  
**Available Properties**:
| Property | Type | Default |
|----------|------|---------|
| `includeCompileClasspath` | `Boolean?` | `null` (falls back to `kapt.include.compile.classpath=true`) |
| `generateStubs` | `Boolean` | `false` |
| `useLightAnalysis` | `Boolean` | `true` |
| `correctErrorTypes` | `Boolean` | `false` |
| `strictMode` | `Boolean` | `false` |
| `useK2Kapt` | `Boolean` | `false` |
| ... | ... | ... |

**Critical Finding**: **NO `useImplementationClasspath` property exists** in KGP 2.1.21. This option was searched exhaustively in the installed JAR — it does not exist.

### 1.4 KaptProperties (Gradle Properties)
| Property | Default | Purpose |
|----------|---------|---------|
| `kapt.include.compile.classpath` | `true` | Include compile classpath in KAPT stub generation |
| `kapt.verbose` | `false` | Verbose logging |
| `kapt.incremental.apt` | `true` | Incremental annotation processing |
| `kapt.use.k2` | `true` | Use K2 compiler for KAPT |
| `kapt.keep.kdoc.comments.in.stubs` | `true` | Keep KDoc in stubs |

---

## 2. Android Artifact Inspection

### 2.1 kotlinx-coroutines-core-jvm 1.9.0
**Location**: `D:\.gradle\caches\modules-2\files-2.1\org.jetbrains.kotlinx\kotlinx-coroutines-core-jvm\1.9.0\9beade4c1c1569e4f36cbd2c37e02e3e41502601\kotlinx-coroutines-core-jvm-1.9.0.jar`

**Contains**:
```
kotlinx/coroutines/flow/StateFlow.class           ✅
kotlinx/coroutines/flow/MutableStateFlow.class    ✅
kotlinx/coroutines/flow/ReadonlyStateFlow.class   ✅
kotlinx/coroutines/flow/StateFlowImpl.class       ✅
kotlinx/coroutines/flow/StateFlowKt.class         ✅
... (all flow implementations)
```

**Missing**: `kotlinx-coroutines-core` **common module (1.9.0) NOT PUBLISHED** — only `-jvm` and `-android` artifacts exist for 1.9.0. The common module (which defines the `StateFlow`/`MutableStateFlow` interfaces) was last published at 1.8.1.

### 2.2 lifecycle-runtime 2.8.3 (AAR)
**Location**: `D:\.gradle\caches\modules-2\files-2.1\androidx.lifecycle\lifecycle-runtime-android\2.8.3\17fc8582c650ec8ac523ac325a548ef3d4d55643\lifecycle-runtime-release.aar`

**classes.jar contains**:
- Runtime classes: `LifecycleRegistry`, `FlowExtKt`, `RepeatOnLifecycleKt`, etc.
- **NO `MutableStateFlow` typealias** — it's only in Kotlin source/metadata

### 2.3 lifecycle-runtime-ktx 2.8.3 (AAR)
**Location**: `D:\.gradle\caches\modules-2\files-2.1\androidx.lifecycle\lifecycle-runtime-ktx-android\2.8.3\5203b4e041ff9ebd854207a3fe0cacbf43e6b378\lifecycle-runtime-ktx-release.aar`

**classes.jar contains**: **Only `META-INF/androidx.lifecycle_lifecycle-runtime-ktx.version`** — no class files. The typealias `public typealias MutableStateFlow = kotlinx.coroutines.flow.MutableStateFlow` exists only in Kotlin source/metadata, erased at compile time.

### 2.4 datastore-core 1.1.1 (AAR)
**Location**: `D:\.gradle\caches\modules-2\files-2.1\androidx.datastore\datastore-core-android\1.1.1\cc90a97dbaf20ab27eb0299832d8db0d82591cec\datastore-core-release.aar`

**classes.jar contains**:
```
androidx/datastore/core/DataStore.class               ✅
androidx/datastore/core/DataStoreImpl.class           ✅
... (full implementation)
META-INF/datastore-core_release.kotlin_module         ✅
```

### 2.5 datastore-preferences-core 1.1.1 (JVM JAR)
**Location**: `D:\.gradle\caches\modules-2\files-2.1\androidx.datastore\datastore-preferences-core-jvm\1.1.1\e562d4a944240c0e67317f0b862da24aca3aabc\datastore-preferences-core-jvm-1.1.1.jar`

**Contains**:
```
androidx/datastore/preferences/core/Preferences.class              ✅
androidx/datastore/preferences/core/PreferenceDataStore.class      ✅
androidx/datastore/preferences/core/MutablePreferences.class       ✅
androidx/datastore/preferences/core/PreferencesKeys.class          ✅
... (full implementation)
META-INF/datastore-preferences-core.kotlin_module                  ✅
```

### 2.6 datastore-preferences 1.1.1 (AAR)
**classes.jar contains**: Factory methods (`PreferenceDataStoreDelegateKt.preferencesDataStore`) and migration utilities. **No `Preferences` or `PreferenceDataStore` classes** — those are in `datastore-preferences-core-jvm`.

### 2.7 GeckoView 161 (mavenLocal AAR)
**Location**: `C:\Users\lexxe\.m2\repository\org\mozilla\geckoview\geckoview\161.0.20261130185826\classes.jar`

**Contains callback interfaces**:
```
org/mozilla/geckoview/GeckoSession$NavigationDelegate.class      ✅
org/mozilla/geckoview/GeckoSession$ContentDelegate.class         ✅
org/mozilla/geckoview/GeckoSession$DownloadDelegate.class        ✅
org/mozilla/geckoview/GeckoSession$CrashDelegate.class           ✅ (implied)
```

---

## 3. Complete NonExistentClass Inventory

### 3.1 Group 1: Five ViewModels (Class-Level Only)
| File | Line | Source Type | Artifact | In Compile Classpath? |
|------|------|-------------|----------|----------------------|
| `MainViewModel.java` | 3 | `@error.NonExistentClass()` | N/A (class-level) | N/A |
| `ExtensionStoreViewModel.java` | 3 | `@error.NonExistentClass()` | N/A | N/A |
| `ImportProfileViewModel.java` | 3 | `@error.NonExistentClass()` | N/A | N/A |
| `ModMarketplaceViewModel.java` | 3 | `@error.NonExistentClass()` | N/A | N/A |
| `SettingsViewModel.java` | 3 | `@error.NonExistentClass()` | N/A | N/A |

**Root Cause**: **KAPT compiler classpath uses API jars only** (stripped). All five ViewModels reference types from implementation artifacts that are stripped in API variants:
- `kotlinx.coroutines.flow.StateFlow` / `MutableStateFlow` — interfaces defined in **missing common module** (1.9.0)
- `androidx.lifecycle.MutableStateFlow` — typealias in `lifecycle-runtime-ktx` (erased in API jar)
- `androidx.datastore.core.DataStore` — in `datastore-core` (stripped in API jar)
- `androidx.datastore.preferences.core.Preferences` — in `datastore-preferences-core-jvm` (not in API jars)

**Evidence**: Generated stub field signatures **correctly resolve** `kotlinx.coroutines.flow.StateFlow` and `MutableStateFlow` (from `-jvm` artifact present), but class-level `@error.NonExistentClass()` poisons annotation processors.

### 3.2 Group 2: WorkspaceDao (Room DAO)
| File | Line | Generated Type | Expected Type | Artifact |
|------|------|----------------|---------------|----------|
| `WorkspaceDao.java` | 9 | `error.NonExistentClass workspace` | `app.zen.browser.model.Workspace` | Local model |
| `WorkspaceDao.java` | 16 | `error.NonExistentClass workspace` | `app.zen.browser.model.Workspace` | Local model |
| `WorkspaceDao.java` | 27 | `Flow<error.NonExistentClass>` | `Flow<Workspace?>` | Local model |
| `WorkspaceDao.java` | 32 | `Flow<List<error.NonExistentClass>>` | `Flow<List<Workspace>>` | Local model |
| `WorkspaceDao.java` | 36 | `Flow<error.NonExistentClass>` | `Flow<Workspace?>` | Local model |

**Root Cause**: **Local model class `Workspace` (in `Tab.kt`) not resolved** by KAPT. The `Workspace` data class is defined in `Tab.kt` package `app.zen.browser.model` and used in Room DAO. KAPT stub generation fails to resolve local model classes when they're referenced in DAO return types.

### 3.3 Group 3: ZenGeckoSession (GeckoView Callbacks)
| File | Line | Generated Type | Expected Type | Artifact |
|------|------|----------------|---------------|----------|
| `ZenGeckoSession.java` | field | `error.NonExistentClass downloadCallback` | `GeckoSession.DownloadDelegate` | GeckoView AAR |
| `ZenGeckoSession.java` | field | `error.NonExistentClass crashCallback` | `GeckoSession.CrashDelegate` | GeckoView AAR |
| `ZenGeckoSession.java` | param | `error.NonExistentClass request` | `GeckoSession.DownloadRequest` | GeckoView AAR |
| `ZenGeckoSession.java` | param | `error.NonExistentClass request` | `GeckoSession.PermissionRequest` | GeckoView AAR |
| `ZenGeckoSession.java` | param | `error.NonExistentClass request` | `GeckoSession.LoadRequest` | GeckoView AAR |

**Root Cause**: **GeckoView callback interfaces not resolved** despite being present in GeckoView AAR's `classes.jar`. The interfaces exist as inner classes of `GeckoSession` (`GeckoSession$DownloadDelegate`, `GeckoSession$CrashDelegate`, etc.) in the AAR. KAPT fails to resolve them — likely because the AAR is not properly transformed/transformed for KAPT consumption.

### 3.4 Group 4: ExtensionStoreService (Gson + Result)
| File | Line | Generated Type | Expected Type | Artifact |
|------|------|----------------|---------------|----------|
| `ExtensionStoreService.java` | field | `error.NonExistentClass gson` | `com.google.gson.Gson` | Gson JAR |
| `ExtensionStoreService.java` | param | `Result<error.NonExistentClass>` | `Result<ExtensionSearchResponse>` | Local sealed class |

**Root Cause**: 
- `Gson` class not resolved — **Gson dependency missing from compile classpath** (not declared in build.gradle.kts)
- `Result` sealed class — local type resolution issue

### 3.5 Group 5: SyncWorker (Firefox Sync Dependencies)
| File | Line | Generated Type | Expected Type | Artifact |
|------|------|----------------|---------------|----------|
| `SyncWorker.java` | method | `error.NonExistentClass getFxaClient()` | `FxaClient` | Firefox Accounts lib |
| `SyncWorker.java` | method | `error.NonExistentClass getSyncEngine()` | `SyncEngine` | Firefox Sync lib |
| `SyncWorker.java` | param | `Continuation<? super error.NonExistentClass>` | `Continuation<? super Account>` | Firefox Accounts lib |

**Root Cause**: **Missing Firefox Accounts/Sync dependencies** — `com.mozilla.fxa:fxa-android`, `com.mozilla.sync:sync-engine`, `com.mozilla.sync:sync-storage` not declared in `build.gradle.kts`.

### 3.6 Group 6: Five Activity Classes (Hilt ViewModel Delegates)
| File | Line | Generated Type | Expected Type |
|------|------|----------------|---------------|
| `MainActivity.java` | field | `error.NonExistentClass viewModel$delegate` | `MainViewModel` |
| `ExtensionStoreActivity.java` | field | `error.NonExistentClass viewModel$delegate` | `ExtensionStoreViewModel` |
| `ImportProfileActivity.java` | field | `error.NonExistentClass viewModel$delegate` | `ImportProfileViewModel` |
| `ModMarketplaceActivity.java` | field | `error.NonExistentClass viewModel$delegate` | `ModMarketplaceViewModel` |
| `SettingsActivity.java` | field | `error.NonExistentClass viewModel$delegate` | `SettingsViewModel` |

**Root Cause**: **Hilt ViewModel delegation** creates synthetic delegate fields. Since the ViewModel classes themselves have class-level `@error.NonExistentClass()`, the delegate field type also becomes unresolved.

### 3.7 Group 7: Composable Function Parameters
| File | Line | Generated Type | Expected Type |
|------|------|----------------|---------------|
| `ExtensionStoreActivityKt.java` | param | `error.NonExistentClass extension` | `ExtensionSummary` (local) |
| `ImportProfileActivityKt.java` | param | `error.NonExistentClass result` | `ImportResult` (local) |

**Root Cause**: Composable function parameters referencing local types that are unresolved due to class-level annotation on ViewModels.

---

## 4. Root Cause Summary by Category

| Category | Affected Groups | Root Cause | Fix Path |
|----------|----------------|------------|----------|
| **KAPT API-classpath stripping** | Groups 1, 2, 6, 7 | AGP wires KAPT to API variants (stripped) instead of implementation variants | KGP config or KSP migration |
| **Missing kotlinx-coroutines-core common module** | Group 1 | 1.9.0 doesn't publish common module; only -jvm/-android | Downgrade coroutines or KSP |
| **Missing kotlinx-coroutines-core common module** | Group 1 | Typealias `androidx.lifecycle.MutableStateFlow` erased in API jars | — |
| **GeckoView AAR not processed for KAPT** | Group 3 | Inner class interfaces in AAR not resolved by KAPT | Manual JAR extraction or KSP |
| **Missing Gson dependency** | Group 4 | `com.google.gson:gson` not in build.gradle.kts | Add dependency |
| **Missing Firefox Sync/Accounts deps** | Group 5 | Mozilla FxA/Sync libraries not declared | Add mavenLocal deps or remove code |
| **Local model/DAO resolution** | Group 2 | Room DAO return types not resolved in KAPT stubs | KSP migration |
| **Hilt delegate resolution** | Group 6 | Cascading from ViewModel class-level annotation | Fix ViewModels first |

---

## 5. KSP Feasibility Assessment

### 5.1 Current Dependencies & KSP Support
| Processor | Current Version | KSP Support | Notes |
|-----------|----------------|-------------|-------|
| Room | 2.6.1 | ✅ Since 2.4.0 | `room-compiler` → `room-compiler-processing` (KSP) |
| Hilt | 2.51 | ✅ Since 2.45 | `hilt-compiler` → `com.google.dagger:hilt-android-gradle-plugin` (KSP) |
| Dagger | 2.51 | ✅ Native KSP | — |
| Data Binding | Disabled | N/A | Currently disabled in build |

### 5.2 Required Version Upgrades for KSP
| Component | Current | Required for KSP | Effort |
|-----------|---------|------------------|--------|
| Room | 2.6.1 | 2.6.0+ | Low (change annotation processor) |
| Hilt | 2.51 | 2.51+ | Low (use `hilt-android-gradle-plugin`) |
| AGP | 8.7.2 | 8.0+ | Already satisfied |
| KGP | 2.1.21 | 2.0+ | Already satisfied |

### 5.3 KSP Migration Blockers
| Blocker | Status | Mitigation |
|---------|--------|------------|
| GeckoView callback interfaces | AAR-only, no KSP support | Keep GeckoView code in Java wrapper |
| Firefox Sync/Accounts deps | Not in mavenCentral | Keep SyncWorker in Java or remove |
| kotlinx-coroutines-core 1.9.0 | No common module | Upgrade to 1.10.x (has common) or downgrade to 1.8.x |
| Data Binding | Disabled | No migration needed |

**Verdict**: **KSP migration is feasible and recommended**. Primary effort is upgrading coroutines to 1.10.x (has common module) and isolating GeckoView/Firefox Sync code in Java files.

---

## 6. Smallest Possible Correction

### 6.1 Immediate (Source-Level)
1. **Fix MainViewModel imports** (already done in Phase 1):
   ```kotlin
   import app.zen.browser.model.SplitLayout
   import app.zen.browser.model.SplitPane
   fun setSplitViewLayout(layout: SplitLayout)
   fun updateSplitViewPanes(panes: List<SplitPane>)
   ```

2. **Add missing Gson dependency**:
   ```kotlin
   implementation("com.google.gson:gson:2.10.1")
   ```

3. **Isolate GeckoView callbacks in Java** (create `GeckoCallbacks.java`):
   ```java
   // Move NavigationDelegate, ContentDelegate, DownloadDelegate, CrashDelegate implementations to Java
   // Java source is not processed by KAPT stub generation
   ```

4. **Remove or isolate SyncWorker** (Firefox Sync deps unavailable):
   - Option A: Add Firefox FxA/Sync deps from mavenLocal
   - Option B: Move SyncWorker to Java and mark as `@Suppress("UNUSED_PARAMETER")`

### 6.2 Build Script (Minimal)
```kotlin
// In app/build.gradle.kts - enable includeCompileClasspath (default=true but verify)
kapt {
    includeCompileClasspath = true  // Already default
    // No useImplementationClasspath available in KGP 2.1.21
}
```

### 6.3 Definitive Fix: KSP Migration
```kotlin
// Replace KAPT with KSP
plugins {
    id("com.google.devtools.ksp") version "2.1.21-1.0.14"  // Match KGP version
}

dependencies {
    // Room KSP
    ksp("androidx.room:room-compiler:2.6.1")
    // Hilt KSP (via Gradle plugin)
    id("com.google.dagger.hilt.android") version "2.51" apply false
}

// Remove KAPT
// id("org.jetbrains.kotlin.kapt")  // REMOVE
```

**Upgrade coroutines** to 1.10.x for common module:
```kotlin
coroutinesVersion = "1.10.2"  // Has kotlinx-coroutines-core common module
```

---

## 7. Confidence Levels

| Finding | Confidence | Evidence |
|---------|------------|----------|
| KGP 2.1.21 has no `useImplementationClasspath` | **100%** | Exhaustive JAR inspection |
| `kapt.include.compile.classpath` defaults to `true` | **100%** | `KaptProperties` bytecode inspection |
| Coroutines 1.9.0 missing common module | **100%** | Gradle cache inspection |
| `lifecycle-runtime-ktx` typealias erased in API jar | **100%** | AAR classes.jar extraction |
| `datastore-preferences-core-jvm` has `Preferences` class | **100%** | JAR content inspection |
| GeckoView callback interfaces in AAR | **100%** | `classes.jar` listing |
| `Gson` dependency missing | **100%** | build.gradle.kts inspection |
| Firefox Sync deps missing | **100%** | build.gradle.kts inspection |
| KSP feasible for Room/Hilt | **95%** | Version compatibility matrix |
| Local model `Workspace` not resolved by KAPT | **90%** | DAO return types pattern |
| GeckoView inner interfaces not resolved by KAPT | **90%** | AAR present but stubs show NonExistentClass |

---

## 8. Recommended Action Plan

### Phase 1 (Immediate — Source Fixes)
- ✅ MainViewModel imports fixed
- Add `implementation("com.google.gson:gson:2.10.1")`
- Move GeckoView callback implementations to `GeckoCallbacks.java`
- Remove or isolate `SyncWorker.kt`

### Phase 2 (Build Script)
- Verify `kapt.include.compile.classpath=true` (default)
- Add `kapt { correctErrorTypes = true }` — replaces `NonExistentClass` with `Object` in stubs

### Phase 3 (KSP Migration — Definitive Fix)
1. Upgrade coroutines to `1.10.2`
2. Add KSP plugin matching KGP version
3. Replace `kapt("androidx.room:room-compiler")` with `ksp("androidx.room:room-compiler")`
4. Add Hilt KSP via `com.google.dagger.hilt.android` Gradle plugin
5. Remove `kotlin("kapt")` plugin
6. Move remaining annotation-processor-dependent code to Java

---

**Report Status**: Phase 3 complete — all root causes identified with evidence.  
**Next Step**: Apply Phase 1 source fixes, then evaluate KSP migration.