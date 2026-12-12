plugins {
    id("org.jetbrains.kotlin.jvm")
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
    implementation(kotlin("test"))
    implementation("org.junit.jupiter:junit-jupiter:5.10.2")
    implementation("org.junit.platform:junit-platform-launcher:1.10.0")
    implementation("org.assertj:assertj-core:3.25.3")
    implementation("org.mockito:mockito-core:5.11.0")
}

tasks.withType<Test> {
    useJUnitPlatform()
}