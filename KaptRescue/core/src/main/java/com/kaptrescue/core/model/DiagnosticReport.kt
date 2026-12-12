package com.kaptrescue.core.model

import com.fasterxml.jackson.annotation.JsonProperty
import java.time.Instant

data class DiagnosticReport(
    @JsonProperty("reportId") val reportId: String,
    @JsonProperty("generatedAt") val generatedAt: Instant,
    @JsonProperty("projectRoot") val projectRoot: String,
    @JsonProperty("environment") val environment: BuildEnvironment,
    @JsonProperty("annotationProcessors") val annotationProcessors: List<AnnotationProcessor>,
    @JsonProperty("kaptFailures") val kaptFailures: List<KaptFailure>,
    @JsonProperty("findings") val findings: List<DiagnosticFinding>,
    @JsonProperty("recommendations") val recommendations: List<Recommendation>,
    @JsonProperty("appliedPatches") val appliedPatches: List<AppliedPatch>,
    @JsonProperty("verificationResults") val verificationResults: List<VerificationResult>,
    @JsonProperty("summary") val summary: ReportSummary
)

data class AppliedPatch(
    @JsonProperty("id") val id: String,
    @JsonProperty("recommendationId") val recommendationId: String,
    @JsonProperty("appliedAt") val appliedAt: Instant,
    @JsonProperty("filesModified") val filesModified: List<String>,
    @JsonProperty("backupLocation") val backupLocation: String,
    @JsonProperty("success") val success: Boolean,
    @JsonProperty("errorMessage") val errorMessage: String?
)

data class VerificationResult(
    @JsonProperty("id") val id: String,
    @JsonProperty("patchId") val patchId: String?,
    @JsonProperty("verifiedAt") val verifiedAt: Instant,
    @JsonProperty("taskExecuted") val taskExecuted: String,
    @JsonProperty("success") val success: Boolean,
    @JsonProperty("buildOutput") val buildOutput: String?,
    @JsonProperty("errors") val errors: List<String>,
    @JsonProperty("warnings") val warnings: List<String>,
    @JsonProperty("durationMs") val durationMs: Long
)

data class ReportSummary(
    @JsonProperty("totalFindings") val totalFindings: Int,
    @JsonProperty("criticalFindings") val criticalFindings: Int,
    @JsonProperty("highFindings") val highFindings: Int,
    @JsonProperty("mediumFindings") val mediumFindings: Int,
    @JsonProperty("lowFindings") val lowFindings: Int,
    @JsonProperty("totalFailures") val totalFailures: Int,
    @JsonProperty("totalProcessors") val totalProcessors: Int,
    @JsonProperty("hasErrorModuleFailure") val hasErrorModuleFailure: Boolean,
    @JsonProperty("hasEmptyStubs") val hasEmptyStubs: Boolean,
    @JsonProperty("recommendationCount") val recommendationCount: Int,
    @JsonProperty("appliedPatchCount") val appliedPatchCount: Int,
    @JsonProperty("verificationSuccess") val verificationSuccess: Boolean
)