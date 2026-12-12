// Top-level build file where you can add configuration options common to all sub-projects/modules.
// AGP 9 provides built-in Kotlin: org.jetbrains.kotlin.android is no longer applied. Declaring the
// compose/serialization plugins at 2.4.21 aligns the Kotlin Gradle plugin version.

plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.google.dagger.hilt.android") version "2.61" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.15" apply false
}
