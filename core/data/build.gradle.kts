plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.tileshell.core.data"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        // gradle.properties → tileshell.taskReminders; see TaskReminders.ENABLED.
        val taskReminders = providers.gradleProperty("tileshell.taskReminders").orNull?.toBoolean() ?: true
        buildConfigField("boolean", "TASK_REMINDERS", taskReminders.toString())
        // gradle.properties → tileshell.hubTasks / tileshell.hubEntries; see HubTasks and HubEntries.
        val hubTasks = providers.gradleProperty("tileshell.hubTasks").orNull?.toBoolean() ?: false
        val hubEntries = providers.gradleProperty("tileshell.hubEntries").orNull?.toBoolean() ?: false
        buildConfigField("boolean", "HUB_TASKS", hubTasks.toString())
        buildConfigField("boolean", "HUB_ENTRIES", hubEntries.toString())
        // gradle.properties → tileshell.healthConnect; see HealthConnectFeature.
        val healthConnect = providers.gradleProperty("tileshell.healthConnect").orNull?.toBoolean() ?: false
        buildConfigField("boolean", "HEALTH_CONNECT", healthConnect.toString())
        // gradle.properties → tileshell.dockOverApps; see DockOverAppsFeature.
        val dockOverApps = providers.gradleProperty("tileshell.dockOverApps").orNull?.toBoolean() ?: false
        buildConfigField("boolean", "DOCK_OVER_APPS", dockOverApps.toString())
    }

    buildTypes {
        // gradle.properties → tileshell.keyboard (release builds; debug always has the
        // keyboard, as the app module does); see KeyboardFeature.ENABLED.
        val keyboard = providers.gradleProperty("tileshell.keyboard").orNull?.toBoolean() ?: false
        getByName("debug") { buildConfigField("boolean", "KEYBOARD", "true") }
        getByName("release") { buildConfigField("boolean", "KEYBOARD", keyboard.toString()) }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

// Export Room schemas for migration tracking / future versioned migrations.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    // Real org.json for unit tests (the android.jar stub throws "not mocked").
    // BackupManager serializes/deserializes JSON in the core data layer.
    testImplementation("org.json:json:20240303")
    // runTest, for the suspend/concurrent behaviour in QuoteCache — its whole
    // point is de-duplicating *concurrent* callers, which needs a real
    // coroutine test scope to exercise.
    testImplementation(libs.kotlinx.coroutines.test)
}
