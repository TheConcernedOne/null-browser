package com.kaptrescue.ksp

import com.kaptrescue.core.model.AnnotationProcessor
import com.kaptrescue.core.model.BuildEnvironment
import com.kaptrescue.core.model.DiagnosticFinding
import com.kaptrescue.core.model.FindingCategory
import com.kaptrescue.core.model.Recommendation
import com.kaptrescue.core.model.ProposedFix
import com.kaptrescue.core.model.ProposedFileChange
import com.kaptrescue.core.model.FixType
import com.kaptrescue.core.model.ChangeType
import com.kaptrescue.core.model.RiskLevel
import com.kaptrescue.core.model.PatchMode
import com.kaptrescue.core.util.compareVersion
import org.slf4j.LoggerFactory
import java.util.UUID

class KspMigrationAnalyzer {
    private val logger = LoggerFactory.getLogger(KspMigrationAnalyzer::class.java)

    fun analyzeMigration(
        environment: BuildEnvironment,
        processors: List<AnnotationProcessor>
    ): KspMigrationPlan {
        val migratableProcessors = mutableListOf<MigratableProcessor>()
        val nonMigratableProcessors = mutableListOf<AnnotationProcessor>()

        for (processor in processors) {
            val migratable = checkMigratable(processor, environment)
            if (migratable != null) {
                migratableProcessors.add(migratable)
            } else {
                nonMigratableProcessors.add(processor)
            }
        }

        val migrationRecommendations = generateMigrationRecommendations(migratableProcessors, environment)

        return KspMigrationPlan(
            migratableProcessors = migratableProcessors,
            nonMigratableProcessors = nonMigratableProcessors,
            recommendations = migrationRecommendations,
            estimatedEffort = estimateEffort(migratableProcessors.size),
            prerequisites = checkPrerequisites(environment)
        )
    }

    private fun checkMigratable(processor: AnnotationProcessor, environment: BuildEnvironment): MigratableProcessor? {
        return when {
            processor is com.kaptrescue.core.model.RoomProcessor -> {
                val minKotlin = "1.7.0"
                val minRoom = "2.4.0"
                val kotlinCompatible = environment.kotlin.version.compareVersion(minKotlin) >= 0
                val roomCompatible = processor.version.compareVersion(minRoom) >= 0

                if (kotlinCompatible && roomCompatible) {
                    MigratableProcessor(
                        processor = processor,
                        kspArtifact = "androidx.room:room-compiler:${processor.version}",
                        kspPluginVersion = "${environment.kotlin.version}-1.0.13",
                        migrationNotes = "Room 2.4+ supports KSP. Requires KSP plugin version matching Kotlin version.",
                        confidence = 0.95
                    )
                } else {
                    null
                }
            }
            processor is com.kaptrescue.core.model.HiltProcessor -> {
                val minKotlin = "1.7.0"
                val minHilt = "2.42"
                val kotlinCompatible = environment.kotlin.version.compareVersion(minKotlin) >= 0
                val hiltCompatible = processor.version.compareVersion(minHilt) >= 0

                if (kotlinCompatible && hiltCompatible) {
                    MigratableProcessor(
                        processor = processor,
                        kspArtifact = "com.google.dagger:hilt-android-gradle-plugin:${processor.version}",
                        kspPluginVersion = "${environment.kotlin.version}-1.0.13",
                        migrationNotes = "Hilt 2.42+ supports KSP via hilt-android-gradle-plugin. Also requires KSP plugin.",
                        confidence = 0.9
                    )
                } else {
                    null
                }
            }
            processor is com.kaptrescue.core.model.DaggerProcessor -> {
                val minKotlin = "1.7.0"
                val minDagger = "2.42"
                val kotlinCompatible = environment.kotlin.version.compareVersion(minKotlin) >= 0
                val daggerCompatible = processor.version.compareVersion(minDagger) >= 0

                if (kotlinCompatible && daggerCompatible) {
                    MigratableProcessor(
                        processor = processor,
                        kspArtifact = "com.google.dagger:dagger-compiler:${processor.version}",
                        kspPluginVersion = "${environment.kotlin.version}-1.0.13",
                        migrationNotes = "Dagger 2.42+ supports KSP. Requires KSP plugin.",
                        confidence = 0.85
                    )
                } else {
                    null
                }
            }
            processor is com.kaptrescue.core.model.KspProcessor -> {
                // Already using KSP
                MigratableProcessor(
                    processor = processor,
                    kspArtifact = processor.artifact,
                    kspPluginVersion = processor.version,
                    migrationNotes = "Already using KSP",
                    confidence = 1.0
                )
            }
            else -> null
        }
    }

    private fun generateMigrationRecommendations(
        migratableProcessors: List<MigratableProcessor>,
        environment: BuildEnvironment
    ): List<Recommendation> {
        if (migratableProcessors.isEmpty()) return emptyList()

        val roomProcessors = migratableProcessors.filter { it.processor is com.kaptrescue.core.model.RoomProcessor }
        val hiltProcessors = migratableProcessors.filter { it.processor is com.kaptrescue.core.model.HiltProcessor }
        val daggerProcessors = migratableProcessors.filter { it.processor is com.kaptrescue.core.model.DaggerProcessor }

        val recommendations = mutableListOf<Recommendation>()

        if (roomProcessors.isNotEmpty()) {
            recommendations.add(createRoomMigrationRecommendation(roomProcessors, environment))
        }

        if (hiltProcessors.isNotEmpty()) {
            recommendations.add(createHiltMigrationRecommendation(hiltProcessors, environment))
        }

        if (daggerProcessors.isNotEmpty()) {
            recommendations.add(createDaggerMigrationRecommendation(daggerProcessors, environment))
        }

        // General KSP plugin recommendation
        if (!environment.modules.any { it.hasKsp }) {
            recommendations.add(Recommendation(
                id = UUID.randomUUID().toString(),
                title = "Add KSP Gradle plugin",
                description = "KSP plugin is required for KSP-based annotation processing",
                findingIds = emptyList(),
                problem = "KSP plugin not configured",
                evidence = emptyList(),
                proposedFix = ProposedFix(
                    type = FixType.MIGRATE_TO_KSP,
                    targetFiles = listOf(ProposedFileChange(
                        filePath = "build.gradle.kts (root)",
                        changeType = ChangeType.ADD,
                        originalContent = "plugins {",
                        proposedContent = "plugins {\n    id(\"com.google.devtools.ksp\") version \"${environment.kotlin.version}-1.0.13\" apply false\n    ",
                        unifiedDiff = generateDiff("plugins {", "plugins {\n    id(\"com.google.devtools.ksp\") version \"${environment.kotlin.version}-1.0.13\" apply false")
                    )),
                    description = "Add KSP plugin to root build.gradle.kts"
                ),
                riskLevel = RiskLevel.LOW,
                expectedEffect = "Enables KSP annotation processing",
                verificationProcedure = "Run ./gradlew kspGenerateStubs<Variant>",
                rollbackProcedure = "Remove KSP plugin",
                requiresUserApproval = true,
                applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
            ))
        }

        return recommendations
    }

    private fun createRoomMigrationRecommendation(
        processors: List<MigratableProcessor>,
        environment: BuildEnvironment
    ): Recommendation {
        val roomVersion = processors.first().processor.version
        return Recommendation(
            id = UUID.randomUUID().toString(),
            title = "Migrate Room from KAPT to KSP",
            description = "Room $roomVersion supports KSP which is faster and more stable than KAPT",
            findingIds = emptyList(),
            problem = "Room using deprecated KAPT",
            evidence = emptyList(),
            proposedFix = ProposedFix(
                type = FixType.MIGRATE_TO_KSP,
                targetFiles = listOf(
                    ProposedFileChange(
                        filePath = "build.gradle.kts (module)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "kapt \"androidx.room:room-compiler:$roomVersion\"",
                        proposedContent = "ksp \"androidx.room:room-compiler:$roomVersion\"",
                        unifiedDiff = generateDiff("kapt \"androidx.room:room-compiler:$roomVersion\"", "ksp \"androidx.room:room-compiler:$roomVersion\"")
                    ),
                    ProposedFileChange(
                        filePath = "build.gradle.kts (module)",
                        changeType = ChangeType.ADD,
                        originalContent = "plugins {",
                        proposedContent = "plugins {\n    id(\"com.google.devtools.ksp\")\n    ",
                        unifiedDiff = generateDiff("plugins {", "plugins {\n    id(\"com.google.devtools.ksp\")")
                    )
                ),
                description = "Replace kapt with ksp for Room compiler and add KSP plugin"
            ),
            riskLevel = RiskLevel.MEDIUM,
            expectedEffect = "Faster annotation processing, better error messages, avoids KAPT issues",
            verificationProcedure = "1. Add KSP plugin\n2. Replace kapt with ksp for Room\n3. Run ./gradlew kspGenerateStubs<Variant>\n4. Verify generated DAO/Entity implementations",
            rollbackProcedure = "Revert to kapt and remove KSP plugin from module",
            requiresUserApproval = true,
            applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
        )
    }

    private fun createHiltMigrationRecommendation(
        processors: List<MigratableProcessor>,
        environment: BuildEnvironment
    ): Recommendation {
        val hiltVersion = processors.first().processor.version
        return Recommendation(
            id = UUID.randomUUID().toString(),
            title = "Migrate Hilt from KAPT to KSP",
            description = "Hilt $hiltVersion supports KSP via hilt-android-gradle-plugin",
            findingIds = emptyList(),
            problem = "Hilt using deprecated KAPT",
            evidence = emptyList(),
            proposedFix = ProposedFix(
                type = FixType.MIGRATE_TO_KSP,
                targetFiles = listOf(
                    ProposedFileChange(
                        filePath = "build.gradle.kts (root)",
                        changeType = ChangeType.ADD,
                        originalContent = "plugins {",
                        proposedContent = "plugins {\n    id(\"com.google.dagger.hilt.android\") version \"$hiltVersion\" apply false\n    ",
                        unifiedDiff = generateDiff("plugins {", "plugins {\n    id(\"com.google.dagger.hilt.android\") version \"$hiltVersion\" apply false")
                    ),
                    ProposedFileChange(
                        filePath = "build.gradle.kts (module)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "kapt \"com.google.dagger:hilt-compiler:$hiltVersion\"",
                        proposedContent = "// Hilt KSP migration requires:\n// 1. hilt-android-gradle-plugin in root\n// 2. KSP plugin\n// 3. id(\"com.google.dagger.hilt.android\") in module\n// 4. ksp(\"com.google.dagger:hilt-compiler:$hiltVersion\")\n// See: https://dagger.dev/hilt/ksp-migration",
                        unifiedDiff = generateDiff("kapt \"com.google.dagger:hilt-compiler:$hiltVersion\"", "// MIGRATE TO KSP - see Hilt KSP migration guide")
                    )
                ),
                description = "Migrate Hilt to KSP using hilt-android-gradle-plugin (see official migration guide)"
            ),
            riskLevel = RiskLevel.HIGH,
            expectedEffect = "Enables Hilt with KSP (requires hilt-android-gradle-plugin)",
            verificationProcedure = "Follow official Hilt KSP migration guide at dagger.dev/hilt/ksp-migration",
            rollbackProcedure = "Revert to kapt and remove hilt-android-gradle-plugin",
            requiresUserApproval = true,
            applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
        )
    }

    private fun createDaggerMigrationRecommendation(
        processors: List<MigratableProcessor>,
        environment: BuildEnvironment
    ): Recommendation {
        val daggerVersion = processors.first().processor.version
        return Recommendation(
            id = UUID.randomUUID().toString(),
            title = "Migrate Dagger from KAPT to KSP",
            description = "Dagger $daggerVersion supports KSP",
            findingIds = emptyList(),
            problem = "Dagger using deprecated KAPT",
            evidence = emptyList(),
            proposedFix = ProposedFix(
                type = FixType.MIGRATE_TO_KSP,
                targetFiles = listOf(
                    ProposedFileChange(
                        filePath = "build.gradle.kts (module)",
                        changeType = ChangeType.MODIFY,
                        originalContent = "kapt \"com.google.dagger:dagger-compiler:$daggerVersion\"",
                        proposedContent = "ksp \"com.google.dagger:dagger-compiler:$daggerVersion\"",
                        unifiedDiff = generateDiff("kapt \"com.google.dagger:dagger-compiler:$daggerVersion\"", "ksp \"com.google.dagger:dagger-compiler:$daggerVersion\"")
                    ),
                    ProposedFileChange(
                        filePath = "build.gradle.kts (module)",
                        changeType = ChangeType.ADD,
                        originalContent = "plugins {",
                        proposedContent = "plugins {\n    id(\"com.google.devtools.ksp\")\n    ",
                        unifiedDiff = generateDiff("plugins {", "plugins {\n    id(\"com.google.devtools.ksp\")")
                    )
                ),
                description = "Replace kapt with ksp for Dagger compiler and add KSP plugin"
            ),
            riskLevel = RiskLevel.MEDIUM,
            expectedEffect = "Faster annotation processing for Dagger",
            verificationProcedure = "1. Add KSP plugin\n2. Replace kapt with ksp for Dagger\n3. Run ./gradlew kspGenerateStubs<Variant>\n4. Verify generated Dagger components",
            rollbackProcedure = "Revert to kapt and remove KSP plugin from module",
            requiresUserApproval = true,
            applicableModes = setOf(PatchMode.PREVIEW, PatchMode.APPLY)
        )
    }

    private fun estimateEffort(migratableCount: Int): String {
        return when {
            migratableCount == 0 -> "None"
            migratableCount <= 2 -> "Low (1-2 processors)"
            migratableCount <= 5 -> "Medium (3-5 processors)"
            else -> "High (6+ processors)"
        }
    }

    private fun checkPrerequisites(environment: BuildEnvironment): List<String> {
        val prerequisites = mutableListOf<String>()

        if (environment.kotlin.version.compareVersion("1.7.0") < 0) {
            prerequisites.add("Kotlin 1.7.0+ required for KSP")
        }

        if (!environment.modules.any { it.hasKsp }) {
            prerequisites.add("KSP plugin not configured - needs to be added")
        }

        if (environment.agp.version?.compareVersion("7.0") ?: 0 < 0) {
            prerequisites.add("AGP 7.0+ recommended for KSP")
        }

        return prerequisites
    }

    private fun generateDiff(original: String, proposed: String): String {
        return """--- original
+++ proposed
@@ -1 +1 @@
-$original
+$proposed""".trimIndent()
    }
}

data class KspMigrationPlan(
    val migratableProcessors: List<MigratableProcessor>,
    val nonMigratableProcessors: List<AnnotationProcessor>,
    val recommendations: List<Recommendation>,
    val estimatedEffort: String,
    val prerequisites: List<String>
)

data class MigratableProcessor(
    val processor: AnnotationProcessor,
    val kspArtifact: String,
    val kspPluginVersion: String,
    val migrationNotes: String,
    val confidence: Double
)