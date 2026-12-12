package com.kaptrescue.core.model

import com.fasterxml.jackson.annotation.JsonProperty

enum class ProcessorType {
    KAPT, KSP, ROOM, HILT, DAGGER, OTHER
}

open class AnnotationProcessor(
    @JsonProperty("id") open val id: String = "",
    @JsonProperty("group") open val group: String = "",
    @JsonProperty("artifact") open val artifact: String = "",
    @JsonProperty("version") open val version: String = "",
    @JsonProperty("className") open val className: String? = null,
    @JsonProperty("configuration") open val configuration: String = "",
    @JsonProperty("module") open val module: String = "",
    @JsonProperty("options") open val options: Map<String, String> = emptyMap(),
    @JsonProperty("processorType") open val processorType: ProcessorType = ProcessorType.OTHER
)

data class KaptProcessor(
    @JsonProperty("id") override val id: String,
    @JsonProperty("group") override val group: String,
    @JsonProperty("artifact") override val artifact: String,
    @JsonProperty("version") override val version: String,
    @JsonProperty("className") override val className: String?,
    @JsonProperty("configuration") override val configuration: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("options") override val options: Map<String, String>,
    @JsonProperty("processorType") override val processorType: ProcessorType = ProcessorType.KAPT
) : AnnotationProcessor(id, group, artifact, version, className, configuration, module, options, processorType)

data class KspProcessor(
    @JsonProperty("id") override val id: String,
    @JsonProperty("group") override val group: String,
    @JsonProperty("artifact") override val artifact: String,
    @JsonProperty("version") override val version: String,
    @JsonProperty("className") override val className: String?,
    @JsonProperty("configuration") override val configuration: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("options") override val options: Map<String, String>,
    @JsonProperty("processorType") override val processorType: ProcessorType = ProcessorType.KSP
) : AnnotationProcessor(id, group, artifact, version, className, configuration, module, options, processorType)

data class RoomProcessor(
    @JsonProperty("id") override val id: String,
    @JsonProperty("group") override val group: String,
    @JsonProperty("artifact") override val artifact: String,
    @JsonProperty("version") override val version: String,
    @JsonProperty("className") override val className: String?,
    @JsonProperty("configuration") override val configuration: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("options") override val options: Map<String, String>,
    @JsonProperty("processorType") override val processorType: ProcessorType = ProcessorType.ROOM,
    @JsonProperty("schemaExport") val schemaExport: Boolean,
    @JsonProperty("fallbackToDestructiveMigration") val fallbackToDestructiveMigration: Boolean
) : AnnotationProcessor(id, group, artifact, version, className, configuration, module, options, processorType)

data class HiltProcessor(
    @JsonProperty("id") override val id: String,
    @JsonProperty("group") override val group: String,
    @JsonProperty("artifact") override val artifact: String,
    @JsonProperty("version") override val version: String,
    @JsonProperty("className") override val className: String?,
    @JsonProperty("configuration") override val configuration: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("options") override val options: Map<String, String>,
    @JsonProperty("processorType") override val processorType: ProcessorType = ProcessorType.HILT
) : AnnotationProcessor(id, group, artifact, version, className, configuration, module, options, processorType)

data class DaggerProcessor(
    @JsonProperty("id") override val id: String,
    @JsonProperty("group") override val group: String,
    @JsonProperty("artifact") override val artifact: String,
    @JsonProperty("version") override val version: String,
    @JsonProperty("className") override val className: String?,
    @JsonProperty("configuration") override val configuration: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("options") override val options: Map<String, String>,
    @JsonProperty("processorType") override val processorType: ProcessorType = ProcessorType.DAGGER
) : AnnotationProcessor(id, group, artifact, version, className, configuration, module, options, processorType)

data class OtherProcessor(
    @JsonProperty("id") override val id: String,
    @JsonProperty("group") override val group: String,
    @JsonProperty("artifact") override val artifact: String,
    @JsonProperty("version") override val version: String,
    @JsonProperty("className") override val className: String?,
    @JsonProperty("configuration") override val configuration: String,
    @JsonProperty("module") override val module: String,
    @JsonProperty("options") override val options: Map<String, String>,
    @JsonProperty("processorType") override val processorType: ProcessorType = ProcessorType.OTHER
) : AnnotationProcessor(id, group, artifact, version, className, configuration, module, options, processorType)