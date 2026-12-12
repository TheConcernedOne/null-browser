package com.kaptrescue.core.engine

import com.kaptrescue.core.model.BuildEnvironment
import com.kaptrescue.core.model.DiagnosticFinding
import com.kaptrescue.core.model.KaptFailure
import org.slf4j.LoggerFactory

class DiagnosticEngine(
    private val detectors: List<Detector>
) {
    private val logger = LoggerFactory.getLogger(DiagnosticEngine::class.java)

    fun runDiagnosis(
        environment: BuildEnvironment,
        failures: List<KaptFailure>,
        context: DetectionContext
    ): List<DiagnosticFinding> {
        val applicableDetectors = detectors.filter { it.isApplicable(environment, failures) }
            .sortedBy { it.priority }

        logger.info("Running diagnosis with ${applicableDetectors.size} applicable detectors")

        val allFindings = mutableListOf<DiagnosticFinding>()

        for (detector in applicableDetectors) {
            try {
                logger.debug("Running detector: ${detector.detectorName}")
                val findings = detector.detect(environment, failures, context)
                allFindings.addAll(findings)
                logger.debug("Detector ${detector.detectorName} produced ${findings.size} findings")
            } catch (e: Exception) {
                logger.error("Detector ${detector.detectorName} failed", e)
            }
        }

        val deduplicated = deduplicateFindings(allFindings)
        logger.info("Diagnosis complete. Total findings: ${deduplicated.size}")
        return deduplicated
    }

    private fun deduplicateFindings(findings: List<DiagnosticFinding>): List<DiagnosticFinding> {
        return findings
            .groupBy { it.category }
            .flatMap { (_, group) ->
                group.distinctBy { it.title + it.affectedModules.joinToString(",") }
            }
            .toList()
    }
}