package com.kaptrescue.detectors

import com.kaptrescue.core.model.AnnotationProcessor
import com.kaptrescue.core.model.BuildEnvironment
import com.kaptrescue.core.model.DiagnosticFinding
import com.kaptrescue.core.model.FindingCategory
import com.kaptrescue.core.model.KaptFailure
import com.kaptrescue.core.model.ModuleInfo
import com.kaptrescue.core.engine.DetectionContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class AnnotationProcessorDetectorTest {

    private lateinit var detector: AnnotationProcessorDetector
    private lateinit var tempDir: Path

    @BeforeEach
    fun setup(@TempDir tempDir: Path) {
        this.tempDir = tempDir
        detector = AnnotationProcessorDetector()
        createTestProjectStructure()
    }

    private fun createTestProjectStructure() {
        // Create settings.gradle.kts
        Files.writeString(tempDir.resolve("settings.gradle.kts"), """
            rootProject.name = "TestProject"
            include(":app")
        """.trimIndent())

        // Create app module
        val appDir = tempDir.resolve("app")
        Files.createDirectories(appDir)

        Files.writeString(appDir.resolve("build.gradle.kts"), """
            plugins {
                id("com.android.application") version "8.2.0"
                id("org.jetbrains.kotlin.android") version "1.9.20"
                id("kotlin-kapt")
            }

            android {
                namespace = "com.example.test"
                compileSdk = 34
                defaultConfig {
                    applicationId = "com.example.test"
                    minSdk = 24
                    targetSdk = 34
                }
                kotlinOptions {
                    jvmTarget = "17"
                }
            }

            dependencies {
                implementation("androidx.room:room-runtime:2.6.1")
                kapt("androidx.room:room-compiler:2.6.1")
                implementation("com.google.dagger:hilt-android:2.48")
                kapt("com.google.dagger:hilt-compiler:2.48")
                implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
            }
        """.trimIndent())
    }

    @Test
    fun testDetectorIsApplicableWithKapt() {
        val environment = createTestEnvironment(hasKapt = true, hasKsp = false)
        val failures = emptyList<KaptFailure>()

        val applicable = detector.isApplicable(environment, failures)
        assert(applicable) { "Detector should be applicable when KAPT is used" }
    }

    @Test
    fun testDetectorIsApplicableWithKsp() {
        val environment = createTestEnvironment(hasKapt = false, hasKsp = true)
        val failures = emptyList<KaptFailure>()

        val applicable = detector.isApplicable(environment, failures)
        assert(applicable) { "Detector should be applicable when KSP is used" }
    }

    @Test
    fun testDetectorNotApplicableWithoutProcessors() {
        val environment = createTestEnvironment(hasKapt = false, hasKsp = false)
        val failures = emptyList<KaptFailure>()

        val applicable = detector.isApplicable(environment, failures)
        assert(!applicable) { "Detector should not be applicable when no processors" }
    }

    @Test
    fun testDetectProcessors() {
        val environment = createTestEnvironment(hasKapt = true, hasKsp = false)
        val failures = emptyList<KaptFailure>()
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        // Should find Room and Hilt processors
        println("Findings: ${findings.size}")
        for (finding in findings) {
            println("  - ${finding.title} (${finding.category})")
        }
    }

    @Test
    fun testDetectDuplicateProcessors() {
        // Create environment with duplicate processors
        val appDir = tempDir.resolve("app")
        Files.writeString(appDir.resolve("build.gradle.kts"), """
            plugins {
                id("com.android.application") version "8.2.0"
                id("org.jetbrains.kotlin.android") version "1.9.20"
                id("kotlin-kapt")
                id("com.google.devtools.ksp") version "1.9.20-1.0.13"
            }

            android {
                namespace = "com.example.test"
                compileSdk = 34
                defaultConfig {
                    applicationId = "com.example.test"
                    minSdk = 24
                    targetSdk = 34
                }
                kotlinOptions {
                    jvmTarget = "17"
                }
            }

            dependencies {
                implementation("androidx.room:room-runtime:2.6.1")
                kapt("androidx.room:room-compiler:2.6.1")
                ksp("androidx.room:room-compiler:2.6.1")
            }
        """.trimIndent())

        val environment = createTestEnvironment(hasKapt = true, hasKsp = true)
        val failures = emptyList<KaptFailure>()
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        val duplicateFinding = findings.find { it.category == FindingCategory.DUPLICATE_PROCESSOR }
        assert(duplicateFinding != null) { "Should detect duplicate Room processor in KAPT and KSP" }
    }

    private fun createTestEnvironment(hasKapt: Boolean, hasKsp: Boolean): BuildEnvironment {
        val module = ModuleInfo(
            name = "app",
            path = tempDir.resolve("app"),
            buildFile = tempDir.resolve("app/build.gradle.kts"),
            isAndroid = true,
            isKotlin = true,
            hasKapt = hasKapt,
            hasKsp = hasKsp,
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
                version = "8.2.0",
                pluginId = "com.android.application",
                appliedInModules = listOf("app")
            ),
            kotlin = com.kaptrescue.core.model.KotlinInfo(
                version = "1.9.20",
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

    private fun createDetectionContext(): DetectionContext {
        return DetectionContext(
            projectRoot = tempDir,
            moduleName = "app",
            variant = "debug",
            logPaths = emptyList(),
            stubPaths = emptyList(),
            buildFiles = mapOf("app" to tempDir.resolve("app/build.gradle.kts")),
            additionalData = emptyMap()
        )
    }
}