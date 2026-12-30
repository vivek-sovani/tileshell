package com.tileshell.core.data

/**
 * The dock drawn over other apps by the accessibility service. A release decision
 * (gradle.properties → `tileshell.dockOverApps`): it is a new use of that service,
 * which Play has to be told about before it can ship.
 */
object DockOverAppsFeature {
    val ENABLED: Boolean = BuildConfig.DOCK_OVER_APPS
}
