pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

rootProject.name = "kaptrescue"

include("core")
include("detectors")
include("logs")
include("stubs")
include("recovery")
include("verification")
include("ksp")
include("reporting")
include("cli")
include("tests")