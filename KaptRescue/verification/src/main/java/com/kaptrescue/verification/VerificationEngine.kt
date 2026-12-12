package com.kaptrescue.verification

import com.kaptrescue.core.model.BuildEnvironment
import com.kaptrescue.core.model.KaptFailure
import com.kaptrescue.core.model.VerificationResult
import org.slf4j.LoggerFactory
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit

class VerificationEngine {
    private val logger = LoggerFactory.getLogger(VerificationEngine::class.java)

    fun verifyFix(
        projectRoot: Path,
        environment: BuildEnvironment,
        module: String,
        variant: String,
        taskName: String,
        patchId: String?
    ): VerificationResult {
        val startTime = System.currentTimeMillis()
        val gradleCommand: String = if (Files.exists(projectRoot.resolve("gradlew.bat"))) "gradlew.bat" else "./gradlew"
        val fullTaskName = ":$module:$taskName${variant.replaceFirstChar { it.uppercase() }}"

        logger.info("Running verification: $gradleCommand $fullTaskName")

        val processBuilder = ProcessBuilder(gradleCommand, fullTaskName, "--stacktrace", "--info")
        processBuilder.directory(projectRoot.toFile())
        processBuilder.redirectErrorStream(true)

        val output = StringBuilder()
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        try {
            val process = processBuilder.start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            var line: String? = reader.readLine()
            while (line != null) {
                output.append(line).append("\n")
                if (line.contains("ERROR") || line.contains("error:")) {
                    errors.add(line)
                } else if (line.contains("WARNING") || line.contains("warning:")) {
                    warnings.add(line)
                }
                line = reader.readLine()
            }
            val exited = process.waitFor(5, TimeUnit.MINUTES)
            val exitCode = if (exited) process.exitValue() else -1
            val durationMs = System.currentTimeMillis() - startTime

            val success = exitCode == 0 && errors.none { it.contains("Could not load module") && it.contains("Error module") }

            return VerificationResult(
                id = UUID.randomUUID().toString(),
                patchId = patchId,
                verifiedAt = Instant.now(),
                taskExecuted = fullTaskName,
                success = success,
                buildOutput = output.toString(),
                errors = errors,
                warnings = warnings,
                durationMs = durationMs
            )
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startTime
            logger.error("Verification failed", e)
            return VerificationResult(
                id = UUID.randomUUID().toString(),
                patchId = patchId,
                verifiedAt = Instant.now(),
                taskExecuted = fullTaskName,
                success = false,
                buildOutput = output.toString(),
                errors = listOf(e.message ?: "Unknown error"),
                warnings = warnings,
                durationMs = durationMs
            )
        }
    }

    fun verifyStubsGenerated(projectRoot: Path, module: String, variant: String): Boolean {
        val stubDirs = listOf(
            projectRoot.resolve(module).resolve("build/generated/kapt/kotlin/$variant"),
            projectRoot.resolve(module).resolve("build/generated/ksp/kotlin/$variant")
        )

        for (stubDir in stubDirs) {
            if (Files.exists(stubDir)) {
                val fileCount = Files.walk(stubDir).filter { Files.isRegularFile(it) && it.toString().endsWith(".java") }.count()
                if (fileCount > 0) {
                    logger.info("Found $fileCount stub files in $stubDir")
                    return true
                }
            }
        }
        return false
    }

    fun compareResults(before: List<KaptFailure>, after: List<KaptFailure>): VerificationComparison {
        val beforeErrorModule = before.any { it is com.kaptrescue.core.model.ErrorModuleFailure }
        val afterErrorModule = after.any { it is com.kaptrescue.core.model.ErrorModuleFailure }

        val beforeStubGenFailures = before.count { it is com.kaptrescue.core.model.StubGenerationFailure }
        val afterStubGenFailures = after.count { it is com.kaptrescue.core.model.StubGenerationFailure }

        val beforeProcessorExceptions = before.count { it is com.kaptrescue.core.model.ProcessorExceptionFailure }
        val afterProcessorExceptions = after.count { it is com.kaptrescue.core.model.ProcessorExceptionFailure }

        val improved = !afterErrorModule && beforeErrorModule
        val stubGenImproved = afterStubGenFailures < beforeStubGenFailures
        val processorImproved = afterProcessorExceptions < beforeProcessorExceptions

        return VerificationComparison(
            errorModuleResolved = improved,
            stubGenerationImproved = stubGenImproved,
            processorExceptionsReduced = processorImproved,
            totalFailuresBefore = before.size,
            totalFailuresAfter = after.size,
            summary = "Error module: ${if (improved) "RESOLVED" else if (afterErrorModule) "STILL PRESENT" else "NOT PRESENT"}. " +
                "Stub gen failures: $beforeStubGenFailures -> $afterStubGenFailures. " +
                "Processor exceptions: $beforeProcessorExceptions -> $afterProcessorExceptions"
        )
    }
}

data class VerificationComparison(
    val errorModuleResolved: Boolean,
    val stubGenerationImproved: Boolean,
    val processorExceptionsReduced: Boolean,
    val totalFailuresBefore: Int,
    val totalFailuresAfter: Int,
    val summary: String
)