package com.tileshell.feature.livetiles.health

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthConnectLogicTest {
    @Test fun androidEightHasNoHealthConnect() {
        assertEquals(HcAvailability.UNSUPPORTED, availabilityOf(HC_SDK_AVAILABLE, 27))
        assertEquals(HcAvailability.UNSUPPORTED, availabilityOf(HC_SDK_UNAVAILABLE, 26))
    }

    @Test fun availabilityFollowsTheSdkStatusFromAndroidNine() {
        assertEquals(HcAvailability.NOT_INSTALLED, availabilityOf(HC_SDK_UNAVAILABLE, 28))
        assertEquals(HcAvailability.UPDATE_NEEDED, availabilityOf(HC_SDK_UPDATE_REQUIRED, 30))
        assertEquals(HcAvailability.AVAILABLE, availabilityOf(HC_SDK_AVAILABLE, 34))
    }

    @Test fun rowIsHiddenWhenTheSwitchIsOffOrAndroidIsTooOld() {
        assertEquals(HcRowState.HIDDEN, rowState(false, HcAvailability.AVAILABLE, emptySet(), HcType.entries.toSet()))
        assertEquals(HcRowState.HIDDEN, rowState(true, HcAvailability.UNSUPPORTED, emptySet(), HcType.entries.toSet()))
    }

    @Test fun rowStatesFollowWhatIsAllowed() {
        val all = HcType.entries.toSet()
        assertEquals(HcRowState.GET_APP, rowState(true, HcAvailability.NOT_INSTALLED, emptySet(), all))
        assertEquals(HcRowState.UPDATE_APP, rowState(true, HcAvailability.UPDATE_NEEDED, emptySet(), all))
        assertEquals(HcRowState.CONNECT, rowState(true, HcAvailability.AVAILABLE, emptySet(), all))
        assertEquals(HcRowState.NEEDS_ACCESS, rowState(true, HcAvailability.AVAILABLE, setOf(HcType.STEPS), all))
        assertEquals(HcRowState.CONNECTED, rowState(true, HcAvailability.AVAILABLE, all, all))
    }

    @Test fun aKindSwitchedOffDoesNotMakeItNeedAccess() {
        val granted = setOf(HcType.STEPS, HcType.SLEEP)
        assertEquals(HcRowState.CONNECTED, rowState(true, HcAvailability.AVAILABLE, granted, granted))
    }

    @Test fun sourcesAreGroupedPerAppAndSortedByName() {
        val rows = groupSources(
            mapOf(
                HcType.STEPS to setOf("com.sec.android.app.shealth", "com.fitbit.FitbitMobile"),
                HcType.SLEEP to setOf("com.fitbit.FitbitMobile"),
                HcType.HEART_RATE to setOf("com.fitbit.FitbitMobile"),
            ),
        ) { if (it.contains("fitbit")) "Fitbit" else "Samsung Health" }
        assertEquals(listOf("Fitbit", "Samsung Health"), rows.map { it.label })
        assertEquals(setOf(HcType.STEPS, HcType.SLEEP, HcType.HEART_RATE), rows[0].types)
        assertEquals(setOf(HcType.STEPS), rows[1].types)
    }

    @Test fun typesLineReadsAsAList() {
        assertEquals("nothing yet", typesLine(emptySet()))
        assertEquals("steps", typesLine(setOf(HcType.STEPS)))
        assertEquals("steps and sleep", typesLine(setOf(HcType.SLEEP, HcType.STEPS)))
        assertEquals("steps, sleep and heart rate", typesLine(setOf(HcType.HEART_RATE, HcType.SLEEP, HcType.STEPS)))
    }

    @Test fun anUnknownPackageGetsAReadableName() {
        assertEquals("Healthdata", fallbackLabel("com.google.android.apps.healthdata"))
        assertEquals("Foo", fallbackLabel("foo"))
    }

    @Test fun choicesRoundTrip() {
        assertEquals(HcType.entries.toSet(), decodeTypes(null))
        assertEquals(emptySet<HcType>(), decodeTypes(""))
        val some = setOf(HcType.SLEEP, HcType.WORKOUTS)
        assertEquals(some, decodeTypes(encodeTypes(some)))
        assertEquals(setOf(HcType.STEPS), decodeTypes("STEPS,GONE"))
    }
}
