# KaptRescue Troubleshooting Guide

## Common Issues and Solutions

### 1. "Could not load module <Error module>"

**Symptoms**:
- KAPT task fails with `error: Could not load module <Error module>`
- Generated stubs directory is empty
- No specific processor error visible

**Root Causes** (in order of likelihood):
1. **JVM IR stub generation failure** - Kotlin 1.9+ uses JVM IR for stub generation which can fail on certain code patterns, especially with Room/Hilt/Compose combinations
2. **Version incompatibility** - Kotlin/AGP/Gradle/JDK mismatch
3. **Conflicting annotation processors** - Same processor in both KAPT and KSP
4. **Corrupted Gradle cache** - Stale incremental data

**Diagnosis with KaptRescue**:
```bash
kaptrescue diagnose . --module app --variant debug
# Output includes:
# - error-module-jvm-ir-hypothesis: JVM IR hypothesis with confidence score
# - error-module-processor-compatibility: Processor combination analysis
# - error-module-workaround-available: kapt.use.jvm.ir=false suggestion
```

**Solutions** (try in order):
```bash
# 1. Clean and rebuild (try first)
./gradlew clean kaptGenerateStubsDebug

# 2. Upgrade Kotlin to 1.9.22+ (recommended - fixes IR backend)
# In build.gradle.kts (root):
kotlin("android") version "1.9.22" apply false

# 3. Try JVM IR workaround (if upgrade not possible)
# In gradle.properties:
kapt.use.jvm.ir=false

# 4. Increase daemon heap
# In gradle.properties:
org.gradle.jvmargs=-Xmx4096m

# 5. Disable daemon for debugging
./gradlew --no-daemon kaptGenerateStubsDebug
```

### 2. Empty Stubs Directory

**Symptoms**:
- `build/generated/kapt/kotlin/debug` exists but contains no `.java` files
- Or directory doesn't exist at all

**Diagnosis**:
```bash
kaptrescue inspect-stubs . --module app --variant debug
```

**Solutions**:
1. Check if KAPT plugin is applied: `id("kotlin-kapt")` in module build.gradle.kts
2. Verify annotation processors are declared with `kapt` configuration
3. Run with `--info` to see KAPT task execution: `./gradlew kaptGenerateStubsDebug --info`
4. Check for compilation errors in main source that prevent stub generation

### 3. Annotation Processor Exceptions

#### Room Processor
```
error: Exception in Room processor
at androidx.room.RoomProcessor.process(RoomProcessor.java:xxx)
Caused by: java.lang.NullPointerException
```

**Causes**:
- Room version incompatible with Kotlin version
- Invalid `@Entity` / `@Dao` / `@Database` annotations
- Schema export directory not configured

**Fixes**:
- Align Room version with Kotlin (see COMPATIBILITY.md)
- Add `kapt { arguments { room.schemaLocation = "$projectDir/schemas" } }`
- Check entity/Dao syntax

#### Hilt Processor
```
error: Exception in Hilt processor
at dagger.hilt.android.processor.HiltProcessor.process(HiltProcessor.java:xxx)
```

**Causes**:
- Hilt version incompatible with Kotlin/AGP
- Missing `@HiltAndroidApp` or `@AndroidEntryPoint`
- KAPT/KSP coexistence conflict

**Fixes**:
- Align Hilt version (see COMPATIBILITY.md)
- Migrate to KSP using `hilt-android-gradle-plugin` (Hilt 2.42+)
- Remove duplicate processor from KSP if using KAPT

### 4. Version Incompatibility Errors

#### Kotlin/AGP Mismatch
```
e: This version of the Android Gradle Plugin requires Kotlin 1.8.20 or newer
```

**Fix**: Update Kotlin in root build.gradle.kts:
```kotlin
plugins {
    id("org.jetbrains.kotlin.android") version "1.9.22" apply false
}
```

#### Gradle/AGP Mismatch
```
e: This version of AGP requires Gradle 8.0 or newer
```

**Fix**: Update gradle-wrapper.properties:
```properties
distributionUrl=https\://services.gradle.org/distributions/gradle-8.5-bin.zip
```

#### KSP/Kotlin Mismatch
```
e: KSP version 1.9.20-1.0.13 is not compatible with Kotlin 1.8.22
```

**Fix**: Match KSP version to Kotlin version exactly:
```kotlin
id("com.google.devtools.ksp") version "1.8.22-1.0.11" apply false
```

### 5. Missing KAPT/KSP Plugin

**Symptoms**:
- `kapt` configuration not recognized
- Processors not running
- "Could not find method kapt()"

**Fix**: Apply plugin in module build.gradle.kts:
```kotlin
plugins {
    id("kotlin-kapt")  // For KAPT
    // or
    id("com.google.devtools.ksp")  // For KSP
}
```

### 6. Duplicate Processors (KAPT + KSP)

**Symptoms**:
- Warning: "Processor 'androidx.room.RoomProcessor' registered multiple times"
- Duplicate class errors in generated code

**Fix**: Use only ONE configuration per processor:
```kotlin
dependencies {
    // WRONG - duplicate
    kapt("androidx.room:room-compiler:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // CORRECT - choose one
    ksp("androidx.room:room-compiler:2.6.1")
}
```

### 7. JVM Target Issues

**Symptoms**:
- `Class file version 61.0 required, found 55.0`
- `jvmTarget 1.8 is not supported`

**Fix**: Set consistent JVM target in module build.gradle.kts:
```kotlin
android {
    kotlinOptions {
        jvmTarget = "17"
    }
    // Or use toolchain (preferred)
    kotlin {
        jvmToolchain(17)
    }
}
compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
```

### 8. Daemon OOM / Crashes

**Symptoms**:
- `Daemon process terminated unexpectedly`
- `OOM killed` in logs
- Build works with `--no-daemon` but fails normally

**Fixes**:
```properties
# gradle.properties
org.gradle.jvmargs=-Xmx4096m -XX:MaxMetaspaceSize=1024m
org.gradle.daemon=true
```

Or disable daemon:
```bash
./gradlew --no-daemon kaptGenerateStubsDebug
```

## Using KaptRescue for Diagnosis

### Full Diagnostic Run
```bash
kaptrescue diagnose . --module app --variant debug --format markdown --output diagnosis.md
```
**Output includes**:
- Build environment versions (Kotlin, AGP, Gradle, JDK)
- Annotation processor inventory (Room, Hilt, etc.)
- KAPT failure classification (ErrorModule, StubGen, ProcessorException, etc.)
- Compatibility findings with severity and confidence
- **Error module hypotheses**: JVM IR failure, Processor compatibility, Workaround availability

### Analyze Specific Log File
```bash
kaptrescue inspect-logs . --log-file build/reports/kapt/kaptGenerateStubsDebug.txt
```

### Check Version Compatibility
```bash
kaptrescue compatibility .
```

### Generate Recommendations Only
```bash
kaptrescue recommend . --report diagnosis.json
```

### Preview Patches
```bash
kaptrescue patch --dry-run . --recommendation-ids rec-1,rec-2
```

### Apply Patches
```bash
kaptrescue patch --apply . --recommendation-ids rec-1
```

### Verify Fix
```bash
kaptrescue verify . --module app --variant debug
```

### Rollback if Needed
```bash
kaptrescue rollback . --backup-dir .kaptrescue/backups/patch-rec-1-20240101
```

## Interpreting Error Module Findings

When `kaptrescue diagnose` detects "Could not load module <Error module>", it generates these findings:

| Finding ID | Category | Severity | Confidence | Action |
|------------|----------|----------|------------|--------|
| `error-module-jvm-ir-hypothesis-*` | JVM_IR_ISSUE | HIGH | 0.7-0.85 | Upgrade Kotlin or try `kapt.use.jvm.ir=false` |
| `error-module-processor-compatibility-*` | PROCESSOR_EXCEPTION | HIGH | 0.75 | Review Room/Hilt/Compose versions |
| `error-module-workaround-available` | JVM_IR_ISSUE | MEDIUM | 0.8 | Add `kapt.use.jvm.ir=false` to gradle.properties |

**Confidence scoring**:
- 0.85: Empty stub directory + Error module during stub generation
- 0.7: Error module during stub generation but stubs not confirmed empty
- 0.75: Room/Hilt/Compose processors detected with Kotlin 1.9+

## Advanced Debugging

### Enable KAPT Verbose Logging
```properties
# gradle.properties
kapt.verbose=true
kapt.use.worker.api=false
```

### Debug Annotation Processing
```bash
./gradlew kaptGenerateStubsDebug --info --stacktrace 2>&1 | tee kapt-debug.log
```

### Check Processor Classpath
```bash
./gradlew dependencies --configuration kaptClasspath
```

### Analyze Generated Stubs Manually
```bash
find build/generated/kapt -name "*.java" -exec grep -l "Error module" {} \;
```

## Known Workarounds

### Workaround 1: JVM IR Disable
```properties
# gradle.properties
kapt.use.jvm.ir=false
```
**When to use**: Kotlin 1.9+ with persistent "Error module" failures that disappear with this flag.
**Trade-off**: Uses legacy stub generation, slower, may miss IR optimizations.

### Workaround 2: Incremental Annotation Processing Disable
```properties
# gradle.properties
kapt.incremental.apt=false
```
**When to use**: Incremental processing causing stale state issues.

### Workaround 3: Separate KAPT Task
```kotlin
// build.gradle.kts
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KaptGenerateStubs> {
    doLast {
        // Custom logic after stub generation
    }
}
```

## Reporting Issues

If KaptRescue doesn't detect your issue:

1. Run with verbose output: `kaptrescue diagnose . --verbose`
2. Include the generated report (JSON preferred)
3. Include relevant log files
4. Specify: Kotlin, AGP, Gradle, JDK, Room, Hilt versions
5. Describe the exact error message and when it occurs

## Performance Tips

1. **Use Gradle daemon**: Keep enabled for repeated runs
2. **Increase heap**: 4GB+ for large projects with many processors
3. **Parallel execution**: `org.gradle.parallel=true` in gradle.properties
4. **Configuration cache**: `org.gradle.configuration-cache=true` (experimental)
5. **KSP over KAPT**: Migrate supported processors for 2x speed improvement

## Windows-Specific Issues

### Path Length Limitations
Enable long paths in Windows:
```powershell
# Run as Administrator
git config --system core.longpaths true
# Or in Windows Settings: Developer Mode → File System → Enable long paths
```

### Gradle Wrapper Execution
```cmd
# Use .bat on Windows
gradlew.bat kaptGenerateStubsDebug

# Or with PowerShell
.\gradlew.bat kaptGenerateStubsDebug
```

### Line Endings in Reports
Reports use LF line endings. Open with VS Code, Notepad++, or any modern editor.

## Frequently Asked Questions

**Q: Does KaptRescue modify my build files automatically?**
A: No. Only in `--apply` mode with explicit `--recommendation-ids` and confirmation.

**Q: Can KaptRescue fix all KAPT errors?**
A: It diagnoses and recommends fixes for known patterns. Some issues require manual code changes.

**Q: Is KaptRescue a replacement for KAPT/KSP?**
A: No. It's a diagnostic tool that helps you configure KAPT/KSP correctly.

**Q: Does it work with multi-module projects?**
A: Yes. Specify `--module` for a specific module or run without for all modules.

**Q: Can it analyze CI/CD logs?**
A: Yes. Use `inspect-logs` with the log file from your CI system.

**Q: How often is the compatibility matrix updated?**
A: With each release. Check COMPATIBILITY.md for current versions.