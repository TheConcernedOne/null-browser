package com.kaptrescue.recovery

import com.kaptrescue.core.model.*
import org.slf4j.LoggerFactory
import java.nio.file.Path
import java.util.UUID

class RecoveryEngine {
    private val logger = LoggerFactory.getLogger(RecoveryEngine::class.java)

    fun generateRecommendations(
        findings: List<DiagnosticFinding>,
        environment: BuildEnvironment,
        failures: List<KaptFailure>
    ): List<Recommendation> {
        val recommendations = mutableListOf<Recommendation>()

        for (finding in findings) {
            val recs = generateRecommendationsForFinding(finding, environment, failures)
            recommendations.addAll(recs)
        }

        // Add global recommendations based on failure patterns
        val globalRecs = generateGlobalRecommendations(findings, environment, failures)
        recommendations.addAll(globalRecs)

        // Sort by severity and confidence
        return recommendations.sortedByDescending { it.riskLevel.ordinal * 100 + (it.proposedFix.targetFiles.size * 10) + (it.evidence.firstOrNull()?.confidence?.toInt() ?: 0) }
    }

    private fun generateRecommendationsForFinding(
        finding: DiagnosticFinding,
        environment: BuildEnvironment,
        failures: List<KaptFailure>
    ): List<Recommendation> {
        return when (finding.category) {
            FindingCategory.VERSION_INCOMPATIBILITY -> generateVersionFixRecommendations(finding, environment)
            FindingCategory.DUPLICATE_PROCESSOR -> generateDuplicateProcessorRecommendations(finding, environment)
            FindingCategory.KAPT_PLUGIN_ISSUE -> generateKaptPluginRecommendations(finding, environment)
            FindingCategory.KSP_PLUGIN_ISSUE -> generateKspPluginRecommendations(finding, environment)
            FindingCategory.JVM_IR_ISSUE -> generateJvmIrRecommendations(finding, environment, failures)
            FindingCategory.STUB_GENERATION_ISSUE -> generateStubGenerationRecommendations(finding, environment, failures)
            FindingCategory.PROCESSOR_EXCEPTION -> generateProcessorExceptionRecommendations(finding, environment, failures)
            FindingCategory.MISSING_DEPENDENCY -> generateMissingDependencyRecommendations(finding, environment)
            FindingCategory.INCORRECT_CONFIGURATION -> generateConfigurationRecommendations(finding, environment)
            FindingCategory.COMPILER_DAEMON_ISSUE -> generateDaemonRecommendations(finding, environment)
            FindingCategory.INTEROP_ISSUE -> generateInteropRecommendations(finding, environment)
            else -> emptyList()
        }
    }

    private fun generateVersionFixRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment
    ): List<Recommendation> {
        val metadata = finding.metadata
        val kotlinVersion = metadata["kotlinVersion"]
        val agpVersion = metadata["agpVersion"]
        val roomVersion = metadata["roomVersion"]
        val hiltVersion = metadata["hiltVersion"]
        val kspVersion = metadata["kspVersion"]
        val gradleVersion = metadata["gradleVersion"]
        val jdkVersion = metadata["jdkVersion"]

        return when {
            agpVersion != null && kotlinVersion != null -> listOf(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Update Kotlin version to be compatible with AGP $agpVersion",
                description = "AGP $agpVersion requires Kotlin ${getRequiredKotlinForAgp(agpVersion)}. Current version: $kotlinVersion",
                findingIds = listOf(finding.id),
                problem = "Kotlin $kotlinVersion is incompatible with AGP $agpVersion",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.UPDATE_DEPENDENCY_VERSION,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build.gradle.kts (root)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "kotlin(\"android\") version \"$kotlinVersion\"",
                        proposedContent = "kotlin(\"android\") version \"${getRequiredKotlinForAgp(agpVersion)}\"",
                        unifiedDiff = generateDiff("kotlin(\"android\") version \"$kotlinVersion\"", "kotlin(\"android\") version \"${getRequiredKotlinForAgp(agpVersion)}\"")
                    )),
                    description = "Update Kotlin Gradle Plugin version to ${getRequiredKotlinForAgp(agpVersion)}"
                ),
                riskLevel = RiskLevel.MEDIUM,
                expectedEffect = "Resolves Kotlin/AGP version incompatibility that causes KAPT failures",
                verificationProcedure = "Run ./gradlew kaptGenerateStubs${environment.modules.firstOrNull()?.androidVariant?.capitalize() ?: "Debug"} and verify no 'Could not load module' error",
                rollbackProcedure = "Revert Kotlin version in build.gradle.kts and gradle.properties",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
            roomVersion != null && kotlinVersion != null -> listOf(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Update Room or Kotlin version for compatibility",
                description = "Room $roomVersion requires Kotlin ${getRequiredKotlinForRoom(roomVersion)}+. Current: $kotlinVersion",
                findingIds = listOf(finding.id),
                problem = "Room $roomVersion incompatible with Kotlin $kotlinVersion",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.UPDATE_DEPENDENCY_VERSION,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build.gradle.kts (module)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "roomVersion = \"$roomVersion\"",
                        proposedContent = "roomVersion = \"${getCompatibleRoomForKotlin(kotlinVersion)}\"",
                        unifiedDiff = generateDiff("roomVersion = \"$roomVersion\"", "roomVersion = \"${getCompatibleRoomForKotlin(kotlinVersion)}\"")
                    )),
                    description = "Update Room version to ${getCompatibleRoomForKotlin(kotlinVersion)} or update Kotlin"
                ),
                riskLevel = RiskLevel.MEDIUM,
                expectedEffect = "Resolves Room/Kotlin version incompatibility",
                verificationProcedure = "Run KAPT task and verify Room processor completes without errors",
                rollbackProcedure = "Revert Room version in build.gradle.kts",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
            hiltVersion != null && kotlinVersion != null -> listOf(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Update Hilt or Kotlin/AGP version for compatibility",
                description = "Hilt $hiltVersion requires Kotlin ${getRequiredKotlinForHilt(hiltVersion)}+ and AGP ${getRequiredAgpForHilt(hiltVersion)}+",
                findingIds = listOf(finding.id),
                problem = "Hilt $hiltVersion incompatible with Kotlin $kotlinVersion / AGP ${environment.agp.version}",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.UPDATE_DEPENDENCY_VERSION,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build.gradle.kts (module)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "hiltVersion = \"$hiltVersion\"",
                        proposedContent = "hiltVersion = \"${getCompatibleHiltForKotlinAgp(kotlinVersion, environment.agp.version ?: "")}\"",
                        unifiedDiff = generateDiff("hiltVersion = \"$hiltVersion\"", "hiltVersion = \"${getCompatibleHiltForKotlinAgp(kotlinVersion, environment.agp.version ?: "")}\"")
                    )),
                    description = "Update Hilt version to compatible version"
                ),
                riskLevel = RiskLevel.MEDIUM,
                expectedEffect = "Resolves Hilt/Kotlin/AGP version incompatibility",
                verificationProcedure = "Run KAPT task and verify Hilt processor completes without errors",
                rollbackProcedure = "Revert Hilt version in build.gradle.kts",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
            kspVersion != null && kotlinVersion != null -> listOf(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Align KSP version with Kotlin version",
                description = "KSP version $kspVersion (for Kotlin ${kspVersion.substringBefore("-")}) does not match project Kotlin $kotlinVersion",
                findingIds = listOf(finding.id),
                problem = "KSP/Kotlin version mismatch",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.UPDATE_DEPENDENCY_VERSION,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build.gradle.kts (root)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "id(\"com.google.devtools.ksp\") version \"$kspVersion\"",
                        proposedContent = "id(\"com.google.devtools.ksp\") version \"$kotlinVersion-1.0.13\"",
                        unifiedDiff = generateDiff("id(\"com.google.devtools.ksp\") version \"$kspVersion\"", "id(\"com.google.devtools.ksp\") version \"$kotlinVersion-1.0.13\"")
                    )),
                    description = "Update KSP to match Kotlin version exactly"
                ),
                riskLevel = RiskLevel.LOW,
                expectedEffect = "Resolves KSP/Kotlin version mismatch",
                verificationProcedure = "Run KSP task and verify processors execute",
                rollbackProcedure = "Revert KSP version in build.gradle.kts",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
            gradleVersion != null && agpVersion != null -> listOf(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Update Gradle wrapper to be compatible with AGP $agpVersion",
                description = "AGP $agpVersion requires Gradle ${getRequiredGradleForAgp(agpVersion)}+. Current: $gradleVersion",
                findingIds = listOf(finding.id),
                problem = "Gradle $gradleVersion incompatible with AGP $agpVersion",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.UPDATE_DEPENDENCY_VERSION,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "gradle/wrapper/gradle-wrapper.properties",
                        changeType = ChangeType.MODIFY,
                        originalContent = "distributionUrl=.*gradle-$gradleVersion-",
                        proposedContent = "distributionUrl=...gradle-${getRequiredGradleForAgp(agpVersion)}-",
                        unifiedDiff = generateDiff("gradle-$gradleVersion", "gradle-${getRequiredGradleForAgp(agpVersion)}")
                    )),
                    description = "Update Gradle wrapper to ${getRequiredGradleForAgp(agpVersion)}"
                ),
                riskLevel = RiskLevel.MEDIUM,
                expectedEffect = "Resolves Gradle/AGP version incompatibility",
                verificationProcedure = "Run ./gradlew --version and then KAPT task",
                rollbackProcedure = "Revert gradle-wrapper.properties",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
            jdkVersion != null -> listOf(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Use compatible JDK version",
                description = "Current JDK ${environment.jdk.version} may be incompatible with Gradle/Kotlin",
                findingIds = listOf(finding.id),
                problem = "JDK version incompatibility",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.CORRECT_TOOLCHAIN_CONFIGURATION,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build.gradle.kts (root/module)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "// No toolchain configured",
                        proposedContent = "javaToolchain { languageVersion = JavaLanguageVersion.of(${getRequiredJdkForGradle(gradleVersion ?: environment.gradle.wrapperVersion)}) }",
                        unifiedDiff = generateDiff("", "javaToolchain { languageVersion = JavaLanguageVersion.of(${getRequiredJdkForGradle(gradleVersion ?: environment.gradle.wrapperVersion)}) }")
                    )),
                    description = "Configure Java toolchain to use JDK ${getRequiredJdkForGradle(gradleVersion ?: environment.gradle.wrapperVersion)}"
                ),
                riskLevel = RiskLevel.LOW,
                expectedEffect = "Ensures correct JDK is used for compilation",
                verificationProcedure = "Run ./gradlew --version and verify JDK version",
                rollbackProcedure = "Remove javaToolchain block",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
            else -> emptyList()
        }
    }

    private fun generateDuplicateProcessorRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment
    ): List<Recommendation> {
        val artifact = finding.metadata["artifact"]
        val configurations = finding.metadata["configurations"]

        return listOf(Recommendation(
            id = UUID.randomUUID().toString(),
            title = "Remove duplicate annotation processor: $artifact",
            description = "Processor '$artifact' is configured in both $configurations. Keep only one configuration.",
            findingIds = listOf(finding.id),
            problem = "Duplicate processor in KAPT and KSP",
            evidence = finding.evidence,
            proposedFix = ProposedFix(
                type = FixType.REMOVE_DUPLICATE_PROCESSOR,
                targetFiles = listOf(ProposedFileChange(
                    filePath = "build.gradle.kts (module)",
                    changeType = ChangeType.REMOVE,
                    originalContent = "kapt \"$artifact\" // or ksp \"$artifact\"",
                    proposedContent = "// Remove duplicate: keep only one of kapt or ksp for $artifact",
                    unifiedDiff = generateDiff("kapt \"$artifact\"", "// REMOVED: kapt \"$artifact\" (duplicate)")
                )),
                description = "Remove the processor from either kapt or ksp configuration"
            ),
            riskLevel = RiskLevel.LOW,
            expectedEffect = "Eliminates duplicate processing conflicts",
            verificationProcedure = "Run KAPT/KSP tasks and verify no duplicate processor warnings",
            rollbackProcedure = "Re-add the removed processor configuration",
            requiresUserApproval = true,
            applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
        ))
    }

    private fun generateKaptPluginRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment
    ): List<Recommendation> {
        val module = finding.affectedModules.firstOrNull() ?: "unknown"

        return listOf(Recommendation(
            id = UUID.randomUUID().toString(),
            title = "Apply KAPT plugin in module $module",
            description = "Module has kapt dependencies but kotlin-kapt plugin is not applied",
            findingIds = listOf(finding.id),
            problem = "Missing KAPT plugin",
            evidence = finding.evidence,
            proposedFix = ProposedFix(
                type = FixType.CORRECT_PLUGIN_CONFIGURATION,
                targetFiles = listOf(ProposedFileChange(
                    filePath = "$module/build.gradle.kts",
                    changeType = ChangeType.ADD,
                    originalContent = "plugins { /* ... */ }",
                    proposedContent = "plugins { id(\"kotlin-kapt\") /* ... */ }",
                    unifiedDiff = generateDiff("plugins {", "plugins {\n    id(\"kotlin-kapt\")")
                )),
                description = "Add kotlin-kapt plugin to the module"
            ),
            riskLevel = RiskLevel.LOW,
            expectedEffect = "Enables KAPT annotation processing",
            verificationProcedure = "Run ./gradlew kaptGenerateStubs${environment.modules.first { it.name == module }?.androidVariant?.capitalize() ?: "Debug"}",
            rollbackProcedure = "Remove id(\"kotlin-kapt\") from plugins block",
            requiresUserApproval = true,
            applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
        ))
    }

    private fun generateKspPluginRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment
    ): List<Recommendation> {
        return emptyList() // KSP plugin issues handled in version checks
    }

    private fun generateJvmIrRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment,
        failures: List<KaptFailure>
    ): List<Recommendation> {
        val hasErrorModule = failures.any { it is ErrorModuleFailure }
        val isKotlin19Plus = environment.kotlin.version.compareVersion("1.9.0") >= 0

        val recommendations = mutableListOf<Recommendation>()

        // Recommendation 1: Try enabling JVM IR if disabled
        if (!isKotlin19Plus) {
            recommendations.add(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Consider upgrading to Kotlin 1.9+ for improved JVM IR",
                description = "Kotlin 1.9+ has significantly improved JVM IR-based stub generation which may resolve 'Could not load module' errors",
                findingIds = listOf(finding.id),
                problem = "Old Kotlin version with legacy stub generation",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.UPDATE_DEPENDENCY_VERSION,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build.gradle.kts (root)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "kotlin(\"android\") version \"${environment.kotlin.version}\"",
                        proposedContent = "kotlin(\"android\") version \"1.9.22\"",
                        unifiedDiff = generateDiff("kotlin(\"android\") version \"${environment.kotlin.version}\"", "kotlin(\"android\") version \"1.9.22\"")
                    )),
                    description = "Upgrade Kotlin to 1.9.22"
                ),
                riskLevel = RiskLevel.MEDIUM,
                expectedEffect = "Improved JVM IR stub generation may resolve Error module failures",
                verificationProcedure = "Run KAPT task and check for Error module error",
                rollbackProcedure = "Revert Kotlin version",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
        }

        // Recommendation 2: Disable JVM IR as workaround (only for older Kotlin)
        if (isKotlin19Plus && hasErrorModule) {
            recommendations.add(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Try kapt.use.jvm.ir=false workaround",
                description = "Disable JVM IR-based stub generation as a workaround for 'Could not load module <Error module>'",
                findingIds = listOf(finding.id),
                problem = "JVM IR stub generation failure",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.ENABLE_DISABLE_JVM_IR,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "gradle.properties",
                        changeType = ChangeType.ADD,
                        originalContent = "# KAPT JVM IR setting",
                        proposedContent = "kapt.use.jvm.ir=false",
                        unifiedDiff = generateDiff("", "kapt.use.jvm.ir=false")
                    )),
                    description = "Disable JVM IR for KAPT stub generation"
                ),
                riskLevel = RiskLevel.MEDIUM,
                expectedEffect = "Falls back to legacy stub generation which may work around the issue",
                verificationProcedure = "Run KAPT task and verify stubs are generated and no Error module error",
                rollbackProcedure = "Remove kapt.use.jvm.ir=false from gradle.properties",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
        }

        return recommendations
    }

    private fun generateStubGenerationRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment,
        failures: List<KaptFailure>
    ): List<Recommendation> {
        val hasEmptyStubs = failures.any { it is StubGenerationFailure && it.filesGenerated == 0 }
        val hasErrorModule = failures.any { it is ErrorModuleFailure }

        val recommendations = mutableListOf<Recommendation>()

        if (hasEmptyStubs || hasErrorModule) {
            recommendations.add(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Clear generated KAPT outputs and rebuild",
                description = "Stale or corrupted generated stubs can cause empty stub directories and Error module failures",
                findingIds = listOf(finding.id),
                problem = "Empty or corrupted stub directory",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.CLEAR_GENERATED_OUTPUTS,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build/ (generated)",
                        changeType = ChangeType.REMOVE,
                        originalContent = "build/generated/kapt/*, build/generated/ksp/*",
                        proposedContent = "// Clean these directories",
                        unifiedDiff = generateDiff("build/generated/", "// REMOVED: build/generated/ (clean)")
                    )),
                    description = "Delete build/generated/kapt and build/generated/ksp directories, then rebuild"
                ),
                riskLevel = RiskLevel.LOW,
                expectedEffect = "Removes stale generated files that may cause conflicts",
                verificationProcedure = "Run ./gradlew clean kaptGenerateStubs<Variant> and verify stubs are generated",
                rollbackProcedure = "No rollback needed - just re-run build",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))

            recommendations.add(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Increase Gradle daemon heap size",
                description = "Large annotation processing tasks may exceed default daemon heap causing silent failures",
                findingIds = listOf(finding.id),
                problem = "Possible daemon OOM during stub generation",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.CORRECT_TOOLCHAIN_CONFIGURATION,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "gradle.properties",
                        changeType = ChangeType.MODIFY,
                        originalContent = "org.gradle.jvmargs=-Xmx2048m",
                        proposedContent = "org.gradle.jvmargs=-Xmx4096m",
                        unifiedDiff = generateDiff("org.gradle.jvmargs=-Xmx2048m", "org.gradle.jvmargs=-Xmx4096m")
                    )),
                    description = "Increase Gradle daemon max heap to 4GB"
                ),
                riskLevel = RiskLevel.LOW,
                expectedEffect = "Prevents daemon OOM during annotation processing",
                verificationProcedure = "Run KAPT task with --info and monitor daemon memory",
                rollbackProcedure = "Revert org.gradle.jvmargs",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
        }

        return recommendations
    }

    private fun generateProcessorExceptionRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment,
        failures: List<KaptFailure>
    ): List<Recommendation> {
        val processorClass = finding.metadata["processorClass"] ?: "Unknown"
        val exceptionClass = finding.metadata["exceptionClass"] ?: "Unknown"

        return listOf(Recommendation(
            id = UUID.randomUUID().toString(),
            title = "Investigate processor exception: $exceptionClass in $processorClass",
            description = "Annotation processor threw an exception. Check processor version compatibility and configuration.",
            findingIds = listOf(finding.id),
            problem = "Processor exception: $exceptionClass",
            evidence = finding.evidence,
            proposedFix = ProposedFix(
                type = FixType.UPDATE_DEPENDENCY_VERSION,
                targetFiles = listOf(ProposedFileChange(
                    filePath = "build.gradle.kts (module)",
                    changeType = ChangeType.MODIFY,
                    originalContent = "// Processor dependency",
                    proposedContent = "// Update processor to latest compatible version",
                    unifiedDiff = generateDiff("// old version", "// new version")
                )),
                description = "Update the problematic annotation processor to a compatible version"
            ),
            riskLevel = RiskLevel.MEDIUM,
            expectedEffect = "Resolves processor crash",
            verificationProcedure = "Run KAPT task and verify processor completes without exceptions",
            rollbackProcedure = "Revert processor version",
            requiresUserApproval = true,
            applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
        ))
    }

    private fun generateMissingDependencyRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment
    ): List<Recommendation> {
        val missingClass = finding.metadata["missingClass"] ?: "Unknown"
        val missingArtifact = finding.metadata["missingArtifact"] ?: "Unknown"

        return listOf(Recommendation(
            id = UUID.randomUUID().toString(),
            title = "Add missing dependency for $missingClass",
            description = "KAPT cannot find required class $missingClass. Add the missing dependency.",
            findingIds = listOf(finding.id),
            problem = "Missing class: $missingClass",
            evidence = finding.evidence,
            proposedFix = ProposedFix(
                type = FixType.ADD_MISSING_DEPENDENCY,
                targetFiles = listOf(ProposedFileChange(
                    filePath = "build.gradle.kts (module)",
                    changeType = ChangeType.ADD,
                    originalContent = "dependencies {",
                    proposedContent = "dependencies {\n    implementation(\"group:artifact:version\") // for $missingClass",
                    unifiedDiff = generateDiff("dependencies {", "dependencies {\n    implementation(\"group:artifact:version\")")
                )),
                description = "Add the missing dependency that provides $missingClass"
            ),
            riskLevel = RiskLevel.LOW,
            expectedEffect = "Resolves missing class error",
            verificationProcedure = "Run KAPT task and verify no missing class errors",
            rollbackProcedure = "Remove the added dependency",
            requiresUserApproval = true,
            applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
        ))
    }

    private fun generateConfigurationRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment
    ): List<Recommendation> {
        return when {
            finding.id.contains("jvm-target") -> listOf(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Configure Kotlin JVM target",
                description = "Set kotlinOptions.jvmTarget to match your JDK version",
                findingIds = listOf(finding.id),
                problem = "Missing or incorrect JVM target",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.CORRECT_KAPT_OPTIONS,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build.gradle.kts (module)",
                        changeType = ChangeType.ADD,
                        originalContent = "kotlin {",
                        proposedContent = "kotlin {\n    jvmToolchain(17)\n    ",
                        unifiedDiff = generateDiff("kotlin {", "kotlin {\n    jvmToolchain(17)")
                    )),
                    description = "Add JVM target configuration"
                ),
                riskLevel = RiskLevel.LOW,
                expectedEffect = "Ensures correct bytecode version for annotation processors",
                verificationProcedure = "Run compilation and verify no target version warnings",
                rollbackProcedure = "Remove jvmToolchain line",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
            finding.id.contains("jvm-target-exceeds") -> listOf(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Lower JVM target or upgrade JDK",
                description = "JVM target exceeds available JDK version. Either lower target or install newer JDK.",
                findingIds = listOf(finding.id),
                problem = "JVM target > JDK version",
                evidence = finding.evidence,
                proposedFix = ProposedFix(
                    type = FixType.CORRECT_KAPT_OPTIONS,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build.gradle.kts (module)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "jvmTarget = \"21\"",
                        proposedContent = "jvmTarget = \"17\"",
                        unifiedDiff = generateDiff("jvmTarget = \"21\"", "jvmTarget = \"17\"")
                    )),
                    description = "Lower JVM target to match installed JDK"
                ),
                riskLevel = RiskLevel.LOW,
                expectedEffect = "Resolves target version mismatch",
                verificationProcedure = "Run compilation and verify success",
                rollbackProcedure = "Restore original JVM target after JDK upgrade",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
            else -> emptyList()
        }
    }

    private fun generateDaemonRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment
    ): List<Recommendation> {
        return listOf(Recommendation(
            id = UUID.randomUUID().toString(),
            title = "Increase Gradle daemon heap and disable daemon for debugging",
            description = "Compiler daemon crashed or was killed. Increase heap or disable daemon.",
            findingIds = listOf(finding.id),
            problem = "Daemon failure",
            evidence = finding.evidence,
            proposedFix = ProposedFix(
                type = FixType.CORRECT_TOOLCHAIN_CONFIGURATION,
                targetFiles = listOf(
                    ProposedFileChange(
                        filePath = "gradle.properties",
                        changeType = ChangeType.MODIFY,
                        originalContent = "org.gradle.jvmargs=-Xmx2048m",
                        proposedContent = "org.gradle.jvmargs=-Xmx4096m",
                        unifiedDiff = generateDiff("-Xmx2048m", "-Xmx4096m")
                    ),
                    ProposedFileChange(
                        filePath = "gradle.properties",
                        changeType = ChangeType.MODIFY,
                        originalContent = "org.gradle.daemon=true",
                        proposedContent = "org.gradle.daemon=false",
                        unifiedDiff = generateDiff("org.gradle.daemon=true", "org.gradle.daemon=false")
                    )
                ),
                description = "Increase heap to 4GB and disable daemon for debugging"
            ),
            riskLevel = RiskLevel.LOW,
            expectedEffect = "Prevents daemon OOM and enables better error visibility",
            verificationProcedure = "Run ./gradlew --no-daemon kaptGenerateStubs<Variant>",
            rollbackProcedure = "Restore daemon settings",
            requiresUserApproval = true,
            applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
        ))
    }

    private fun generateInteropRecommendations(
        finding: DiagnosticFinding,
        environment: BuildEnvironment
    ): List<Recommendation> {
        return listOf(Recommendation(
            id = UUID.randomUUID().toString(),
            title = "Fix Java/Kotlin interop issue",
            description = "Interop issue detected between Java and Kotlin code. Check for platform types, nullability, and inline classes.",
            findingIds = listOf(finding.id),
            problem = "Java/Kotlin interop failure",
            evidence = finding.evidence,
            proposedFix = ProposedFix(
                type = FixType.CORRECT_KAPT_OPTIONS,
                targetFiles = listOf(ProposedFileChange(
                    filePath = "build.gradle.kts (module)",
                    changeType = ChangeType.ADD,
                    originalContent = "kotlin {",
                    proposedContent = "kotlin {\n    compilerOptions {\n        freeCompilerArgs.addAll(listOf(\"-Xjsr305=strict\"))\n    }\n    ",
                    unifiedDiff = generateDiff("kotlin {", "kotlin {\n    compilerOptions {\n        freeCompilerArgs.addAll(listOf(\"-Xjsr305=strict\"))\n    }")
                )),
                description = "Enable strict JSR-305 nullability checking"
            ),
            riskLevel = RiskLevel.LOW,
            expectedEffect = "Improves Java/Kotlin interop during annotation processing",
            verificationProcedure = "Run KAPT task and verify no interop errors",
            rollbackProcedure = "Remove compilerOptions block",
            requiresUserApproval = true,
            applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
        ))
    }

    private fun generateGlobalRecommendations(
        findings: List<DiagnosticFinding>,
        environment: BuildEnvironment,
        failures: List<KaptFailure>
    ): List<Recommendation> {
        val recommendations = mutableListOf<Recommendation>()

        // If ErrorModuleFailure present, add specific recommendations
        val hasErrorModule = failures.any { it is ErrorModuleFailure }
        val hasEmptyStubs = findings.any { it.category == FindingCategory.STUB_GENERATION_ISSUE }

        if (hasErrorModule && hasEmptyStubs) {
            recommendations.add(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Comprehensive fix for 'Could not load module <Error module>' with empty stubs",
                description = "This pattern typically indicates JVM IR stub generation failure. Try the following in order: 1) Clean and rebuild, 2) Upgrade Kotlin to 1.9.22+, 3) Try kapt.use.jvm.ir=false, 4) Check for conflicting processors",
                findingIds = findings.map { it.id },
                problem = "Error module + empty stubs = JVM IR stub generation failure",
                evidence = findings.flatMap { it.evidence },
                proposedFix = ProposedFix(
                    type = FixType.OTHER,
                    targetFiles = listOf(
                        ProposedFileChange(
                            filePath = "gradle.properties",
                            changeType = ChangeType.ADD,
                            originalContent = "",
                            proposedContent = "kapt.use.jvm.ir=false",
                            unifiedDiff = generateDiff("", "kapt.use.jvm.ir=false")
                        ),
                        ProposedFileChange(
                            filePath = "build.gradle.kts (root)",
                            changeType = ChangeType.MODIFY,
                            originalContent = "kotlin(\"android\") version \"${environment.kotlin.version}\"",
                            proposedContent = "kotlin(\"android\") version \"1.9.22\"",
                            unifiedDiff = generateDiff("\"${environment.kotlin.version}\"", "\"1.9.22\"")
                        )
                    ),
                    description = "Try JVM IR workaround and Kotlin upgrade"
                ),
                riskLevel = RiskLevel.MEDIUM,
                expectedEffect = "Resolves the most common cause of Error module with empty stubs",
                verificationProcedure = "1. ./gradlew clean\n2. ./gradlew kaptGenerateStubs<Variant>\n3. Check build/generated/kapt/ for stubs\n4. Verify no 'Could not load module' error",
                rollbackProcedure = "Revert both changes",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
        }

        // Migration to KSP recommendation
        val hasKapt = environment.modules.any { it.hasKapt }
        val hasRoom = findings.any { it.metadata.containsKey("roomVersion") }
        val hasHilt = findings.any { it.metadata.containsKey("hiltVersion") }

        if (hasKapt && (hasRoom || hasHilt) && environment.kotlin.version.compareVersion("1.8.0") >= 0) {
            recommendations.add(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Consider migrating Room/Hilt from KAPT to KSP",
                description = "KSP is faster and more stable than KAPT. Room 2.4+ and Hilt 2.42+ support KSP.",
                findingIds = findings.map { it.id },
                problem = "KAPT is deprecated for Room/Hilt; KSP is recommended",
                evidence = findings.flatMap { it.evidence },
                proposedFix = ProposedFix(
                    type = FixType.MIGRATE_TO_KSP,
                    targetFiles = listOf(
                        ProposedFileChange(
                            filePath = "build.gradle.kts (root)",
                            changeType = ChangeType.ADD,
                            originalContent = "plugins {",
                            proposedContent = "plugins {\n    id(\"com.google.devtools.ksp\") version \"${environment.kotlin.version}-1.0.13\" apply false\n    ",
                            unifiedDiff = generateDiff("plugins {", "plugins {\n    id(\"com.google.devtools.ksp\") version \"${environment.kotlin.version}-1.0.13\" apply false")
                        ),
                        ProposedFileChange(
                            filePath = "build.gradle.kts (module)",
                            changeType = ChangeType.MODIFY,
                            originalContent = "kapt \"androidx.room:room-compiler:\"",
                            proposedContent = "ksp \"androidx.room:room-compiler:\"",
                            unifiedDiff = generateDiff("kapt \"androidx.room:room-compiler:\"", "ksp \"androidx.room:room-compiler:\"")
                        )
                    ),
                    description = "Add KSP plugin and migrate Room/Hilt processors"
                ),
                riskLevel = RiskLevel.MEDIUM,
                expectedEffect = "Faster, more reliable annotation processing with KSP",
                verificationProcedure = "1. Add KSP plugin\n2. Replace kapt with ksp for Room/Hilt\n3. Run ./gradlew kspGenerateStubs<Variant>\n4. Verify generated sources",
                rollbackProcedure = "Revert to kapt and remove KSP plugin",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
        }

        return recommendations
    }

    // Version compatibility helpers
    private fun getRequiredKotlinForAgp(agpVersion: String): String {
        return when {
            agpVersion.compareVersion("8.0") >= 0 -> "1.8.20"
            agpVersion.compareVersion("7.4") >= 0 -> "1.7.0"
            else -> "1.6.0"
        }
    }

    private fun getRequiredGradleForAgp(agpVersion: String): String {
        return when {
            agpVersion.compareVersion("8.0") >= 0 -> "8.0"
            agpVersion.compareVersion("7.4") >= 0 -> "7.5"
            else -> "7.0"
        }
    }

    private fun getRequiredKotlinForRoom(roomVersion: String): String {
        return when {
            roomVersion.compareVersion("2.6") >= 0 -> "1.8.0"
            roomVersion.compareVersion("2.5") >= 0 -> "1.7.0"
            else -> "1.6.0"
        }
    }

    private fun getCompatibleRoomForKotlin(kotlinVersion: String): String {
        return when {
            kotlinVersion.compareVersion("1.9") >= 0 -> "2.6.1"
            kotlinVersion.compareVersion("1.8") >= 0 -> "2.5.2"
            kotlinVersion.compareVersion("1.7") >= 0 -> "2.4.3"
            else -> "2.3.0"
        }
    }

    private fun getRequiredKotlinForHilt(hiltVersion: String): String {
        return when {
            hiltVersion.compareVersion("2.50") >= 0 -> "1.8.0"
            hiltVersion.compareVersion("2.48") >= 0 -> "1.7.0"
            else -> "1.6.0"
        }
    }

    private fun getRequiredAgpForHilt(hiltVersion: String): String {
        return when {
            hiltVersion.compareVersion("2.50") >= 0 -> "8.0"
            hiltVersion.compareVersion("2.48") >= 0 -> "7.3"
            else -> "7.0"
        }
    }

    private fun getCompatibleHiltForKotlinAgp(kotlinVersion: String, agpVersion: String): String {
        if (kotlinVersion.compareVersion("1.8") >= 0 && agpVersion.compareVersion("8.0") >= 0) return "2.50"
        if (kotlinVersion.compareVersion("1.7") >= 0 && agpVersion.compareVersion("7.3") >= 0) return "2.48"
        return "2.45"
    }

    private fun getRequiredJdkForGradle(gradleVersion: String): Int {
        return if (gradleVersion.compareVersion("8.0") >= 0) 17 else 11
    }

    private fun generateDiff(original: String, proposed: String): String {
        return """--- original
+++ proposed
@@ -1 +1 @@
-$original
+$proposed""".trimIndent()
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