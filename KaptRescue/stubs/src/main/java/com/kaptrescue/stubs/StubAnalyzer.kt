package com.kaptrescue.stubs

import com.kaptrescue.core.model.Evidence
import com.kaptrescue.core.model.EvidenceType
import com.kaptrescue.core.model.KaptFailure
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path
import java.util.regex.Pattern

class StubAnalyzer {
    private val logger = LoggerFactory.getLogger(StubAnalyzer::class.java)

    fun analyzeStubs(stubPaths: List<Path>, module: String, variant: String?): StubAnalysisResult {
        var totalFiles = 0
        var totalDirectories = 0
        val emptyDirs = mutableListOf<Path>()
        val stubFiles = mutableListOf<StubFileInfo>()
        val issues = mutableListOf<String>()

        for (stubPath in stubPaths) {
            if (!Files.exists(stubPath)) {
                issues.add("Stub directory does not exist: $stubPath")
                continue
            }

            val result = analyzeStubDirectory(stubPath)
            totalFiles += result.fileCount
            totalDirectories += result.dirCount
            emptyDirs.addAll(result.emptyDirs)
            stubFiles.addAll(result.files)
        }

        val isEmpty = totalFiles == 0
        val hasExpectedStructure = hasExpectedStubStructure(stubFiles)

        val evidence = mutableListOf<Evidence>()
        evidence.add(Evidence(
            type = EvidenceType.STUB_FILE,
            source = "stub-analysis",
            description = "Stub analysis summary",
            content = "Total files: $totalFiles, Total dirs: $totalDirectories, Empty dirs: ${emptyDirs.size}",
            confidence = 1.0
        ))

        if (isEmpty) {
            evidence.add(Evidence(
                type = EvidenceType.STUB_FILE,
                source = "stub-analysis",
                description = "Stub directory is empty",
                content = "No Java stub files were generated. This indicates KAPT failed before or during stub generation.",
                confidence = 0.95
            ))
        }

        if (!hasExpectedStructure && !isEmpty) {
            evidence.add(Evidence(
                type = EvidenceType.STUB_FILE,
                source = "stub-analysis",
                description = "Stub directory structure is incomplete",
                content = "Expected package structure for annotated classes not found.",
                confidence = 0.8
            ))
        }

        return StubAnalysisResult(
            module = module,
            variant = variant,
            stubPaths = stubPaths,
            totalFiles = totalFiles,
            totalDirectories = totalDirectories,
            isEmpty = isEmpty,
            hasExpectedStructure = hasExpectedStructure,
            emptyDirectories = emptyDirs,
            files = stubFiles,
            issues = issues,
            evidence = evidence
        )
    }

    private fun analyzeStubDirectory(stubPath: Path): StubDirectoryResult {
        var fileCount = 0
        var dirCount = 0
        val emptyDirs = mutableListOf<Path>()
        val files = mutableListOf<StubFileInfo>()

        Files.walk(stubPath).forEach { path ->
            if (Files.isDirectory(path)) {
                dirCount++
                if (Files.list(path).count() == 0L) {
                    emptyDirs.add(path)
                }
            } else if (path.toString().endsWith(".java")) {
                fileCount++
                val relativePath = stubPath.relativize(path)
                val content = Files.readString(path)
                files.add(StubFileInfo(
                    path = path,
                    relativePath = relativePath.toString(),
                    size = Files.size(path),
                    packageName = extractPackageName(content),
                    className = extractClassName(content),
                    isEmpty = content.trim().isEmpty(),
                    imports = extractImports(content),
                    annotations = extractAnnotations(content)
                ))
            }
        }

        return StubDirectoryResult(fileCount, dirCount, emptyDirs, files)
    }

    private fun hasExpectedStubStructure(files: List<StubFileInfo>): Boolean {
        if (files.isEmpty()) return false

        // Check for common patterns: Room entities, Dao, Database, Hilt modules, etc.
        val hasEntities = files.any { it.annotations.any { it.contains("Entity") } }
        val hasDaos = files.any { it.annotations.any { it.contains("Dao") } }
        val hasDatabase = files.any { it.annotations.any { it.contains("Database") } }
        val hasHiltModules = files.any { it.annotations.any { it.contains("Module") && it.contains("InstallIn") } }

        return hasEntities || hasDaos || hasDatabase || hasHiltModules || files.size > 10
    }

    private fun extractPackageName(content: String): String? {
        val pattern = Pattern.compile("^\\s*package\\s+([\\w.]+);", Pattern.MULTILINE)
        val matcher = pattern.matcher(content)
        return if (matcher.find()) matcher.group(1) else null
    }

    private fun extractClassName(content: String): String? {
        val pattern = Pattern.compile("(?:public\\s+)?(?:abstract\\s+)?(?:class|interface)\\s+(\\w+)")
        val matcher = pattern.matcher(content)
        return if (matcher.find()) matcher.group(1) else null
    }

    private fun extractImports(content: String): List<String> {
        val pattern = Pattern.compile("^\\s*import\\s+([\\w.]+);", Pattern.MULTILINE)
        val matcher = pattern.matcher(content)
        val imports = mutableListOf<String>()
        while (matcher.find()) {
            imports.add(matcher.group(1))
        }
        return imports
    }

    private fun extractAnnotations(content: String): List<String> {
        val pattern = Pattern.compile("@(\\w+)")
        val matcher = pattern.matcher(content)
        val annotations = mutableListOf<String>()
        while (matcher.find()) {
            annotations.add(matcher.group(1))
        }
        return annotations.distinct()
    }

    private data class StubDirectoryResult(
        val fileCount: Int,
        val dirCount: Int,
        val emptyDirs: List<Path>,
        val files: List<StubFileInfo>
    )
}

data class StubAnalysisResult(
    val module: String,
    val variant: String?,
    val stubPaths: List<Path>,
    val totalFiles: Int,
    val totalDirectories: Int,
    val isEmpty: Boolean,
    val hasExpectedStructure: Boolean,
    val emptyDirectories: List<Path>,
    val files: List<StubFileInfo>,
    val issues: List<String>,
    val evidence: List<Evidence>
)

data class StubFileInfo(
    val path: Path,
    val relativePath: String,
    val size: Long,
    val packageName: String?,
    val className: String?,
    val isEmpty: Boolean,
    val imports: List<String>,
    val annotations: List<String>
)