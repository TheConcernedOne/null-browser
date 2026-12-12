package app.zen.compiler.ksp

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Zen KSP Processor Plugin
 * 
 * Registers custom KSP symbol processors for Room, Hilt, and other annotation processing needs.
 * This replaces the need for kapt by using KSP's faster, Kotlin-native symbol processing.
 * 
 * Note: This is a design-time plugin structure. Actual KSP processor implementations
 * require the KSP API which is distributed via the Gradle Plugin Portal.
 */
class ZenKspProcessorPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.logger.lifecycle("Applying Zen KSP Processor Plugin")

        // Apply KSP plugin
        project.plugins.apply("com.google.devtools.ksp")

        // Add extension for configuration
        project.extensions.create("zenKsp", ZenKspExtension::class.java)
    }
}

/**
 * Extension for configuring Zen KSP Processors
 */
open class ZenKspExtension {
    var enableRoomProcessor = true
    var enableHiltProcessor = true
    var enableSerializationProcessor = true
    var processorOptions = mutableMapOf<String, String>()
    
    fun processorOption(key: String, value: String) {
        processorOptions[key] = value
    }
}

/**
 * Placeholder for Zen Symbol Processor Provider
 * 
 * In a real implementation, this would implement SymbolProcessorProvider
 * and register actual SymbolProcessor implementations for Room, Hilt, etc.
 * 
 * The KSP API classes (SymbolProcessor, SymbolProcessorProvider, SymbolProcessorEnvironment, etc.)
 * are only available from the Gradle Plugin Portal and cannot be compiled against directly
 * in a standard Maven/Gradle build without the KSP plugin being applied.
 */
object ZenSymbolProcessorProvider {
    // Placeholder for actual SymbolProcessorProvider implementation
    // Would create instances of ZenRoomProcessor, ZenHiltProcessor, ZenSerializationProcessor
}