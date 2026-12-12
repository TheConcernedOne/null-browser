package com.kaptrescue.detectors

import com.kaptrescue.core.engine.Detector
import com.kaptrescue.core.engine.DetectionContext
import com.kaptrescue.core.model.*
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.util.regex.Pattern

class AnnotationProcessorDetector : Detector {
    override val detectorId = "annotation-processor-detector"
    override val detectorName = "Annotation Processor Detector"
    override val description = "Detects and inventories all annotation processors in the project"
    override val priority = 10

    private val logger = LoggerFactory.getLogger(AnnotationProcessorDetector::class.java)

    override fun isApplicable(environment: BuildEnvironment, failures: List<KaptFailure>): Boolean {
        return environment.modules.any { it.hasKapt || it.hasKsp }
    }

    override fun detect(
        environment: BuildEnvironment,
        failures: List<KaptFailure>,
        context: DetectionContext
    ): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()
        val processors = discoverProcessors(environment, context)

        // Check for duplicate processors
        val duplicateFindings = checkDuplicateProcessors(processors, environment)
        findings.addAll(duplicateFindings)

        // Check for version mismatches
        val versionFindings = checkProcessorVersionMismatches(processors, environment, failures)
        findings.addAll(versionFindings)

        // Check for KAPT/KSP coexistence issues
        val coexistenceFindings = checkKaptKspCoexistence(processors, environment)
        findings.addAll(coexistenceFindings)

        // Check for incorrect configurations
        val configFindings = checkProcessorConfigurations(processors, environment, failures)
        findings.addAll(configFindings)

        return findings
    }

    private fun discoverProcessors(
        environment: BuildEnvironment,
        context: DetectionContext
    ): List<AnnotationProcessor> {
        val processors = mutableListOf<AnnotationProcessor>()

        for (module in environment.modules) {
            val buildFile = module.buildFile
            if (!Files.exists(buildFile)) continue

            val content = Files.readString(buildFile)
            val lines = content.lines().toList()

            // Find kapt dependencies
            val kaptPattern = Pattern.compile("kapt\\s*[\"']([^\"']+):([^\"']+):([^\"']+)[\"']")
            val kaptKotlinPattern = Pattern.compile("kapt\\([\"']([^\"']+):([^\"']+):([^\"']+)[\"']\\)")

            for (line in lines) {
                var matcher = kaptPattern.matcher(line)
                if (matcher.find()) {
                    val group = matcher.group(1)
                    val artifact = matcher.group(2)
                    val version = matcher.group(3)
                    processors.add(createProcessor(group, artifact, version, "kapt", module.name, line))
                    continue
                }

                matcher = kaptKotlinPattern.matcher(line)
                if (matcher.find()) {
                    val group = matcher.group(1)
                    val artifact = matcher.group(2)
                    val version = matcher.group(3)
                    processors.add(createProcessor(group, artifact, version, "kapt", module.name, line))
                    continue
                }
            }

            // Find KSP dependencies
            val kspPattern = Pattern.compile("ksp\\s*[\"']([^\"']+):([^\"']+):([^\"']+)[\"']")
            val kspKotlinPattern = Pattern.compile("ksp\\([\"']([^\"']+):([^\"']+):([^\"']+)[\"']\\)")

            for (line in lines) {
                var matcher = kspPattern.matcher(line)
                if (matcher.find()) {
                    val group = matcher.group(1)
                    val artifact = matcher.group(2)
                    val version = matcher.group(3)
                    processors.add(createProcessor(group, artifact, version, "ksp", module.name, line))
                    continue
                }

                matcher = kspKotlinPattern.matcher(line)
                if (matcher.find()) {
                    val group = matcher.group(1)
                    val artifact = matcher.group(2)
                    val version = matcher.group(3)
                    processors.add(createProcessor(group, artifact, version, "ksp", module.name, line))
                    continue
                }
            }

            // Find Room compiler
            val roomPattern = Pattern.compile("room-compiler\\s*[\"']([^\"']+):([^\"']+):([^\"']+)[\"']")
            val roomMatcher = roomPattern.matcher(content)
            while (roomMatcher.find()) {
                val group = roomMatcher.group(1)
                val artifact = roomMatcher.group(2)
                val version = roomMatcher.group(3)
                processors.add(RoomProcessor(
                    id = "room-$version",
                    group = group,
                    artifact = artifact,
                    version = version,
                    className = "androidx.room.RoomProcessor",
                    configuration = "kapt",
                    module = module.name,
                    options = mapOf(),
                    schemaExport = true,
                    fallbackToDestructiveMigration = false
                ))
            }

            // Find Hilt compiler
            val hiltPattern = Pattern.compile("hilt-compiler\\s*[\"']([^\"']+):([^\"']+):([^\"']+)[\"']")
            val hiltMatcher = hiltPattern.matcher(content)
            while (hiltMatcher.find()) {
                val group = hiltMatcher.group(1)
                val artifact = hiltMatcher.group(2)
                val version = hiltMatcher.group(3)
                processors.add(HiltProcessor(
                    id = "hilt-$version",
                    group = group,
                    artifact = artifact,
                    version = version,
                    className = "dagger.hilt.android.processor.HiltProcessor",
                    configuration = "kapt",
                    module = module.name,
                    options = mapOf()
                ))
            }

            // Find KSP plugins
            if (content.contains("com.google.devtools.ksp")) {
                val kspVersionPattern = Pattern.compile("id\\(\"com\\.google\\.devtools\\.ksp\"\\)\\s+version\\s*[\"']([^\"']+)[\"']")
                val kspVersionMatcher = kspVersionPattern.matcher(content)
                if (kspVersionMatcher.find()) {
                    val version = kspVersionMatcher.group(1)
                    processors.add(KspProcessor(
                        id = "ksp-plugin-$version",
                        group = "com.google.devtools.ksp",
                        artifact = "ksp",
                        version = version,
                        className = null,
                        configuration = "ksp",
                        module = module.name,
                        options = mapOf()
                    ))
                }
            }
        }

        return processors
    }

    private fun createProcessor(
        group: String,
        artifact: String,
        version: String,
        configuration: String,
        module: String,
        sourceLine: String
    ): AnnotationProcessor {
        val id = "$configuration-$artifact-$version"
        val lowerArtifact = artifact.lowercase()

        return when {
            lowerArtifact.contains("room") -> RoomProcessor(
                id = id,
                group = group,
                artifact = artifact,
                version = version,
                className = "androidx.room.RoomProcessor",
                configuration = configuration,
                module = module,
                options = mapOf(),
                schemaExport = true,
                fallbackToDestructiveMigration = false
            )
            lowerArtifact.contains("hilt") -> HiltProcessor(
                id = id,
                group = group,
                artifact = artifact,
                version = version,
                className = "dagger.hilt.android.processor.HiltProcessor",
                configuration = configuration,
                module = module,
                options = mapOf()
            )
            lowerArtifact.contains("dagger") -> DaggerProcessor(
                id = id,
                group = group,
                artifact = artifact,
                version = version,
                className = "dagger.internal.codegen.ComponentProcessor",
                configuration = configuration,
                module = module,
                options = mapOf()
            )
            else -> OtherProcessor(
                id = id,
                group = group,
                artifact = artifact,
                version = version,
                className = null,
                configuration = configuration,
                module = module,
                options = mapOf()
            )
        }
    }

    private fun checkDuplicateProcessors(
        processors: List<AnnotationProcessor>,
        environment: BuildEnvironment
    ): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()

        val byArtifact = processors.groupBy { it.artifact }
        for ((artifact, procs) in byArtifact) {
            if (procs.size > 1) {
                val configs = procs.map { it.configuration }.distinct()
                if (configs.size > 1) {
                    findings.add(DiagnosticFinding(
                        id = "duplicate-processor-$artifact",
                        title = "Duplicate annotation processor: $artifact",
                        description = "Processor '$artifact' is configured in multiple configurations: ${configs.joinToString(", ")}. This can cause conflicts.",
                        category = FindingCategory.DUPLICATE_PROCESSOR,
                        severity = Severity.HIGH,
                        confidence = 0.9,
                        evidence = listOf(Evidence(
                            type = EvidenceType.BUILD_CONFIG,
                            source = "build.gradle.kts",
                            description = "Processor $artifact found in ${procs.map { it.configuration }.joinToString(", ")}",
                            content = procs.joinToString("\n") { "${it.configuration}: ${it.group}:${it.artifact}:${it.version}" },
                            confidence = 0.9
                        )),
                        affectedModules = procs.map { it.module }.distinct(),
                        relatedFailures = emptyList(),
                        metadata = mapOf("artifact" to artifact, "configurations" to configs.joinToString(","))
                    ))
                }
            }
        }

        return findings
    }

    private fun checkProcessorVersionMismatches(
        processors: List<AnnotationProcessor>,
        environment: BuildEnvironment,
        failures: List<KaptFailure>
    ): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()

        // Check Room version vs Kotlin version compatibility
        val roomProcessors = processors.filter { it is RoomProcessor }
        val kotlinVersion = environment.kotlin.version

        for (room in roomProcessors) {
            val roomVersion = room.version
            val compatibility = checkRoomKotlinCompatibility(roomVersion, kotlinVersion)
            if (!compatibility.compatible) {
                findings.add(DiagnosticFinding(
                    id = "room-kotlin-version-mismatch-${roomVersion}-$kotlinVersion",
                    title = "Room $roomVersion may be incompatible with Kotlin $kotlinVersion",
                    description = compatibility.message,
                    category = FindingCategory.VERSION_INCOMPATIBILITY,
                    severity = Severity.HIGH,
                    confidence = compatibility.confidence,
                    evidence = listOf(Evidence(
                        type = EvidenceType.BUILD_CONFIG,
                        source = "build.gradle.kts",
                        description = "Room version: $roomVersion, Kotlin version: $kotlinVersion",
                        content = "Room: $roomVersion\nKotlin: $kotlinVersion",
                        confidence = compatibility.confidence
                    )),
                    affectedModules = listOf(room.module),
                    relatedFailures = failures.filter { it.message.contains("Room") || it.message.contains("room") }.map { it.id },
                    metadata = mapOf("roomVersion" to roomVersion, "kotlinVersion" to kotlinVersion)
                ))
            }
        }

        // Check Hilt version vs Kotlin/AGP compatibility
        val hiltProcessors = processors.filter { it is HiltProcessor }
        val agpVersion = environment.agp.version

        for (hilt in hiltProcessors) {
            val hiltVersion = hilt.version
            val compatibility = checkHiltCompatibility(hiltVersion, kotlinVersion, agpVersion)
            if (!compatibility.compatible) {
                findings.add(DiagnosticFinding(
                    id = "hilt-compatibility-${hiltVersion}-$kotlinVersion-$agpVersion",
                    title = "Hilt $hiltVersion may be incompatible with Kotlin $kotlinVersion / AGP $agpVersion",
                    description = compatibility.message,
                    category = FindingCategory.VERSION_INCOMPATIBILITY,
                    severity = Severity.HIGH,
                    confidence = compatibility.confidence,
                    evidence = listOf(Evidence(
                        type = EvidenceType.BUILD_CONFIG,
                        source = "build.gradle.kts",
                        description = "Hilt version: $hiltVersion, Kotlin version: $kotlinVersion, AGP version: $agpVersion",
                        content = "Hilt: $hiltVersion\nKotlin: $kotlinVersion\nAGP: $agpVersion",
                        confidence = compatibility.confidence
                    )),
                    affectedModules = listOf(hilt.module),
                    relatedFailures = failures.filter { it.message.contains("Hilt") || it.message.contains("hilt") }.map { it.id },
                    metadata = mapOf("hiltVersion" to hiltVersion, "kotlinVersion" to kotlinVersion, "agpVersion" to (agpVersion ?: "unknown"))
                ))
            }
        }

        // Check KSP version vs Kotlin version
        val kspProcessors = processors.filter { it is KspProcessor }
        for (ksp in kspProcessors) {
            val kspVersion = ksp.version
            val compatibility = checkKspKotlinCompatibility(kspVersion, kotlinVersion)
            if (!compatibility.compatible) {
                findings.add(DiagnosticFinding(
                    id = "ksp-kotlin-version-mismatch-${kspVersion}-$kotlinVersion",
                    title = "KSP $kspVersion may be incompatible with Kotlin $kotlinVersion",
                    description = compatibility.message,
                    category = FindingCategory.VERSION_INCOMPATIBILITY,
                    severity = Severity.HIGH,
                    confidence = compatibility.confidence,
                    evidence = listOf(Evidence(
                        type = EvidenceType.BUILD_CONFIG,
                        source = "build.gradle.kts",
                        description = "KSP version: $kspVersion, Kotlin version: $kotlinVersion",
                        content = "KSP: $kspVersion\nKotlin: $kotlinVersion",
                        confidence = compatibility.confidence
                    )),
                    affectedModules = listOf(ksp.module),
                    relatedFailures = emptyList(),
                    metadata = mapOf("kspVersion" to kspVersion, "kotlinVersion" to kotlinVersion)
                ))
            }
        }

        return findings
    }

    private fun checkKaptKspCoexistence(
        processors: List<AnnotationProcessor>,
        environment: BuildEnvironment
    ): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()

        val kaptProcessors = processors.filter { it.configuration == "kapt" }
        val kspProcessors = processors.filter { it.configuration == "ksp" }

        if (kaptProcessors.isNotEmpty() && kspProcessors.isNotEmpty()) {
            // Check if same processor is in both
            val kaptArtifacts = kaptProcessors.map { it.artifact }.toSet()
            val kspArtifacts = kspProcessors.map { it.artifact }.toSet()
            val overlap = kaptArtifacts.intersect(kspArtifacts)

            if (overlap.isNotEmpty()) {
                findings.add(DiagnosticFinding(
                    id = "kapt-ksp-overlap",
                    title = "Same processors configured in both KAPT and KSP",
                    description = "Processors ${overlap.joinToString(", ")} are configured in both KAPT and KSP. This can cause duplicate processing and conflicts.",
                    category = FindingCategory.INCORRECT_CONFIGURATION,
                    severity = Severity.HIGH,
                    confidence = 0.85,
                    evidence = listOf(Evidence(
                        type = EvidenceType.BUILD_CONFIG,
                        source = "build.gradle.kts",
                        description = "Overlapping processors: ${overlap.joinToString(", ")}",
                        content = "KAPT: ${kaptArtifacts.joinToString(", ")}\nKSP: ${kspArtifacts.joinToString(", ")}",
                        confidence = 0.85
                    )),
                    affectedModules = environment.modules.filter { it.hasKapt && it.hasKsp }.map { it.name },
                    relatedFailures = emptyList(),
                    metadata = mapOf("overlap" to overlap.joinToString(","))
                ))
            }
        }

        return findings
    }

    private fun checkProcessorConfigurations(
        processors: List<AnnotationProcessor>,
        environment: BuildEnvironment,
        failures: List<KaptFailure>
    ): List<DiagnosticFinding> {
        val findings = mutableListOf<DiagnosticFinding>()

        for (module in environment.modules) {
            if (module.hasKapt) {
                val buildFile = module.buildFile
                val content = Files.readString(buildFile)

                // Check for kapt.use.jvm.ir property
                val gradleProperties = environment.projectRoot.resolve("gradle.properties")
                if (Files.exists(gradleProperties)) {
                    val propsContent = Files.readString(gradleProperties)
                    if (propsContent.contains("kapt.use.jvm.ir=false")) {
                        findings.add(DiagnosticFinding(
                            id = "kapt-jvm-ir-disabled",
                            title = "kapt.use.jvm.ir=false is set",
                            description = "The kapt.use.jvm.ir=false workaround is enabled. This disables JVM IR-based stub generation which may hide underlying issues.",
                            category = FindingCategory.JVM_IR_ISSUE,
                            severity = Severity.MEDIUM,
                            confidence = 0.7,
                            evidence = listOf(Evidence(
                                type = EvidenceType.BUILD_CONFIG,
                                source = "gradle.properties",
                                description = "kapt.use.jvm.ir=false found",
                                content = "kapt.use.jvm.ir=false",
                                confidence = 0.7
                            )),
                            affectedModules = listOf(module.name),
                            relatedFailures = failures.filter { it is JvmIrFailure }.map { it.id },
                            metadata = mapOf()
                        ))
                    }
                }

                // Check for missing kapt plugin
                if (!content.contains("kotlin(\"kapt\")") && !content.contains("id(\"kotlin-kapt\")") &&
                    !content.contains("id 'kotlin-kapt'")) {
                    findings.add(DiagnosticFinding(
                        id = "missing-kapt-plugin-${module.name}",
                        title = "KAPT plugin not applied in module ${module.name}",
                        description = "Module has kapt dependencies but kotlin-kapt plugin is not applied.",
                        category = FindingCategory.KAPT_PLUGIN_ISSUE,
                        severity = Severity.CRITICAL,
                        confidence = 0.95,
                        evidence = listOf(Evidence(
                            type = EvidenceType.BUILD_CONFIG,
                            source = buildFile.toString(),
                            description = "No kapt plugin found",
                            content = content,
                            confidence = 0.95
                        )),
                        affectedModules = listOf(module.name),
                        relatedFailures = emptyList(),
                        metadata = mapOf()
                    ))
                }
            }
        }

        return findings
    }

    private data class CompatibilityResult(
        val compatible: Boolean,
        val message: String,
        val confidence: Double
    )

    private fun checkRoomKotlinCompatibility(roomVersion: String, kotlinVersion: String): CompatibilityResult {
        // Room 2.5.x requires Kotlin 1.7.0+
        // Room 2.6.x requires Kotlin 1.8.0+
        // Room 2.4.x requires Kotlin 1.6.0+
        return when {
            roomVersion.startsWith("2.6.") && kotlinVersion.compareVersion("1.8.0") < 0 -> CompatibilityResult(
                false, "Room 2.6.x requires Kotlin 1.8.0 or higher", 0.9
            )
            roomVersion.startsWith("2.5.") && kotlinVersion.compareVersion("1.7.0") < 0 -> CompatibilityResult(
                false, "Room 2.5.x requires Kotlin 1.7.0 or higher", 0.9
            )
            roomVersion.startsWith("2.4.") && kotlinVersion.compareVersion("1.6.0") < 0 -> CompatibilityResult(
                false, "Room 2.4.x requires Kotlin 1.6.0 or higher", 0.9
            )
            else -> CompatibilityResult(true, "Compatible", 0.5)
        }
    }

    private fun checkHiltCompatibility(hiltVersion: String, kotlinVersion: String, agpVersion: String?): CompatibilityResult {
        // Hilt 2.48+ requires AGP 7.3+ and Kotlin 1.7+
        // Hilt 2.50+ requires AGP 8.0+ and Kotlin 1.8+
        return when {
            hiltVersion.compareVersion("2.50") >= 0 && (agpVersion?.compareVersion("8.0") ?: 1) < 0 -> CompatibilityResult(
                false, "Hilt 2.50+ requires AGP 8.0+", 0.9
            )
            hiltVersion.compareVersion("2.50") >= 0 && kotlinVersion.compareVersion("1.8.0") < 0 -> CompatibilityResult(
                false, "Hilt 2.50+ requires Kotlin 1.8.0+", 0.9
            )
            hiltVersion.compareVersion("2.48") >= 0 && (agpVersion?.compareVersion("7.3") ?: 1) < 0 -> CompatibilityResult(
                false, "Hilt 2.48+ requires AGP 7.3+", 0.9
            )
            hiltVersion.compareVersion("2.48") >= 0 && kotlinVersion.compareVersion("1.7.0") < 0 -> CompatibilityResult(
                false, "Hilt 2.48+ requires Kotlin 1.7.0+", 0.9
            )
            else -> CompatibilityResult(true, "Compatible", 0.5)
        }
    }

    private fun checkKspKotlinCompatibility(kspVersion: String, kotlinVersion: String): CompatibilityResult {
        // KSP version format: 1.9.20-1.0.13
        // First part should match Kotlin version
        val kspKotlinVersion = kspVersion.substringBefore("-")
        if (kspKotlinVersion != kotlinVersion) {
            return CompatibilityResult(
                false, "KSP version $kspVersion (Kotlin $kspKotlinVersion) does not match project Kotlin version $kotlinVersion", 0.95
            )
        }
        return CompatibilityResult(true, "Compatible", 0.5)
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