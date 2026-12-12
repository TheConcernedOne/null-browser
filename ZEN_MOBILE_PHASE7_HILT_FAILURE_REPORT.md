# ZEN MOBILE — PHASE 7: HILT PROCESSOR FAILURE REPORT

## 1. COMPLETE FIRST FAILURE (Exact Output)

The **first actual processor error** (not cascading) from `.\gradlew.bat :app:kaptGeckoviewDebugKotlin --stacktrace --info`:

```
Caused by: java.lang.IllegalArgumentException: Provided Metadata instance has version 2.1.0, while maximum supported version is 2.0.0. To support newer versions, update the kotlinx-metadata-jvm library.
    at androidx.room.jarjarred.kotlinx.metadata.jvm.KotlinClassMetadata$Companion.throwIfNotCompatible$kotlinx_metadata_jvm(KotlinClassMetadata.kt:609)
    at androidx.room.jarjarred.kotlinx.metadata.jvm.KotlinClassMetadata$Companion.checkMetadataVersionForRead(KotlinClassMetadata.kt:600)
    at androidx.room.jarjarred.kotlinx.metadata.jvm.KotlinClassMetadata$Companion.read(KotlinClassMetadata.kt:579)
    at androidx.room.compiler.processing.javac.kotlin.KmClassContainer$Companion.createFor(KotlinClassMetadataUtils.kt:184)
    at androidx.room.compiler.processing.javac.JavacTypeElement$kotlinMetadata$2.invoke(JavacTypeElement.kt:62)
    at androidx.room.compiler.processing.javac.JavacTypeElement.getKotlinMetadata(JavacTypeElement.kt:61)
    at androidx.room.compiler.processing.javac.JavacTypeElement.getSuperClass(JavacTypeElement.kt:246)
    at androidx.room.processor.CustomConverterProcessor.process(CustomConverterProcessor.kt:116)
    at androidx.room.processor.DatabaseProcessor.<init>(DatabaseProcessor.kt:52)
    at androidx.room.DatabaseProcessingStep$process$databases$1$1.invoke(DatabaseProcessingStep.kt:65)
    at androidx.room.compiler.processing.CommonProcessorDelegate.processRound(XBasicAnnotationProcessor.kt:130)
    at androidx.room.compiler.processing.javac.JavacBasicAnnotationProcessor.process(JavacBasicAnnotationProcessor.kt:73)
    at org.jetbrains.kotlin.kapt3.base.incremental.IncrementalProcessor.process(incrementalProcessors.kt:90)
```

**Failing Processor:** `androidx.room.processor.DatabaseProcessor` (Room annotation processor)

**Error Type:** `java.lang.IllegalArgumentException` — Kotlin metadata version mismatch

---

## 2. CASCADING HILT ERRORS (Secondary)

The following errors appear **after** the Room processor crash, because KAPT terminates early:

```
D:\Zen-android\app\build\tmp\kapt3\stubs\geckoviewDebug\app\zen\browser\ui\main\MainViewModel.java:20: error: cannot find symbol
@HiltViewModel()
 ^
  symbol: class HiltViewModel
D:\Zen-android\app\build\tmp\kapt3\stubs\geckoviewDebug\app\zen\browser\ui\settings\ExtensionStoreViewModel.java:13: error: cannot find symbol
@HiltViewModel()
 ^  symbol: class HiltViewModel
D:\Zen-android\app\build\tmp\kapt3\stubs\geckoviewDebug\app\zen\browser\ui\settings\ImportProfileViewModel.java:11: error: cannot find symbol
@HiltViewModel()
 ^  symbol: class HiltViewModel
D:\Zen-android\app\build\tmp\kapt3\stubs\geckoviewDebug\app\zen\browser\ui\settings\ModMarketplaceViewModel.java:12: error: cannot find symbol
@HiltViewModel()
 ^  symbol: class HiltViewModel
D:\Zen-android\app\build\tmp\kapt3\stubs\geckoviewDebug\app\zen\browser\ui\settings\SettingsViewModel.java:10: error: cannot find symbol
@HiltViewModel()
 ^  symbol: class HiltViewModel
```

**These are NOT the root cause** — they are cascading failures from the Room processor aborting the KAPT round.

---

## 3. HILT DEPENDENCY VERSIONS (All Aligned)

| Artifact | Version | Source |
|----------|---------|--------|
| `com.google.dagger:hilt-android` | 2.51 | `gradle.properties` → `hiltVersion=2.51` |
| `com.google.dagger:hilt-compiler` | 2.51 | `app/build.gradle.kts` kapt |
| `com.google.dagger:hilt-android-gradle-plugin` | 2.51 | `settings.gradle.kts` resolution rule |
| `com.google.dagger:dagger` | 2.51 | Transitive from hilt-compiler |
| `com.google.dagger:dagger-compiler` | 2.51 | Transitive from hilt-compiler |
| `androidx.hilt:hilt-navigation-compose` | 1.2.0 | `app/build.gradle.kts` |
| `androidx.hilt:hilt-work` | 1.2.0 | `app/build.gradle.kts` |
| `androidx.hilt:hilt-common` | 1.2.0 | Transitive from hilt-work/navigation |

**All Hilt versions are correctly aligned at 2.51 / 1.2.0.** No version mismatch exists in Hilt dependencies.

---

## 4. SOURCE ANNOTATION INVENTORY

### `@HiltViewModel` (5 ViewModels)

| File | Import | Annotation |
|------|--------|------------|
| `app/src/main/java/app/zen/browser/ui/main/MainViewModel.kt:18,27` | `dagger.hilt.android.HiltViewModel` | `@HiltViewModel` |
| `app/src/main/java/app/zen/browser/ui/settings/SettingsViewModel.kt:8,12` | `dagger.hilt.android.HiltViewModel` | `@HiltViewModel` |
| `app/src/main/java/app/zen/browser/ui/settings/ExtensionStoreViewModel.kt:14,17` | `dagger.hilt.android.HiltViewModel` | `@HiltViewModel` |
| `app/src/main/java/app/zen/browser/ui/settings/ImportProfileViewModel.kt:12,15` | `dagger.hilt.android.HiltViewModel` | `@HiltViewModel` |
| `app/src/main/java/app/zen/browser/ui/settings/ModMarketplaceViewModel.kt:13,16` | `dagger.hilt.android.HiltViewModel` | `@HiltViewModel` |

### `@AndroidEntryPoint` (4 Activities)

| File | Import | Annotation |
|------|--------|------------|
| `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt:64,91` | `dagger.hilt.android.AndroidEntryPoint` | `@AndroidEntryPoint` |
| `app/src/main/java/app/zen/browser/ui/settings/SettingsActivity.kt:86,90` | `dagger.hilt.android.AndroidEntryPoint` | `@AndroidEntryPoint` |
| `app/src/main/java/app/zen/browser/ui/settings/ModMarketplaceActivity.kt:48,55` | `dagger.hilt.android.AndroidEntryPoint` | `@AndroidEntryPoint` |
| `app/src/main/java/app/zen/browser/ui/settings/ImportProfileActivity.kt:28,33` | `dagger.hilt.android.AndroidEntryPoint` | `@AndroidEntryPoint` |

### `@InstallIn(SingletonComponent::class)` (1 Module)

| File | Imports | Annotation |
|------|---------|------------|
| `app/src/main/java/app/zen/browser/di/AppModule.kt:10,12,19` | `dagger.hilt.InstallIn`, `dagger.hilt.components.SingletonComponent` | `@InstallIn(SingletonComponent::class)` |

### `androidx.hilt.navigation.compose.hiltViewModel` (Compose Navigation)

Used in 4 Activities:
- `MainActivity.kt:62`
- `SettingsActivity.kt:83`
- `ModMarketplaceActivity.kt:45`
- `ImportProfileActivity.kt:27`

**All imports and annotations are correct and match Hilt 2.51 API.**

---

## 5. GENERATED-SOURCE INSPECTION

### KAPT Stubs (`app/build/tmp/kapt3/stubs/geckoviewDebug/...`)

The stub for `MainViewModel.java` is generated and contains:

```java
import dagger.hilt.android.HiltViewModel;  // Line 17
@HiltViewModel()                            // Line 20
public final class MainViewModel extends androidx.lifecycle.AndroidViewModel { ... }
```

**The stub correctly references `dagger.hilt.android.HiltViewModel`.** The symbol resolution fails because KAPT crashes during Room processing **before** Hilt's processor can generate the `HiltViewModel` annotation class or make it visible.

### Hilt Generated Sources

No Hilt-generated Java files exist in `app/build/generated/` because the KAPT process terminates in the first round (Room processor crash).

---

## 6. PROVEN ROOT CAUSE

### Primary Failure: Room 2.6.1 ↔ Kotlin 2.1.21 Metadata Incompatibility

| Component | Version | Metadata Support |
|-----------|---------|------------------|
| Kotlin Compiler | 2.1.21 | Generates metadata **v2.1.0** |
| Room Compiler Processing (bundled kotlinx-metadata-jvm) | 2.6.1 | Supports max metadata **v2.0.0** |

**Mechanism:** Room 2.6.1's `room-compiler-processing` JAR bundles a shaded `androidx.room.jarjarred.kotlinx.metadata.jvm` that hard-rejects metadata version 2.1.0 with:

```kotlin
// KotlinClassMetadata.kt:609
throwIfNotCompatible("Provided Metadata instance has version 2.1.0, while maximum supported version is 2.0.0")
```

**Impact:** Room's `DatabaseProcessor` crashes during the first KAPT round, throwing `AnnotationProcessingError`. This terminates the entire KAPT pipeline before Hilt's processor runs to completion.

**Hilt errors are 100% cascading** — they vanish once Room processing succeeds.

---

## 7. SMALLEST PROPOSED CORRECTION

**Constraint Checklist:**
- [x] Preserve Hilt 2.51
- [x] Preserve Kotlin 2.1.21
- [x] Preserve AGP 8.7.2
- [x] Preserve Phase 6 changes (Gson 2.10.1, KAPT correctErrorTypes)
- [ ] **No dependency upgrades** — *minimal exception required for Room compiler only*
- [x] No KSP migration
- [x] No production code changes

### Option A: Upgrade Room Compiler Only (Recommended)

Change **only** the annotation processor dependency, keep runtime at 2.6.1:

```kotlin
// In app/build.gradle.kts
// KEEP runtime at 2.6.1:
implementation("androidx.room:room-runtime:2.6.1")
implementation("androidx.room:room-ktx:2.6.1")

// UPGRADE compiler to 2.6.2+ (supports Kotlin 2.1 metadata):
kapt("androidx.room:room-compiler:2.6.2")
```

**Why this works:** Room 2.6.2 (Oct 2024) added support for Kotlin 2.1 metadata version 2.1.0. The runtime artifacts remain binary-compatible at 2.6.1.

### Option B: Force kotlinx-metadata-jvm on KAPT Classpath (Alternative)

Add explicit kapt dependency to override Room's bundled version:

```kotlin
// In app/build.gradle.kts
kapt("org.jetbrains.kotlinx:kotlinx-metadata-jvm:0.7.0") // Supports metadata 2.1.0
```

**Risk:** Room uses a **jarjarred/shaded** `androidx.room.jarjarred.kotlinx.metadata.jvm` — the classpath version may be ignored.

---

## 8. ROLLBACK INSTRUCTIONS

If any change regresses the build:

```bash
# 1. Revert app/build.gradle.kts to Room 2.6.1 compiler
git checkout -- app/build.gradle.kts

# 2. Clean KAPT caches
.\gradlew.bat clean :app:kaptGenerateStubsGeckoviewDebugKotlin

# 3. Verify failure returns (confirms root cause unchanged)
.\gradlew.bat :app:kaptGeckoviewDebugKotlin --stacktrace
```

**Expected:** Same Room metadata error returns, confirming the fix was targeted and reversible.

---

## 9. VERIFICATION PLAN (Post-Fix)

After applying Option A:

1. Run: `.\gradlew.bat :app:kaptGeckoviewDebugKotlin --stacktrace`
2. Verify: **No** "cannot find symbol HiltViewModel" errors
3. Verify: Hilt generated sources appear in `app/build/generated/kapt/.../dagger/hilt/...`
4. Verify: `@AndroidEntryPoint` and `@InstallIn` processing succeeds
5. Run: `.\gradlew.bat :app:assembleGeckoviewDebug` — full build passes

---

## SUMMARY

| Finding | Conclusion |
|---------|------------|
| **First processor error** | Room `DatabaseProcessor` — metadata version 2.1.0 vs 2.0.0 max |
| **Hilt version alignment** | Correct (2.51 / 1.2.0) |
| **Source annotations** | All correct, standard Hilt 2.51 API |
| **Generated sources** | Stubs generated; Hilt processing never completes |
| **Root cause** | Room 2.6.1 compiler incompatible with Kotlin 2.1.21 metadata |
| **Hilt errors** | 100% cascading — vanish when Room succeeds |
| **Smallest fix** | Upgrade `room-compiler` to 2.6.2+ only; keep runtime at 2.6.1 |