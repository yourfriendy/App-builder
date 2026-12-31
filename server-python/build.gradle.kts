plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python")
}

// The Python backend add-on: the normal template sources plus an embedded CPython (Chaquopy) and Flask.
val abis = (findProperty("serverAbis") as String? ?: "arm64-v8a").split(",")

android {
    namespace = "app.webshell.runtime"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.placeholder.webapp"
        versionCode = 1
        versionName = "__VERSION_NAME__"
        minSdk = 24
        targetSdk = 34
        ndk { abiFilters += abis }
    }
    sourceSets.getByName("main") {
        manifest.srcFile("../template/src/main/AndroidManifest.xml")
        res.srcDirs("../template/src/main/res")
        assets.srcDirs("../template/src/server/assets")
        java.srcDirs("../template/src/main/java", "../template/src/noads/java", "../template/src/server/java", "src/main/java")
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { useLegacyPackaging = true } } // compressed libraries, extracted at install
    lint { checkReleaseBuilds = false; abortOnError = false }
}

chaquopy {
    defaultConfig {
        version = "3.11"
        pip {
            install("flask")
            install("requests")
            install("bottle")
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.webkit:webkit:1.11.0")
}
