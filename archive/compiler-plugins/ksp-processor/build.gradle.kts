dependencies {
    // Kotlin stdlib
    implementation(kotlin("stdlib-jdk8"))
    implementation(kotlin("reflect"))

    // Gradle API
    implementation(gradleApi())
    implementation(localGroovy())

    // Kotlin Compiler
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.0.21")
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.21")

    // Android - use compile-only annotations to avoid AAR resolution issues
    compileOnly("com.android.tools.build:gradle-api:8.7.2")

    // Room annotations for processor (compile-only to avoid AAR issues)
    compileOnly("androidx.room:room-common:2.6.1")

    // KotlinPoet for code generation
    implementation("com.squareup:kotlinpoet:2.1.0")

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    // Testing
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
}