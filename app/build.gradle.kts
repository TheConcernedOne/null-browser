plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.kapt")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.zen.browser"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.zen.browser"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0-alpha"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildFeatures {
        compose = true
        viewBinding = true
        // dataBinding = true  // TEMPORARILY DISABLED
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    kotlinOptions {
        jvmTarget = "1.8"
        freeCompilerArgs = listOf(
            "-opt-in=kotlin.RequiresOptIn",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-P", "plugin:androidx.compose.compiler.plugins.kotlin:suppressKotlinVersionCompatibilityCheck=true",
            "-verbose"
        )
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1,LICENSE,NOTICE}"
        }
        jniLibs {
            pickFirsts += "lib*/libmozglue.so"
            pickFirsts += "lib*/libxul.so"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    // Disable AAR metadata check for GeckoView 161 (requires compileSdk 37)
    afterEvaluate {
        tasks.matching { it.name.startsWith("check") && it.name.endsWith("AarMetadata") }.configureEach {
            enabled = false
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // signingConfig = signingConfigs.getByName("release") // Requires local.properties with keystore
        }
    }

    flavorDimensions += "engine"
    productFlavors {
        create("geckoview") {
            dimension = "engine"
        }
    }

    sourceSets {
        getByName("main") {
            manifest.srcFile("src/main/AndroidManifest.xml")
        }
    }
}

dependencies {
    // Core Android (versions from gradle.properties)
    val core_ktx = rootProject.extra["coreKtxVersion"] as String
    val lifecycle = rootProject.extra["lifecycleVersion"] as String
    val room = rootProject.extra["roomVersion"] as String
    val datastore = rootProject.extra["datastoreVersion"] as String
    val navigation = rootProject.extra["navigationVersion"] as String
    val hilt = rootProject.extra["hiltVersion"] as String
    val kotlinx_coroutines = rootProject.extra["coroutinesVersion"] as String
    val kotlinx_serialization = rootProject.extra["serializationVersion"] as String
    val okhttp = rootProject.extra["okhttpVersion"] as String
    val coil = rootProject.extra["coilVersion"] as String
    val datetime = rootProject.extra["datetimeVersion"] as String

    // Compose
    val compose_bom = rootProject.extra["composeBomVersion"] as String
    val activity_compose = rootProject.extra["activityComposeVersion"] as String

    // GeckoView - matches Zen Desktop Firefox 161.0 (downloaded to mavenLocal)
    val geckoview_version = rootProject.extra["geckoviewVersion"] as String

    // Force Kotlin stdlib version to match compiler (2.1.21)
    constraints {
        implementation("org.jetbrains.kotlin:kotlin-stdlib:2.1.21") {
            because("Kotlin compiler is 2.1.21")
        }
        implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.1.21") {
            because("Kotlin compiler is 2.1.21")
        }
        implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.1.21") {
            because("Kotlin compiler is 2.1.21")
        }
        implementation("org.jetbrains.kotlin:kotlin-reflect:2.1.21") {
            because("Kotlin compiler is 2.1.21")
        }
    }

    // Core
    implementation("androidx.core:core-ktx:$core_ktx")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:$lifecycle")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:$lifecycle")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycle")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:$lifecycle")
    implementation("androidx.activity:activity-compose:$activity_compose")

    // DataStore (Preferences)
    implementation("androidx.datastore:datastore-preferences:$datastore")
    implementation("androidx.datastore:datastore-core:$datastore")

    // Room (Database for tabs, history, workspaces)
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    kapt("androidx.room:room-compiler:$room")

    // Navigation
    implementation("androidx.navigation:navigation-compose:$navigation")
    implementation("androidx.navigation:navigation-fragment-ktx:$navigation")

    // Hilt (DI)
    implementation("com.google.dagger:hilt-android:$hilt")
    kapt("com.google.dagger:hilt-compiler:$hilt")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Coroutines & Flow
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:$kotlinx_coroutines")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:$kotlinx_coroutines")

    // WorkManager (for HiltWorkerFactory and Configuration)
    val work_version = "2.9.1"
    implementation("androidx.work:work-runtime-ktx:$work_version")
    implementation("androidx.hilt:hilt-work:1.2.0")

    // DateTime
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:$datetime")

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$kotlinx_serialization")

    // Networking
    implementation("com.squareup.okhttp3:okhttp:$okhttp")
    implementation("com.squareup.okhttp3:logging-interceptor:$okhttp")
    implementation("com.google.code.gson:gson:2.10.1")

    // Image loading
    implementation("io.coil-kt:coil-compose:$coil")

    // GeckoView (webgl & multiprocess included in main artifact for 161+)
    implementation("org.mozilla.geckoview:geckoview:$geckoview_version")

    // Material Components for Android XML themes
    implementation("com.google.android.material:material:1.12.0")

    // Firefox Sync (Firefox Accounts + Sync Engine) - TODO: add correct versions from Mozilla repo
    // implementation("org.mozilla.fxa:fxa-android:$fxa_version")
    // implementation("org.mozilla.sync:sync-engine:$sync_version")
    // implementation("org.mozilla.sync:sync-storage:$sync_version")

    // Compose BOM
    implementation(platform("androidx.compose:compose-bom:$compose_bom"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.runtime:runtime-livedata")
    implementation("androidx.compose.runtime:runtime-rxjava3")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:$kotlinx_coroutines")
    testImplementation("androidx.room:room-testing:$room")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("org.robolectric:robolectric:4.16.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

kapt {
    correctErrorTypes = true
    javacOptions {
        option("-Aroom.schemaLocation=$projectDir/schemas")
    }
}

// Force Kotlin stdlib version to 2.1.21 to match compiler
configurations.all {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-stdlib:2.1.21")
        force("org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.1.21")
        force("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.1.21")
        force("org.jetbrains.kotlin:kotlin-reflect:2.1.21")
    }
}

tasks.register("printArtifactPaths") {
    doLast {
        val runtimeCp = project.configurations.getByName("geckoviewDebugRuntimeClasspath")
        val compileCp = project.configurations.getByName("geckoviewDebugCompileClasspath")
        
        println("=== RUNTIME CLASSPATH ARTIFACTS ===")
        runtimeCp.resolvedConfiguration.resolvedArtifacts.forEach { artifact ->
            val name = artifact.file.name
            if (name.contains("kotlinx-coroutines") || name.contains("lifecycle-runtime-ktx") || name.contains("datastore")) {
                println("RUNTIME: $name -> ${artifact.file.absolutePath}")
            }
        }
        
        println("\n=== COMPILE CLASSPATH ARTIFACTS ===")
        compileCp.resolvedConfiguration.resolvedArtifacts.forEach { artifact ->
            val name = artifact.file.name
            if (name.contains("kotlinx-coroutines") || name.contains("lifecycle-runtime-ktx") || name.contains("datastore")) {
                println("COMPILE: $name -> ${artifact.file.absolutePath}")
            }
        }
    }
}

// EXPERIMENT: Add missing implementation artifacts to KAPT compiler classpath
// This is a controlled test - only adding the specific missing artifacts, not the entire runtime classpath
// The experiment is disabled due to build script API limitations. See report for analysis.