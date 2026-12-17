package com.tileshell.core.data

/**
 * Health Connect seen from the rest of the app. The permissions and the rationale activity are
 * in the manifest only while the `tileshell.healthConnect` switch is on (a release decision,
 * see gradle.properties), so every Health Connect screen checks [ENABLED] first.
 */
object HealthConnectFeature {
    /** Switch, from gradle.properties → `tileshell.healthConnect`. */
    val ENABLED: Boolean = BuildConfig.HEALTH_CONNECT
}
