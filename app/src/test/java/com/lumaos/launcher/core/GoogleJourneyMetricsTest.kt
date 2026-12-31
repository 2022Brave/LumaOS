package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test

class GoogleJourneyMetricsTest {
    @Test fun rejectsUnknownAndInvalidProviderEstimates() {
        assertNull(GoogleJourneyMetrics.from(-1,0))
        assertNull(GoogleJourneyMetrics.from(100,-1))
        assertNull(GoogleJourneyMetrics.from(100,Int.MAX_VALUE))
    }
    @Test fun keepsActualProviderValuesAndRoundsTimeUp() {
        val m=GoogleJourneyMetrics.from(450,61)!!
        assertEquals(450,m.meters)
        assertEquals(61,m.seconds)
        assertEquals("450 m",m.distanceLabel())
        assertEquals("2 min",m.durationLabel())
    }
    @Test fun formatsLongDurations() {
        assertEquals("1 h 5 min",GoogleJourneyMetrics.from(5000,3900)!!.durationLabel())
    }
}
