package com.kaptrescue.core.model

import com.fasterxml.jackson.annotation.JsonProperty
import java.nio.file.Path

data class BuildEnvironment(
    @JsonProperty("jdk") val jdk: JdkInfo,
    @JsonProperty("gradle") val gradle: GradleInfo,
    @JsonProperty("agp") val agp: AgpInfo,
    @JsonProperty("kotlin") val kotlin: KotlinInfo,
    @JsonProperty("os") val os: OsInfo,
    @JsonProperty("gradleDaemon") val gradleDaemon: GradleDaemonInfo,
    @JsonProperty("projectRoot") val projectRoot: Path,
    @JsonProperty("modules") val modules: List<ModuleInfo>,
    @JsonProperty("kotlinJvmTarget") val kotlinJvmTarget: String?,
    @JsonProperty("javaToolchain") val javaToolchain: JavaToolchainInfo?
)

data class JdkInfo(
    @JsonProperty("version") val version: String,
    @JsonProperty("vendor") val vendor: String,
    @JsonProperty("home") val home: Path?,
    @JsonProperty("isToolchain") val isToolchain: Boolean
)

data class GradleInfo(
    @JsonProperty("wrapperVersion") val wrapperVersion: String,
    @JsonProperty("gradleHome") val gradleHome: Path?,
    @JsonProperty("isWrapperUsed") val isWrapperUsed: Boolean
)

data class AgpInfo(
    @JsonProperty("version") val version: String?,
    @JsonProperty("pluginId") val pluginId: String,
    @JsonProperty("appliedInModules") val appliedInModules: List<String>
)

data class KotlinInfo(
    @JsonProperty("version") val version: String,
    @JsonProperty("pluginId") val pluginId: String,
    @JsonProperty("appliedInModules") val appliedInModules: List<String>,
    @JsonProperty("jvmTarget") val jvmTarget: String?,
    @JsonProperty("languageVersion") val languageVersion: String?,
    @JsonProperty("apiVersion") val apiVersion: String?
)

data class OsInfo(
    @JsonProperty("name") val name: String,
    @JsonProperty("arch") val arch: String,
    @JsonProperty("version") val version: String
)

data class GradleDaemonInfo(
    @JsonProperty("enabled") val enabled: Boolean,
    @JsonProperty("maxHeapSize") val maxHeapSize: String?,
    @JsonProperty("jvmArgs") val jvmArgs: List<String>
)

data class ModuleInfo(
    @JsonProperty("name") val name: String,
    @JsonProperty("path") val path: Path,
    @JsonProperty("buildFile") val buildFile: Path,
    @JsonProperty("isAndroid") val isAndroid: Boolean,
    @JsonProperty("isKotlin") val isKotlin: Boolean,
    @JsonProperty("hasKapt") val hasKapt: Boolean,
    @JsonProperty("hasKsp") val hasKsp: Boolean,
    @JsonProperty("androidVariant") val androidVariant: String?
)

data class JavaToolchainInfo(
    @JsonProperty("version") val version: String,
    @JsonProperty("vendor") val vendor: String?,
    @JsonProperty("autoDetect") val autoDetect: Boolean
)