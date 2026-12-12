package app.zen.compiler.ksp

/**
 * Zen Serialization Processor - Design-time placeholder
 * 
 * This is a design-time representation of a KSP-based Kotlinx Serialization annotation processor.
 * 
 * In a real implementation with the KSP API available, this would:
 * 1. Implement SymbolProcessor interface
 * 2. Process @Serializable, @SerialName, @Contextual, @Transient, @Polymorphic, @Subclass annotations
 * 3. Generate KSerializer implementations for @Serializable classes
 * 4. Use KotlinPoet to generate source code
 * 
 * The actual KSP API (com.google.devtools.ksp.*) is distributed via the Gradle Plugin Portal
 * and requires the KSP Gradle plugin to be applied for compilation.
 */
class ZenSerializationProcessor(
    // private val environment: SymbolProcessorEnvironment
) {
    // Design-time placeholder for KSP Serialization processor
    
    // In real implementation:
    // override fun process(resolver: Resolver): List<KSAnnotated> { ... }
    // private fun processFile(file: KSFile, symbols: MutableList<KSAnnotated>) { ... }
    // private fun processClass(classDecl: KSClassDeclaration, symbols: MutableList<KSAnnotated>) { ... }
    // private fun generateSerializerCode(serializableClass: KSClassDeclaration) { ... }
    
    companion object {
        const val SERIALIZABLE_ANNOTATION = "kotlinx.serialization.Serializable"
        const val SERIAL_NAME_ANNOTATION = "kotlinx.serialization.SerialName"
        const val CONTEXTUAL_ANNOTATION = "kotlinx.serialization.Contextual"
        const val TRANSIENT_ANNOTATION = "kotlinx.serialization.Transient"
        const val POLYMORPHIC_ANNOTATION = "kotlinx.serialization.Polymorphic"
        const val SUB_CLASS_ANNOTATION = "kotlinx.serialization.Subclass"
    }
}