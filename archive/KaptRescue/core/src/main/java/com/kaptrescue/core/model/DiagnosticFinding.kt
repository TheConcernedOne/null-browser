package com.kaptrescue.core.model

import com.fasterxml.jackson.annotation.JsonProperty

data class DiagnosticFinding(
    @JsonProperty("id") val id: String,
    @JsonProperty("title") val title: String,
    @JsonProperty("description") val description: String,
    @JsonProperty("category") val category: FindingCategory,
    @JsonProperty("severity") val severity: Severity,
    @JsonProperty("confidence") val confidence: Double,
    @JsonProperty("evidence") val evidence: List<Evidence>,
    @JsonProperty("affectedModules") val affectedModules: List<String>,
    @JsonProperty("relatedFailures") val relatedFailures: List<String>,
    @JsonProperty("metadata") val metadata: Map<String, String>
)

enum class FindingCategory {
    VERSION_INCOMPATIBILITY,
    MISSING_DEPENDENCY,
    DUPLICATE_PROCESSOR,
    INCORRECT_CONFIGURATION,
    KAPT_PLUGIN_ISSUE,
    KSP_PLUGIN_ISSUE,
    JVM_IR_ISSUE,
    STUB_GENERATION_ISSUE,
    PROCESSOR_EXCEPTION,
    COMPILER_DAEMON_ISSUE,
    INTEROP_ISSUE,
    ENVIRONMENT_ISSUE,
    UNKNOWN
}

enum class Severity {
    CRITICAL,
    HIGH,
    MEDIUM,
    LOW,
    INFO
}

data class Recommendation(
    @JsonProperty("id") val id: String,
    @JsonProperty("title") val title: String,
    @JsonProperty("description") val description: String,
    @JsonProperty("findingIds") val findingIds: List<String>,
    @JsonProperty("problem") val problem: String,
    @JsonProperty("evidence") val evidence: List<Evidence>,
    @JsonProperty("proposedFix") val proposedFix: ProposedFix,
    @JsonProperty("riskLevel") val riskLevel: RiskLevel,
    @JsonProperty("expectedEffect") val expectedEffect: String,
    @JsonProperty("verificationProcedure") val verificationProcedure: String,
    @JsonProperty("rollbackProcedure") val rollbackProcedure: String,
    @JsonProperty("requiresUserApproval") val requiresUserApproval: Boolean,
    @JsonProperty("applicableModes") val applicableModes: Set<PatchMode>
)

enum class RiskLevel {
    NONE,
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL
}

enum class PatchMode {
    DIAGNOSE,
    PREVIEW,
    APPLY
}

data class ProposedFix(
    @JsonProperty("type") val type: FixType,
    @JsonProperty("targetFiles") val targetFiles: List<ProposedFileChange>,
    @JsonProperty("description") val description: String
)

enum class FixType {
    UPDATE_DEPENDENCY_VERSION,
    REMOVE_DUPLICATE_PROCESSOR,
    CORRECT_PLUGIN_CONFIGURATION,
    ENABLE_DISABLE_JVM_IR,
    MIGRATE_TO_KSP,
    CLEAR_GENERATED_OUTPUTS,
    ADD_MISSING_DEPENDENCY,
    CORRECT_TOOLCHAIN_CONFIGURATION,
    CORRECT_KAPT_OPTIONS,
    OTHER
}

data class ProposedFileChange(
    @JsonProperty("filePath") val filePath: String,
    @JsonProperty("changeType") val changeType: ChangeType,
    @JsonProperty("originalContent") val originalContent: String?,
    @JsonProperty("proposedContent") val proposedContent: String?,
    @JsonProperty("unifiedDiff") val unifiedDiff: String?
)

enum class ChangeType {
    MODIFY,
    ADD,
    REMOVE,
    BACKUP_ONLY
}