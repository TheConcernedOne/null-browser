dependencies {
    // Kotlin stdlib
    implementation(kotlin("stdlib-jdk8"))
    implementation(kotlin("reflect"))

    // Gradle API
    implementation(gradleApi())
    implementation(localGroovy())

    // Kotlin Compiler Plugins API
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.0.21")
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.21")

    // Android Gradle Plugin API
    implementation("com.android.tools.build:gradle-api:8.7.2")

    // Room compiler for reference
    implementation("androidx.room:room-compiler:2.6.1")

    // Hilt compiler for reference
    implementation("com.google.dagger:hilt-compiler:2.51")

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    // Testing
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testImplementation("org.mockito:mockito-core:5.11.0")
}