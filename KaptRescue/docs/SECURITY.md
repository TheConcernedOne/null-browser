# KaptRescue Security Policy

## Security Model

KaptRescue is designed with security as a fundamental principle:

- **No Network Access**: KaptRescue does not make any network requests. All analysis is performed locally.
- **No Credential Storage**: KaptRescue never stores, transmits, or logs credentials, tokens, API keys, or passwords.
- **Local Execution Only**: All processing happens on your machine. No data is sent to external servers.
- **Explicit Approval Required**: No modifications are made to your project without explicit user confirmation.

## Data Handling

### What KaptRescue Reads

KaptRescue reads the following from your project:
- Gradle build files (`build.gradle.kts`, `build.gradle`, `settings.gradle.kts`)
- Gradle wrapper properties (`gradle/wrapper/gradle-wrapper.properties`)
- Gradle properties (`gradle.properties`, `local.properties`)
- KAPT/KSP generated stubs (`build/generated/kapt/`, `build/generated/ksp/`)
- Gradle daemon logs (`~/.gradle/daemon/` or `gradle.user.home/daemon/`)
- Build output and logs

### What KaptRescue Does NOT Read

- Source code (`.kt`, `.java` files) - only reads generated stubs
- Keystore files (`*.jks`, `*.keystore`)
- Credential files (`*.properties` with secrets - but see redaction below)
- Git history or configuration
- IDE configuration files

### Redaction

Reports automatically redact sensitive values:
- Passwords in `gradle.properties` (lines containing `password`, `secret`, `token`, `key`)
- API keys and tokens
- Keystore passwords
- Any value in `local.properties` (treated as potentially sensitive)

Example redaction:
```
# Input
signing.keyAlias=my-key
signing.keyPassword=secret123
signing.storePassword=secret456

# Output in report
signing.keyAlias=my-key
signing.keyPassword=[REDACTED]
signing.storePassword=[REDACTED]
```

## Patch Application Security

### Mode A: Diagnose (Default)
- **Read-only**: No files modified
- **No risk**: Safe to run anytime

### Mode B: Preview
- **Read-only**: Shows unified diffs of proposed changes
- **No modifications**: Files untouched
- **Review required**: User must explicitly choose to apply

### Mode C: Apply
- **Explicit approval required**: `--apply` flag + `--recommendation-ids`
- **Automatic backups**: Every modified file backed up before change
- **Backup location**: `.kaptrescue/backups/patch-<id>-<timestamp>/`
- **Rollback available**: `kaptrescue rollback` restores from backup
- **Audit trail**: All changes logged with timestamps

### Files That Can Be Modified

Only these file types can be modified in Apply mode:
- `build.gradle.kts` / `build.gradle` (version updates, plugin additions)
- `gradle.properties` (JVM args, KAPT options, daemon settings)
- `gradle/wrapper/gradle-wrapper.properties` (Gradle version)
- `settings.gradle.kts` (plugin management)

### Files That Are NEVER Modified

- Source code files
- Manifest files
- Resource files
- Keystore files
- Any file not explicitly listed above

## Verification Security

- Verification runs Gradle tasks locally using your existing Gradle wrapper
- No custom Gradle distributions downloaded
- No modification to Gradle daemon configuration during verification
- Build output captured but not stored persistently

## Supply Chain Security

### Dependencies

KaptRescue uses minimal, well-maintained dependencies:
- Kotlin Standard Library (JetBrains)
- Jackson (FasterXML) - JSON/Markdown processing
- Picocli (Remko Popma) - CLI parsing
- SLF4J/Logback - Logging
- Guava (Google) - Core utilities
- JUnit/AssertJ/Mockito - Testing only

### Build Verification

```bash
# Verify dependency integrity
./gradlew dependencyCheckAnalyze

# Check for vulnerable dependencies
./gradlew dependencyCheckUpdate
```

## Reporting Security Issues

If you discover a security vulnerability in KaptRescue:

1. **Do NOT** open a public issue
2. Email: security@kaptrescue.example.com (replace with actual contact)
3. Include:
   - Description of the vulnerability
   - Steps to reproduce
   - Potential impact
   - Suggested fix (if any)

We will acknowledge within 48 hours and provide a timeline for fix.

## Threat Model

### Threats Considered

| Threat | Mitigation |
|--------|------------|
| Malicious build file modification | Explicit approval, backups, rollback |
| Credential leakage in reports | Automatic redaction |
| Supply chain attack | Minimal dependencies, pinned versions |
| Path traversal in file operations | Path validation, project root boundary |
| Code injection via Gradle execution | Uses project's own Gradle wrapper |

### Threats NOT Considered (Out of Scope)

- Compromised host machine
- Malicious Gradle wrapper (user controls wrapper)
- Insider threats with file system access
- Physical access to machine

## Secure Usage Guidelines

1. **Review before apply**: Always use `--dry-run` first
2. **Check diffs**: Verify proposed changes make sense for your project
3. **Test in branch**: Apply patches in a feature branch, not directly on main
4. **Verify after apply**: Run `kaptrescue verify` to confirm fix
5. **Keep backups**: Don't delete `.kaptrescue/backups/` until verified
6. **Audit logs**: Check `kaptrescue-report.md` for unexpected findings

## Compliance

KaptRescue helps with:
- **Supply chain visibility**: Documents all annotation processors and versions
- **Version hygiene**: Identifies outdated/incompatible dependencies
- **Build reproducibility**: Documents exact toolchain versions

## Contact

Security questions: security@kaptrescue.example.com
General issues: GitHub Issues