pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.mozilla.org/maven2/")
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "org.jetbrains.kotlin.jvm") {
                useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.21")
            }
            if (requested.id.id == "org.jetbrains.kotlin.plugin.serialization") {
                useModule("org.jetbrains.kotlin:kotlin-serialization:2.0.21")
            }
            if (requested.id.id == "kotlin-dsl") {
                useModule("org.gradle.kotlin:gradle-kotlin-dsl-plugins:3.3.6")
            }
            if (requested.id.id == "com.gradle.plugin-publish") {
                useModule("com.gradle.plugin-publish:plugin-publish-plugin:2.0.0")
            }
        }
    }
}

rootProject.name = "zen-compiler-plugins"

include("kapt-replacement")
include("ksp-processor")
include("compose-compiler")