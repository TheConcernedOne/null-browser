package com.kaptrescue.core.scanner

import com.kaptrescue.core.model.*
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path
import java.util.regex.Pattern

class ProjectScanner {
    private val logger = LoggerFactory.getLogger(ProjectScanner::class.java)

    fun scan(projectRoot: Path): BuildEnvironment {
        logger.info("Scanning project at: $projectRoot")

        val modules = findModules(projectRoot)
        val gradleInfo = detectGradle(projectRoot)
        val jdkInfo = detectJdk()
        val agpInfo = detectAgp(modules)
        val kotlinInfo = detectKotlin(modules)
        val osInfo = detectOs()
        val gradleDaemonInfo = detectGradleDaemon(projectRoot)
        val kotlinJvmTarget = detectKotlinJvmTarget(modules)
        val javaToolchain = detectJavaToolchain(modules)

        return BuildEnvironment(
            jdk = jdkInfo,
            gradle = gradleInfo,
            agp = agpInfo,
            kotlin = kotlinInfo,
            os = osInfo,
            gradleDaemon = gradleDaemonInfo,
            projectRoot = projectRoot,
            modules = modules,
            kotlinJvmTarget = kotlinJvmTarget,
            javaToolchain = javaToolchain
        )
    }

    private fun findModules(projectRoot: Path): List<ModuleInfo> {
        val modules = mutableListOf<ModuleInfo>()

        val settingsGradle = projectRoot.resolve("settings.gradle.kts")
        if (!Files.exists(settingsGradle)) {
            settingsGradle.resolveSibling("settings.gradle")
        }

        val includedProjects = parseSettingsGradle(settingsGradle).toMutableList()
        includedProjects.add(":") // root project

        for (projectPath in includedProjects) {
            val modulePath = if (projectPath == ":") {
                projectRoot
            } else {
                projectRoot.resolve(projectPath.substring(1).replace(":", "/"))
            }

            val buildFileKts = modulePath.resolve("build.gradle.kts")
            val buildFileGroovy = modulePath.resolve("build.gradle")
            val buildFile = if (Files.exists(buildFileKts)) buildFileKts else buildFileGroovy

            if (Files.exists(buildFile)) {
                val content = Files.readString(buildFile)
                val isAndroid = content.contains("com.android.application") ||
                    content.contains("com.android.library") ||
                    content.contains("id(\"com.android") ||
                    content.contains("id 'com.android")

                val isKotlin = content.contains("kotlin(") || content.contains("id(\"org.jetbrains.kotlin") ||
                    content.contains("id 'org.jetbrains.kotlin")

                val hasKapt = content.contains("kapt") || content.contains("kotlin(\"kapt\")") ||
                    content.contains("id(\"kotlin-kapt\")") || content.contains("id 'kotlin-kapt'")

                val hasKsp = content.contains("ksp") || content.contains("kotlin(\"ksp\")") ||
                    content.contains("id(\"com.google.devtools.ksp\")") || content.contains("id 'com.google.devtools.ksp'")

                val androidVariant = extractAndroidVariant(content)

                modules.add(ModuleInfo(
                    name = if (projectPath == ":") "root" else projectPath.substring(1).replace("/", ":"),
                    path = modulePath,
                    buildFile = buildFile,
                    isAndroid = isAndroid,
                    isKotlin = isKotlin,
                    hasKapt = hasKapt,
                    hasKsp = hasKsp,
                    androidVariant = androidVariant
                ))
            }
        }

        return modules
    }

    private fun parseSettingsGradle(settingsFile: Path): List<String> {
        val projects = mutableListOf<String>()
        if (!Files.exists(settingsFile)) return projects

        val content = Files.readString(settingsFile)
        val includePattern = Pattern.compile("include\\s*[\"']([^\"']+)[\"']")
        val matcher = includePattern.matcher(content)

        while (matcher.find()) {
            projects.add(matcher.group(1))
        }

        // Also check for includeProject
        val includeProjectPattern = Pattern.compile("includeProject\\s*[\"']([^\"']+)[\"']")
        val matcher2 = includeProjectPattern.matcher(content)
        while (matcher2.find()) {
            projects.add(matcher2.group(1))
        }

        return projects
    }

    private fun extractAndroidVariant(content: String): String? {
        // Try to find buildTypes or flavorDimensions
        val buildTypePattern = Pattern.compile("buildTypes\\s*\\{([^}]+)\\}")
        val matcher = buildTypePattern.matcher(content)
        if (matcher.find()) {
            val buildTypesContent = matcher.group(1)
            val debugPattern = Pattern.compile("(debug|release)\\s*\\{")
            val debugMatcher = debugPattern.matcher(buildTypesContent)
            if (debugMatcher.find()) {
                return debugMatcher.group(1)
            }
        }
        return "debug"
    }

    private fun detectGradle(projectRoot: Path): GradleInfo {
        val wrapperProperties = projectRoot.resolve("gradle/wrapper/gradle-wrapper.properties")
        var wrapperVersion = "unknown"
        var isWrapperUsed = false

        if (Files.exists(wrapperProperties)) {
            val content = Files.readString(wrapperProperties)
            val versionPattern = Pattern.compile("distributionUrl=.*gradle-([\\d.]+)-")
            val matcher = versionPattern.matcher(content)
            if (matcher.find()) {
                wrapperVersion = matcher.group(1)
                isWrapperUsed = true
            }
        }

        return GradleInfo(
            wrapperVersion = wrapperVersion,
            gradleHome = System.getenv("GRADLE_HOME")?.let { Path.of(it) },
            isWrapperUsed = isWrapperUsed
        )
    }

    private fun detectJdk(): JdkInfo {
        val version = System.getProperty("java.version")
        val vendor = System.getProperty("java.vendor")
        val home = System.getProperty("java.home")?.let { Path.of(it).parent }

        return JdkInfo(
            version = version,
            vendor = vendor,
            home = home,
            isToolchain = false
        )
    }

    private fun detectAgp(modules: List<ModuleInfo>): AgpInfo {
        var version: String? = null
        val appliedInModules = mutableListOf<String>()

        for (module in modules) {
            val content = Files.readString(module.buildFile)
            val agpPattern = Pattern.compile("com\\.android\\.(application|library)\\s+version\\s*[\"']([^\"']+)[\"']")
            val matcher = agpPattern.matcher(content)
            if (matcher.find()) {
                version = matcher.group(2)
                appliedInModules.add(module.name)
            } else {
                // Check for plugins block
                val pluginPattern = Pattern.compile("id\\(\"com\\.android\\.(application|library)\"\\)\\s+version\\s*[\"']([^\"']+)[\"']")
                val pluginMatcher = pluginPattern.matcher(content)
                if (pluginMatcher.find()) {
                    version = pluginMatcher.group(2)
                    appliedInModules.add(module.name)
                }
            }
        }

        return AgpInfo(
            version = version,
            pluginId = "com.android.application",
            appliedInModules = appliedInModules
        )
    }

    private fun detectKotlin(modules: List<ModuleInfo>): KotlinInfo {
        var version: String? = null
        val appliedInModules = mutableListOf<String>()
        var jvmTarget: String? = null
        var languageVersion: String? = null
        var apiVersion: String? = null

        for (module in modules) {
            val content = Files.readString(module.buildFile)
            val kotlinPattern = Pattern.compile("kotlin\\(\"[^\"]+\"\\)\\s+version\\s*[\"']([^\"']+)[\"']")
            val matcher = kotlinPattern.matcher(content)
            if (matcher.find()) {
                version = matcher.group(1)
                appliedInModules.add(module.name)
            } else {
                val pluginPattern = Pattern.compile("id\\(\"org\\.jetbrains\\.kotlin\\.[^\"]+\"\\)\\s+version\\s*[\"']([^\"']+)[\"']")
                val pluginMatcher = pluginPattern.matcher(content)
                if (pluginMatcher.find()) {
                    version = pluginMatcher.group(1)
                    appliedInModules.add(module.name)
                }
            }

            // Extract JVM target
            val jvmTargetPattern = Pattern.compile("jvmTarget\\s*=\\s*[\"']([^\"']+)[\"']")
            val jvmMatcher = jvmTargetPattern.matcher(content)
            if (jvmMatcher.find()) {
                jvmTarget = jvmMatcher.group(1)
            }

            val langVersionPattern = Pattern.compile("languageVersion\\s*=\\s*[\"']([^\"']+)[\"']")
            val langMatcher = langVersionPattern.matcher(content)
            if (langMatcher.find()) {
                languageVersion = langMatcher.group(1)
            }

            val apiVersionPattern = Pattern.compile("apiVersion\\s*=\\s*[\"']([^\"']+)[\"']")
            val apiMatcher = apiVersionPattern.matcher(content)
            if (apiMatcher.find()) {
                apiVersion = apiMatcher.group(1)
            }
        }

        return KotlinInfo(
            version = version ?: "unknown",
            pluginId = "org.jetbrains.kotlin.android",
            appliedInModules = appliedInModules,
            jvmTarget = jvmTarget,
            languageVersion = languageVersion,
            apiVersion = apiVersion
        )
    }

    private fun detectOs(): OsInfo {
        return OsInfo(
            name = System.getProperty("os.name"),
            arch = System.getProperty("os.arch"),
            version = System.getProperty("os.version")
        )
    }

    private fun detectGradleDaemon(projectRoot: Path): GradleDaemonInfo {
        val gradleProperties = projectRoot.resolve("gradle.properties")
        var enabled = true
        var maxHeapSize: String? = null
        val jvmArgs = mutableListOf<String>()

        if (Files.exists(gradleProperties)) {
            val content = Files.readString(gradleProperties)
            for (line in content.lines()) {
                val trimmed = line.trim()
                if (trimmed.startsWith("org.gradle.daemon=")) {
                    enabled = trimmed.substringAfter("=").toBoolean()
                } else if (trimmed.startsWith("org.gradle.jvmargs=")) {
                    val args = trimmed.substringAfter("=")
                    jvmArgs.addAll(args.split(" ").filter { it.isNotBlank() })
                    // Extract heap size
                    val heapPattern = Pattern.compile("-Xmx([^\\s]+)")
                    val matcher = heapPattern.matcher(args)
                    if (matcher.find()) {
                        maxHeapSize = matcher.group(1)
                    }
                }
            }
        }

        return GradleDaemonInfo(
            enabled = enabled,
            maxHeapSize = maxHeapSize,
            jvmArgs = jvmArgs
        )
    }

    private fun detectKotlinJvmTarget(modules: List<ModuleInfo>): String? {
        for (module in modules) {
            val content = Files.readString(module.buildFile)
            val pattern = Pattern.compile("jvmTarget\\s*=\\s*[\"']([^\"']+)[\"']")
            val matcher = pattern.matcher(content)
            if (matcher.find()) {
                return matcher.group(1)
            }
        }
        return null
    }

    private fun detectJavaToolchain(modules: List<ModuleInfo>): JavaToolchainInfo? {
        for (module in modules) {
            val content = Files.readString(module.buildFile)
            if (content.contains("javaToolchain") || content.contains("toolchain")) {
                val versionPattern = Pattern.compile("languageVersion\\s*=\\s*JavaLanguageVersion\\.(\\d+)")
                val matcher = versionPattern.matcher(content)
                if (matcher.find()) {
                    return JavaToolchainInfo(
                        version = matcher.group(1),
                        vendor = null,
                        autoDetect = true
                    )
                }
            }
        }
        return null
    }
}