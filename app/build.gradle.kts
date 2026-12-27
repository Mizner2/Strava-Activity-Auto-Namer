// app/build.gradle.kts
import java.util.Properties

plugins {
    // AGP 9 has built-in Kotlin, so don't add org.jetbrains.kotlin.android
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun secret(key: String): String {
    val value = localProps.getProperty(key) ?: System.getenv(key) ?: ""
    return "\"${value.trim()}\""
}

android {
    namespace = "com.example.stravaautonamer"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.stravaautonamer"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "STRAVA_CLIENT_ID", secret("STRAVA_CLIENT_ID"))
        buildConfigField("String", "STRAVA_CLIENT_SECRET", secret("STRAVA_CLIENT_SECRET"))
        buildConfigField("String", "STRAVA_REDIRECT_URI", "\"stravaautonamer://localhost\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.browser)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons.core)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.retrofit)
    implementation(libs.retrofit.moshi)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.moshi)
    ksp(libs.moshi.codegen)

    implementation(libs.reorderable)

    testImplementation(libs.junit)
}
