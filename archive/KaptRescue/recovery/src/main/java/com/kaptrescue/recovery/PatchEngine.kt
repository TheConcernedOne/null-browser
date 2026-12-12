package com.kaptrescue.recovery

import com.kaptrescue.core.model.ProposedFileChange
import com.kaptrescue.core.model.Recommendation
import org.slf4j.LoggerFactory
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.format.DateTimeFormatter

class PatchEngine {
    private val logger = LoggerFactory.getLogger(PatchEngine::class.java)

    fun generatePreview(recommendations: List<Recommendation>): List<PatchPreview> {
        return recommendations.filter { it.applicableModes.contains(com.kaptrescue.core.model.PatchMode.PREVIEW) }
            .map { recommendation ->
                val fileChanges = recommendation.proposedFix.targetFiles.map { fileChange ->
                    FileChangePreview(
                        filePath = fileChange.filePath,
                        changeType = fileChange.changeType,
                        originalContent = fileChange.originalContent,
                        proposedContent = fileChange.proposedContent,
                        unifiedDiff = fileChange.unifiedDiff ?: generateUnifiedDiff(fileChange)
                    )
                }
                PatchPreview(
                    recommendationId = recommendation.id,
                    title = recommendation.title,
                    fileChanges = fileChanges
                )
            }
    }

    fun applyPatches(
        projectRoot: Path,
        recommendations: List<Recommendation>,
        backupDir: Path
    ): List<PatchResult> {
        val results = mutableListOf<PatchResult>()

        for (recommendation in recommendations) {
            if (!recommendation.applicableModes.contains(com.kaptrescue.core.model.PatchMode.APPLY)) {
                results.add(PatchResult(
                    recommendationId = recommendation.id,
                    success = false,
                    message = "Recommendation not applicable for APPLY mode",
                    filesModified = emptyList(),
                    backupLocation = null
                ))
                continue
            }

            val timestamp = DateTimeFormatter.ISO_INSTANT.format(Instant.now()).replace(":", "-")
            val recommendationBackupDir = backupDir.resolve("patch-${recommendation.id}-$timestamp")
            Files.createDirectories(recommendationBackupDir)

            var allSuccess = true
            val modifiedFiles = mutableListOf<String>()
            var errorMessage: String? = null

            for (fileChange in recommendation.proposedFix.targetFiles) {
                try {
                    val targetFile = projectRoot.resolve(fileChange.filePath)
                    if (!Files.exists(targetFile)) {
                        logger.warn("Target file does not exist: $targetFile")
                        continue
                    }

                    // Backup original
                    val relativePath = projectRoot.relativize(targetFile)
                    val backupFile = recommendationBackupDir.resolve(relativePath)
                    Files.createDirectories(backupFile.parent)
                    Files.copy(targetFile, backupFile, StandardCopyOption.REPLACE_EXISTING)

                    // Apply change
                    val newContent = fileChange.proposedContent ?: ""
                    Files.writeString(targetFile, newContent)

                    modifiedFiles.add(fileChange.filePath)
                    logger.info("Applied patch to: $targetFile")
                } catch (e: Exception) {
                    logger.error("Failed to apply patch to ${fileChange.filePath}", e)
                    allSuccess = false
                    errorMessage = e.message
                }
            }

            results.add(PatchResult(
                recommendationId = recommendation.id,
                success = allSuccess,
                message = errorMessage,
                filesModified = modifiedFiles,
                backupLocation = recommendationBackupDir.toString()
            ))
        }

        return results
    }

    fun rollback(backupLocation: Path, projectRoot: Path): RollbackResult {
        var success = true
        var errorMessage: String? = null
        val restoredFiles = mutableListOf<String>()

        try {
            Files.walk(backupLocation).forEach { backupFile ->
                if (Files.isRegularFile(backupFile)) {
                    val relativePath = backupLocation.relativize(backupFile)
                    val targetFile = projectRoot.resolve(relativePath)
                    Files.createDirectories(targetFile.parent)
                    Files.copy(backupFile, targetFile, StandardCopyOption.REPLACE_EXISTING)
                    restoredFiles.add(relativePath.toString())
                }
            }
        } catch (e: Exception) {
            success = false
            errorMessage = e.message
            logger.error("Rollback failed", e)
        }

        return RollbackResult(success, errorMessage, restoredFiles)
    }

    private fun generateUnifiedDiff(fileChange: ProposedFileChange): String {
        val original = fileChange.originalContent ?: ""
        val proposed = fileChange.proposedContent ?: ""
        return """--- a/${fileChange.filePath}
+++ b/${fileChange.filePath}
@@ -1 +1 @@
-$original
+$proposed""".trimIndent()
    }
}

data class PatchPreview(
    val recommendationId: String,
    val title: String,
    val fileChanges: List<FileChangePreview>
)

data class FileChangePreview(
    val filePath: String,
    val changeType: com.kaptrescue.core.model.ChangeType,
    val originalContent: String?,
    val proposedContent: String?,
    val unifiedDiff: String
)

data class PatchResult(
    val recommendationId: String,
    val success: Boolean,
    val message: String?,
    val filesModified: List<String>,
    val backupLocation: String?
)

data class RollbackResult(
    val success: Boolean,
    val errorMessage: String?,
    val restoredFiles: List<String>
)