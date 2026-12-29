plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.webshell.runtime"
    compileSdk = 35

    defaultConfig {
        // These three values are placeholders: the builder patches them inside the compiled APK.
        applicationId = "com.placeholder.webapp"
        versionCode = 1
        versionName = "__VERSION_NAME__"
        minSdk = 24
        targetSdk = 34
    }
    // "plain" has no ad code at all; "ads" adds Google Mobile Ads + consent. The builder picks one per app.
    flavorDimensions += "ads"
    productFlavors {
        create("plain") { dimension = "ads" }
        create("ads") { dimension = "ads" }
    }
    sourceSets {
        getByName("plain") { java.srcDirs("src/noads/java", "src/noserver/java") }
        getByName("ads") { java.srcDirs("src/ads/java", "src/noserver/java") }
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
    "adsImplementation"("com.google.android.gms:play-services-ads:24.5.0")
    "adsImplementation"("com.google.android.ump:user-messaging-platform:3.2.0")
}
