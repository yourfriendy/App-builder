plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The generated apps are built from the :template module. Its release APK is embedded into this app
// as assets/template.apk, and the on-device builder patches + signs a copy of it for every build.
val templateAssetsDir = layout.buildDirectory.dir("generated/templateAssets")
val embedTemplate = tasks.register<Copy>("embedTemplate") {
    dependsOn(":template:assemblePlainRelease", ":template:assembleAdsRelease")
    from(rootProject.layout.projectDirectory.dir("template/build/outputs/apk/plain/release")) {
        include("*.apk")
        rename { "template.apk" }
    }
    from(rootProject.layout.projectDirectory.dir("template/build/outputs/apk/ads/release")) {
        include("*.apk")
        rename { "template-ads.apk" }
    }
    into(templateAssetsDir)
    doLast {
        for (name in listOf("template.apk", "template-ads.apk")) check(templateAssetsDir.get().file(name).asFile.exists()) { "$name was not produced by :template" }
    }
}
// every task that packages assets must wait for the template
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("Assets") }.configureEach { dependsOn(embedTemplate) }

val releaseKeystore: String? = System.getenv("KEYSTORE_PATH")
// CI sets VERSION_CODE (the workflow run number); the in-app updater compares it with the latest release tag v1.0.<VERSION_CODE>.
val ciBuild = (System.getenv("VERSION_CODE") ?: "1").toInt()

android {
    namespace = "com.webapkbuilder.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.webapkbuilder.app"
        minSdk = 26
        targetSdk = 34
        versionCode = ciBuild
        versionName = "1.0.$ciBuild"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // Without a keystore (no secrets) the release APK is signed with the debug key so it still installs.
            signingConfig = signingConfigs.getByName(if (releaseKeystore != null) "release" else "debug")
        }
    }
    sourceSets.getByName("main").assets.srcDir(templateAssetsDir)
    sourceSets.getByName("main").assets.srcDir(rootProject.layout.projectDirectory.dir("samples")) // backend starter projects

    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES", "META-INF/INDEX.LIST")
    }
    lint { checkReleaseBuilds = false; abortOnError = false }
}

dependencies {
    implementation(project(":core"))

    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.webkit:webkit:1.11.0")
}
