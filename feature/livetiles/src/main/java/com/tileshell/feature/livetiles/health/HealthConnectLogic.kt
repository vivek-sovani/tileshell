package com.tileshell.feature.livetiles.health

/**
 * Health Connect, the pure part: what state the settings row is in, which kinds of data the
 * owner switched on, and which apps wrote what. No Android types, so it is unit-tested.
 * Decisions: design/mockups/health-connect/DECISIONS.md.
 */

/** The kinds of data the owner can switch on one by one (the connected screen's switches). */
enum class HcType(val label: String, val note: String) {
    STEPS("steps", "the steps your watch counted, merged with this phone's"),
    SLEEP("sleep", "sessions with their stages"),
    HEART_RATE("heart rate", "resting, through the day and during workouts"),
    WORKOUTS("workouts", "walks and runs, with distance, speed, calories and route"),
}

/** Health Connect on this phone, from `HealthConnectClient.getSdkStatus` and the Android version. */
enum class HcAvailability {
    /** Android 8: Health Connect does not exist, the row is not shown at all. */
    UNSUPPORTED,
    /** Android 9 to 13 without the Health Connect app: link to the Play Store. */
    NOT_INSTALLED,
    /** Installed but too old for this library: link to the Play Store. */
    UPDATE_NEEDED,
    AVAILABLE,
}

const val HC_SDK_UNAVAILABLE = 1
const val HC_SDK_UPDATE_REQUIRED = 2
const val HC_SDK_AVAILABLE = 3
/** Health Connect's own app needs Android 9 (API 28); TileShell's minSdk is 26. */
const val HC_MIN_API = 28

fun availabilityOf(sdkStatus: Int, apiLevel: Int): HcAvailability = when {
    apiLevel < HC_MIN_API -> HcAvailability.UNSUPPORTED
    sdkStatus == HC_SDK_AVAILABLE -> HcAvailability.AVAILABLE
    sdkStatus == HC_SDK_UPDATE_REQUIRED -> HcAvailability.UPDATE_NEEDED
    else -> HcAvailability.NOT_INSTALLED
}

/** What the "health connect" row in the hub's settings says and does. */
enum class HcRowState {
    /** No row (feature off, or Android 8). */
    HIDDEN,
    GET_APP,
    UPDATE_APP,
    /** Available, nothing allowed yet. */
    CONNECT,
    /** Some of the kinds the owner switched on were not allowed. */
    NEEDS_ACCESS,
    CONNECTED,
}

/**
 * [granted] = kinds with every read permission they need; [wanted] = kinds switched on. Connected
 * needs at least one granted; any wanted kind that is not granted makes it "needs access".
 */
fun rowState(enabled: Boolean, availability: HcAvailability, granted: Set<HcType>, wanted: Set<HcType>): HcRowState = when {
    !enabled -> HcRowState.HIDDEN
    availability == HcAvailability.UNSUPPORTED -> HcRowState.HIDDEN
    availability == HcAvailability.NOT_INSTALLED -> HcRowState.GET_APP
    availability == HcAvailability.UPDATE_NEEDED -> HcRowState.UPDATE_APP
    granted.isEmpty() -> HcRowState.CONNECT
    (wanted - granted).isNotEmpty() -> HcRowState.NEEDS_ACCESS
    else -> HcRowState.CONNECTED
}

/** One app that wrote data into Health Connect, and which of our kinds it wrote. */
data class HcSource(val packageName: String, val label: String, val types: Set<HcType>)

/** Groups "which packages wrote each kind" into one row per app, apps sorted by label. */
fun groupSources(origins: Map<HcType, Set<String>>, labelOf: (String) -> String): List<HcSource> {
    val byPackage = linkedMapOf<String, MutableSet<HcType>>()
    HcType.entries.forEach { type -> origins[type].orEmpty().forEach { pkg -> byPackage.getOrPut(pkg) { linkedSetOf() }.add(type) } }
    return byPackage.map { (pkg, types) -> HcSource(pkg, labelOf(pkg), types) }.sortedBy { it.label.lowercase() }
}

/** "steps, sleep and heart rate" style list for a source's second line. */
fun typesLine(types: Set<HcType>): String {
    val names = HcType.entries.filter { it in types }.map { it.label }
    return when (names.size) {
        0 -> "nothing yet"
        1 -> names[0]
        else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
    }
}

/** A readable name for a package nobody can label (not visible, uninstalled): its last part, capitalised. */
fun fallbackLabel(packageName: String): String =
    packageName.substringAfterLast('.').ifBlank { packageName }.replaceFirstChar { it.uppercase() }
