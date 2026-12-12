package com.kaptrescue.detectors

import com.kaptrescue.core.model.*
import com.kaptrescue.core.engine.DetectionContext
import com.kaptrescue.logs.KaptLogAnalyzer
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID

class ErrorModuleDetectorTest {

    private lateinit var detector: BuildEnvironmentDetector
    private lateinit var tempDir: Path
    private lateinit var logAnalyzer: KaptLogAnalyzer

    @BeforeEach
    fun setup(@TempDir tempDir: Path) {
        this.tempDir = tempDir
        detector = BuildEnvironmentDetector()
        logAnalyzer = KaptLogAnalyzer()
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
                repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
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
                    versionCode = 1
                    versionName = "1.0"
                }
                buildTypes {
                    release { isMinifyEnabled = false }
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
                implementation("androidx.room:room-runtime:2.6.1")
                kapt("androidx.room:room-compiler:2.6.1")
                implementation("com.google.dagger:hilt-android:2.48")
                kapt("com.google.dagger:hilt-compiler:2.48")
            }
        """.trimIndent())
    }

    private fun createEnvironment(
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
            jdk = JdkInfo(version = "17.0.9", vendor = "Eclipse Adoptium", home = null, isToolchain = false),
            gradle = GradleInfo(wrapperVersion = "8.5", gradleHome = null, isWrapperUsed = true),
            agp = AgpInfo(version = agpVersion, pluginId = "com.android.application", appliedInModules = listOf("app")),
            kotlin = KotlinInfo(version = kotlinVersion, pluginId = "org.jetbrains.kotlin.android", appliedInModules = listOf("app"), jvmTarget = "17", languageVersion = "1.9", apiVersion = "1.9"),
            os = OsInfo(name = "Windows 11", arch = "amd64", version = "10.0"),
            gradleDaemon = GradleDaemonInfo(enabled = true, maxHeapSize = "2048m", jvmArgs = listOf("-Xmx2048m")),
            projectRoot = tempDir,
            modules = listOf(module),
            kotlinJvmTarget = "17",
            javaToolchain = null
        )
    }

    private fun createDetectionContext(): DetectionContext {
        val logFile = tempDir.resolve("kapt-error.log")
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: Could not load module <Error module>
            at org.jetbrains.kotlin.kapt3.base.ProcessorWrapper.process(ProcessorWrapper.kt:42)
            at jdk.compiler/com.sun.tools.javac.processing.JavacProcessingEnvironment.callProcessor(JavacProcessingEnvironment.java:980)
        """.trimIndent()
        Files.writeString(logFile, logContent)

        return DetectionContext(
            projectRoot = tempDir,
            moduleName = "app",
            variant = "debug",
            logPaths = listOf(logFile),
            stubPaths = emptyList(),
            buildFiles = mapOf("app" to tempDir.resolve("app/build.gradle.kts")),
            additionalData = emptyMap()
        )
    }

    @Test
    fun testDetectErrorModuleJvmIrHypothesis() {
        val environment = createEnvironment(kotlinVersion = "1.9.20", agpVersion = "8.2.0")
        val logFile = tempDir.resolve("kapt-error.log")
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: Could not load module <Error module>
            at org.jetbrains.kotlin.kapt3.base.ProcessorWrapper.process(ProcessorWrapper.kt:42)
        """.trimIndent()
        Files.writeString(logFile, logContent)

        val failures = logAnalyzer.analyzeLogs(listOf(logFile))
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        val jvmIrFinding = findings.find { it.id.startsWith("error-module-jvm-ir-hypothesis") }
        assert(jvmIrFinding != null) { "Should detect JVM IR hypothesis for Error module" }
        jvmIrFinding?.let {
            assert(it.category == FindingCategory.JVM_IR_ISSUE) { "Should be JVM_IR_ISSUE category" }
            assert(it.severity == Severity.HIGH) { "Should be HIGH severity" }
            assert(it.confidence >= 0.7) { "Should have reasonable confidence" }
            assert(it.metadata["kotlinVersion"] == "1.9.20") { "Should have Kotlin version in metadata" }
            assert(it.metadata["jvmIrEnabled"] == "true") { "Should indicate JVM IR is enabled" }
        }
    }

    @Test
    fun testDetectErrorModuleProcessorCompatibility() {
        val environment = createEnvironment()
        val logFile = tempDir.resolve("kapt-error.log")
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: Could not load module <Error module>
            at org.jetbrains.kotlin.kapt3.base.ProcessorWrapper.process(ProcessorWrapper.kt:42)
        """.trimIndent()
        Files.writeString(logFile, logContent)

        val failures = logAnalyzer.analyzeLogs(listOf(logFile))
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        val processorFinding = findings.find { it.id.startsWith("error-module-processor-compatibility") }
        assert(processorFinding != null) { "Should detect processor compatibility issue" }
        processorFinding?.let {
            assert(it.category == FindingCategory.PROCESSOR_EXCEPTION) { "Should be PROCESSOR_EXCEPTION category" }
            assert(it.metadata["processors"]?.contains("Room") == true) { "Should detect Room processor" }
            assert(it.metadata["processors"]?.contains("Hilt") == true) { "Should detect Hilt processor" }
        }
    }

    @Test
    fun testDetectErrorModuleWorkaroundAvailable() {
        val environment = createEnvironment()
        val logFile = tempDir.resolve("kapt-error.log")
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: Could not load module <Error module>
            at org.jetbrains.kotlin.kapt3.base.ProcessorWrapper.process(ProcessorWrapper.kt:42)
        """.trimIndent()
        Files.writeString(logFile, logContent)

        val failures = logAnalyzer.analyzeLogs(listOf(logFile))
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        val workaroundFinding = findings.find { it.id == "error-module-workaround-available" }
        assert(workaroundFinding != null) { "Should detect workaround availability" }
        workaroundFinding?.let {
            assert(it.category == FindingCategory.JVM_IR_ISSUE) { "Should be JVM_IR_ISSUE category" }
            assert(it.severity == Severity.MEDIUM) { "Should be MEDIUM severity" }
            assert(it.metadata["workaround"] == "kapt.use.jvm.ir=false") { "Should suggest the workaround" }
        }
    }

    @Test
    fun testNoErrorModuleFindingWhenNoFailure() {
        val environment = createEnvironment()
        val failures = emptyList<KaptFailure>()
        val context = createDetectionContext()

        val findings = detector.detect(environment, failures, context)

        val errorModuleFindings = findings.filter { it.id.startsWith("error-module") }
        assert(errorModuleFindings.isEmpty()) { "Should not report error module findings without failures" }
    }
}