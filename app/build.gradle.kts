import java.util.Properties

plugins {
    id("com.android.application")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val releaseSigningEnvNames = mapOf(
    "storeFile" to "ZEN_KEYSTORE_FILE",
    "storePassword" to "ZEN_KEYSTORE_PASSWORD",
    "keyAlias" to "ZEN_KEY_ALIAS",
    "keyPassword" to "ZEN_KEY_PASSWORD",
)
val releaseSigningEnv = releaseSigningEnvNames.mapValues { (_, name) ->
    providers.environmentVariable(name).orNull
}
val releaseSigningFile = rootProject.file("keystore.properties")
val releaseSigningValues = when {
    releaseSigningEnv.values.any { it != null } -> releaseSigningEnv.mapValues { (key, value) ->
        requireNotNull(value?.takeIf { it.isNotBlank() }) {
            "Release signing requires ${releaseSigningEnvNames.getValue(key)}."
        }
    }
    releaseSigningFile.exists() -> {
        val properties = Properties().apply {
            releaseSigningFile.inputStream().use { load(it) }
        }
        releaseSigningEnvNames.keys.associateWith { key ->
            requireNotNull(properties.getProperty(key)?.takeIf { it.isNotBlank() }) {
                "Release signing requires '$key' in keystore.properties."
            }
        }
    }
    else -> null
}

android {
    namespace = "app.zen.browser"
    // GeckoView 162's AAR metadata requires compileSdk 37.2 (BUG-006)
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.zen.browser"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0-alpha"
        buildConfigField("String", "RELEASE_TAG", "\"v0.5.2\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
        viewBinding = true
        // dataBinding = true  // TEMPORARILY DISABLED
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1,LICENSE,NOTICE}"
        }
        jniLibs {
            // Prefer a smaller APK download at the cost of extracting native libraries at install time.
            useLegacyPackaging = true
            pickFirsts += "lib*/libmozglue.so"
            pickFirsts += "lib*/libxul.so"
        }
    }

    compileOptions {
        // Compose 1.13 (BOM 2026.12.00) is built for JVM 11+; Kotlin jvmTarget follows this (brief 005)
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    val releaseSigningConfig = releaseSigningValues?.let { values ->
        signingConfigs.create("release") {
            storeFile = rootProject.file(values.getValue("storeFile"))
            storePassword = values.getValue("storePassword")
            keyAlias = values.getValue("keyAlias")
            keyPassword = values.getValue("keyPassword")
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
            // The daily-driver phone is arm64-v8a. Shipping every GeckoView ABI made the debug APK ~730 MB.
            ndk { abiFilters += "arm64-v8a" }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Use the release key when configured. Local builds can fall back to the debug key.
            signingConfig = releaseSigningConfig ?: signingConfigs.getByName("debug").also {
                logger.warn("release build signed with the DEBUG key")
            }
            ndk { abiFilters += "arm64-v8a" }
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
        // Room schema JSON for MigrationTestHelper: Robolectric only sees the tested variant's assets (debug only).
        getByName("debug") {
            assets.srcDirs(files("$projectDir/schemas"))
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

    // GeckoView - release channel, from maven.mozilla.org
    val geckoview_version = rootProject.extra["geckoviewVersion"] as String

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
    ksp("androidx.room:room-compiler:$room")

    // Navigation
    implementation("androidx.navigation:navigation-compose:$navigation")
    implementation("androidx.navigation:navigation-fragment-ktx:$navigation")

    // Hilt (DI)
    implementation("com.google.dagger:hilt-android:$hilt")
    ksp("com.google.dagger:hilt-compiler:$hilt")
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
    testImplementation("org.robolectric:robolectric:4.18.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=kotlin.RequiresOptIn",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
