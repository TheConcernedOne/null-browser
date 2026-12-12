# KaptRescue Compatibility Matrix

## Version Compatibility Rules

### Kotlin ↔ Android Gradle Plugin (AGP)

| AGP Version | Minimum Kotlin | Recommended Kotlin | Notes |
|-------------|----------------|-------------------|-------|
| 8.4+ | 1.9.20 | 1.9.22 | Latest stable |
| 8.3 | 1.9.10 | 1.9.20 | |
| 8.2 | 1.8.20 | 1.9.20 | |
| 8.1 | 1.8.10 | 1.8.22 | |
| 8.0 | 1.8.0 | 1.8.22 | Major AGP release |
| 7.4 | 1.7.0 | 1.7.20 | |
| 7.3 | 1.6.0 | 1.7.10 | |
| 7.2 | 1.6.0 | 1.6.21 | |
| 7.1 | 1.5.0 | 1.6.10 | |

**Rule**: AGP 8.x requires Kotlin 1.8.0+. AGP 7.x requires Kotlin 1.6.0+.

### Gradle ↔ AGP

| AGP Version | Minimum Gradle | Recommended Gradle |
|-------------|----------------|-------------------|
| 8.4+ | 8.6 | 8.7 |
| 8.3 | 8.5 | 8.6 |
| 8.2 | 8.3 | 8.5 |
| 8.1 | 8.1 | 8.3 |
| 8.0 | 8.0 | 8.2 |
| 7.4 | 7.5 | 7.6 |
| 7.3 | 7.4 | 7.5 |
| 7.2 | 7.3 | 7.4 |

**Rule**: AGP 8.x requires Gradle 8.0+. AGP 7.4+ requires Gradle 7.5+.

### JDK ↔ Gradle

| Gradle Version | Minimum JDK | Recommended JDK | Notes |
|----------------|-------------|-----------------|-------|
| 8.6+ | 17 | 17/21 | JDK 21 supported |
| 8.0 - 8.5 | 17 | 17 | JDK 17 required |
| 7.6 - 7.5 | 11 | 17 | JDK 11 minimum |
| 7.4 - 7.0 | 11 | 11 | JDK 11 required |

**Rule**: Gradle 8.x requires JDK 17+. Gradle 7.x requires JDK 11+.

### JDK ↔ Kotlin

| Kotlin Version | Minimum JDK | Recommended JDK |
|----------------|-------------|-----------------|
| 2.0+ | 17 | 17/21 |
| 1.9.x | 11 | 17 |
| 1.8.x | 11 | 11/17 |
| 1.7.x | 11 | 11 |
| 1.6.x | 8 | 11 |

**Rule**: Kotlin 2.0+ requires JDK 17+. Kotlin 1.9+ requires JDK 11+.

### Kotlin ↔ KSP

| Kotlin Version | KSP Version Pattern | Example |
|----------------|---------------------|---------|
| 1.9.20 | 1.9.20-1.0.x | 1.9.20-1.0.13 |
| 1.8.22 | 1.8.22-1.0.x | 1.8.22-1.0.11 |
| 1.7.20 | 1.7.20-1.0.x | 1.7.20-1.0.9 |
| 1.6.21 | 1.6.21-1.0.x | 1.6.21-1.0.7 |

**Rule**: KSP version MUST match Kotlin version exactly (prefix before `-`).

### Room ↔ Kotlin

| Room Version | Minimum Kotlin | Recommended Kotlin | KSP Support |
|--------------|----------------|-------------------|-------------|
| 2.6.x | 1.8.0 | 1.9.x | ✅ Full |
| 2.5.x | 1.7.0 | 1.8.x | ✅ Full |
| 2.4.x | 1.6.0 | 1.7.x | ✅ Full |
| 2.3.x | 1.5.0 | 1.6.x | ❌ KAPT only |

### Hilt ↔ Kotlin/AGP

| Hilt Version | Minimum Kotlin | Minimum AGP | KSP Support |
|--------------|----------------|-------------|-------------|
| 2.50+ | 1.8.0 | 8.0 | ✅ Via hilt-android-gradle-plugin |
| 2.48-2.49 | 1.7.0 | 7.3 | ✅ Via hilt-android-gradle-plugin |
| 2.46-2.47 | 1.6.0 | 7.0 | ⚠️ Experimental |
| 2.45 and below | 1.5.0 | 7.0 | ❌ KAPT only |

### Dagger ↔ Kotlin

| Dagger Version | Minimum Kotlin | KSP Support |
|----------------|----------------|-------------|
| 2.50+ | 1.8.0 | ✅ Full |
| 2.48-2.49 | 1.7.0 | ✅ Full |
| 2.47 and below | 1.6.0 | ❌ KAPT only |

## KaptRescue Detection Capabilities

### Detected Incompatibilities

| Category | Detection | Auto-Fix Available |
|----------|-----------|-------------------|
| Kotlin/AGP | ✅ | ✅ (version update) |
| Gradle/AGP | ✅ | ✅ (wrapper update) |
| JDK/Gradle | ✅ | ✅ (toolchain config) |
| Kotlin/JDK | ✅ | ✅ (toolchain config) |
| Kotlin/KSP | ✅ | ✅ (version alignment) |
| Room/Kotlin | ✅ | ✅ (version update) |
| Hilt/Kotlin/AGP | ✅ | ✅ (version update) |
| Dagger/Kotlin | ✅ | ✅ (version update) |
| JVM Target | ✅ | ✅ (config fix) |
| Duplicate Processors | ✅ | ✅ (remove duplicate) |
| Missing KAPT Plugin | ✅ | ✅ (add plugin) |
| Missing KSP Plugin | ✅ | ✅ (add plugin) |

### Known KAPT Failure Patterns

| Error Pattern | Root Cause Category | Typical Fix |
|---------------|---------------------|-------------|
| `Could not load module <Error module>` | JVM IR stub generation | Upgrade Kotlin, try `kapt.use.jvm.ir=false`, clean rebuild |
| `Stub generation failed` | Processor exception / config | Check processor versions, clean rebuild |
| `cannot find symbol` | Missing dependency | Add missing dependency |
| `ProcessorException` | Processor version mismatch | Align processor versions |
| `Daemon crashed / OOM` | Heap too small | Increase `org.gradle.jvmargs=-Xmx4g` |
| `JVM IR backend failed` | Kotlin version too old | Upgrade to Kotlin 1.9+ |
| `Interop error` | Java/Kotlin nullability | Add `-Xjsr305=strict` |

### Error Module Failure Analysis (New in Milestone 2)

When `Could not load module <Error module>` is detected, KaptRescue generates these diagnostic findings:

| Finding ID | Category | Severity | Confidence | Evidence |
|------------|----------|----------|------------|----------|
| `error-module-jvm-ir-hypothesis-{version}` | JVM_IR_ISSUE | HIGH | 0.7-0.85 | Error module during stub generation, Kotlin 1.9+, Room/Hilt/Compose processors |
| `error-module-processor-compatibility-{processors}` | PROCESSOR_EXCEPTION | HIGH | 0.75 | Room/Hilt/Compose processors detected with Kotlin 1.9+ |
| `error-module-workaround-available` | JVM_IR_ISSUE | MEDIUM | 0.8 | `kapt.use.jvm.ir=false` not currently set |

**Confidence Scoring Logic**:
- 0.85: Empty stub directory + Error module during stub generation + Kotlin 1.9+
- 0.70: Error module during stub generation but stubs not confirmed empty
- 0.75: Room/Hilt/Compose processors detected with Kotlin 1.9+

**Important**: An empty stub directory alone does NOT confirm JVM IR failure. It is one piece of evidence. The hypothesis requires:
1. Error module failure during `kaptGenerateStubs` task
2. Kotlin 1.9+ (JVM IR enabled by default)
3. At least one of: Room, Hilt, or Compose processors

## Tested Combinations

### Working Combinations (Verified)

| Kotlin | AGP | Gradle | JDK | Room | Hilt | KSP | Status |
|--------|-----|--------|-----|------|------|-----|--------|
| 1.9.22 | 8.2.2 | 8.5 | 17 | 2.6.1 | 2.48 | 1.9.22-1.0.13 | ✅ |
| 1.9.20 | 8.2.0 | 8.4 | 17 | 2.6.1 | 2.48 | 1.9.20-1.0.13 | ✅ |
| 1.8.22 | 8.1.0 | 8.0 | 17 | 2.5.2 | 2.47 | 1.8.22-1.0.11 | ✅ |
| 1.7.20 | 7.4.0 | 7.5 | 11 | 2.4.3 | 2.45 | 1.7.20-1.0.9 | ✅ |

### Known Problematic Combinations

| Kotlin | AGP | Gradle | Issue |
|--------|-----|--------|-------|
| 1.7.x | 8.x | any | Kotlin too old for AGP 8.x |
| 1.9.x | 7.x | 7.x | Works but not recommended |
| any | any | 8.x with JDK 11 | JDK too old for Gradle 8.x |
| 1.9.20 | 8.2.0 | 8.5 | `kapt.use.jvm.ir=false` may be needed for some projects |

### Error Module Fixture Test Results

The `fixtures/error-module-fixture` simulates a real `Could not load module <Error module>` failure:

| Configuration | Detection Result |
|---------------|------------------|
| Kotlin 1.9.20, AGP 8.2.0, Gradle 8.5, JDK 17 | JVM IR hypothesis (confidence 0.85) |
| Room 2.6.1 + Hilt 2.48 processors | Processor compatibility finding |
| No `kapt.use.jvm.ir=false` | Workaround availability finding |

## KSP Migration Readiness

| Processor | KAPT Artifact | KSP Artifact | Minimum Version | Migration Effort |
|-----------|---------------|--------------|-----------------|------------------|
| Room | `androidx.room:room-compiler` | `androidx.room:room-compiler` | 2.4.0 | Low (change kapt→ksp) |
| Hilt | `com.google.dagger:hilt-compiler` | `com.google.dagger:hilt-android-gradle-plugin` + KSP | 2.42 | Medium (plugin + config) |
| Dagger | `com.google.dagger:dagger-compiler` | `com.google.dagger:dagger-compiler` | 2.42 | Low (change kapt→ksp) |
| Moshi | `com.squareup.moshi:moshi-kotlin-codegen` | `com.squareup.moshi:moshi-kotlin-codegen` | 1.13.0 | Low |
| Protobuf | `com.google.protobuf:protobuf-kotlin-gradle-plugin` | Built-in | N/A | Plugin migration |

## Environment Detection

KaptRescue detects:
- JDK version (from `java.version` system property)
- Gradle wrapper version (from `gradle/wrapper/gradle-wrapper.properties`)
- AGP version (from `build.gradle.kts` plugins block)
- Kotlin version (from `build.gradle.kts` plugins block)
- Kotlin JVM target (from `kotlinOptions.jvmTarget` or `jvmToolchain`)
- Java toolchain configuration (from `javaToolchain` block)
- OS and architecture
- Gradle daemon settings (from `gradle.properties`)

## Limitations

1. **Dynamic versions** - Cannot resolve `+` or dynamic version ranges
2. **Composite builds** - Limited support for included builds
3. **Non-standard layouts** - Assumes standard Gradle project structure
4. **Offline mode** - Cannot check for newer versions online
5. **Custom processors** - May not recognize proprietary annotation processors
6. **Real KAPT execution** - Requires Android SDK (not available in test environment)