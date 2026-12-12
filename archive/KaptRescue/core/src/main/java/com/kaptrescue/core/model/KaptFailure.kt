package com.kaptrescue.core.model

import com.fasterxml.jackson.annotation.JsonProperty

enum class FailureType {
    ERROR_MODULE, STUB_GENERATION, PROCESSOR_EXCEPTION, MISSING_DEPENDENCY,
    JVM_IR, COMPILER_DAEMON, INTEROP, UNKNOWN
}

open class KaptFailure(
    @JsonProperty("id") open val id: String = "",
    @JsonProperty("message") open val message: String = "",
    @JsonProperty("stackTrace") open val stackTrace: String? = null,
    @JsonProperty("taskName") open val taskName: String = "",
    @JsonProperty("module") open val module: String = "",
    @JsonProperty("variant") open val variant: String? = null,
    @JsonProperty("timestamp") open val timestamp: Long = 0,
    @JsonProperty("evidence") open val evidence: List<Evidence> = emptyList(),
    @JsonProperty("failureType") open val failureType: FailureType = FailureType.UNKNOWN
)

data class ErrorModuleFailure(
    @JsonProperty("id") override val id: String,
    @JsonProperty("message") override val message: String,
    @JsonProperty("stackTrace") override val stackTrace: String?,
    @JsonProperty("taskName") override val taskName: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("variant") override val variant: String?,
    @JsonProperty("timestamp") override val timestamp: Long,
    @JsonProperty("evidence") override val evidence: List<Evidence>,
    @JsonProperty("failureType") override val failureType: FailureType = FailureType.ERROR_MODULE,
    @JsonProperty("errorModuleName") val errorModuleName: String?,
    @JsonProperty("occurredDuringStubGeneration") val occurredDuringStubGeneration: Boolean,
    @JsonProperty("stubDirectoryEmpty") val stubDirectoryEmpty: Boolean
) : KaptFailure(id, message, stackTrace, taskName, module, variant, timestamp, evidence, failureType)

data class StubGenerationFailure(
    @JsonProperty("id") override val id: String,
    @JsonProperty("message") override val message: String,
    @JsonProperty("stackTrace") override val stackTrace: String?,
    @JsonProperty("taskName") override val taskName: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("variant") override val variant: String?,
    @JsonProperty("timestamp") override val timestamp: Long,
    @JsonProperty("evidence") override val evidence: List<Evidence>,
    @JsonProperty("failureType") override val failureType: FailureType = FailureType.STUB_GENERATION,
    @JsonProperty("stubDirectory") val stubDirectory: String?,
    @JsonProperty("filesGenerated") val filesGenerated: Int,
    @JsonProperty("expectedFiles") val expectedFiles: Int?
) : KaptFailure(id, message, stackTrace, taskName, module, variant, timestamp, evidence, failureType)

data class ProcessorExceptionFailure(
    @JsonProperty("id") override val id: String,
    @JsonProperty("message") override val message: String,
    @JsonProperty("stackTrace") override val stackTrace: String?,
    @JsonProperty("taskName") override val taskName: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("variant") override val variant: String?,
    @JsonProperty("timestamp") override val timestamp: Long,
    @JsonProperty("evidence") override val evidence: List<Evidence>,
    @JsonProperty("failureType") override val failureType: FailureType = FailureType.PROCESSOR_EXCEPTION,
    @JsonProperty("processorClassName") val processorClassName: String?,
    @JsonProperty("exceptionClassName") val exceptionClassName: String?
) : KaptFailure(id, message, stackTrace, taskName, module, variant, timestamp, evidence, failureType)

data class MissingDependencyFailure(
    @JsonProperty("id") override val id: String,
    @JsonProperty("message") override val message: String,
    @JsonProperty("stackTrace") override val stackTrace: String?,
    @JsonProperty("taskName") override val taskName: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("variant") override val variant: String?,
    @JsonProperty("timestamp") override val timestamp: Long,
    @JsonProperty("evidence") override val evidence: List<Evidence>,
    @JsonProperty("failureType") override val failureType: FailureType = FailureType.MISSING_DEPENDENCY,
    @JsonProperty("missingClass") val missingClass: String?,
    @JsonProperty("missingArtifact") val missingArtifact: String?
) : KaptFailure(id, message, stackTrace, taskName, module, variant, timestamp, evidence, failureType)

data class JvmIrFailure(
    @JsonProperty("id") override val id: String,
    @JsonProperty("message") override val message: String,
    @JsonProperty("stackTrace") override val stackTrace: String?,
    @JsonProperty("taskName") override val taskName: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("variant") override val variant: String?,
    @JsonProperty("timestamp") override val timestamp: Long,
    @JsonProperty("evidence") override val evidence: List<Evidence>,
    @JsonProperty("failureType") override val failureType: FailureType = FailureType.JVM_IR,
    @JsonProperty("jvmIrEnabled") val jvmIrEnabled: Boolean,
    @JsonProperty("relatedToStubGeneration") val relatedToStubGeneration: Boolean
) : KaptFailure(id, message, stackTrace, taskName, module, variant, timestamp, evidence, failureType)

data class CompilerDaemonFailure(
    @JsonProperty("id") override val id: String,
    @JsonProperty("message") override val message: String,
    @JsonProperty("stackTrace") override val stackTrace: String?,
    @JsonProperty("taskName") override val taskName: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("variant") override val variant: String?,
    @JsonProperty("timestamp") override val timestamp: Long,
    @JsonProperty("evidence") override val evidence: List<Evidence>,
    @JsonProperty("failureType") override val failureType: FailureType = FailureType.COMPILER_DAEMON,
    @JsonProperty("daemonPid") val daemonPid: Long?,
    @JsonProperty("oomKilled") val oomKilled: Boolean
) : KaptFailure(id, message, stackTrace, taskName, module, variant, timestamp, evidence, failureType)

data class InteropFailure(
    @JsonProperty("id") override val id: String,
    @JsonProperty("message") override val message: String,
    @JsonProperty("stackTrace") override val stackTrace: String?,
    @JsonProperty("taskName") override val taskName: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("variant") override val variant: String?,
    @JsonProperty("timestamp") override val timestamp: Long,
    @JsonProperty("evidence") override val evidence: List<Evidence>,
    @JsonProperty("failureType") override val failureType: FailureType = FailureType.INTEROP,
    @JsonProperty("kotlinClass") val kotlinClass: String?,
    @JsonProperty("javaClass") val javaClass: String?
) : KaptFailure(id, message, stackTrace, taskName, module, variant, timestamp, evidence, failureType)

data class UnknownFailure(
    @JsonProperty("id") override val id: String,
    @JsonProperty("message") override val message: String,
    @JsonProperty("stackTrace") override val stackTrace: String?,
    @JsonProperty("taskName") override val taskName: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("variant") override val variant: String?,
    @JsonProperty("timestamp") override val timestamp: Long,
    @JsonProperty("evidence") override val evidence: List<Evidence>,
    @JsonProperty("failureType") override val failureType: FailureType = FailureType.UNKNOWN
) : KaptFailure(id, message, stackTrace, taskName, module, variant, timestamp, evidence, failureType)

data class Evidence(
    @JsonProperty("type") val type: EvidenceType,
    @JsonProperty("source") val source: String,
    @JsonProperty("description") val description: String,
    @JsonProperty("content") val content: String?,
    @JsonProperty("confidence") val confidence: Double
)

enum class EvidenceType {
    LOG_LINE,
    STUB_FILE,
    BUILD_CONFIG,
    DEPENDENCY_TREE,
    COMPILER_OUTPUT,
    GRADLE_OUTPUT,
    ENVIRONMENT
}