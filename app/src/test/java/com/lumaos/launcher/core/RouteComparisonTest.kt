package com.lumaos.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class RouteComparisonTest {
    @Test fun compactDistanceLabelHandlesSubKmAndKmAccurately() {
        assertEquals("0 m", compactDistanceLabel(-5.0, Locale.US))
        assertEquals("0 m", compactDistanceLabel(Double.NaN, Locale.US))
        assertEquals("450 m", compactDistanceLabel(450.0, Locale.US))
        assertEquals("999 m", compactDistanceLabel(999.0, Locale.US))
        assertEquals("1.0 km", compactDistanceLabel(1000.0, Locale.US))
        assertEquals("4.3 km", compactDistanceLabel(4260.0, Locale.US))
    }

    @Test fun routeComparisonLabelFormatsHonestDeltas() {
        assertEquals("Same time", routeComparisonLabel(1800.0, 20_000.0, 1820.0, 20_050.0, Locale.US))
        assertEquals("+5 min · +2.4 km", routeComparisonLabel(2100.0, 22_400.0, 1800.0, 20_000.0, Locale.US))
        assertEquals("-3 min · -1.5 km", routeComparisonLabel(1620.0, 18_500.0, 1800.0, 20_000.0, Locale.US))
        assertEquals("+2 min", routeComparisonLabel(1920.0, 20_030.0, 1800.0, 20_000.0, Locale.US))
    }
}
