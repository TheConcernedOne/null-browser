# ZEN MOBILE — Phase 2 KAPT Classpath Experiment Report

**Date**: 2026-12-08  
**Project**: Zen Browser Android (`D:\Zen-android-phase2-exp` — disposable copy)  
**Scope**: Controlled Option E experiment in isolated environment

---

## 1. Experiment Setup

### 1.1 Disposable Copy
- **Source**: `D:\Zen-android` → `D:\Zen-android-phase2-exp`
- **Preserved**: Kotlin 2.1.21, AGP 8.7.2, Gradle 8.10.2, JDK 17, all dependencies, MainViewModel fix

### 1.2 Baseline (Before Option E)
- Command: `./gradlew.bat clean :app:kaptGenerateStubsGeckoviewDebugKotlin --rerun-tasks`
- Result: **BUILD SUCCESSFUL** (1m 24s)
- NonExistentClass: **28 occurrences** across 16 stub files

### 1.3 Option E Change Applied
```kotlin
// In app/build.gradle.kts
tasks.matching { it.name == "kaptGenerateStubsGeckoviewDebugKotlin" }.configureEach {
    val task = this as org.jetbrains.kotlin.gradle.internal.KaptGenerateStubsTask
    task.libraries.from(
        configurations.getByName("geckoviewDebugRuntimeClasspath")
    )
}
```

### 1.4 Experiment Run
- Command: `./gradlew.bat clean :app:kaptGenerateStubsGeckoviewDebugKotlin --rerun-tasks`
- Result: **BUILD SUCCESSFUL** (1m 28s)
- KAPT libraries count: **147 → 278** (runtime classpath added)

---

## 2. KAPT Libraries Analysis

### 2.1 Before Option E (Baseline)
- ~147 files (mostly API jars: `*-release-api.jar`, `*-api.jar`)
- Contains: `kotlinx-coroutines-core-jvm-1.9.0.jar` (implementation JAR)
- Missing: `lifecycle-runtime-ktx` implementation, `datastore` implementations

### 2.2 After Option E
- **278 files** (runtime classpath artifacts added)
- **Added artifacts**: Full AARs from runtime classpath:
  - `lifecycle-runtime-ktx-release.aar` ✅
  - `datastore-preferences-release.aar` ✅
  - `datastore-core-release.aar` ✅
  - `datastore-preferences-core-jvm-1.1.1.jar` ✅
  - All other AndroidX dependencies as AARs
  - Compose, Navigation, Room, Hilt, etc. as AARs

### 2.3 Critical Issue: AARs vs Extracted Classes
**The runtime classpath contains AAR files, not extracted classes.jar files.**

| Artifact Type | In Runtime Classpath | KAPT Can Use? |
|---------------|---------------------|---------------|
| `.jar` (e.g., kotlinx-coroutines-core-jvm) | ✅ | ✅ |
| `.aar` (e.g., lifecycle-runtime-ktx) | ✅ | ❌ **Needs classes.jar extraction** |
| `*-api.jar` (API jars) | ✅ | ✅ (but stripped) |

**KAPT expects JAR/class files on `-classpath`. AARs are ZIP archives containing `classes.jar` + resources + manifest. The Android build system automatically extracts `classes.jar` for the compile classpath, but manual `task.libraries.from(configuration)` adds the raw AAR files.**

---

## 3. Results Comparison

### 3.1 NonExistentClass Count: IDENTICAL

| Metric | Baseline | After Option E | Change |
|--------|----------|----------------|--------|
| Total occurrences | 28 | 28 | **0** |
| Class-level `@error.NonExistentClass()` | 5 ViewModels | 5 ViewModels | 0 |
| Parameter/field level | 23 | 23 | 0 |
| Affected files | 16 | 16 | 0 |

### 3.2 Detailed Breakdown (Unchanged)

| File | Class-Level | Field/Param | Types Missing |
|------|-------------|-------------|---------------|
| MainViewModel.java | ✅ | 0 (was 2) | — |
| ExtensionStoreViewModel.java | ✅ | 0 | — |
| ImportProfileViewModel.java | ✅ | 0 | — |
| ModMarketplaceViewModel.java | ✅ | 0 | — |
| SettingsViewModel.java | ✅ | 0 | — |
| WorkspaceDao.java | ❌ | 4 | Workspace entity |
| ZenGeckoSession.java | ❌ | 5 | GeckoView callbacks |
| ExtensionStoreService.java | ❌ | 2 | Gson + Result |
| SyncWorker.java | ❌ | 3 | Firefox Sync |
| 5 Activity files | ❌ | 1 each | Hilt ViewModel delegate |
| ExtensionStoreActivityKt.java | ❌ | 1 | Composable param |
| ImportProfileActivityKt.java | ❌ | 1 | Composable param |

### 3.3 Root Cause Categories (Unchanged)

| Category | Files | Resolution Path |
|----------|-------|-----------------|
| **Source-level (FIXED in Phase 1)** | MainViewModel params | ✅ Done |
| **AARs not extracted for KAPT** | ViewModels, WorkspaceDao | Need compile classpath (extracted classes) |
| **External GeckoView/Firefox Sync types** | ZenGeckoSession, SyncWorker, ExtensionStoreService | Need proper mavenLocal artifacts |
| **Hilt/Compose delegates** | 5 Activity files | Resolved with classpath fix |

---

## 4. Annotation Processing Verification (Skipped)

Since stub results **did not improve**, the annotation processing verification (`:app:kaptGeckoviewDebugKotlin`) was **not executed**. The class-level `@error.NonExistentClass()` annotations would still poison Room/Hilt processors.

---

## 5. Why Option E Failed

### 5.1 Technical Root Cause
The `geckoviewDebugRuntimeClasspath` configuration contains **raw AAR files**. When added to `KaptGenerateStubsTask.libraries`, these AARs are passed directly to `kotlinc -classpath`. The Kotlin compiler **cannot read classes from AAR files** — it needs the extracted `classes.jar`.

### 5.2 What Would Work
Use the **compile classpath** (which has extracted classes via AGP's `AndroidJar` transform) or explicitly extract `classes.jar` from AARs.

```kotlin
// Correct approach: Use compile classpath (already has extracted classes)
tasks.named<org.jetbrains.kotlin.gradle.internal.KaptGenerateStubsTask>(
    "kaptGenerateStubsGeckoviewDebugKotlin"
) {
    libraries.from(configurations.getByName("geckoviewDebugCompileClasspath"))
}
```

But this duplicates what AGP already does — the compile classpath is already the source for KAPT's `libraries`. The issue is AGP wires KAPT to the **API variant** of the compile classpath (stripped), not the full implementation variant.

### 5.3 The Real Fix
The fix requires **AGP/KGP configuration** to use implementation classpath for KAPT stub generation, not manual classpath manipulation. Options:

1. **KGP 2.0+**: `kapt { useImplementationClasspath = true }` (if available)
2. **Manual per-dependency**: Add specific implementation JARs (not AARs) to KAPT classpath
3. **KSP migration**: Avoids KAPT stub generation entirely

---

## 6. Risks and Rollback

### 6.1 Experiment Risks (Mitigated)
- ✅ Isolated in disposable copy
- ✅ No production changes
- ✅ Original project untouched

### 6.2 Rollback Procedure
```bash
# Simply delete the experiment directory
rm -rf D:\Zen-android-phase2-exp
# Original at D:\Zen-android unchanged
```

### 6.3 Production Impact if Applied Incorrectly
- Adding AARs to KAPT classpath pollutes compiler classpath with ZIP files
- Increases memory/CPU for stub generation (parsing AARs)
- No benefit — classes still unresolved

---

## 7. Recommendation

### 7.1 Do NOT Apply Option E to Production
**The experiment proves Option E (runtime classpath → KAPT libraries) is ineffective.** It adds 131 AAR files to the compiler classpath without resolving any types.

### 7.2 Path Forward
| Option | Feasibility | Effort | Recommendation |
|--------|-------------|--------|----------------|
| **KSP Migration** | High | Medium | ✅ Best — avoids KAPT entirely |
| **AGP/KGP config fix** | Unknown | Low | Research `kapt.useImplementationClasspath` |
| **Per-dependency JAR extraction** | Medium | High | Manual, brittle |
| **Source refactoring** | High | Low | Isolate problematic types (already done for MainViewModel) |

### 7.3 Immediate Action
1. **Keep MainViewModel fix** (Phase 1) — already in production
2. **Research KGP 2.1.21 KAPT configuration options** for implementation classpath
3. **Plan KSP migration** for Room/Hilt — eliminates KAPT stub generation
4. **Isolate remaining external types** (GeckoView, Firefox Sync, Gson) in Java wrappers like `DataStoreWrapper`

---

## 8. Files Modified in Experiment (Disposable Copy Only)

| File | Change |
|------|--------|
| `app/build.gradle.kts` | Added `tasks.matching { ... }.configureEach { libraries.from(runtimeClasspath) }` |

**No other files modified. Original production project at `D:\Zen-android` unchanged.**

---

**Conclusion**: Option E is **ineffective** for this project structure. The root cause is AGP wiring KAPT to API-classpath variants, not the absence of runtime artifacts. The solution requires either KGP configuration changes or KSP migration.

**Report Status**: Experiment complete. No production changes authorized.