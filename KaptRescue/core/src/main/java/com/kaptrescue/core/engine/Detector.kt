package com.kaptrescue.core.engine

import com.kaptrescue.core.model.BuildEnvironment
import com.kaptrescue.core.model.DiagnosticFinding
import com.kaptrescue.core.model.KaptFailure

interface Detector {
    val detectorId: String
    val detectorName: String
    val description: String
    val priority: Int

    fun detect(
        environment: BuildEnvironment,
        failures: List<KaptFailure>,
        context: DetectionContext
    ): List<DiagnosticFinding>

    fun isApplicable(environment: BuildEnvironment, failures: List<KaptFailure>): Boolean
}

data class DetectionContext(
    val projectRoot: java.nio.file.Path,
    val moduleName: String?,
    val variant: String?,
    val logPaths: List<java.nio.file.Path>,
    val stubPaths: List<java.nio.file.Path>,
    val buildFiles: Map<String, java.nio.file.Path>,
    val additionalData: Map<String, Any>
)