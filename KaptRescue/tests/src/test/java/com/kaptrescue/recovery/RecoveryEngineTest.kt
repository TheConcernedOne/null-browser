package com.kaptrescue.recovery

import com.kaptrescue.core.model.BuildEnvironment
import com.kaptrescue.core.model.DiagnosticFinding
import com.kaptrescue.core.model.FindingCategory
import com.kaptrescue.core.model.KaptFailure
import com.kaptrescue.core.model.ModuleInfo
import com.kaptrescue.core.model.Recommendation
import com.kaptrescue.core.model.Severity
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

class RecoveryEngineTest {

    private lateinit var recoveryEngine: RecoveryEngine
    private lateinit var tempDir: Path

    @BeforeEach
    fun setup(@TempDir tempDir: Path) {
        this.tempDir = tempDir
        recoveryEngine = RecoveryEngine()
    }

    @Test
    fun testGenerateVersionFixForKotlinAgp() {
        val finding = DiagnosticFinding(
            id = "kotlin-agp-incompatible-1.7.0-8.2.0",
            title = "Kotlin 1.7.0 is incompatible with AGP 8.2.0",
            description = "AGP 8.2.0 requires Kotlin 1.8.20+",
            category = FindingCategory.VERSION_INCOMPATIBILITY,
            severity = Severity.CRITICAL,
            confidence = 0.95,
            evidence = emptyList(),
            affectedModules = listOf("app"),
            relatedFailures = emptyList(),
            metadata = mapOf("kotlinVersion" to "1.7.0", "agpVersion" to "8.2.0")
        )

        val environment = createTestEnvironment(kotlinVersion = "1.7.0", agpVersion = "8.2.0")
        val failures = emptyList<KaptFailure>()

        val recommendations = recoveryEngine.generateRecommendations(listOf(finding), environment, failures)

        val versionFix = recommendations.find { it.proposedFix.type == com.kaptrescue.core.model.FixType.UPDATE_DEPENDENCY_VERSION
            && it.proposedFix.targetFiles.any { it.filePath.contains("build.gradle.kts") } }
        assert(versionFix != null) { "Should generate Kotlin version update recommendation" }
        versionFix?.let {
            assert(it.riskLevel == com.kaptrescue.core.model.RiskLevel.MEDIUM) { "Should be MEDIUM risk" }
            assert(it.requiresUserApproval == true) { "Should require user approval" }
        }
    }

    @Test
    fun testGenerateJvmIrWorkaround() {
        val finding = DiagnosticFinding(
            id = "kapt-jvm-ir-disabled",
            title = "kapt.use.jvm.ir=false is set",
            description = "JVM IR workaround is enabled",
            category = FindingCategory.JVM_IR_ISSUE,
            severity = Severity.MEDIUM,
            confidence = 0.7,
            evidence = emptyList(),
            affectedModules = listOf("app"),
            relatedFailures = listOf("error-module-1"),
            metadata = emptyMap()
        )

        val environment = createTestEnvironment()
        val failures = listOf(
            com.kaptrescue.core.model.ErrorModuleFailure(
                id = "error-module-1",
                message = "Could not load module <Error module>",
                stackTrace = null,
                taskName = "kaptGenerateStubsDebug",
                module = "app",
                variant = "debug",
                timestamp = Instant.now().toEpochMilli(),
                evidence = emptyList(),
                errorModuleName = null,
                occurredDuringStubGeneration = true,
                stubDirectoryEmpty = true
            )
        )

        val recommendations = recoveryEngine.generateRecommendations(listOf(finding), environment, failures)

        val jvmIrRec = recommendations.find { it.id.contains("jvm-ir") || it.proposedFix.type == com.kaptrescue.core.model.FixType.ENABLE_DISABLE_JVM_IR }
        assert(jvmIrRec != null) { "Should generate JVM IR workaround recommendation" }
        jvmIrRec?.let {
            assert(it.proposedFix.targetFiles.any { it.proposedContent?.contains("kapt.use.jvm.ir=false") == true }) { "Should propose kapt.use.jvm.ir=false" }
        }
    }

    @Test
    fun testGenerateKspMigrationRecommendation() {
        val finding = DiagnosticFinding(
            id = "room-kotlin-version-mismatch",
            title = "Room version mismatch",
            description = "Room version mismatch with Kotlin",
            category = FindingCategory.VERSION_INCOMPATIBILITY,
            severity = Severity.HIGH,
            confidence = 0.9,
            evidence = emptyList(),
            affectedModules = listOf("app"),
            relatedFailures = emptyList(),
            metadata = mapOf("roomVersion" to "2.6.1", "kotlinVersion" to "1.9.20")
        )

        val environment = createTestEnvironment(kotlinVersion = "1.9.20")
        val failures = emptyList<KaptFailure>()

        val recommendations = recoveryEngine.generateRecommendations(listOf(finding), environment, failures)

        val migrationRec = recommendations.find { it.proposedFix.type == com.kaptrescue.core.model.FixType.MIGRATE_TO_KSP }
        assert(migrationRec != null) { "Should generate KSP migration recommendation for Room" }
        migrationRec?.let {
            assert(it.riskLevel == com.kaptrescue.core.model.RiskLevel.MEDIUM) { "Should be MEDIUM risk" }
        }
    }

    @Test
    fun testGenerateClearOutputsRecommendation() {
        val finding = DiagnosticFinding(
            id = "stub-generation-issue",
            title = "Empty stub directory",
            description = "No stubs generated",
            category = FindingCategory.STUB_GENERATION_ISSUE,
            severity = Severity.HIGH,
            confidence = 0.95,
            evidence = emptyList(),
            affectedModules = listOf("app"),
            relatedFailures = listOf("error-module-1"),
            metadata = emptyMap()
        )

        val environment = createTestEnvironment()
        val failures = listOf(
            com.kaptrescue.core.model.ErrorModuleFailure(
                id = "error-module-1",
                message = "Could not load module <Error module>",
                stackTrace = null,
                taskName = "kaptGenerateStubsDebug",
                module = "app",
                variant = "debug",
                timestamp = Instant.now().toEpochMilli(),
                evidence = emptyList(),
                errorModuleName = null,
                occurredDuringStubGeneration = true,
                stubDirectoryEmpty = true
            )
        )

        val recommendations = recoveryEngine.generateRecommendations(listOf(finding), environment, failures)

        val clearRec = recommendations.find { it.proposedFix.type == com.kaptrescue.core.model.FixType.CLEAR_GENERATED_OUTPUTS }
        assert(clearRec != null) { "Should generate clear outputs recommendation" }
        clearRec?.let {
            assert(it.riskLevel == com.kaptrescue.core.model.RiskLevel.LOW) { "Should be LOW risk" }
        }
    }

    private fun createTestEnvironment(
        kotlinVersion: String = "1.9.20",
        agpVersion: String = "8.2.0"
    ): BuildEnvironment {
        val module = ModuleInfo(
            name = "app",
            path = tempDir.resolve("app"),
            buildFile = tempDir.resolve("app/build.gradle.kts"),
            isAndroid = true,
            isKotlin = true,
            hasKapt = true,
            hasKsp = false,
            androidVariant = "debug"
        )

        return BuildEnvironment(
            jdk = com.kaptrescue.core.model.JdkInfo(
                version = "17.0.9",
                vendor = "Eclipse Adoptium",
                home = null,
                isToolchain = false
            ),
            gradle = com.kaptrescue.core.model.GradleInfo(
                wrapperVersion = "8.5",
                gradleHome = null,
                isWrapperUsed = true
            ),
            agp = com.kaptrescue.core.model.AgpInfo(
                version = agpVersion,
                pluginId = "com.android.application",
                appliedInModules = listOf("app")
            ),
            kotlin = com.kaptrescue.core.model.KotlinInfo(
                version = kotlinVersion,
                pluginId = "org.jetbrains.kotlin.android",
                appliedInModules = listOf("app"),
                jvmTarget = "17",
                languageVersion = "1.9",
                apiVersion = "1.9"
            ),
            os = com.kaptrescue.core.model.OsInfo(
                name = "Windows 11",
                arch = "amd64",
                version = "10.0"
            ),
            gradleDaemon = com.kaptrescue.core.model.GradleDaemonInfo(
                enabled = true,
                maxHeapSize = "2048m",
                jvmArgs = listOf("-Xmx2048m")
            ),
            projectRoot = tempDir,
            modules = listOf(module),
            kotlinJvmTarget = "17",
            javaToolchain = null
        )
    }
}