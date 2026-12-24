plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.kapt")
}
val testAppId = "ca-app-pub-3940256099942544~3347511713"
val testBanner = "ca-app-pub-3940256099942544/9214589741"
val testInterstitial = "ca-app-pub-3940256099942544/1033173712"
val releaseAppId = providers.gradleProperty("VERSOME_ADMOB_APP_ID").orElse(testAppId)
val releaseBanner = providers.gradleProperty("VERSOME_ADMOB_BANNER_ID").orElse(testBanner)
val releaseInterstitial = providers.gradleProperty("VERSOME_ADMOB_INTERSTITIAL_ID").orElse(testInterstitial)
android {
    namespace = "fi.vladi.versome"
    compileSdk = 36
    defaultConfig {
        applicationId = "fi.vladi.versome"
        minSdk = 26
        targetSdk = 36
        versionCode = 19
        versionName = "0.15.0-cinematic"
        manifestPlaceholders["admobAppId"] = releaseAppId.get()
        buildConfigField("String", "ADMOB_BANNER_ID", "\""+releaseBanner.get()+"\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\""+releaseInterstitial.get()+"\"")
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".cinematic"
            versionNameSuffix = "-debug"
            manifestPlaceholders["admobAppId"] = testAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\""+testBanner+"\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\""+testInterstitial+"\"")
        }
        getByName("release") { isMinifyEnabled = false }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    kapt("androidx.room:room-compiler:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("com.google.android.gms:play-services-ads:25.5.0")
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")
    implementation("com.google.mlkit:face-detection:16.1.7")
    implementation("androidx.camera:camera-core:1.6.2")
    implementation("androidx.camera:camera-camera2:1.6.2")
    implementation("androidx.camera:camera-lifecycle:1.6.2")
    implementation("androidx.camera:camera-view:1.6.2")
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    testImplementation("junit:junit:4.13.2")
}
val guardRelease by tasks.registering {
    doLast {
        // This is a deliberately incomplete prototype. Release remains blocked until its gates are reviewed.
        error("VersoMe is a development prototype. Complete content, artwork, localization, ads and release review first.")
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(guardRelease) }
