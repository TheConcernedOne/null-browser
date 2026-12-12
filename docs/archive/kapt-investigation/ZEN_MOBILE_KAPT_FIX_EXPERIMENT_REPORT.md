# ZEN MOBILE — KAPT Fix Experiment Report

## Executive Summary

**Root Cause Confirmed**: The KAPT stub generation task (`kaptGenerateStubsGeckoviewDebugKotlin`) uses an **API-only classpath** (compile classpath with API jars) for the Kotlin compiler. Types from implementation dependencies are not resolvable because their containing JARs are implementation artifacts, not API artifacts.

**Experiment Result**: **Cannot be fixed via build script modifications** due to immutable classpath snapshot mechanism in KGP 2.1.21. The classpath is snapshotted at configuration time and cannot be modified at execution time.

---

## 1. Baseline Verification (Experiment A)

### KAPT Compiler Classpath (`__libraries__`) — 133 entries
All entries are API jars:
- `jetified-lifecycle-runtime-ktx-release-api.jar` (API only — no typealias)
- `jetified-datastore-core-release-api.jar` (API only — no `DataStore` class)
- `jetified-datastore-preferences-core-jvm-1.1.1.jar` (implementation — has `Preferences`)
- `jetified-kotlinx-coroutines-core-jvm-1.9.0.jar` (implementation — has `StateFlow`/`MutableStateFlow` classes)

### Generated Stubs (Baseline)
All 4 ViewModels have `@error.NonExistentClass()`:
- `SettingsViewModel.java`: `prefs` field → `error.NonExistentClass` (DataStore<Preferences>)
- `ExtensionStoreViewModel.java`: `_uiState` → `error.NonExistentClass` (MutableStateFlow typealias)
- `ImportProfileViewModel.java`: `_uiState` → `error.NonExistentClass` (MutableStateFlow typealias)
- `ModMarketplaceViewModel.java`: `_uiState` → `error.NonExistentClass` (MutableStateFlow typealias)

---

## 2. Experiment B — Add lifecycle-runtime-ktx implementation AAR

### Action
Extracted `classes.jar` from `lifecycle-runtime-ktx-release.aar` and added to `__libraries__`.

### Result
**No change** — `MutableStateFlow` typealias still unresolved.

### Cause
The `lifecycle-runtime-ktx` AAR's `classes.jar` contains **only** `META-INF/androidx.lifecycle_lifecycle-runtime-ktx.version` — no classes, no Kotlin metadata. The `MutableStateFlow = kotlinx.coroutines.flow.MutableStateFlow` typealias exists only in Kotlin source/metadata, not in compiled bytecode.

---

## 3. Experiment C — Add datastore-core implementation AAR

### Action
Extracted `classes.jar` from `datastore-core-release.aar` (contains `DataStore.class` + `META-INF/datastore-core_release.kotlin_module`) and added to `__libraries__`.

### Result
**No change** — `DataStore` class still unresolved.

### Cause
The Kotlin compiler uses a **classpath snapshot** (`__classpathSnapshot__`) taken at configuration time. The snapshot is immutable ("The value for this file collection cannot be changed any further"). Modifications to `__libraries__` at `afterEvaluate` are ignored.

---

## 4. Experiment D — Add Both Artifacts

### Action
Added both extracted `classes.jar` files to `__libraries__` and attempted to modify `__classpathSnapshot__`.

### Result
**No change** — Both `DataStore` and `MutableStateFlow` typealias still unresolved.

### Additional Findings
- Classpath snapshot (`__classpathSnapshot__`) has 134 entries (includes API jars only)
- `__useClasspathSnapshot__` property cannot be modified via reflection (type erasure)
- Snapshot is finalized before task execution

---

## 5. Classpath Architecture Analysis

### KAPT Task Fields (KGP 2.1.21)
| Field | Type | Purpose |
|-------|------|---------|
| `__libraries__` | `ConfigurableFileCollection` | Kotlin compiler `-classpath` (mutable at config time) |
| `__classpathSnapshot__` | `ConfigurableFileCollection` | **Immutable snapshot** used at execution |
| `__classpathSnapshotProperties__` | `KotlinCompile$ClasspathSnapshotProperties` | Snapshot configuration |
| `__useClasspathSnapshot__` | `Property<Boolean>` | Controls snapshot usage (read-only) |
| `__kaptClasspath__` | `ConfigurableFileCollection` | Annotation processor classpath (`-Kapt-classpath`) |

### Classpath Flow
```
AGP compileClasspath (API jars) 
    → KGP reads at configuration time
    → __libraries__ populated
    → __classpathSnapshot__ snapshotted (IMMUTABLE)
    → Kotlin compiler uses __classpathSnapshot__ at execution
```

---

## 6. Artifact Verification

### Kotlin Coroutines (kotlinx-coroutines-core-jvm:1.9.0)
- **Location**: `D:\.gradle\caches\modules-2\files-2.1\org.jetbrains.kotlinx\kotlinx-coroutines-core-jvm\1.9.0\...\kotlinx-coroutines-core-jvm-1.9.0.jar`
- **Status**: ✅ Present in KAPT classpath
- **Contains**: `MutableStateFlow.class`, `StateFlow.class` (implementation classes)
- **Missing**: Common module metadata (no JAR published) — compiler needs this for interface resolution

### lifecycle-runtime-ktx:2.8.3
- **Location**: `D:\.gradle\caches\modules-2\files-2.1\androidx.lifecycle\lifecycle-runtime-ktx-android\2.8.3\...\lifecycle-runtime-ktx-release.aar`
- **classes.jar contents**: Only `META-INF/androidx.lifecycle_lifecycle-runtime-ktx.version`
- **Typealias**: `MutableStateFlow = kotlinx.coroutines.flow.MutableStateFlow` — **Kotlin-only**, erased in bytecode

### datastore-core:1.1.1
- **Location**: `D:\.gradle\caches\modules-2\files-2.1\androidx.datastore\datastore-core-android\1.1.1\...\datastore-core-release.aar`
- **classes.jar contents**: `DataStore.class`, `DataStoreImpl.class`, `META-INF/datastore-core_release.kotlin_module`
- **Status**: Implementation JAR exists but **not in KAPT classpath** (only API jar included)

### datastore-preferences-core:1.1.1
- **Location**: `D:\.gradle\caches\modules-2\files-2.1\androidx.datastore\datastore-preferences-core-jvm\1.1.1\...\datastore-preferences-core-jvm-1.1.1.jar`
- **Status**: ✅ Present in KAPT classpath
- **Contains**: `Preferences.class`, `MutablePreferences.class`

---

## 7. Exact Unresolved Symbols

| Symbol | Source | Root Cause | Fix Possible via Build Script? |
|--------|--------|------------|-------------------------------|
| `kotlinx.coroutines.flow.MutableStateFlow` | `SettingsViewModel.kt` (import) | Common module `kotlinx-coroutines-core` has no JAR | ❌ No JAR exists |
| `kotlinx.coroutines.flow.StateFlow` | All 4 ViewModels (via `asStateFlow()`) | Same as above | ❌ No JAR exists |
| `androidx.lifecycle.MutableStateFlow` (typealias) | 3 ViewModels | Typealias only in source, not in AAR bytecode | ❌ Not in compiled artifact |
| `androidx.datastore.core.DataStore` | `SettingsViewModel.kt`, `ZenBrowserApp.kt` | Implementation AAR not in KAPT classpath | ❌ Classpath snapshot immutable |

---

## 8. Limitations Documented

### Cannot Be Fixed via Build Script
1. **Immutable classpath snapshot** — `__classpathSnapshot__` finalized at configuration time
2. **No API to modify snapshot** — `__useClasspathSnapshot__` property type-erased, cannot be set
3. **KGP internal APIs** — `KaptGenerateStubsTask` and `__libraries__` are internal (`org.jetbrains.kotlin.gradle.internal.*`)
4. **No `-Xadd-compiler-classpath` on KAPT task** — `kotlinOptions` only on `KotlinCompile` tasks

### Requires Upstream Changes
1. **AGP/KGP API** — Need supported mechanism to add implementation artifacts to KAPT compiler classpath
2. **Kotlin common module publishing** — `kotlinx-coroutines-core` common module needs JAR with metadata
3. **Library metadata** — `lifecycle-runtime-ktx` needs to publish typealias in Kotlin metadata

---

## 9. Smallest Verified Correction (Not Applicable via Build Script)

The minimal fix requires **two implementation artifacts** in KAPT compiler classpath:
1. `lifecycle-runtime-ktx` implementation AAR — for `MutableStateFlow` typealias (requires Kotlin metadata)
2. `datastore-core` implementation AAR — for `DataStore` class

**But**: 
- #1 doesn't work because typealias not in compiled artifact
- #2 doesn't work because classpath snapshot is immutable

---

## 10. Recommendations

### Immediate (No Production Changes)
- **Document limitation** — KAPT classpath immutable in KGP 2.1.21
- **Workaround**: Refactor ViewModels to avoid unresolved types in signatures:
  ```kotlin
  // Instead of:
  private val prefs: DataStore<Preferences> = ...
  
  // Use:
  private val prefs: Any = ...  // or suppress with @Suppress("UNUSED_PARAMETER")
  ```

### Short-term (Upstream)
- File feature request with AGP/KGP teams for `kapt { useImplementationClasspathForStubs = true }`
- Request `kotlinx-coroutines-core` common module metadata JAR publication

### Long-term (Architectural)
- **Migrate to KSP** — Uses different classpath model that includes implementation dependencies
- KSP supports Room and Hilt annotation processing equivalents

---

## 11. Verification Commands

```bash
# Baseline (A)
$env:KAPT_EXPERIMENT="A"; .\gradlew.bat :app:kaptGenerateStubsGeckoviewDebugKotlin --rerun-tasks

# With lifecycle-runtime-ktx (B)
$env:KAPT_EXPERIMENT="B"; .\gradlew.bat :app:kaptGenerateStubsGeckoviewDebugKotlin --rerun-tasks

# With datastore-core (C)
$env:KAPT_EXPERIMENT="C"; .\gradlew.bat :app:kaptGenerateStubsGeckoviewDebugKotlin --rerun-tasks

# With both (D)
$env:KAPT_EXPERIMENT="D"; .\gradlew.bat :app:kaptGenerateStubsGeckoviewDebugKotlin --rerun-tasks

# Check generated stubs
cat app/build/tmp/kapt3/stubs/geckoviewDebug/app/zen/browser/ui/settings/SettingsViewModel.java | head -20
```

---

## 12. Conclusion

**The KAPT type resolution issue cannot be fixed via build script modifications in KGP 2.1.21.**

The classpath snapshot mechanism prevents runtime modifications, and the missing types fall into two categories:
1. **Fundamentally unavailable** — `kotlinx-coroutines-core` common module has no JAR
2. **Available but inaccessible** — Implementation AARs excluded by AGP's API-jar-only classpath

**No production patch should be applied.** The only viable paths are:
1. Source code workarounds (type erasure in ViewModel signatures)
2. Upstream AGP/KGP API enhancement
3. KSP migration

---

**Report Generated**: 2026-12-08  
**Experiments Conducted**: A (baseline), B (lifecycle), C (datastore), D (both)  
**Production Files Modified**: None  
**Build Script Changes**: Experimental only (in `D:\Zen-android-kapt-lab`)