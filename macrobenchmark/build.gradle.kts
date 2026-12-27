plugins {
    alias(libs.plugins.android.test)
}

android {
    namespace = "com.mnzonex.sonara.macrobenchmark"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true

    // AGP 9 matches the test APK variant to the app variant by build-type name.
    // The app's "benchmark" variant has a separate package ID from the user's Perf install.
    buildTypes {
        create("benchmark") {
            initWith(getByName("debug"))
            isDebuggable = false
            // Keep the test runner unshrunk for reliable instrumentation and faster builds.
            // Only the tested :app:benchmark variant is minified.
            isMinifyEnabled = false
            matchingFallbacks += listOf("perf", "release", "debug")
        }
    }
}

dependencies {
    implementation("androidx.benchmark:benchmark-macro-junit4:1.5.0")
    implementation("androidx.test.uiautomator:uiautomator:2.3.0")
    implementation(libs.androidx.test.junit)

    // Explicitly include optional runtime classes referenced by the benchmark and AndroidX test runtime.
    implementation("androidx.arch.core:core-runtime:2.2.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.startup:startup-runtime:1.2.0")
    implementation("androidx.tracing:tracing:1.3.0")
    implementation("com.google.errorprone:error_prone_annotations:2.3.4")
}