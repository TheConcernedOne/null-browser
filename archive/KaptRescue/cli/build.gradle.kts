plugins {
    id("org.jetbrains.kotlin.jvm")
    id("application")
}

dependencies {
    implementation(project(":core"))
    implementation(project(":detectors"))
    implementation(project(":logs"))
    implementation(project(":stubs"))
    implementation(project(":recovery"))
    implementation(project(":verification"))
    implementation(project(":ksp"))
    implementation(project(":reporting"))
    implementation(kotlin("stdlib-jdk8"))
    implementation(kotlin("reflect"))
    implementation("org.slf4j:slf4j-api:2.0.9")
    implementation("ch.qos.logback:logback-classic:1.5.3")
    implementation("info.picocli:picocli:4.7.6")
}

application {
    mainClass.set("com.kaptrescue.cli.KaptRescueCliKt")
    applicationName = "kaptresuce"
}

tasks {
    jar {
        manifest {
            attributes("Main-Class" to "com.kaptrescue.cli.KaptRescueCliKt")
        }
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }
}