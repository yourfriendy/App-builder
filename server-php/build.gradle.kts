plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// The PHP backend add-on: the normal template sources plus a static PHP binary shipped as lib/<abi>/libphp.so
// (see build-php.sh). Android may only execute programs that were installed as native libraries.
val abis = (findProperty("serverAbis") as String? ?: "arm64-v8a").split(",")

android {
    namespace = "app.webshell.runtime"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.placeholder.webapp"
        versionCode = 1
        versionName = "__VERSION_NAME__"
        minSdk = 26 // PHP needs libc functions that appeared in Android 8
        targetSdk = 34
        ndk { abiFilters += abis }
    }
    sourceSets.getByName("main") {
        manifest.srcFile("../template/src/main/AndroidManifest.xml")
        res.srcDirs("../template/src/main/res")
        java.srcDirs("../template/src/main/java", "../template/src/noads/java", "../template/src/server/java", "src/main/java")
        assets.srcDirs("src/main/assets", "../template/src/server/assets")
        jniLibs.srcDirs("src/main/jniLibs")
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

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.webkit:webkit:1.11.0")
}

// fail loudly instead of shipping an add-on without PHP in it
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("NativeLibs") }.configureEach {
    doFirst { for (abi in abis) check(file("src/main/jniLibs/$abi/libphp.so").exists()) { "Run server-php/build-php.sh $abi first" } }
}
