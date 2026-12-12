package com.kaptrescue.detectors

import com.kaptrescue.core.engine.Detector
import com.kaptrescue.core.engine.DetectionContext
import com.kaptrescue.core.model.*
import org.slf4j.LoggerFactory
import java.nio.file.Files

class BuildEnvironmentDetector : Detector {
    override val detectorId = "build-environment-detector"
    override val detectorName = "Build Environment Detector"
    override val description = "Detects build environment version incompatibilities (Kotlin, AGP, Gradle, JDK)"
    override val priority = 5

    private val logger = LoggerFactory.getLogger(BuildEnvironmentDetector::class.java)

    override fun isApplicable(environment: BuildEnvironment, failures: List<KaptFailure>): Boolean {
        return true // Always applicable
    }

    override fun detect(
        environment: BuildEnvironment,
        failures: List<KaptFailure>,
        context: DetectionContext
    ): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()

        // Check Kotlin + AGP compatibility
        val agpCompatibility = checkKotlinAgpCompatibility(environment, failures)
        findings.addAll(agpCompatibility)

        // Check Gradle + AGP compatibility
        val gradleAgpCompatibility = checkGradleAgpCompatibility(environment)
        findings.addAll(gradleAgpCompatibility)

        // Check JDK + Gradle compatibility
        val jdkGradleCompatibility = checkJdkGradleCompatibility(environment)
        findings.addAll(jdkGradleCompatibility)

        // Check Kotlin + JDK compatibility
        val kotlinJdkCompatibility = checkKotlinJdkCompatibility(environment)
        findings.addAll(kotlinJdkCompatibility)

        // Check JVM target configuration
        val jvmTargetFindings = checkJvmTargetConfiguration(environment, failures)
        findings.addAll(jvmTargetFindings)

        // Check for ErrorModuleFailure pattern (JVM IR stub generation failure)
        val errorModuleFindings = checkErrorModuleFailurePattern(environment, failures)
        findings.addAll(errorModuleFindings)

        return findings
    }

    private fun checkErrorModuleFailurePattern(
        environment: BuildEnvironment,
        failures: List<KaptFailure>
    ): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()
        
        val errorModuleFailures = failures.filterIsInstance<ErrorModuleFailure>()
        if (errorModuleFailures.isEmpty()) return findings

        val isKotlin19Plus = environment.kotlin.version.compareVersion("1.9.0") >= 0
        val gradlePropsFile = environment.projectRoot.resolve("gradle.properties")
        val hasJvmIrDisabled = if (Files.exists(gradlePropsFile)) {
            Files.readString(gradlePropsFile).contains("kapt.use.jvm.ir=false")
        } else false
        
        val hasEmptyStubs = failures.any { it is StubGenerationFailure && it.filesGenerated == 0 }
        val occurredDuringStubGen = errorModuleFailures.any { it.occurredDuringStubGeneration }

        // Finding 1: JVM IR stub generation failure hypothesis
        if (isKotlin19Plus && occurredDuringStubGen) {
            findings.add(DiagnosticFinding(
                id = "error-module-jvm-ir-hypothesis-${environment.kotlin.version}",
                title = "Possible JVM IR stub generation failure causing 'Could not load module <Error module>'",
                description = "Kotlin ${environment.kotlin.version} uses JVM IR for stub generation. " +
                    "The 'Error module' failure during kaptGenerateStubs suggests JVM IR backend failed to generate valid stubs. " +
                    "This is a known issue with certain annotation processor combinations (Room, Hilt, Compose).",
                category = FindingCategory.JVM_IR_ISSUE,
                severity = Severity.HIGH,
                confidence = if (hasEmptyStubs) 0.85 else 0.7,
                evidence = listOf(Evidence(
                    type = EvidenceType.LOG_LINE,
                    source = "kaptGenerateStubs log",
                    description = "Error module failure during stub generation",
                    content = errorModuleFailures.first().message,
                    confidence = if (hasEmptyStubs) 0.85 else 0.7
                )),
                affectedModules = errorModuleFailures.flatMap { emf -> 
                    environment.modules.filter { it.name == emf.module }.map { it.name }
                }.distinct(),
                relatedFailures = errorModuleFailures.map { it.id },
                metadata = mapOf(
                    "kotlinVersion" to environment.kotlin.version,
                    "jvmIrEnabled" to (!hasJvmIrDisabled).toString(),
                    "stubDirectoryEmpty" to hasEmptyStubs.toString(),
                    "occurredDuringStubGeneration" to occurredDuringStubGen.toString()
                )
            ))
        }

        // Finding 2: Annotation processor compatibility issue
        val hasRoom = environment.modules.any { module ->
            if (Files.exists(module.buildFile)) {
                Files.readString(module.buildFile).contains("room-compiler")
            } else false
        }
        val hasHilt = environment.modules.any { module ->
            if (Files.exists(module.buildFile)) {
                Files.readString(module.buildFile).contains("hilt-compiler")
            } else false
        }
        val hasCompose = environment.modules.any { module ->
            if (Files.exists(module.buildFile)) {
                Files.readString(module.buildFile).contains("compose")
            } else false
        }

        if (hasRoom || hasHilt || hasCompose) {
            val processors = mutableListOf<String>()
            if (hasRoom) processors.add("Room")
            if (hasHilt) processors.add("Hilt")
            if (hasCompose) processors.add("Compose")
            
            findings.add(DiagnosticFinding(
                id = "error-module-processor-compatibility-${processors.joinToString("-")}",
                title = "Annotation processor combination may trigger JVM IR stub generation bug",
                description = "The combination of ${processors.joinToString(", ")} annotation processors " +
                    "with Kotlin ${environment.kotlin.version} JVM IR backend is known to cause " +
                    "'Could not load module <Error module>' failures. This is a Kotlin compiler bug, not a configuration error.",
                category = FindingCategory.PROCESSOR_EXCEPTION,
                severity = Severity.HIGH,
                confidence = 0.75,
                evidence = listOf(Evidence(
                    type = EvidenceType.BUILD_CONFIG,
                    source = "build.gradle.kts",
                    description = "Processors detected: ${processors.joinToString(", ")}",
                    content = "Kotlin: ${environment.kotlin.version}\nProcessors: ${processors.joinToString(", ")}",
                    confidence = 0.75
                )),
                affectedModules = environment.modules.filter { it.hasKapt }.map { it.name },
                relatedFailures = errorModuleFailures.map { it.id },
                metadata = mapOf(
                    "processors" to processors.joinToString(","),
                    "kotlinVersion" to environment.kotlin.version
                )
            ))
        }

        // Finding 3: Workaround availability
        if (!hasJvmIrDisabled) {
            findings.add(DiagnosticFinding(
                id = "error-module-workaround-available",
                title = "Workaround available: kapt.use.jvm.ir=false",
                description = "Setting kapt.use.jvm.ir=false in gradle.properties disables JVM IR stub generation " +
                    "and falls back to the legacy backend, which often resolves this failure. " +
                    "This is a workaround, not a fix - the underlying issue is in the Kotlin compiler.",
                category = FindingCategory.JVM_IR_ISSUE,
                severity = Severity.MEDIUM,
                confidence = 0.8,
                evidence = listOf(Evidence(
                    type = EvidenceType.BUILD_CONFIG,
                    source = "gradle.properties",
                    description = "kapt.use.jvm.ir=false not currently set",
                    content = "Add: kapt.use.jvm.ir=false",
                    confidence = 0.8
                )),
                affectedModules = environment.modules.filter { it.hasKapt }.map { it.name },
                relatedFailures = errorModuleFailures.map { it.id },
                metadata = mapOf("workaround" to "kapt.use.jvm.ir=false")
            ))
        }

        return findings
    }

    private fun checkKotlinAgpCompatibility(environment: BuildEnvironment, failures: List<KaptFailure>): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()
        val kotlinVersion = environment.kotlin.version
        val agpVersion = environment.agp.version

        if (agpVersion == null) return findings

        // AGP 8.x requires Kotlin 1.8.20+
        // AGP 7.x requires Kotlin 1.6.0+
        val compatible = when {
            agpVersion.startsWith("8.") && kotlinVersion.compareVersion("1.8.20") < 0 -> false
            agpVersion.startsWith("7.") && kotlinVersion.compareVersion("1.6.0") < 0 -> false
            else -> true
        }

        if (!compatible) {
            findings.add(DiagnosticFinding(
                id = "kotlin-agp-incompatible-$kotlinVersion-$agpVersion",
                title = "Kotlin $kotlinVersion is incompatible with AGP $agpVersion",
                description = "AGP $agpVersion requires a newer Kotlin version. This is a common cause of KAPT failures including 'Could not load module <Error module>'.",
                category = FindingCategory.VERSION_INCOMPATIBILITY,
                severity = Severity.CRITICAL,
                confidence = 0.95,
                evidence = listOf(Evidence(
                    type = EvidenceType.BUILD_CONFIG,
                    source = "build.gradle.kts",
                    description = "Kotlin: $kotlinVersion, AGP: $agpVersion",
                    content = "Kotlin: $kotlinVersion\nAGP: $agpVersion",
                    confidence = 0.95
                )),
                affectedModules = environment.kotlin.appliedInModules,
                relatedFailures = failures.map { it.id },
                metadata = mapOf("kotlinVersion" to kotlinVersion, "agpVersion" to agpVersion)
            ))
        }

        return findings
    }

    private fun checkGradleAgpCompatibility(environment: BuildEnvironment): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()
        val gradleVersion = environment.gradle.wrapperVersion
        val agpVersion = environment.agp.version

        if (agpVersion == null || gradleVersion == "unknown") return findings

        // AGP 8.0+ requires Gradle 8.0+
        // AGP 7.4+ requires Gradle 7.5+
        val compatible = when {
            agpVersion.compareVersion("8.0") >= 0 && gradleVersion.compareVersion("8.0") < 0 -> false
            agpVersion.compareVersion("7.4") >= 0 && gradleVersion.compareVersion("7.5") < 0 -> false
            else -> true
        }

        if (!compatible) {
            findings.add(DiagnosticFinding(
                id = "gradle-agp-incompatible-$gradleVersion-$agpVersion",
                title = "Gradle $gradleVersion is incompatible with AGP $agpVersion",
                description = "AGP $agpVersion requires Gradle ${if (agpVersion.compareVersion("8.0") >= 0) "8.0+" else "7.5+"}.",
                category = FindingCategory.VERSION_INCOMPATIBILITY,
                severity = Severity.HIGH,
                confidence = 0.9,
                evidence = listOf(Evidence(
                    type = EvidenceType.BUILD_CONFIG,
                    source = "gradle/wrapper/gradle-wrapper.properties",
                    description = "Gradle: $gradleVersion, AGP: $agpVersion",
                    content = "Gradle: $gradleVersion\nAGP: $agpVersion",
                    confidence = 0.9
                )),
                affectedModules = environment.agp.appliedInModules,
                relatedFailures = emptyList(),
                metadata = mapOf("gradleVersion" to gradleVersion, "agpVersion" to agpVersion)
            ))
        }

        return findings
    }

    private fun checkJdkGradleCompatibility(environment: BuildEnvironment): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()
        val jdkVersion = environment.jdk.version
        val gradleVersion = environment.gradle.wrapperVersion

        // Extract major JDK version
        val jdkMajor = extractMajorVersion(jdkVersion)
        val gradleMajor = extractMajorVersion(gradleVersion)

        // Gradle 8.x requires JDK 17+
        // Gradle 7.x requires JDK 11+
        val compatible = when {
            gradleVersion.compareVersion("8.0") >= 0 && jdkMajor < 17 -> false
            gradleVersion.compareVersion("7.0") >= 0 && jdkMajor < 11 -> false
            else -> true
        }

        if (!compatible) {
            findings.add(DiagnosticFinding(
                id = "jdk-gradle-incompatible-$jdkVersion-$gradleVersion",
                title = "JDK ${jdkMajor} is incompatible with Gradle $gradleVersion",
                description = "Gradle $gradleVersion requires JDK ${if (gradleVersion.compareVersion("8.0") >= 0) "17+" else "11+"}. Using an incompatible JDK can cause KAPT failures.",
                category = FindingCategory.VERSION_INCOMPATIBILITY,
                severity = Severity.HIGH,
                confidence = 0.85,
                evidence = listOf(Evidence(
                    type = EvidenceType.ENVIRONMENT,
                    source = "java.version / gradle-wrapper.properties",
                    description = "JDK: $jdkVersion, Gradle: $gradleVersion",
                    content = "JDK: $jdkVersion\nGradle: $gradleVersion",
                    confidence = 0.85
                )),
                affectedModules = environment.modules.map { it.name },
                relatedFailures = emptyList(),
                metadata = mapOf("jdkVersion" to jdkVersion, "gradleVersion" to gradleVersion)
            ))
        }

        return findings
    }

    private fun checkKotlinJdkCompatibility(environment: BuildEnvironment): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()
        val kotlinVersion = environment.kotlin.version
        val jdkVersion = environment.jdk.version
        val jdkMajor = extractMajorVersion(jdkVersion)

        // Kotlin 1.9+ requires JDK 11+
        // Kotlin 2.0+ requires JDK 17+
        val compatible = when {
            kotlinVersion.compareVersion("2.0") >= 0 && jdkMajor < 17 -> false
            kotlinVersion.compareVersion("1.9") >= 0 && jdkMajor < 11 -> false
            else -> true
        }

        if (!compatible) {
            findings.add(DiagnosticFinding(
                id = "kotlin-jdk-incompatible-$kotlinVersion-$jdkVersion",
                title = "Kotlin $kotlinVersion may be incompatible with JDK ${jdkMajor}",
                description = "Kotlin $kotlinVersion requires JDK ${if (kotlinVersion.compareVersion("2.0") >= 0) "17+" else "11+"}.",
                category = FindingCategory.VERSION_INCOMPATIBILITY,
                severity = Severity.MEDIUM,
                confidence = 0.8,
                evidence = listOf(Evidence(
                    type = EvidenceType.ENVIRONMENT,
                    source = "java.version / build.gradle.kts",
                    description = "Kotlin: $kotlinVersion, JDK: $jdkVersion",
                    content = "Kotlin: $kotlinVersion\nJDK: $jdkVersion",
                    confidence = 0.8
                )),
                affectedModules = environment.kotlin.appliedInModules,
                relatedFailures = emptyList(),
                metadata = mapOf("kotlinVersion" to kotlinVersion, "jdkVersion" to jdkVersion)
            ))
        }

        return findings
    }

    private fun checkJvmTargetConfiguration(environment: BuildEnvironment, failures: List<KaptFailure>): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()
        val jvmTarget = environment.kotlinJvmTarget
        val kotlinVersion = environment.kotlin.version

        if (jvmTarget == null) {
            findings.add(DiagnosticFinding(
                id = "missing-jvm-target",
                title = "Kotlin JVM target not configured",
                description = "No jvmTarget is set in Kotlin compiler options. This can cause interoperability issues with annotation processors.",
                category = FindingCategory.INCORRECT_CONFIGURATION,
                severity = Severity.MEDIUM,
                confidence = 0.7,
                evidence = listOf(Evidence(
                    type = EvidenceType.BUILD_CONFIG,
                    source = "build.gradle.kts",
                    description = "No jvmTarget found in Kotlin configuration",
                    content = "Kotlin version: $kotlinVersion",
                    confidence = 0.7
                )),
                affectedModules = environment.kotlin.appliedInModules,
                relatedFailures = failures.filter { it is InteropFailure }.map { it.id },
                metadata = mapOf("kotlinVersion" to kotlinVersion)
            ))
        } else {
            val targetVersion = extractMajorVersion(jvmTarget)
            val jdkMajor = extractMajorVersion(environment.jdk.version)

            if (targetVersion > jdkMajor) {
                findings.add(DiagnosticFinding(
                    id = "jvm-target-exceeds-jdk",
                    title = "JVM target ($jvmTarget) exceeds available JDK ($jdkMajor)",
                    description = "The configured JVM target version is higher than the JDK version. This will cause compilation failures.",
                    category = FindingCategory.INCORRECT_CONFIGURATION,
                    severity = Severity.HIGH,
                    confidence = 0.95,
                    evidence = listOf(Evidence(
                        type = EvidenceType.BUILD_CONFIG,
                        source = "build.gradle.kts / java.version",
                        description = "JVM target: $jvmTarget, JDK: ${environment.jdk.version}",
                        content = "JVM target: $jvmTarget\nJDK: ${environment.jdk.version}",
                        confidence = 0.95
                    )),
                    affectedModules = environment.kotlin.appliedInModules,
                    relatedFailures = emptyList(),
                    metadata = mapOf("jvmTarget" to jvmTarget, "jdkVersion" to environment.jdk.version)
                ))
            }
        }

        return findings
    }

    private fun extractMajorVersion(version: String): Int {
        // Handle versions like "1.8.0_292", "17.0.1", "21-ea", etc.
        val cleaned = version.replace("ea", "").replace("-", ".")
        val parts = cleaned.split(".")
        if (parts.size >= 2 && parts[0] == "1") {
            // Java 1.8 -> 8
            return parts[1].toIntOrNull() ?: 8
        }
        return parts[0].toIntOrNull() ?: 8
    }
}

private fun String.compareVersion(other: String): Int {
    val thisParts = this.split(".").map { it.toIntOrNull() ?: 0 }
    val otherParts = other.split(".").map { it.toIntOrNull() ?: 0 }
    val maxSize = maxOf(thisParts.size, otherParts.size)
    for (i in 0 until maxSize) {
        val thisVal = thisParts.getOrElse(i) { 0 }
        val otherVal = otherParts.getOrElse(i) { 0 }
        if (thisVal != otherVal) return thisVal.compareTo(otherVal)
    }
    return 0
}