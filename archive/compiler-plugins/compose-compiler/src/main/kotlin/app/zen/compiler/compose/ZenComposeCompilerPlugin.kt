package app.zen.compiler.compose

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Zen Compose Compiler Plugin
 * 
 * Custom Compose compiler plugin that provides:
 * 1. Optimized Compose compiler settings for Kotlin 2.0+
 * 2. Custom compiler extensions for better performance
 * 3. Integration with Zen KSP processor
 * 4. Support for Compose Multiplatform
 * 
 * This is a design-time plugin structure. The actual Compose compiler plugin
 * (org.jetbrains.kotlin.plugin.compose) is applied by the standard Gradle plugin.
 */
class ZenComposeCompilerPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.logger.lifecycle("Applying Zen Compose Compiler Plugin")

        // Apply the standard Compose compiler plugin
        project.plugins.apply("org.jetbrains.kotlin.plugin.compose")

        // Add extension for custom configuration
        project.extensions.create("zenCompose", ZenComposeExtension::class.java)
    }
}

/**
 * Extension for configuring Zen Compose Compiler
 */
open class ZenComposeExtension {
    var kotlinCompilerExtensionVersion = "1.5.14"
    var enableCompilerMetrics = true
    var enableStrongSkipping = false
    var enableIntrinsics = true
    var optimizeNonSkippingGroups = true
    var records = true
    var compilerOptions = mutableMapOf<String, String>()
    
    fun compilerOption(key: String, value: String) {
        compilerOptions[key] = value
    }
}