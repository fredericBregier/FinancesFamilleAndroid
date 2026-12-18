plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "org.famille.finances.android"
    compileSdk = 37 // AGP 9.5 supporte jusqu'à l'API 37 ; adapte à ton SDK installé

    defaultConfig {
        applicationId = "org.famille.finances.android"
        minSdk = 26
        targetSdk = 36
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    implementation(libs.slf4j.api)
    implementation(libs.jackson.databind)
    implementation(libs.jackson.jsr310)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)
    testImplementation(libs.assertj)
    testRuntimeOnly(libs.slf4j.simple)
}