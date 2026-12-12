# Zen Browser ProGuard Rules

# Keep GeckoView classes
-keep class org.mozilla.geckoview.** { *; }
-keep interface org.mozilla.geckoview.** { *; }

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }

# Keep Room entities and DAOs
-keep class app.zen.browser.model.** { *; }
-keep class app.zen.browser.db.** { *; }

# Keep ViewModels
-keep class app.zen.browser.ui.** { *; }

# Keep serialization classes
-keep class kotlinx.serialization.** { *; }

# Keep DataStore
-keep class androidx.datastore.** { *; }

# Keep WorkManager
-keep class androidx.work.** { *; }

# Keep OkHttp
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Keep Coil
-keep class coil.** { *; }

# Keep Kotlin coroutines
-keep class kotlinx.coroutines.** { *; }

# Keep Material3
-keep class androidx.compose.material3.** { *; }

# Keep Navigation
-keep class androidx.navigation.** { *; }

# Keep Lifecycle
-keep class androidx.lifecycle.** { *; }

# Keep Core KTX
-keep class androidx.core.** { *; }

# WebExtensions
-keep class org.mozilla.geckoview.WebExtension { *; }
-keep class org.mozilla.geckoview.WebExtensionController { *; }

# Prevent obfuscation of GeckoView native libraries
-keep class org.mozilla.geckoview.GeckoRuntime { *; }
-keep class org.mozilla.geckoview.GeckoSession { *; }
-keep class org.mozilla.geckoview.GeckoView { *; }

# Keep JS interfaces
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep parcelable creators
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Keep enum values
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Room migrations
-keep class * extends androidx.room.migration.Migration { *; }

# Keep Hilt EntryPoints
-keep class * extends dagger.hilt.android.EntryPoint { *; }

# Keep Application class
-keep class app.zen.browser.ZenBrowserApp { *; }

# Suppress warnings for GeckoView
-dontwarn org.mozilla.geckoview.**
-dontwarn org.mozilla.gecko.**
-dontwarn org.mozilla.javascript.**