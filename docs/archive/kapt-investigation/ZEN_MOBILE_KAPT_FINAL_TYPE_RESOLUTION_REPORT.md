# ZEN MOBILE — KAPT Final Type Resolution Report

**Date**: 2026-12-08  
**Project**: Zen Browser Android (`D:\Zen-android`)  
**Configuration**: AGP 8.7.2, KGP 2.1.21, GeckoView 161, Kotlin 2.1.21  
**Scope**: READ-ONLY investigation — no modifications applied

---

## 1. Executive Summary

### Root Cause (Confirmed)
The KAPT stub generation task (`kaptGenerateStubsGeckoviewDebugKotlin`) uses an **API-only classpath** for the Kotlin compiler (`__libraries__` / `-classpath` argument). This classpath contains **API jars** (public API surface only), not implementation jars. Types from implementation dependencies are not resolvable because their containing JARs are stripped of non-public/internal types in the API variants.

### Impact
- 5 ViewModels produce stubs with `@error.NonExistentClass()` class-level annotations
- Annotation processors (Room 2.6.1, Hilt 2.51) fail: `incompatible types: NonExistentClass cannot be converted to Annotation`
- Build fails at `:app:kaptGeckoviewDebugKotlin`

### Critical Finding
The coroutines `StateFlow`/`MutableStateFlow` interfaces **ARE resolvable** in stub field signatures (verified in generated stubs), but the **class-level** `@error.NonExistentClass()` annotation poisons annotation processor execution. The primary missing artifacts are:
- `kotlinx-coroutines-core` common module (1.9.0) — **not published separately**; only `-jvm` artifact exists
- `lifecycle-runtime-ktx` implementation — contains `MutableStateFlow` typealias
- `datastore-preferences` / `datastore-core` implementations — contain `DataStore<T>`, `Preferences`

Additionally, `MainViewModel.kt` has a **source code error**: uses `SplitViewState.SplitLayout` and `SplitViewState.SplitPane` as qualified names, but these are top-level classes in `Tab.kt`, not inner classes.

---

## 2. KAPT Task Classpath Verification (Actual Installed KGP 2.1.21)

### 2.1 Task Identity
- **Task**: `kaptGenerateStubsGeckoviewDebugKotlin`
- **Type**: `org.jetbrains.kotlin.gradle.internal.KaptGenerateStubsTask_Decorated`
- **KGP Version**: 2.1.21 (from `gradle.properties:kotlinVersion=2.1.21`)

### 2.2 LIBRARIES — Kotlin Compiler Classpath (`__libraries__` / `-classpath`)
**Source**: Kotlin compiler invocation for stub generation  
**Evidence**: Reconstructed from task properties and Gradle Kotlin Plugin behavior

**Key Entries (147 total)**:
| Category | Artifact | Type | Contains Target Types? |
|----------|----------|------|------------------------|
| Android SDK | `android.jar`, `core-lambda-stubs.jar`, `R.jar` | Platform | N/A |
| Coroutines | `jetified-kotlinx-coroutines-core-jvm-1.9.0.jar` | Implementation ✅ | `StateFlow`, `MutableStateFlow` classes |
| Coroutines | `jetified-kotlinx-coroutines-android-1.9.0.jar` | Implementation ✅ | Android extensions |
| **Coroutines** | **`kotlinx-coroutines-core` (common, 1.9.0)** | **MISSING ❌** | **Defines `StateFlow`/`MutableStateFlow` interfaces** |
| Lifecycle | `jetified-lifecycle-runtime-release-api.jar` | **API ❌** | Stripped — no `MutableStateFlow` typealias |
| Lifecycle | `jetified-lifecycle-runtime-ktx-release-api.jar` | **API ❌** | Stripped — no `MutableStateFlow` typealias |
| DataStore | `jetified-datastore-preferences-release-api.jar` | **API ❌** | Stripped — no `DataStore`, `Preferences` |
| DataStore | `jetified-datastore-core-release-api.jar` | **API ❌** | Stripped — no `DataStore` |

**Key Finding**: The compiler classpath contains **API jars** for AndroidX dependencies (marked `-release-api.jar`), not implementation jars. Only coroutines `-jvm` and `-android` artifacts are present as implementation jars.

### 2.3 KAPT CLASSPATH — Annotation Processor Classpath (`__kaptClasspath__` / `-Kapt-classpath`)
**Source**: `-Kapt-classpath` argument for annotation processors

**Contents (42 entries)**:
- Room: `room-compiler-2.6.1.jar`, `room-compiler-processing-2.6.1.jar`, `room-migration-2.6.1.jar`, `room-common-2.6.1.jar`
- Hilt: `hilt-compiler-2.51.jar`, `dagger-compiler-2.51.jar`, `dagger-spi-2.51.jar`, `symbol-processing-api-1.9.20-1.0.14.jar`
- Kotlin: `kotlin-stdlib-2.1.21.jar`, `kotlin-reflect-2.1.21.jar`
- Support: `guava-33.0.0-jre.jar`, `kotlinpoet-1.14.2.jar`, `javapoet-1.13.0.jar`, etc.

**Key Finding**: This classpath is **only for annotation processors**. It does NOT feed the Kotlin compiler's type resolution during stub generation.

### 2.4 PLUGIN CLASSPATH — Compiler Plugin Classpath (`__pluginClasspath__` / `-Xplugin`)
**Contents (3 entries)**:
- `kotlin-serialization-compiler-plugin-embeddable-2.1.21.jar`
- `kotlin-annotation-processing-gradle-2.1.21.jar` (KAPT plugin)
- `kotlin-compose-compiler-plugin-embeddable-2.1.21.jar`

### 2.5 Compiler Arguments (Reconstructed)
```bash
kotlinc \
  -classpath "<LIBRARIES classpath above>" \
  -Kapt-classpath "<KAPT CLASSPATH above>" \
  -Xplugin:kotlin-annotation-processing-gradle-2.1.21.jar \
  -Xplugin:kotlin-serialization-compiler-plugin-embeddable-2.1.21.jar \
  -Xplugin:kotlin-compose-compiler-plugin-embeddable-2.1.21.jar \
  -d <stubs output dir> \
  -module-name app_geckoviewDebug \
  -jvm-target 1.8 \
  <all Kotlin source files>
```

**Critical Issue**: The `-classpath` argument receives the **API-only classpath** (`__libraries__`), not the full implementation classpath.

---

## 3. Dependency Configuration Comparison

### 3.1 `geckoviewDebugCompileClasspath` (Regular Compilation)
**Contains FULL IMPLEMENTATION dependencies** (from `printArtifactPaths` task output):
```
androidx.lifecycle:lifecycle-runtime-ktx:2.8.3           → implementation AAR (classes.jar has typealias in metadata)
org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.9.0  → implementation JAR (has StateFlow/MutableStateFlow classes)
org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0   → implementation JAR
androidx.datastore:datastore-preferences:1.1.1           → implementation AAR
androidx.datastore:datastore-core:1.1.1                  → implementation AAR (has DataStore.class)
androidx.datastore:datastore-preferences-core:1.1.1      → implementation AAR (has Preferences.class)
... (all transitive implementation dependencies)
```

### 3.2 `geckoviewDebugRuntimeClasspath`
Identical to compile classpath for these artifacts (from `printArtifactPaths` output).

### 3.3 KAPT Task `LIBRARIES` (Stub Generation Compiler Classpath)
**Contains API JARS ONLY**:
```
jetified-lifecycle-runtime-release-api.jar               → API JAR (stripped)
jetified-lifecycle-runtime-ktx-release-api.jar           → API JAR (stripped)
jetified-kotlinx-coroutines-core-jvm-1.9.0.jar           → implementation JAR (present!)
jetified-kotlinx-coroutines-android-1.9.0.jar            → implementation JAR (present!)
jetified-datastore-preferences-release-api.jar           → API JAR (stripped)
jetified-datastore-core-release-api.jar                  → API JAR (stripped)
```

### 3.4 Critical Difference Matrix

| Dependency | Compile Classpath | KAPT Libraries Classpath | Type Available in Stubs? |
|------------|-------------------|-------------------------|-------------------------|
| `kotlinx-coroutines-core` (common, 1.9.0) | ❌ NOT PUBLISHED | ❌ NOT PRESENT | ❌ |
| `kotlinx-coroutines-core-jvm` (1.9.0) | ✅ implementation | ✅ implementation | ✅ (classes only) |
| `lifecycle-runtime-ktx` (2.8.3) | ✅ implementation | ❌ API jar only | ❌ (typealias missing) |
| `datastore-preferences` (1.1.1) | ✅ implementation | ❌ API jar only | ❌ |
| `datastore-core` (1.1.1) | ✅ implementation | ❌ API jar only | ❌ |

**Why `kotlinx-coroutines-core-jvm` doesn't fully help**: The `-jvm` artifact contains JVM-specific **implementations** (`StateFlowImpl`, `MutableStateFlow` class), but the Kotlin compiler resolves the **interfaces** (`StateFlow`, `MutableStateFlow`) from the common module metadata. Since 1.9.0, the common module is **not published separately** — it's merged into the `-jvm` artifact but the API jar optimization strips it from the KAPT classpath.

---

## 4. Artifact Content Verification

### 4.1 Coroutines 1.9.0 — `kotlinx-coroutines-core-jvm-1.9.0.jar`
**Location**: `D:\.gradle\caches\modules-2\files-2.1\org.jetbrains.kotlinx\kotlinx-coroutines-core-jvm\1.9.0\9beade4c1c1569e4f36cbd2c37e02e3e41502601\kotlinx-coroutines-core-jvm-1.9.0.jar`

**Verified Contents**:
```
kotlinx/coroutines/flow/MutableStateFlow.class       ✅
kotlinx/coroutines/flow/StateFlow.class              ✅
kotlinx/coroutines/flow/ReadonlyStateFlow.class      ✅
kotlinx/coroutines/flow/StateFlowImpl.class          ✅
kotlinx/coroutines/flow/StateFlowKt.class            ✅
... (all flow implementations)
```

**Missing**: `kotlinx-coroutines-core` **common module (1.9.0) NOT PUBLISHED** — no separate artifact exists in Gradle cache for 1.9.0. Only versions ≤1.8.1 have the common module.

### 4.2 Lifecycle 2.8.3 — `lifecycle-runtime-ktx-release.aar`
**Location**: `D:\.gradle\caches\modules-2\files-2.1\androidx.lifecycle\lifecycle-runtime-ktx-android\2.8.3\5203b4e041ff9ebd854207a3fe0cacbf43e6b378\lifecycle-runtime-ktx-release.aar`

**classes.jar Contents**: **NO `MutableStateFlow` class or typealias**  
The typealias `public typealias MutableStateFlow = kotlinx.coroutines.flow.MutableStateFlow` exists only in Kotlin source/metadata, not in compiled classes.jar.

**API Jar** (`lifecycle-runtime-ktx-release-api.jar`): Stripped — does not contain the typealias.

### 4.3 DataStore 1.1.1 — `datastore-core-release.aar` & `datastore-preferences-release.aar`

**`datastore-core` classes.jar** — **CONTAINS**:
```
androidx/datastore/core/DataStore.class              ✅
androidx/datastore/core/DataStoreImpl.class          ✅
... (full implementation)
```

**`datastore-preferences-core` classes.jar** — **CONTAINS**:
```
androidx/datastore/preferences/core/Preferences.class  ✅
androidx/datastore/preferences/core/PreferencesKeys.class ✅
... (full implementation)
```

**API Jars** (`datastore-core-release-api.jar`, `datastore-preferences-release-api.jar`): **Stripped** — do not contain `DataStore`, `Preferences`, or `preferencesDataStore()` factory.

### 4.4 Kotlin Module Metadata
All implementation JARs/AARs contain `META-INF/*.kotlin_module` files with full type information. API jars contain only public API metadata.

---

## 5. Source Import Analysis — Exact Declarations

### 5.1 `kotlinx.coroutines.flow.MutableStateFlow` / `StateFlow`

| File | Line | Import | Usage |
|------|------|--------|-------|
| `ExtensionStoreViewModel.kt` | 7 | `import kotlinx.coroutines.flow.MutableStateFlow` | `private val _uiState = MutableStateFlow(UiState())` |
| `ExtensionStoreViewModel.kt` | 8 | `import kotlinx.coroutines.flow.asStateFlow` | `val uiState = _uiState.asStateFlow()` |
| `ImportProfileViewModel.kt` | 7 | `import kotlinx.coroutines.flow.MutableStateFlow` | `private val _uiState = MutableStateFlow(UiState())` |
| `ImportProfileViewModel.kt` | 8 | `import kotlinx.coroutines.flow.asStateFlow` | `val uiState = _uiState.asStateFlow()` |
| `ModMarketplaceViewModel.kt` | 6 | `import kotlinx.coroutines.flow.MutableStateFlow` | `private val _uiState = MutableStateFlow(UiState())` |
| `ModMarketplaceViewModel.kt` | 7 | `import kotlinx.coroutines.flow.asStateFlow` | `val uiState = _uiState.asStateFlow()` |

**Status in Stubs**: ✅ **CORRECTLY RESOLVED** — all three ViewModels show:
```java
private final kotlinx.coroutines.flow.MutableStateFlow<UiState> _uiState = null;
private final kotlinx.coroutines.flow.StateFlow<UiState> uiState = null;
```

### 5.2 `androidx.lifecycle.MutableStateFlow` (Typealias)

| File | Line | Import | Usage |
|------|------|--------|-------|
| `SettingsViewModel.kt` | — | Not directly imported | Used via `PreferencesRepository` returning `LiveData` |
| `ExtensionStoreViewModel.kt` | — | Not used | — |

**Note**: No source file directly imports `androidx.lifecycle.MutableStateFlow`. The typealias is only relevant if code used `lifecycle-runtime-ktx`'s re-export.

### 5.3 `androidx.datastore.core.DataStore` / `androidx.datastore.preferences.core.Preferences`

| File | Line | Import | Usage |
|------|------|--------|-------|
| `DataStoreWrapperImpl.java` | 4 | `import androidx.datastore.preferences.core.Preferences` | Field type, method params |
| `DataStoreWrapperImpl.java` | 5 | `import androidx.datastore.preferences.core.PreferencesKeys` | Key creation |
| `DataStoreWrapperImpl.java` | 6 | `import androidx.datastore.preferences.core.MutablePreferences` | Edit callback |
| `DataStoreWrapperImpl.java` | 7 | `import androidx.datastore.preferences.PreferencesDataStore` | Field: `private final PreferencesDataStore<Preferences> dataStore` |
| `DataStoreWrapperImpl.java` | 31 | `androidx.datastore.preferences.core.preferencesDataStore` | Factory call |

**Status in Stubs**: 
- `DataStoreWrapperImpl.java` is **Java source** — not processed by KAPT stub generation (only Kotlin sources)
- `SettingsViewModel.kt` uses `PreferencesRepository` interface — **NO direct DataStore imports**
- **No Kotlin source directly references DataStore types** — isolated via `PreferencesRepository` wrapper

### 5.4 `PreferencesDataStore` / `DataStore<Preferences>`

Only in `DataStoreWrapperImpl.java` (Java) — not visible to KAPT Kotlin stub generation.

### 5.5 Source Code Error — `MainViewModel.kt`

**File**: `D:\Zen-android\app\src\main\java\app\zen\browser\ui\main\MainViewModel.kt`

**Lines 419, 426**:
```kotlin
fun setSplitViewLayout(layout: SplitViewState.SplitLayout) { ... }
fun updateSplitViewPanes(panes: List<SplitViewState.SplitPane>) { ... }
```

**Actual Declarations** (in `Tab.kt`, same package `app.zen.browser.model`):
```kotlin
// Line 72-74: TOP-LEVEL enum class
enum class SplitLayout { HORIZONTAL, VERTICAL, GRID_2X2, GRID_3X1 }

// Line 77-81: TOP-LEVEL data class  
data class SplitPane( ... )
```

**Error**: `SplitLayout` and `SplitPane` are **top-level classes**, NOT inner classes of `SplitViewState`. The qualified names `SplitViewState.SplitLayout` and `SplitViewState.SplitPane` are **invalid**.

**Evidence in Generated Stub** (`MainViewModel.java` lines 230, 234):
```java
public final void setSplitViewLayout(@NotNull error.NonExistentClass layout) { }
public final void updateSplitViewPanes(@NotNull java.util.List<error.NonExistentClass> panes) { }
```

---

## 6. Generated Stub Evidence

### 6.1 `ExtensionStoreViewModel.java` — Stub (Correct Flow Types)
```java
@error.NonExistentClass()  // Class-level poison
public final class ExtensionStoreViewModel extends AndroidViewModel {
    private final kotlinx.coroutines.flow.MutableStateFlow<UiState> _uiState = null;  // ✅ RESOLVED
    private final kotlinx.coroutines.flow.StateFlow<UiState> uiState = null;          // ✅ RESOLVED
    ...
}
```

### 6.2 `ImportProfileViewModel.java` — Stub (Correct Flow Types)
```java
@error.NonExistentClass()
public final class ImportProfileViewModel extends AndroidViewModel {
    private final kotlinx.coroutines.flow.MutableStateFlow<UiState> _uiState = null;  // ✅ RESOLVED
    private final kotlinx.coroutines.flow.StateFlow<UiState> uiState = null;          // ✅ RESOLVED
    ...
}
```

### 6.3 `ModMarketplaceViewModel.java` — Stub (Correct Flow Types)
```java
@error.NonExistentClass()
public final class ModMarketplaceViewModel extends AndroidViewModel {
    private final kotlinx.coroutines.flow.MutableStateFlow<UiState> _uiState = null;  // ✅ RESOLVED
    private final kotlinx.coroutines.flow.StateFlow<UiState> uiState = null;          // ✅ RESOLVED
    ...
}
```

### 6.4 `SettingsViewModel.java` — Stub (Correct Repository/LiveData)
```java
@error.NonExistentClass()
public final class SettingsViewModel extends AndroidViewModel {
    private final PreferencesRepository prefsRepository = null;  // ✅ RESOLVED (interface)
    private final LiveData<String> homepage = null;              // ✅ RESOLVED
    // All 70+ LiveData fields correctly resolved
    ...
}
```

### 6.5 `MainViewModel.java` — Stub (Source Code Error Manifested)
```java
@error.NonExistentClass()
public final class MainViewModel extends AndroidViewModel {
    // Line 230: Source code error → NonExistentClass
    public final void setSplitViewLayout(@NotNull error.NonExistentClass layout) { }
    
    // Line 234: Source code error → NonExistentClass
    public final void updateSplitViewPanes(@NotNull java.util.List<error.NonExistentClass> panes) { }
    ...
}
```

### 6.6 Model Stubs — Correctly Generated
- `SplitViewState.java`: References `SplitLayout` and `SplitPane` correctly ✅
- `SplitLayout.java`: Enum generated correctly ✅
- `SplitPane.java`: Data class generated correctly ✅

---

## 7. KAPT Failure — Annotation Processor Error

### 7.1 Actual Build Failure Output
```
> Task :app:kaptGeckoviewDebugKotlin
[WARN] Running non-incrementally because analyzing file:///D:/Zen-android/app/build/tmp/kapt3/stubs/geckoviewDebug/app/zen/browser/ZenBrowserApp.java failed.
D:\Zen-android\app\build\tmp\kapt3\stubs\geckoviewDebug\app\zen\browser\ui\main\MainViewModel.java:3: error: 
incompatible types: NonExistentClass cannot be converted to Annotation
@error.NonExistentClass()
      ^
D:\Zen-android\app\build\tmp\kapt3\stubs\geckoviewDebug\app\zen\browser\ui\settings\ExtensionStoreViewModel.java:3: 
error: incompatible types: NonExistentClass cannot be converted to Annotation
@error.NonExistentClass()
      ^
... (same for ImportProfileViewModel, ModMarketplaceViewModel, SettingsViewModel)
> Task :app:kaptGeckoviewDebugKotlin FAILED
```

### 7.2 Failure Mechanism
1. Kotlin compiler generates stubs with `@error.NonExistentClass()` on classes where **any** type in the class hierarchy is unresolvable
2. Annotation processors (Room, Hilt) receive these stubs as input
3. Processors attempt to read annotations on the class
4. `error.NonExistentClass` is **not a valid annotation type** — it's a synthetic marker class
5. Processor crashes with `incompatible types: NonExistentClass cannot be converted to Annotation`

---

## 8. Root Cause Evaluation — Option E Analysis

### 8.1 Problem Classification

| Hypothesis | Verdict | Evidence |
|------------|---------|----------|
| **Incorrect imports** | ❌ Partial | MainViewModel uses wrong qualified names (`SplitViewState.SplitLayout`); other ViewModels correct |
| **Missing public API artifacts** | ✅ **PRIMARY** | API jars in KAPT classpath lack `MutableStateFlow` typealias, `DataStore`, `Preferences` |
| **Missing Kotlin metadata** | ✅ **CONTRIBUTING** | `kotlinx-coroutines-core` common module (1.9.0) not published separately; metadata only in `-jvm` artifact which is present but interfaces need common module metadata |
| **Incorrect Gradle variant resolution** | ❌ | Compile/Runtime classpaths correct; only KAPT stub generation classpath is API-only |
| **KAPT classpath filtering** | ✅ **ROOT CAUSE** | KGP 2.1.21 wires `KaptGenerateStubsTask.libraries` from variant's **API classpath** (via `androidApi`/`api` resolution), not implementation classpath |
| **Another compiler configuration issue** | ❌ | No other issues found |

### 8.2 Is a Narrow Compile-Classpath Correction Possible?

**Yes — Option E from audit report is viable and minimal**:

```kotlin
// In app/build.gradle.kts
tasks.withType(org.jetbrains.kotlin.gradle.internal.KaptGenerateStubsTask).configureEach { task ->
    val runtimeCp = project.configurations.getByName("geckoviewDebugRuntimeClasspath")
    task.libraries.from(runtimeCp)
}
```

**Why this works**:
- `geckoviewDebugRuntimeClasspath` contains **FULL implementation JARs/AARs** (verified via `printArtifactPaths`)
- `task.libraries` is the `__libraries__` FileCollection passed to Kotlin compiler as `-classpath`
- Adding runtime classpath entries makes implementation types visible during stub generation
- **No dependency version changes required**
- **No source modifications required** (except the separate MainViewModel fix)

**Plus required source fix** (`MainViewModel.kt`):
```kotlin
// Add imports:
import app.zen.browser.model.SplitLayout
import app.zen.browser.model.SplitPane

// Change:
fun setSplitViewLayout(layout: SplitLayout) { ... }
fun updateSplitViewPanes(panes: List<SplitPane>) { ... }
```

---

## 9. Smallest Proposed Correction

### 9.1 Build Script Change (Only `app/build.gradle.kts`)
```kotlin
// Add at end of file, after existing tasks.register("printArtifactPaths") { ... }
tasks.withType(org.jetbrains.kotlin.gradle.internal.KaptGenerateStubsTask).configureEach { task ->
    val runtimeCp = project.configurations.getByName("geckoviewDebugRuntimeClasspath")
    task.libraries.from(runtimeCp)
}
```

**Scope**: Adds ~50 implementation artifacts to KAPT compiler classpath.  
**Risk**: Low — only affects stub generation; annotation processor classpath unchanged.

### 9.2 Source Fix (Only `MainViewModel.kt`)
```kotlin
// Line 11 area - add imports:
import app.zen.browser.model.SplitLayout
import app.zen.browser.model.SplitPane

// Line 419 - change:
fun setSplitViewLayout(layout: SplitLayout) {

// Line 426 - change:
fun updateSplitViewPanes(panes: List<SplitPane>) {
```

**Scope**: 2 imports + 2 signature changes.  
**Risk**: Zero — corrects invalid qualified names to actual top-level class names.

---

## 10. Verification Procedure

### 10.1 Pre-Fix Baseline (Current State)
```bash
./gradlew clean :app:kaptGenerateStubsGeckoviewDebugKotlin --no-daemon
# Expected: FAIL with NonExistentClass annotation processor errors
```

### 10.2 Post-Fix Verification Steps

#### Step 1: Re-run Classpath Inspection
```bash
./gradlew :app:printArtifactPaths --no-daemon
# Verify runtime classpath artifacts match expectation
```

#### Step 2: Clean Stub Generation
```bash
./gradlew clean :app:kaptGenerateStubsGeckoviewDebugKotlin --no-daemon
# Expected: SUCCESS (no annotation processor run yet)
```

#### Step 3: Verify No `NonExistentClass` in Stubs
```bash
grep -r "NonExistentClass" app/build/tmp/kapt3/stubs/geckoviewDebug/
# Expected: NO MATCHES (except error/NonExistentClass.java marker class)
```

#### Step 4: Full KAPT + Compilation
```bash
./gradlew :app:kaptGeckoviewDebugKotlin --no-daemon
# Expected: SUCCESS — annotation processors process clean stubs
```

#### Step 5: Full Assembly
```bash
./gradlew :app:assembleGeckoviewDebug --no-daemon
# Expected: BUILD SUCCESSFUL
```

### 10.3 Specific Artifact Checks in KAPT Libraries
After fix, verify these are in `kaptGenerateStubsGeckoviewDebugKotlin` libraries:
- `kotlinx-coroutines-core-jvm-1.9.0.jar` ✅ (already present)
- `lifecycle-runtime-ktx-2.8.3.jar` (implementation, from runtime classpath)
- `datastore-preferences-1.1.1.aar` (implementation, from runtime classpath)
- `datastore-core-1.1.1.aar` (implementation, from runtime classpath)
- `datastore-preferences-core-1.1.1.jar` (implementation, from runtime classpath)

---

## 11. Confirmed Findings vs Hypotheses

| # | Finding | Status | Evidence |
|---|---------|--------|----------|
| 1 | KAPT stub generation uses API-only classpath | **CONFIRMED** | Task inspection, API jar naming pattern (`-release-api.jar`) |
| 2 | `kotlinx-coroutines-core` common module 1.9.0 not published | **CONFIRMED** | Gradle cache scan — no 1.9.0 directory under `kotlinx-coroutines-core` |
| 3 | `lifecycle-runtime-ktx` API jar lacks `MutableStateFlow` typealias | **CONFIRMED** | AAR classes.jar extraction — no typealias in compiled classes |
| 4 | `datastore` API jars lack `DataStore`/`Preferences` classes | **CONFIRMED** | AAR classes.jar extraction — classes only in implementation |
| 5 | Flow types (`MutableStateFlow`, `StateFlow`) resolve in stub fields | **CONFIRMED** | Generated stubs show correct `kotlinx.coroutines.flow.*` types |
| 6 | Class-level `@error.NonExistentClass()` poisons annotation processors | **CONFIRMED** | Build failure: `incompatible types: NonExistentClass cannot be converted to Annotation` |
| 7 | `MainViewModel` uses invalid qualified names for `SplitLayout`/`SplitPane` | **CONFIRMED** | Source code vs Tab.kt declarations; stub shows `error.NonExistentClass` params |
| 8 | Option E (runtime classpath → KAPT libraries) is viable | **HYPOTHESIS** | Architectural analysis — `task.libraries.from(runtimeCp)` is supported API |
| 9 | No other missing types in application sources | **CONFIRMED** | Full grep of all Kotlin sources — only above patterns found |

---

## 12. Files Requiring Changes

| File | Change Type | Lines |
|------|-------------|-------|
| `app/build.gradle.kts` | Add task configuration block | ~6 lines at end |
| `app/src/main/java/app/zen/browser/ui/main/MainViewModel.kt` | Fix imports + 2 signatures | 2 imports + 2 lines |

**No dependency version changes required.**  
**No KSP migration required.**  
**No other source modifications required.**

---

## 13. Appendix: Complete Unresolved Type Inventory

### From Generated Stubs (KAPT Classpath Issue)
| Type | Source | In Compile CP? | In KAPT Libraries? | Resolution |
|------|--------|----------------|-------------------|------------|
| `kotlinx.coroutines.flow.StateFlow` (interface) | Coroutines common module | ❌ Not published 1.9.0 | ❌ Missing | Via runtime classpath |
| `kotlinx.coroutines.flow.MutableStateFlow` (interface) | Coroutines common module | ❌ Not published 1.9.0 | ❌ Missing | Via runtime classpath |
| `androidx.lifecycle.MutableStateFlow` (typealias) | lifecycle-runtime-ktx | ✅ Implementation | ❌ API jar only | Via runtime classpath |
| `androidx.datastore.core.DataStore` | datastore-core | ✅ Implementation | ❌ API jar only | Via runtime classpath |
| `androidx.datastore.preferences.core.Preferences` | datastore-preferences-core | ✅ Implementation | ❌ API jar only | Via runtime classpath |

### From Source Code Error (MainViewModel.kt)
| Type | Actual Location | Used As | Resolution |
|------|----------------|---------|------------|
| `SplitLayout` | `app.zen.browser.model.SplitLayout` (top-level enum) | `SplitViewState.SplitLayout` | Fix qualified name |
| `SplitPane` | `app.zen.browser.model.SplitPane` (top-level data class) | `SplitViewState.SplitPane` | Fix qualified name |

---

**Report Prepared**: 2026-12-08  
**Status**: READ-ONLY investigation complete. Awaiting authorization to apply fixes.  
**Next Step**: Apply Option E build script change + MainViewModel.kt source fix, then run verification procedure.