package app.zen.compiler.kapt

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.compile.JavaCompile
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * Zen KAPT Replacement Plugin
 * 
 * Replaces the deprecated kapt plugin with a KSP-based implementation
 * that works with Kotlin 2.0+ and provides better performance.
 * 
 * This plugin:
 * 1. Applies the KSP plugin
 * 2. Registers KSP processors for Room, Hilt, and other annotation processors
 * 3. Configures Kotlin compile options for KSP compatibility
 * 4. Provides migration path from kapt to KSP
 */
class ZenKaptReplacementPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.logger.lifecycle("Applying Zen KAPT Replacement Plugin")

        // Apply KSP plugin first
        project.plugins.apply("com.google.devtools.ksp")

        // Register annotation processors
        registerProcessors(project)

        // Configure Kotlin compile tasks
        configureKotlinCompile(project)

        // Add extension for configuration
        project.extensions.create("zenKapt", ZenKaptExtension::class.java)

        // Migrate existing kapt configurations
        migrateKaptConfigurations(project)
    }

    private fun registerProcessors(project: Project) {
        val dependencies = project.dependencies
        // Room KSP processor
        dependencies.add("ksp", dependencies.create("androidx.room:room-compiler:2.6.1"))
        
        // Hilt KSP processor
        dependencies.add("ksp", dependencies.create("com.google.dagger:hilt-compiler:2.51"))
        
        // Serialization KSP processor (if needed)
        dependencies.add("ksp", dependencies.create("org.jetbrains.kotlinx:kotlinx-serialization-compiler:1.6.3"))
    }

    private fun configureKotlinCompile(project: Project) {
        project.tasks.withType(KotlinCompile::class.java).configureEach { task ->
            task.kotlinOptions {
                freeCompilerArgs = listOf(
                    "-opt-in=kotlin.RequiresOptIn",
                    "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
                    "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
                    "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
                    // Enable KSP annotation processing
                    "-Pplugin:com.google.devtools.ksp:skipCompilerPlugin=false",
                )
            }
        }
    }

    private fun migrateKaptConfigurations(project: Project) {
        // Migrate kapt configurations to KSP
        project.afterEvaluate {
            val configurations = project.configurations
            
            // Find kapt configurations and migrate them
            val kaptConfig = configurations.findByName("kapt")
            val kaptAndroidConfig = configurations.findByName("kaptAndroid")
            val kaptTestConfig = configurations.findByName("kaptTest")
            
            kaptConfig?.let { config ->
                config.dependencies.forEach { dep ->
                    project.dependencies.add("ksp", dep)
                }
            }
            
            kaptAndroidConfig?.let { config ->
                config.dependencies.forEach { dep ->
                    project.dependencies.add("ksp", dep)
                }
            }
            
            kaptTestConfig?.let { config ->
                config.dependencies.forEach { dep ->
                    project.dependencies.add("kspTest", dep)
                }
            }
        }
    }
}

/**
 * Extension for configuring Zen KAPT Replacement
 */
open class ZenKaptExtension {
    var generateStubs = true
    var incrementalProcessing = true
    var verboseLogging = false
    var processorOptions = mutableMapOf<String, String>()
    
    fun processorOption(key: String, value: String) {
        processorOptions[key] = value
    }
}