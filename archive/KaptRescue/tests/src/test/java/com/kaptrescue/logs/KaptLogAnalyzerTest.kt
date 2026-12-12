package com.kaptrescue.logs

import com.kaptrescue.core.model.Evidence
import com.kaptrescue.core.model.EvidenceType
import com.kaptrescue.core.model.KaptFailure
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class KaptLogAnalyzerTest {

    private val analyzer = KaptLogAnalyzer()

    @Test
    fun testAnalyzeErrorModuleFailure(@TempDir tempDir: Path) {
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: Could not load module <Error module>
            at org.jetbrains.kotlin.kapt3.base.ProcessorWrapper.process(ProcessorWrapper.kt:42)
            at jdk.compiler/com.sun.tools.javac.processing.JavacProcessingEnvironment.callProcessor(JavacProcessingEnvironment.java:980)
            at jdk.compiler/com.sun.tools.javac.processing.JavacProcessingEnvironment.discoverAndRunProcessors(JavacProcessingEnvironment.java:890)
            at jdk.compiler/com.sun.tools.javac.processing.JavacProcessingEnvironment.doProcessing(JavacProcessingEnvironment.java:1155)
            at jdk.compiler/com.sun.tools.javac.main.JavaCompiler.processAnnotations(JavaCompiler.java:1258)
        """.trimIndent()

        val logFile = tempDir.resolve("kapt-error.log")
        Files.writeString(logFile, logContent)

        val failures = analyzer.analyzeLogs(listOf(logFile))

        assert(failures.size == 1) { "Should detect one ErrorModuleFailure" }
        val failure = failures[0]
        assert(failure is com.kaptrescue.core.model.ErrorModuleFailure) { "Should be ErrorModuleFailure" }
        assert(failure.message.contains("Could not load module <Error module>")) { "Should contain error message" }
        assert(failure.taskName == "kaptGenerateStubs") { "Should detect task name" }
    }

    @Test
    fun testAnalyzeStubGenerationFailure(@TempDir tempDir: Path) {
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: Stub generation failed for module 'app'
            at org.jetbrains.kotlin.kapt3.base.ProcessorWrapper.process(ProcessorWrapper.kt:42)
            Caused by: java.lang.IllegalStateException: Could not generate stubs
        """.trimIndent()

        val logFile = tempDir.resolve("stub-gen-error.log")
        Files.writeString(logFile, logContent)

        val failures = analyzer.analyzeLogs(listOf(logFile))

        val stubFailure = failures.find { it is com.kaptrescue.core.model.StubGenerationFailure }
        assert(stubFailure != null) { "Should detect StubGenerationFailure" }
    }

    @Test
    fun testAnalyzeProcessorException(@TempDir tempDir: Path) {
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: Exception in Room processor
            at androidx.room.RoomProcessor.process(RoomProcessor.java:123)
            Caused by: java.lang.NullPointerException: Cannot invoke method on null
        """.trimIndent()

        val logFile = tempDir.resolve("processor-exception.log")
        Files.writeString(logFile, logContent)

        val failures = analyzer.analyzeLogs(listOf(logFile))

        val procFailure = failures.find { it is com.kaptrescue.core.model.ProcessorExceptionFailure }
        assert(procFailure != null) { "Should detect ProcessorExceptionFailure" }
        val typedFailure = procFailure as com.kaptrescue.core.model.ProcessorExceptionFailure
        assert(typedFailure.processorClassName?.contains("RoomProcessor") == true) { "Should identify Room processor" }
        assert(typedFailure.exceptionClassName?.contains("NullPointerException") == true) { "Should identify exception" }
    }

    @Test
    fun testAnalyzeMissingDependency(@TempDir tempDir: Path) {
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: cannot find symbol
            symbol: class RoomDatabase
            location: package androidx.room
        """.trimIndent()

        val logFile = tempDir.resolve("missing-dep.log")
        Files.writeString(logFile, logContent)

        val failures = analyzer.analyzeLogs(listOf(logFile))

        val missingFailure = failures.find { it is com.kaptrescue.core.model.MissingDependencyFailure }
        assert(missingFailure != null) { "Should detect MissingDependencyFailure" }
    }

    @Test
    fun testAnalyzeJvmIrFailure(@TempDir tempDir: Path) {
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: JVM IR backend failed to generate stubs
            at org.jetbrains.kotlin.ir.backend.jvm.JvmIrBackend.generate(JvmIrBackend.kt:45)
        """.trimIndent()

        val logFile = tempDir.resolve("jvm-ir-error.log")
        Files.writeString(logFile, logContent)

        val failures = analyzer.analyzeLogs(listOf(logFile))

        val jvmIrFailure = failures.find { it is com.kaptrescue.core.model.JvmIrFailure }
        assert(jvmIrFailure != null) { "Should detect JvmIrFailure" }
    }

    @Test
    fun testAnalyzeDaemonFailure(@TempDir tempDir: Path) {
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            Daemon process terminated unexpectedly
            OOM killed: true
            PID: 12345
        """.trimIndent()

        val logFile = tempDir.resolve("daemon-error.log")
        Files.writeString(logFile, logContent)

        val failures = analyzer.analyzeLogs(listOf(logFile))

        val daemonFailure = failures.find { it is com.kaptrescue.core.model.CompilerDaemonFailure }
        assert(daemonFailure != null) { "Should detect CompilerDaemonFailure" }
        val typedFailure = daemonFailure as com.kaptrescue.core.model.CompilerDaemonFailure
        assert(typedFailure.oomKilled == true) { "Should detect OOM kill" }
        assert(typedFailure.daemonPid == 12345L) { "Should extract daemon PID" }
    }

    @Test
    fun testAnalyzeInteropFailure(@TempDir tempDir: Path) {
        val logContent = """
            > Task :app:kaptGenerateStubsDebug
            error: Java/Kotlin interop issue
            at com.example.MyClass.kt:42
            at com.example.JavaClass.java:10
        """.trimIndent()

        val logFile = tempDir.resolve("interop-error.log")
        Files.writeString(logFile, logContent)

        val failures = analyzer.analyzeLogs(listOf(logFile))

        val interopFailure = failures.find { it is com.kaptrescue.core.model.InteropFailure }
        assert(interopFailure != null) { "Should detect InteropFailure" }
    }

    @Test
    fun testAnalyzeGradleOutput() {
        val output = """
            > Task :app:kaptGenerateStubsDebug FAILED
            error: Could not load module <Error module>
            at org.jetbrains.kotlin.kapt3.base.ProcessorWrapper.process(ProcessorWrapper.kt:42)
        """.trimIndent()

        val failures = analyzer.analyzeGradleOutput(output, "app", "debug")

        assert(failures.size == 1) { "Should detect one failure from Gradle output" }
        val failure = failures[0]
        assert(failure is com.kaptrescue.core.model.ErrorModuleFailure) { "Should be ErrorModuleFailure" }
        assert(failure.module == "app") { "Should set module correctly" }
        assert(failure.variant == "debug") { "Should set variant correctly" }
    }
}