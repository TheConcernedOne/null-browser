package com.kaptrescue.detectors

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
import java.util.UUID

class BuildEnvironmentDetectorTest {

    private lateinit var detector: BuildEnvironmentDetector
    private lateinit var tempDir: Path

    @BeforeEach
    fun setup(@TempDir tempDir: Path) {
        this.tempDir = tempDir
        detector = BuildEnvironmentDetector()
        createTestProjectStructure()
    }

    private fun createTestProjectStructure() {
        // Create settings.gradle.kts
        Files.writeString(tempDir.resolve("settings.gradle.kts"), """
            pluginManagement {
                repositories {
                    gradlePluginPortal()
                    google()
                    mavenCentral()
                }
            }
            dependencyResolutionManagement {
                repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                repositories {
                    google()
                    mavenCentral()
                }
            }
            rootProject.name = "TestProject"
            include(":app")
        """.trimIndent())

        // Create gradle/wrapper/gradle-wrapper.properties
        val wrapperDir = tempDir.resolve("gradle/wrapper")
        Files.createDirectories(wrapperDir)
        Files.writeString(wrapperDir.resolve("gradle-wrapper.properties"), """
            distributionBase=GRADLE_USER_HOME
            distributionPath=wrapper/dists
            distributionUrl=https\://services.gradle.org/distributions/gradle-8.5-bin.zip
            zipStoreBase=GRADLE_USER_HOME
            zipStorePath=wrapper/dists
        """.trimIndent())

        // Create gradle.properties
        Files.writeString(tempDir.resolve("gradle.properties"), """
            org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
            org.gradle.daemon=true
            org.gradle.parallel=true
            android.nonTransitiveRClass=true
        """.trimIndent())

        // Create app module
        val appDir = tempDir.resolve("app")
        Files.createDirectories(appDir)

        Files.writeString(appDir.resolve("build.gradle.kts"), """
            plugins {
                id("com.android.application") version "8.2.0" apply false
                id("org.jetbrains.kotlin.android") version "1.9.20" apply false
                id("kotlin-kapt")
            }

            android {
                namespace = "com.example.test"
                compileSdk = 34

                defaultConfig {
                    applicationId = "com.example.test"
                    minSdk = 24
                    targetSdk = 34
                    versionCode = 1
                    versionName = "1.0"
                }

                buildTypes {
                    release {
                        isMinifyEnabled = false
                    }
                }
                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
                kotlinOptions {
                    jvmTarget = "17"
                }
            }

            dependencies {
                implementation("androidx.core:core-ktx:1.12.0")
                implementation("androidx.appcompat:appcompat:1.6.1")
                implementation("com.google.android.material:material:1.11.0")
                implementation("androidx.activity:activity-compose:1.8.2")
                implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
                implementation("androidx.room:room-runtime:2.6.1")
                kapt("androidx.room:room-compiler:2.6.1")
                implementation("com.google.dagger:hilt-android:2.48")
                kapt("com.google.dagger:hilt-compiler:2.48")
            }
        """.trimIndent())
    }

    @Test
    fun testDetectorIsApplicable() {
        val environment = createTestEnvironment()
        val failures = emptyList<KaptFailure>()

        val applicable = detector.isApplicable(environment, failures)
        assert(applicable) { "Detector should always be applicable" }
    }

    @Test
    fun testDetectVersionIncompatibility() {
        val environment = createTestEnvironment()
        val failures = emptyList<KaptFailure>()
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        // Should find Kotlin/AGP compatibility issue (Kotlin 1.9.20 with AGP 8.2.0 is compatible)
        // Should find Gradle/AGP compatibility (Gradle 8.5 with AGP 8.2.0 is compatible)
        // Should find JVM target configured correctly
        println("Findings: ${findings.size}")
        for (finding in findings) {
            println("  - ${finding.title} (${finding.severity})")
        }
    }

    @Test
    fun testDetectIncompatibleKotlinAgp() {
        // Create environment with incompatible versions
        val environment = createTestEnvironment(
            kotlinVersion = "1.7.0",
            agpVersion = "8.2.0"
        )
        val failures = emptyList<KaptFailure>()
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        val incompatibleFinding = findings.find { it.id.contains("kotlin-agp-incompatible") }
        assert(incompatibleFinding != null) { "Should detect Kotlin/AGP incompatibility" }
        assert(incompatibleFinding!!.severity == com.kaptrescue.core.model.Severity.CRITICAL) { "Should be CRITICAL severity" }
    }

    @Test
    fun testDetectIncompatibleGradleAgp() {
        val environment = createTestEnvironment(
            gradleVersion = "7.0",
            agpVersion = "8.2.0"
        )
        val failures = emptyList<KaptFailure>()
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        val incompatibleFinding = findings.find { it.id.contains("gradle-agp-incompatible") }
        assert(incompatibleFinding != null) { "Should detect Gradle/AGP incompatibility" }
    }

    @Test
    fun testDetectMissingJvmTarget() {
        val environment = createTestEnvironment(jvmTarget = null)
        val failures = emptyList<KaptFailure>()
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        val missingTargetFinding = findings.find { it.id == "missing-jvm-target" }
        assert(missingTargetFinding != null) { "Should detect missing JVM target" }
    }

    private fun createTestEnvironment(
        kotlinVersion: String = "1.9.20",
        agpVersion: String = "8.2.0",
        gradleVersion: String = "8.5",
        jdkVersion: String = "17.0.9",
        jvmTarget: String? = "17"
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
                version = jdkVersion,
                vendor = "Eclipse Adoptium",
                home = null,
                isToolchain = false
            ),
            gradle = com.kaptrescue.core.model.GradleInfo(
                wrapperVersion = gradleVersion,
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
                jvmTarget = jvmTarget,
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
            kotlinJvmTarget = jvmTarget,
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