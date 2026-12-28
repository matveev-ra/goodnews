plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val updateRepository = providers.gradleProperty("goodNewsUpdateRepository").orElse("").get().trim()
require(updateRepository.isEmpty() || updateRepository.matches(Regex("[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+"))) {
    "goodNewsUpdateRepository must be a GitHub owner/repository"
}

android {
    namespace = "com.ramzez.goodnews"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ramzez.goodnews"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "GITHUB_UPDATE_REPOSITORY", "\"$updateRepository\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions { jvmTarget = "11" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.material3)
    implementation("com.google.code.gson:gson:2.10.1")
    testImplementation(libs.junit)
}
