package com.kaptrescue.reporting

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.KotlinModule
import com.kaptrescue.core.model.DiagnosticReport
import org.slf4j.LoggerFactory
import java.io.StringWriter
import java.nio.file.Files
import java.nio.file.Path

class ReportGenerator {
    private val logger = LoggerFactory.getLogger(ReportGenerator::class.java)
    private val jsonMapper = ObjectMapper().apply {
        registerModule(KotlinModule())
        registerModule(JavaTimeModule())
        enable(SerializationFeature.INDENT_OUTPUT)
    }

    fun generateJsonReport(report: DiagnosticReport, outputPath: Path) {
        val json = jsonMapper.writeValueAsString(report)
        Files.writeString(outputPath, json)
        logger.info("JSON report written to: $outputPath")
    }

    fun generateMarkdownReport(report: DiagnosticReport, outputPath: Path) {
        val markdown = buildMarkdown(report)
        Files.writeString(outputPath, markdown)
        logger.info("Markdown report written to: $outputPath")
    }

    fun generateJsonString(report: DiagnosticReport): String {
        return jsonMapper.writeValueAsString(report)
    }

    fun generateMarkdownString(report: DiagnosticReport): String {
        return buildMarkdown(report)
    }

    private fun buildMarkdown(report: DiagnosticReport): String {
        val sb = StringBuilder()
        sb.appendLine("# KaptRescue Diagnostic Report")
        sb.appendLine()
        sb.appendLine("**Report ID:** ${report.reportId}")
        sb.appendLine("**Generated:** ${report.generatedAt}")
        sb.appendLine("**Project Root:** ${report.projectRoot}")
        sb.appendLine()

        // Summary
        sb.appendLine("## Summary")
        sb.appendLine()
        sb.appendLine("| Metric | Value |")
        sb.appendLine("|--------|-------|")
        sb.appendLine("| Total Findings | ${report.summary.totalFindings} |")
        sb.appendLine("| Critical | ${report.summary.criticalFindings} |")
        sb.appendLine("| High | ${report.summary.highFindings} |")
        sb.appendLine("| Medium | ${report.summary.mediumFindings} |")
        sb.appendLine("| Low | ${report.summary.lowFindings} |")
        sb.appendLine("| Total KAPT Failures | ${report.summary.totalFailures} |")
        sb.appendLine("| Annotation Processors | ${report.summary.totalProcessors} |")
        sb.appendLine("| Has Error Module Failure | ${report.summary.hasErrorModuleFailure} |")
        sb.appendLine("| Has Empty Stubs | ${report.summary.hasEmptyStubs} |")
        sb.appendLine("| Recommendations | ${report.summary.recommendationCount} |")
        sb.appendLine("| Applied Patches | ${report.summary.appliedPatchCount} |")
        sb.appendLine("| Verification Success | ${report.summary.verificationSuccess} |")
        sb.appendLine()

        // Environment
        sb.appendLine("## Build Environment")
        sb.appendLine()
        sb.appendLine("### JDK")
        sb.appendLine("| Property | Value |")
        sb.appendLine("|----------|-------|")
        sb.appendLine("| Version | ${report.environment.jdk.version} |")
        sb.appendLine("| Vendor | ${report.environment.jdk.vendor} |")
        sb.appendLine("| Home | ${report.environment.jdk.home} |")
        sb.appendLine("| Toolchain | ${report.environment.jdk.isToolchain} |")
        sb.appendLine()

        sb.appendLine("### Gradle")
        sb.appendLine("| Property | Value |")
        sb.appendLine("|----------|-------|")
        sb.appendLine("| Wrapper Version | ${report.environment.gradle.wrapperVersion} |")
        sb.appendLine("| Wrapper Used | ${report.environment.gradle.isWrapperUsed} |")
        sb.appendLine()

        sb.appendLine("### Android Gradle Plugin")
        sb.appendLine("| Property | Value |")
        sb.appendLine("|----------|-------|")
        sb.appendLine("| Version | ${report.environment.agp.version ?: "Not detected"} |")
        sb.appendLine("| Applied In | ${report.environment.agp.appliedInModules.joinToString(", ")} |")
        sb.appendLine()

        sb.appendLine("### Kotlin")
        sb.appendLine("| Property | Value |")
        sb.appendLine("|----------|-------|")
        sb.appendLine("| Version | ${report.environment.kotlin.version} |")
        sb.appendLine("| JVM Target | ${report.environment.kotlin.jvmTarget ?: "Not configured"} |")
        sb.appendLine("| Language Version | ${report.environment.kotlin.languageVersion ?: "Not configured"} |")
        sb.appendLine("| API Version | ${report.environment.kotlin.apiVersion ?: "Not configured"} |")
        sb.appendLine("| Applied In | ${report.environment.kotlin.appliedInModules.joinToString(", ")} |")
        sb.appendLine()

        sb.appendLine("### OS")
        sb.appendLine("| Property | Value |")
        sb.appendLine("|----------|-------|")
        sb.appendLine("| Name | ${report.environment.os.name} |")
        sb.appendLine("| Arch | ${report.environment.os.arch} |")
        sb.appendLine("| Version | ${report.environment.os.version} |")
        sb.appendLine()

        // Modules
        sb.appendLine("## Modules")
        sb.appendLine()
        sb.appendLine("| Module | Path | Android | Kotlin | KAPT | KSP | Variant |")
        sb.appendLine("|--------|------|---------|--------|------|-----|---------|")
        for (module in report.environment.modules) {
            sb.appendLine("| ${module.name} | ${module.path} | ${module.isAndroid} | ${module.isKotlin} | ${module.hasKapt} | ${module.hasKsp} | ${module.androidVariant ?: "-"} |")
        }
        sb.appendLine()

        // Annotation Processors
        sb.appendLine("## Annotation Processors")
        sb.appendLine()
        if (report.annotationProcessors.isEmpty()) {
            sb.appendLine("No annotation processors detected.")
        } else {
            sb.appendLine("| Type | Group | Artifact | Version | Module | Config |")
            sb.appendLine("|------|-------|----------|---------|--------|--------|")
            for (proc in report.annotationProcessors) {
                val type = when (proc) {
                    is com.kaptrescue.core.model.RoomProcessor -> "Room"
                    is com.kaptrescue.core.model.HiltProcessor -> "Hilt"
                    is com.kaptrescue.core.model.DaggerProcessor -> "Dagger"
                    is com.kaptrescue.core.model.KaptProcessor -> "KAPT"
                    is com.kaptrescue.core.model.KspProcessor -> "KSP"
                    else -> "Other"
                }
                sb.appendLine("| $type | ${proc.group} | ${proc.artifact} | ${proc.version} | ${proc.module} | ${proc.configuration} |")
            }
        }
        sb.appendLine()

        // KAPT Failures
        sb.appendLine("## KAPT Failures")
        sb.appendLine()
        if (report.kaptFailures.isEmpty()) {
            sb.appendLine("No KAPT failures detected.")
        } else {
            for (failure in report.kaptFailures) {
                sb.appendLine("### ${failure::class.simpleName?.replace("Failure", "") ?: "Unknown"}")
                sb.appendLine("| Property | Value |")
                sb.appendLine("|----------|-------|")
                sb.appendLine("| ID | ${failure.id} |")
                sb.appendLine("| Message | ${failure.message} |")
                sb.appendLine("| Task | ${failure.taskName} |")
                sb.appendLine("| Module | ${failure.module} |")
                sb.appendLine("| Variant | ${failure.variant ?: "-"} |")
                sb.appendLine("| Timestamp | ${failure.timestamp} |")

                if (failure is com.kaptrescue.core.model.ErrorModuleFailure) {
                    sb.appendLine("| Error Module | ${failure.errorModuleName ?: "N/A"} |")
                    sb.appendLine("| During Stub Gen | ${failure.occurredDuringStubGeneration} |")
                    sb.appendLine("| Empty Stubs | ${failure.stubDirectoryEmpty} |")
                } else if (failure is com.kaptrescue.core.model.StubGenerationFailure) {
                    sb.appendLine("| Stub Dir | ${failure.stubDirectory ?: "N/A"} |")
                    sb.appendLine("| Files Generated | ${failure.filesGenerated} |")
                } else if (failure is com.kaptrescue.core.model.ProcessorExceptionFailure) {
                    sb.appendLine("| Processor | ${failure.processorClassName ?: "N/A"} |")
                    sb.appendLine("| Exception | ${failure.exceptionClassName ?: "N/A"} |")
                }

                sb.appendLine()
                if (failure.stackTrace != null) {
                    sb.appendLine("**Stack Trace:**")
                    sb.appendLine()
                    sb.appendLine("```")
                    sb.appendLine(failure.stackTrace)
                    sb.appendLine("```")
                    sb.appendLine()
                }

                if (failure.evidence.isNotEmpty()) {
                    sb.appendLine("**Evidence:**")
                    for (evidence in failure.evidence) {
                        sb.appendLine("- **${evidence.type}** (${evidence.confidence}): ${evidence.description}")
                        if (evidence.content != null) {
                            sb.appendLine("  ```")
                            sb.appendLine(evidence.content)
                            sb.appendLine("  ```")
                        }
                    }
                }
                sb.appendLine()
            }
        }

        // Findings
        sb.appendLine("## Diagnostic Findings")
        sb.appendLine()
        if (report.findings.isEmpty()) {
            sb.appendLine("No findings.")
        } else {
            for (finding in report.findings) {
                sb.appendLine("### ${finding.title}")
                sb.appendLine("**ID:** ${finding.id}")
                sb.appendLine()
                sb.appendLine("**Category:** ${finding.category}")
                sb.appendLine()
                sb.appendLine("**Severity:** ${finding.severity}")
                sb.appendLine()
                sb.appendLine("**Confidence:** ${(finding.confidence * 100).toInt()}%")
                sb.appendLine()
                sb.appendLine("**Description:** ${finding.description}")
                sb.appendLine()
                sb.appendLine("**Affected Modules:** ${finding.affectedModules.joinToString(", ")}")
                sb.appendLine()

                if (finding.evidence.isNotEmpty()) {
                    sb.appendLine("**Evidence:**")
                    for (evidence in finding.evidence) {
                        sb.appendLine("- **${evidence.type}** (${evidence.confidence}): ${evidence.description}")
                        if (evidence.content != null) {
                            sb.appendLine("  ```")
                            sb.appendLine(evidence.content)
                            sb.appendLine("  ```")
                        }
                    }
                    sb.appendLine()
                }

                if (finding.metadata.isNotEmpty()) {
                    sb.appendLine("**Metadata:**")
                    for ((key, value) in finding.metadata) {
                        sb.appendLine("- $key: $value")
                    }
                    sb.appendLine()
                }
            }
        }

        // Recommendations
        sb.appendLine("## Recommendations")
        sb.appendLine()
        if (report.recommendations.isEmpty()) {
            sb.appendLine("No recommendations.")
        } else {
            for (rec in report.recommendations) {
                sb.appendLine("### ${rec.title}")
                sb.appendLine("**ID:** ${rec.id}")
                sb.appendLine()
                sb.appendLine("**Risk Level:** ${rec.riskLevel}")
                sb.appendLine()
                sb.appendLine("**Problem:** ${rec.problem}")
                sb.appendLine()
                sb.appendLine("**Proposed Fix:** ${rec.proposedFix.description}")
                sb.appendLine()
                sb.appendLine("**Expected Effect:** ${rec.expectedEffect}")
                sb.appendLine()
                sb.appendLine("**Verification:** ${rec.verificationProcedure}")
                sb.appendLine()
                sb.appendLine("**Rollback:** ${rec.rollbackProcedure}")
                sb.appendLine()
                sb.appendLine("**Requires Approval:** ${rec.requiresUserApproval}")
                sb.appendLine()

                if (rec.proposedFix.targetFiles.isNotEmpty()) {
                    sb.appendLine("**File Changes:**")
                    for (fileChange in rec.proposedFix.targetFiles) {
                        sb.appendLine("- **${fileChange.filePath}** (${fileChange.changeType})")
                        if (fileChange.unifiedDiff != null) {
                            sb.appendLine("  ```diff")
                            sb.appendLine(fileChange.unifiedDiff)
                            sb.appendLine("  ```")
                        }
                    }
                    sb.appendLine()
                }
            }
        }

        // Applied Patches
        if (report.appliedPatches.isNotEmpty()) {
            sb.appendLine("## Applied Patches")
            sb.appendLine()
            for (patch in report.appliedPatches) {
                sb.appendLine("### Patch ${patch.id}")
                sb.appendLine("| Property | Value |")
                sb.appendLine("|----------|-------|")
                sb.appendLine("| Recommendation | ${patch.recommendationId} |")
                sb.appendLine("| Applied At | ${patch.appliedAt} |")
                sb.appendLine("| Files Modified | ${patch.filesModified.joinToString(", ")} |")
                sb.appendLine("| Backup Location | ${patch.backupLocation} |")
                sb.appendLine("| Success | ${patch.success} |")
                if (patch.errorMessage != null) {
                    sb.appendLine("| Error | ${patch.errorMessage} |")
                }
                sb.appendLine()
            }
        }

        // Verification Results
        if (report.verificationResults.isNotEmpty()) {
            sb.appendLine("## Verification Results")
            sb.appendLine()
            for (verification in report.verificationResults) {
                sb.appendLine("### Verification ${verification.id}")
                sb.appendLine("| Property | Value |")
                sb.appendLine("|----------|-------|")
                sb.appendLine("| Patch ID | ${verification.patchId ?: "N/A"} |")
                sb.appendLine("| Verified At | ${verification.verifiedAt} |")
                sb.appendLine("| Task | ${verification.taskExecuted} |")
                sb.appendLine("| Success | ${verification.success} |")
                sb.appendLine("| Duration | ${verification.durationMs}ms |")
                sb.appendLine()

                if (verification.errors.isNotEmpty()) {
                    sb.appendLine("**Errors:**")
                    for (error in verification.errors) {
                        sb.appendLine("- $error")
                    }
                    sb.appendLine()
                }
            }
        }

        return sb.toString()
    }

    private fun StringBuilder.appendLine(line: String = "") {
        this.append(line).append("\n")
    }
}