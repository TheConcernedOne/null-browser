pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.mozilla.org/maven2/")
        maven("https://plugins.gradle.org/m2/")
        maven("https://dl.google.com/dl/android/maven2/")
        maven("https://plugins.jetbrains.com/maven2/")
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.android.application") {
                useModule("com.android.tools.build:gradle:8.7.2")
            }
            if (requested.id.id == "org.jetbrains.kotlin.android") {
                useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.21")
            }
            if (requested.id.id == "org.jetbrains.kotlin.plugin.serialization") {
                useModule("org.jetbrains.kotlin:kotlin-serialization:2.1.21")
            }
            if (requested.id.id == "org.jetbrains.kotlin.kapt") {
                useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.21")
            }
            if (requested.id.id == "org.jetbrains.kotlin.plugin.compose") {
                useModule("org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.21")
            }
            if (requested.id.id == "com.google.dagger.hilt.android") {
                useModule("com.google.dagger:hilt-android-gradle-plugin:2.55")
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenLocal()  // Local GeckoView AARs
        google()
        mavenCentral()
        maven("https://maven.mozilla.org/maven2/")
        maven("https://github.com/zen-browser/maven-repo/raw/main/")
        // Fenix nightly GeckoView repository (Mozilla's CI publishes nightlies here)
        maven("https://maven.mozilla.org/maven2/")
    }
}

rootProject.name = "Zen Browser"
include(":app")