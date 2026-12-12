// Compiler Plugins Parent Build
// This module contains custom compiler plugins to replace kapt, KSP, and Compose compiler

plugins {
    // Plugins are applied from root project via convention
}

subprojects {
    group = "app.zen.compiler"
    version = "1.0.0-alpha"

    // Repositories are inherited from root project settings.gradle.kts

    // Apply common plugins
    apply(plugin = "org.jetbrains.kotlin.jvm")
    apply(plugin = "org.jetbrains.kotlin.plugin.serialization")

    dependencies {
        // Dependencies are declared in each subproject's build.gradle.kts
    }

    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
        kotlinOptions {
            jvmTarget = "17"
            freeCompilerArgs = listOf(
                "-Xopt-in=kotlin.RequiresOptIn",
                "-Xopt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            )
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.release = 17
    }
}