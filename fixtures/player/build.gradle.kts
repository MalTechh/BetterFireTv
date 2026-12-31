plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}
android {
    namespace = "fixture.player"
    compileSdk = 35
    defaultConfig { applicationId = providers.gradleProperty("fixtureId").getOrElse("fixture.player"); minSdk = 25; targetSdk = 34; versionCode = 1; versionName = "fixture" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
