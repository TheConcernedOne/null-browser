# KaptRescue Architecture

## Overview

KaptRescue follows a modular architecture with clear separation of concerns. Each module has a single responsibility and communicates through well-defined interfaces.

## Module Diagram

```
┌─────────────────────────────────────────────────────────────────┐
│                        CLI Module                                │
│  (Command parsing, user interaction, workflow orchestration)    │
└─────────────────────────────┬───────────────────────────────────┘
                              │
        ┌─────────────────────┼─────────────────────┐
        ▼                     ▼                     ▼
┌───────────────┐    ┌───────────────┐    ┌───────────────┐
│  Diagnostic   │    │  Recovery     │    │ Verification  │
│   Engine      │    │   Engine      │    │   Engine      │
└───────┬───────┘    └───────┬───────┘    └───────┬───────┘
        │                    │                    │
        ▼                    ▼                    ▼
┌───────────────┐    ┌───────────────┐    ┌───────────────┐
│  Detectors    │    │  Patch Engine │    │  Gradle       │
│  (Plugins)    │    │  (Apply/      │    │  Execution    │
│               │    │   Rollback)   │    │               │
└───────┬───────┘    └───────┬───────┘    └───────────────┘
        │                    │
        ▼                    ▼
┌───────────────┐    ┌───────────────┐
│  Log/Stub     │    │  Reporting    │
│  Analyzers    │    │  (JSON/MD)    │
└───────────────┘    └───────────────┘
```

## Core Modules

### 1. Core (`core/`)
**Purpose**: Shared models, interfaces, and the diagnostic engine.

**Key Components**:
- `BuildEnvironment` - Captures JDK, Gradle, AGP, Kotlin, OS, daemon info
- `AnnotationProcessor` - Sealed interface for processor types (KAPT, KSP, Room, Hilt, Dagger)
- `KaptFailure` - Sealed interface for failure types (ErrorModule, StubGeneration, ProcessorException, etc.)
- `DiagnosticFinding` - Structured finding with category, severity, confidence, evidence
- `Recommendation` - Evidence-based fix with risk level, verification, rollback
- `DiagnosticEngine` - Orchestrates detectors, deduplicates findings
- `DetectionContext` - Provides project paths, logs, stubs to detectors

### 2. Detectors (`detectors/`)
**Purpose**: Pluggable detectors for specific failure patterns.

**Detectors**:
- `BuildEnvironmentDetector` - Version compatibility (Kotlin/AGP, Gradle/AGP, JDK/Gradle, Kotlin/JDK, JVM target)
- `AnnotationProcessorDetector` - Processor inventory, duplicates, version mismatches, KAPT/KSP coexistence, plugin configuration

**Interface**: `Detector` with `detect()`, `isApplicable()`, `priority`

### 3. Logs (`logs/`)
**Purpose**: Parse and analyze Gradle daemon logs, KAPT compiler output.

**Components**:
- `KaptLogAnalyzer` - Analyzes log files and Gradle output for failure patterns

**Failure Patterns Detected**:
- `Could not load module <Error module>`
- Stub generation failures
- Processor exceptions (Room, Hilt, KSP, etc.)
- Missing dependencies/classes
- JVM IR failures
- Compiler daemon crashes/OOM
- Java/Kotlin interop issues

### 4. Stubs (`stubs/`)
**Purpose**: Inspect generated Java stubs from KAPT/KSP.

**Components**:
- `StubAnalyzer` - Analyzes stub directories for completeness

**Analysis**:
- File count and directory structure
- Empty stub detection
- Expected structure validation (Entity, Dao, Database, Hilt modules)
- Package/class/import/annotation extraction

### 5. Recovery (`recovery/`)
**Purpose**: Generate evidence-based fix recommendations and apply patches.

**Components**:
- `RecoveryEngine` - Maps findings to recommendations
- `PatchEngine` - Generates previews, applies patches, handles rollback

**Fix Types**:
- `UPDATE_DEPENDENCY_VERSION` - Kotlin, AGP, Gradle, Room, Hilt, KSP versions
- `REMOVE_DUPLICATE_PROCESSOR` - KAPT/KSP conflicts
- `CORRECT_PLUGIN_CONFIGURATION` - Missing KAPT/KSP plugins
- `ENABLE_DISABLE_JVM_IR` - `kapt.use.jvm.ir=false` workaround
- `MIGRATE_TO_KSP` - Room/Hilt/Dagger KSP migration
- `CLEAR_GENERATED_OUTPUTS` - Clean build/generated directories
- `ADD_MISSING_DEPENDENCY` - Missing classes
- `CORRECT_TOOLCHAIN_CONFIGURATION` - JDK toolchain, daemon heap
- `CORRECT_KAPT_OPTIONS` - JVM target, compiler args

**Recommendation Structure**:
- Problem statement
- Evidence
- Proposed fix (file changes with diffs)
- Risk level (NONE, LOW, MEDIUM, HIGH, CRITICAL)
- Expected effect
- Verification procedure
- Rollback procedure
- Requires user approval

### 6. Verification (`verification/`)
**Purpose**: Verify that applied patches resolve failures.

**Components**:
- `VerificationEngine` - Executes Gradle tasks, compares before/after

**Verification**:
- Runs `kaptGenerateStubs<Variant>` or specified task
- Captures build output, errors, warnings
- Compares failure counts before/after
- Checks stub generation success

### 7. KSP Migration (`ksp/`)
**Purpose**: Analyze KAPT-to-KSP migration potential.

**Components**:
- `KspMigrationAnalyzer` - Checks processor compatibility

**Migratable Processors**:
- Room 2.4+ → KSP (high confidence)
- Hilt 2.42+ → KSP via hilt-android-gradle-plugin (high confidence)
- Dagger 2.42+ → KSP (medium confidence)

### 8. Reporting (`reporting/`)
**Purpose**: Generate diagnostic reports.

**Formats**:
- JSON (machine-readable)
- Markdown (human-readable)

**Report Contents**:
- Environment information
- Module inventory
- Annotation processor inventory
- KAPT failures
- Diagnostic findings
- Recommendations
- Applied patches
- Verification results
- Summary statistics

### 9. CLI (`cli/`)
**Purpose**: Command-line interface using Picocli.

**Commands**:
- `scan`, `diagnose`, `inspect-logs`, `inspect-stubs`
- `compatibility`, `recommend`, `patch`, `verify`
- `report`, `rollback`, `ksp-migration`

## Data Flow

```
1. SCAN
   ProjectScanner → BuildEnvironment + ModuleInfo[]

2. ANALYZE LOGS
   KaptLogAnalyzer → KaptFailure[]

3. ANALYZE STUBS
   StubAnalyzer → StubAnalysisResult

4. DETECT
   DiagnosticEngine → Detector[] → DiagnosticFinding[]

5. RECOMMEND
   RecoveryEngine → Finding[] → Recommendation[]

6. KSP MIGRATION
   KspMigrationAnalyzer → Processors[] → KspMigrationPlan

7. REPORT
   ReportGenerator → DiagnosticReport → JSON/Markdown

8. PATCH (optional)
   PatchEngine → Recommendation[] → PatchResult[] + Backups

9. VERIFY (optional)
   VerificationEngine → VerificationResult[]

10. ROLLBACK (if needed)
    PatchEngine → RollbackResult
```

## Extension Points

### Adding a New Detector
1. Implement `Detector` interface
2. Register in `DiagnosticEngine` constructor
3. Add tests in `tests/`

### Adding a New Failure Type
1. Add sealed subclass to `KaptFailure`
2. Update `KaptLogAnalyzer` to detect it
3. Add handling in `RecoveryEngine`

### Adding a New Fix Type
1. Add to `FixType` enum
2. Add handling in `RecoveryEngine.generateRecommendationsForFinding()`
3. Add patch application logic in `PatchEngine` if needed

## Security Considerations

- No network access required
- No credentials stored or transmitted
- Reports redact sensitive values (passwords, tokens, keys)
- Patches require explicit user approval
- Backups created before any modifications
- Rollback always available

## Platform Support

- **Windows**: Full support (gradlew.bat, paths, line endings)
- **Linux**: Full support (gradlew, paths)
- **macOS**: Full support (gradlew, paths)

## Testing Strategy

- Unit tests for each detector, analyzer, engine
- Integration tests with fixture projects
- Cross-platform path handling tests
- Verification tests with real Gradle execution