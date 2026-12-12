# ZEN MOBILE — KAPT Compiler Classpath Audit

## Executive Summary

**Root Cause**: The KAPT stub generation task (`kaptGenerateStubsGeckoviewDebugKotlin`) uses an **API-only classpath** (compile classpath with API jars) for the Kotlin compiler, not the full implementation classpath. Types from implementation dependencies (`kotlinx.coroutines.flow.StateFlow`, `androidx.lifecycle.MutableStateFlow`, `androidx.datastore.core.DataStore`) are not resolvable because their containing JARs are implementation artifacts, not API artifacts.

**Impact**: Four ViewModels produce stubs with `@error.NonExistentClass()` placeholders, causing annotation processors (Room, Hilt) to fail.

---

## 1. Actual KAPT Task Classpath Evidence

### Task: `kaptGenerateStubsGeckoviewDebugKotlin`
**Type**: `org.jetbrains.kotlin.gradle.internal.KaptGenerateStubsTask_Decorated`

### 1.1 LIBRARIES (Kotlin Compiler Classpath - `__libraries__`)
**Source**: Kotlin compiler `-classpath` argument for stub generation

**Contents** (147 entries):
- Android SDK: `android.jar`, `core-lambda-stubs.jar`, `R.jar`
- **API jars only** (marked `-api.jar` or `release-api`):
  - `jetified-lifecycle-runtime-release-api.jar` ❌ (no `MutableStateFlow`)
  - `jetified-lifecycle-runtime-ktx-release-api.jar` ❌ (no `MutableStateFlow`)
  - `jetified-kotlinx-coroutines-core-jvm-1.9.0.jar` ✅ (contains `StateFlow`, `MutableStateFlow`)
  - `jetified-kotlinx-coroutines-android-1.9.0.jar` ✅
  - `jetified-datastore-preferences-release-api.jar` ❌ (no `DataStore`, `Preferences`)
  - `jetified-datastore-core-release-api.jar` ❌ (no `DataStore`)
  - `jetified-lifecycle-livedata-ktx-2.8.3-api.jar` ❌
  - `jetified-lifecycle-viewmodel-ktx-2.8.3-api.jar` ❌
  - All other AndroidX dependencies as API jars

**Key Finding**: The compiler classpath contains **API jars** (public API surface only), not implementation jars. API jars strip internal/non-public types.

### 1.2 KAPT CLASSPATH (Annotation Processor Classpath - `__kaptClasspath__`)
**Source**: `-Kapt-classpath` argument for annotation processors

**Contents** (42 entries):
- Room: `room-compiler-2.6.1.jar`, `room-compiler-processing-2.6.1.jar`, `room-migration-2.6.1.jar`, `room-common-2.6.1.jar`
- Hilt: `hilt-compiler-2.51.jar`, `dagger-compiler-2.51.jar`, `dagger-spi-2.51.jar`, `symbol-processing-api-1.9.20-1.0.14.jar`
- Kotlin stdlib/reflect (2.1.21)
- Supporting libraries: `guava-33.0.0-jre.jar`, `kotlinpoet-1.14.2.jar`, `javapoet-1.13.0.jar`, etc.

**Key Finding**: This classpath is **only for annotation processors**. It does NOT feed the Kotlin compiler's type resolution during stub generation.

### 1.3 PLUGIN CLASSPATH (Compiler Plugin Classpath - `__pluginClasspath__`)
**Source**: `-Xplugin` arguments

**Contents** (3 entries):
- `kotlin-serialization-compiler-plugin-embeddable-2.1.21.jar`
- `kotlin-annotation-processing-gradle-2.1.21.jar` (KAPT plugin)
- `kotlin-compose-compiler-plugin-embeddable-2.1.21.jar`

### 1.4 SOURCES (`__additionalSources__`, `__friendPaths__`)
**Contents**: All Kotlin source files under `app/src/main/java/...`

---

## 2. Compile Classpath Comparison

### `geckoviewDebugCompileClasspath` (Regular Compilation)
**Contains FULL IMPLEMENTATION dependencies**:
```
androidx.lifecycle:lifecycle-runtime-ktx:2.8.3        → implementation JAR
org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0   → implementation JAR (common module)
org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.9.0
androidx.datastore:datastore-preferences:1.1.1        → implementation JAR
androidx.datastore:datastore-core:1.1.1               → implementation JAR
androidx.datastore:datastore-preferences-core:1.1.1
... (all transitive implementation dependencies)
```

### KAPT Task `LIBRARIES` (Stub Generation Compiler Classpath)
**Contains API JARS ONLY**:
```
jetified-lifecycle-runtime-release-api.jar            → API JAR (stripped)
jetified-lifecycle-runtime-ktx-release-api.jar        → API JAR (stripped)
jetified-kotlinx-coroutines-core-jvm-1.9.0.jar        → implementation JAR (present!)
jetified-kotlinx-coroutines-android-1.9.0.jar         → implementation JAR (present!)
jetified-datastore-preferences-release-api.jar        → API JAR (stripped)
jetified-datastore-core-release-api.jar               → API JAR (stripped)
```

### Critical Difference
| Dependency | Compile Classpath | KAPT Libraries Classpath | Type Available? |
|------------|-------------------|-------------------------|-----------------|
| `kotlinx-coroutines-core` (common) | ✅ implementation | ❌ NOT PRESENT | ❌ |
| `kotlinx-coroutines-core-jvm` | ✅ | ✅ | ✅ |
| `lifecycle-runtime-ktx` | ✅ implementation | ❌ API jar only | ❌ |
| `datastore-preferences` | ✅ implementation | ❌ API jar only | ❌ |
| `datastore-core` | ✅ implementation | ❌ API jar only | ❌ |

---

## 3. Unresolved Type Analysis

### 3.1 `kotlinx.coroutines.flow.MutableStateFlow` / `StateFlow`

**Source Files**:
- `SettingsViewModel.kt`: `import kotlinx.coroutines.flow.MutableStateFlow`
- `ExtensionStoreViewModel.kt`: `import androidx.lifecycle.MutableStateFlow` (typealias)
- `ImportProfileViewModel.kt`: `import androidx.lifecycle.MutableStateFlow`
- `ModMarketplaceViewModel.kt`: `import androidx.lifecycle.MutableStateFlow`

**Generated Stubs** (all four ViewModels):
```java
@error.NonExistentClass()
public final class ExtensionStoreViewModel extends androidx.lifecycle.AndroidViewModel {
    private final error.NonExistentClass _uiState = null;
    private final kotlinx.coroutines.flow.StateFlow<error.NonExistentClass> uiState = null;
}
```

**JAR Verification**:
| JAR | Contains `MutableStateFlow` | In KAPT Libraries? |
|-----|----------------------------|-------------------|
| `kotlinx-coroutines-core` (common, 1.9.0) | ✅ YES | ❌ NO |
| `kotlinx-coroutines-core-jvm` (1.9.0) | ✅ YES | ✅ YES |
| `lifecycle-runtime-ktx` (2.8.3) | ✅ typealias | ❌ API jar only |

**Root Cause**: The **common module** `kotlinx-coroutines-core` (which defines `StateFlow`/`MutableStateFlow` interfaces) is NOT in the KAPT libraries classpath. Only the `-jvm` and `-android` artifacts are present. The Kotlin compiler resolves `kotlinx.coroutines.flow.MutableStateFlow` from the common module, not the JVM artifact.

**Why `kotlinx-coroutines-core-jvm` doesn't help**: The `-jvm` artifact contains JVM-specific extensions, but the core `Flow`/`StateFlow`/`MutableStateFlow` interfaces are defined in the common module (`kotlinx-coroutines-core`). The common module is a separate Maven artifact that is not included in the KAPT compiler classpath.

### 3.2 `androidx.lifecycle.MutableStateFlow`

**Source**: Typealias in `lifecycle-runtime-ktx`:
```kotlin
public typealias MutableStateFlow = kotlinx.coroutines.flow.MutableStateFlow
```

**JAR Verification**:
| JAR | Contains Typealias | In KAPT Libraries? |
|-----|-------------------|-------------------|
| `lifecycle-runtime-ktx` (2.8.3) | ✅ YES | ❌ NO (only API jar) |
| `jetified-lifecycle-runtime-ktx-release-api.jar` | ❌ NO (stripped) | ✅ YES |

**Root Cause**: The API jar `lifecycle-runtime-ktx-release-api.jar` does NOT contain the `MutableStateFlow` typealias (it's considered internal/implementation detail).

### 3.3 `androidx.datastore.core.DataStore` / `androidx.datastore.preferences.core.Preferences`

**Source Files**:
- `ZenBrowserApp.kt`: `import androidx.datastore.preferences.core.preferencesDataStore` → returns `DataStore<Preferences>`
- `SettingsViewModel.kt`: `private val prefs = ZenBrowserApp.getInstance().preferencesDataStore`

**Generated Stub** (`SettingsViewModel.java`):
```java
@error.NonExistentClass()
public final class SettingsViewModel extends androidx.lifecycle.AndroidViewModel {
    private final error.NonExistentClass prefs = null;
    // LiveData fields resolve correctly
}
```

**JAR Verification**:
| JAR | Contains `DataStore`/`Preferences` | In KAPT Libraries? |
|-----|-----------------------------------|-------------------|
| `datastore-core` (1.1.1) | ✅ `DataStore<T>` | ❌ NO |
| `datastore-preferences-core` (1.1.1) | ✅ `Preferences` | ❌ NO |
| `datastore-preferences-release-api.jar` | ❌ NO | ✅ YES |
| `datastore-core-release-api.jar` | ❌ NO | ✅ YES |

**Root Cause**: API jars strip the `DataStore` class and `Preferences` interface. The `preferencesDataStore()` factory function is also not in API jars.

---

## 4. Compiler Arguments (Reconstructed)

Based on task properties and Gradle Kotlin Plugin behavior:

```bash
# Kotlin compiler invocation for stub generation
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

## 5. Why Fix 1 (`kapt("...")`) Will NOT Work

### Proposed Fix 1:
```kotlin
dependencies {
    kapt("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    kapt("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.9.0")
    kapt("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    kapt("androidx.datastore:datastore-preferences:1.1.1")
    kapt("androidx.datastore:datastore-core:1.1.1")
}
```

### Why It Fails:

1. **`kapt` configuration → `__kaptClasspath__` (annotation processor classpath)**
   - Adding dependencies to `kapt` configuration only adds them to the annotation processor classpath
   - Does NOT add them to `__libraries__` (Kotlin compiler classpath for stub generation)

2. **Evidence**: Current `__kaptClasspath__` already contains `kotlin-stdlib-2.1.21.jar`, `kotlin-reflect-2.1.21.jar`, `guava-33.0.0-jre.jar`, etc. — these are from transitive dependencies of Room/Hilt compilers. Adding more jars here only affects annotation processors, not the Kotlin compiler's type resolution.

3. **The compiler classpath (`__libraries__`) is populated from the variant's compile classpath**, which for Android projects uses **API jars** (via `androidApi`/`api` dependency resolution), not implementation jars.

---

## 6. Correct Fix: Make Implementation JARs Available to Stub Generation

### Option A: Configure `kaptGenerateStubs` Task Classpath Directly

```kotlin
// In app/build.gradle.kts
tasks.named("kaptGenerateStubsGeckoviewDebugKotlin", org.jetbrains.kotlin.gradle.internal.KaptGenerateStubsTask::class) {
    // Add implementation dependencies to the compiler classpath
    val implConfigs = listOf(
        "geckoviewDebugImplementation",
        "geckoviewDebugRuntimeClasspath"
    )
    implConfigs.forEach { configName ->
        val config = project.configurations[configName]
        // Filter to only the missing artifacts
        config.resolvedConfiguration.resolvedArtifacts
            .filter { it.name.startsWith("kotlinx-coroutines-core") || 
                       it.name.startsWith("lifecycle-runtime-ktx") ||
                       it.name.startsWith("datastore-preferences") ||
                       it.name.startsWith("datastore-core") ||
                       it.name.startsWith("datastore-preferences-core") }
            .forEach { artifact ->
                libraries.plus= artifact.file
            }
    }
}
```

### Option B: Use `kotlinOptions` to Extend Classpath

```kotlin
tasks.named("kaptGenerateStubsGeckoviewDebugKotlin") {
    kotlinOptions {
        freeCompilerArgs += listOf(
            "-Xadd-compiler-classpath", 
            project.configurations.geckoviewDebugRuntimeClasspath.files
                .filter { it.name.contains("kotlinx-coroutines-core") || 
                          it.name.contains("lifecycle-runtime-ktx") ||
                          it.name.contains("datastore-preferences") ||
                          it.name.contains("datastore-core") }
                .joinToString(File.pathSeparator)
        )
    }
}
```

### Option C: Disable API-jar Optimization for KAPT (AGP 8.7+)

```kotlin
// In app/build.gradle.kts
android {
    // Force full implementation classpath for KAPT stub generation
    kapt {
        // This is hypothetical - check AGP/KGP documentation for actual API
        useImplementationClasspath = true
    }
}
```

### Option D: Minimal Fix - Add Missing Common Module

The simplest fix targeting only the missing common module:

```kotlin
// In app/build.gradle.kts
dependencies {
    // Add the common coroutines module (not -jvm, not -android)
    // This is the module that defines StateFlow/MutableStateFlow interfaces
    kapt("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0") {
        // Force it into the right configuration
    }
}
```

**But wait**: The `kapt` configuration still maps to `__kaptClasspath__`, not `__libraries__`.

### Option E: The Actual Working Fix (Recommended)

Configure the KAPT stub generation task to include the runtime classpath:

```kotlin
// In app/build.gradle.kts
tasks.withType(org.jetbrains.kotlin.gradle.internal.KaptGenerateStubsTask).configureEach { task ->
    // Add the runtime classpath (which has implementation jars) to the compiler classpath
    val runtimeCp = project.configurations.getByName("geckoviewDebugRuntimeClasspath")
    task.libraries.from(runtimeCp)
}
```

**Why this works**: 
- `geckoviewDebugRuntimeClasspath` contains FULL implementation JARs
- `task.libraries` is the `__libraries__` FileCollection passed to Kotlin compiler as `-classpath`
- Adding runtime classpath entries makes implementation types visible during stub generation

---

## 7. Verification Plan

After applying Option E:

1. **Re-run classpath inspection**:
   ```bash
   ./gradlew :app:printKaptTaskProps
   ```
   Verify `LIBRARIES` now contains:
   - `kotlinx-coroutines-core-1.9.0.jar` (common module)
   - `lifecycle-runtime-ktx-2.8.3.jar` (implementation)
   - `datastore-preferences-1.1.1.jar` (implementation)
   - `datastore-core-1.1.1.jar` (implementation)

2. **Clean build**:
   ```bash
   ./gradlew clean :app:kaptGeckoviewDebugKotlin
   ```

3. **Verify no `@error.NonExistentClass()` in generated stubs**:
   ```bash
   grep -r "NonExistentClass" app/build/tmp/kapt3/stubs/geckoviewDebug/
   ```
   Should return no matches.

4. **Full compilation**:
   ```bash
   ./gradlew :app:assembleGeckoviewDebug
   ```

---

## 8. Files Requiring Changes

| File | Change Type |
|------|-------------|
| `app/build.gradle.kts` | Add `tasks.withType(KaptGenerateStubsTask).configureEach { ... }` block |

**No source modifications required.**
**No dependency version changes required.**
**No KSP migration required.**

---

## Appendix: Generated Stub Evidence

### ExtensionStoreViewModel.java (excerpt)
```java
package app.zen.browser.ui.settings;

@error.NonExistentClass()
@kotlin.Metadata(...)
public final class ExtensionStoreViewModel extends androidx.lifecycle.AndroidViewModel {
    @org.jetbrains.annotations.NotNull()
    private final app.zen.browser.service.ExtensionStoreService extensionStoreService = null;
    @org.jetbrains.annotations.NotNull()
    private final error.NonExistentClass _uiState = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<error.NonExistentClass> uiState = null;
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<error.NonExistentClass> getUiState() {
        return null;
    }
}
```

### SettingsViewModel.java (excerpt)
```java
package app.zen.browser.ui.settings;

@error.NonExistentClass()
@kotlin.Metadata(...)
public final class SettingsViewModel extends androidx.lifecycle.AndroidViewModel {
    @org.jetbrains.annotations.NotNull()
    private final error.NonExistentClass prefs = null;
    @org.jetbrains.annotations.NotNull()
    private final androidx.lifecycle.LiveData<java.lang.String> homepage = null;
    // All LiveData fields resolve correctly
}
```

---

## Appendix: JAR Content Verification

### `kotlinx-coroutines-core-jvm-1.9.0.jar` ✅ Contains:
```
kotlinx/coroutines/flow/MutableStateFlow.class
kotlinx/coroutines/flow/StateFlow.class
kotlinx/coroutines/flow/MutableSharedFlow.class
kotlinx/coroutines/flow/SharedFlow.class
... (all flow types)
```

### `kotlinx-coroutines-core` (common, 1.9.0) ❌ NOT in KAPT classpath:
- This is the module that **defines** the `StateFlow`/`MutableStateFlow` interfaces
- The `-jvm` artifact only contains JVM-specific implementations
- Kotlin compiler resolves the interface from the common module

### `lifecycle-runtime-ktx-2.8.3.jar` ❌ NOT in KAPT classpath:
- Contains `public typealias MutableStateFlow = kotlinx.coroutines.flow.MutableStateFlow`
- API jar `lifecycle-runtime-ktx-release-api.jar` does NOT contain this typealias

### `datastore-preferences-1.1.1.jar` / `datastore-core-1.1.1.jar` ❌ NOT in KAPT classpath:
- Contain `DataStore<T>`, `Preferences`, `preferencesDataStore()` factory
- API jars strip these types

---

**Prepared for review. Awaiting authorization to apply Option E fix.**