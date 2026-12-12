# KaptRescue

**Kotlin Annotation Processing Diagnostics & Recovery Toolkit**

KaptRescue is a diagnostic and recovery toolkit for Kotlin annotation-processing failures, particularly KAPT errors such as `Could not load module <Error module>`. It works on Windows and Linux and supports Android projects using Kotlin, Gradle, AGP, KAPT, KSP, Room, Hilt, and Dagger.

## Features

- **Diagnose KAPT failures** - Analyze `Could not load module <Error module>`, stub generation failures, processor exceptions, and more
- **Identify version incompatibilities** - Detect Kotlin, Gradle, AGP, JDK, and annotation processor version mismatches
- **Analyze logs and stubs** - Parse Gradle daemon logs, KAPT compiler output, and inspect generated Java stubs
- **Evidence-based recommendations** - Get fixes with identified problems, evidence, risk levels, and verification procedures
- **Safe patch system** - Three modes: Diagnose (read-only), Preview (show diffs), Apply (with backups and rollback)
- **KSP migration analysis** - Detect processors that can migrate from KAPT to KSP
- **Detailed reports** - Generate JSON and Markdown diagnostic reports

## Installation

### From Source

```bash
git clone https://github.com/your-org/kaptrescue.git
cd kaptrescue
./gradlew installDist
```

The CLI will be available at `cli/build/install/kaptrescue/bin/kaptrescue` (or `.bat` on Windows).

### Requirements

- Java 17+
- Gradle 8.0+ (wrapper included)

## Quick Start

```bash
# Run full diagnosis on current project
kaptrescue diagnose .

# Run diagnosis on specific project directory
kaptrescue diagnose /path/to/android/project

# Specify module and variant
kaptrescue diagnose . --module app --variant debug

# Generate JSON report
kaptrescue diagnose . --format json --output report.json

# Preview patches without applying
kaptrescue patch --dry-run . --recommendation-ids rec-1,rec-2

# Apply patches (requires explicit approval)
kaptrescue patch --apply . --recommendation-ids rec-1

# Verify fixes
kaptrescue verify . --module app --variant debug
```

## Commands

| Command | Description |
|---------|-------------|
| `scan` | Scan project for build configuration and annotation processors |
| `diagnose` | Run full diagnostic analysis |
| `inspect-logs` | Analyze KAPT/Gradle logs for failures |
| `inspect-stubs` | Inspect generated KAPT/KSP stubs |
| `compatibility` | Check version compatibility |
| `recommend` | Generate recovery recommendations |
| `patch` | Generate or apply configuration patches |
| `verify` | Verify that applied patches resolve failures |
| `report` | Generate diagnostic report |
| `rollback` | Rollback applied patches |
| `ksp-migration` | Analyze KAPT to KSP migration potential |

## Patch Modes

### Mode A — Diagnose (Default)
- Read-only inspection
- No project modifications
- Generates findings and recommendations

### Mode B — Preview
```bash
kaptrescue patch --dry-run . --recommendation-ids rec-1,rec-2
```
- Generates proposed configuration changes
- Shows unified diffs
- Explains why each change is recommended
- No files modified

### Mode C — Apply
```bash
kaptrescue patch --apply . --recommendation-ids rec-1
```
- Only runs after explicit user approval
- Backs up every modified file
- Applies the selected patch only
- Records all changes
- Provides rollback functionality

## Example: Diagnosing "Could not load module <Error module>"

```bash
$ kaptrescue diagnose .

Scanning project structure...
Analyzing logs...
Analyzing generated stubs...
Running diagnostic detectors...
Generating recovery recommendations...
Analyzing KSP migration potential...
Diagnosis complete. Report written to: kaptrescue-report.md
```

The report will contain:
- Environment information (JDK, Gradle, AGP, Kotlin versions)
- Detected annotation processors (Room, Hilt, Dagger, etc.)
- KAPT failure classification
- Evidence-backed root-cause candidates
- Recommended recovery steps with risk levels
- KSP migration analysis

## Architecture

```
kaptrescue/
├── core/           # Diagnostic engine and shared models
├── detectors/      # Build configuration and compatibility detectors
├── logs/           # Compiler, Gradle daemon, and KAPT log analysis
├── stubs/          # Generated Java stub inspection
├── recovery/       # Proposed fixes and patch generation
├── verification/   # Build and recovery verification
├── ksp/            # KAPT-to-KSP migration analysis
├── reporting/      # JSON and Markdown reports
├── cli/            # Command-line interface
├── tests/          # Unit, integration, and fixture tests
└── docs/           # Documentation
```

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Usage Guide](docs/USAGE.md)
- [Compatibility Matrix](docs/COMPATIBILITY.md)
- [Troubleshooting](docs/TROUBLESHOOTING.md)
- [Security](docs/SECURITY.md)

## Building

```bash
# Build all modules
./gradlew build

# Run tests
./gradlew test

# Create distribution
./gradlew installDist
```

## Supported Scenarios

1. **Valid Kotlin/Gradle configuration** - Baseline detection
2. **Incompatible Kotlin and AGP** - Version mismatch detection
3. **KAPT failure before stub generation** - Error module analysis
4. **Annotation processor exceptions** - Room, Hilt, Dagger processor crashes
5. **Room configuration problems** - Schema export, version mismatches
6. **Hilt/Dagger configuration problems** - Processor version compatibility
7. **KAPT and KSP coexistence** - Duplicate processor detection
8. **Empty generated stub directories** - Stub analysis
9. **Missing dependencies** - Class not found errors
10. **Failed recovery and rollback** - Verification and rollback testing

## Version Compatibility

| Kotlin | AGP | Gradle | JDK | KSP | Room | Hilt |
|--------|-----|--------|-----|-----|------|------|
| 1.9.20 | 8.2 | 8.5 | 17 | 1.9.20-1.0.13 | 2.6.1 | 2.48 |
| 1.8.22 | 8.1 | 8.0 | 17 | 1.8.22-1.0.11 | 2.5.2 | 2.47 |
| 1.7.20 | 7.4 | 7.5 | 11 | 1.7.20-1.0.9 | 2.4.3 | 2.45 |

KaptRescue checks these combinations and recommends compatible versions.

## Contributing

1. Fork the repository
2. Create a feature branch
3. Add tests for new functionality
4. Ensure all tests pass
5. Submit a pull request

## License

Apache License 2.0

## Disclaimer

KaptRescue is a diagnostic tool. It does not modify your project without explicit approval in Apply mode. Always review proposed changes before applying. The authors are not responsible for any issues caused by applying recommendations.