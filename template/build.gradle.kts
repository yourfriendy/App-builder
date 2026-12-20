plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.webshell.runtime"
    compileSdk = 34

    defaultConfig {
        // These three values are placeholders: the builder patches them inside the compiled APK.
        applicationId = "com.placeholder.webapp"
        versionCode = 1
        versionName = "__VERSION_NAME__"
        minSdk = 24
        targetSdk = 34
    }
    buildTypes {
        release { isMinifyEnabled = false } // keep resource paths and @JavascriptInterface stable
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { checkReleaseBuilds = false; abortOnError = false }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.webkit:webkit:1.11.0")
}
