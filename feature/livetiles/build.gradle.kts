plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.tileshell.feature.livetiles"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    // Health Connect switch (gradle.properties → tileshell.healthConnect): permissions, the Health
    // Connect package query and the rationale activity, merged only while it is on.
    if (providers.gradleProperty("tileshell.healthConnect").orNull?.toBoolean() == true) {
        listOf("debug", "release").forEach { type ->
            sourceSets.getByName(type).manifest.srcFile("src/healthConnect/AndroidManifest.xml")
        }
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:design")) // TileIcons for the media-control buttons

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.media) // MediaBrowserServiceCompat for Android Auto
    // "ask to start a walk": walking detection, and the on-phone step history for what was walked before the tap
    implementation(libs.play.services.location)
    implementation(libs.play.services.fitness)
    implementation(libs.androidx.health.connect.client) // Health Connect (tileshell.healthConnect switch)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    // Real org.json for unit tests (the android.jar stub throws); exercises the
    // Open-Meteo weather parsers.
    testImplementation("org.json:json:20240303")
}
