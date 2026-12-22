package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class RecentDestinationsAndShortcutsTest {
    private val noida = Destination("Noida Sector 18", "Uttar Pradesh", Coordinates(28.5706, 77.3272))
    private val haridwar = Destination("Haridwar", "Uttarakhand", Coordinates(29.9457, 78.1642))

    @Test fun recordsMostRecentFirstDeduplicatesAndBounds() {
        var list = emptyList<Destination>()
        list = RecentDestinationsPolicy.record(list, noida)
        list = RecentDestinationsPolicy.record(list, haridwar)
        // Re-adding Noida moves it to front without duplicating
        list = RecentDestinationsPolicy.record(list, noida)
        assertEquals(2, list.size)
        assertEquals(noida.name, list.first().name)
        assertEquals(haridwar.name, list.last().name)

        // Enforce maximum bound of 10
        repeat(15) { i ->
            list = RecentDestinationsPolicy.record(list, Destination("Place $i", "", Coordinates(28.0 + i * 0.01, 77.0)))
        }
        assertEquals(RecentDestinationsPolicy.MAX_RECENTS, list.size)
        assertEquals("Place 14", list.first().name)
    }

    @Test fun ignoresBlankDestinationNames() {
        val result = RecentDestinationsPolicy.record(listOf(noida), Destination("   ", "", noida.point))
        assertEquals(1, result.size)
    }

    @Test fun findsHomeAndWorkByCategoryOrName() {
        val places = listOf(
            "Home" to noida,
            "Personal" to haridwar.copy(name = "Work")
        )
        assertEquals(noida, RecentDestinationsPolicy.findShortcut(places, "home"))
        assertEquals("Work", RecentDestinationsPolicy.findShortcut(places, "work")?.name)
        assertNull(RecentDestinationsPolicy.findShortcut(places, "Gym"))
    }

    @Test fun diagnosticsReportIsRedactedAndComplete() {
        val report = formatDiagnosticsReport(
            DiagnosticsInput(
                versionName = "2.8.0",
                versionCode = 37,
                androidRelease = "11",
                sdkInt = 28,
                abi = "arm64-v8a",
                cpuCores = 8,
                totalRamMb = 3814,
                lowRam = false,
                memoryPressure = false,
                screenPx = "1280x800",
                densityDpi = 288,
                refreshRatesHz = listOf(60f),
                currentRefreshHz = 60f,
                thermalStatus = null,
                powerSave = false,
                gpsPermission = true,
                gpsListeners = listOf("gps", "network"),
                notificationAccess = true,
                themeMode = "Dark",
                paletteName = "Škoda Signature",
                cockpitFamily = "Emerald Signature",
                musicStyle = "Immersive",
                motionLevel = 1,
                motionRefreshHz = 60f,
                automotiveOs = false
            )
        )
        assertTrue(report.contains("2.8.0 (code 37)"))
        assertTrue(report.contains("SDK 28"))
        assertTrue(report.contains("1280x800 @ 288 dpi"))
        assertTrue(report.contains("Thermal: not exposed"))
        assertTrue(report.contains("Notification access: connected"))
        assertFalse(report.contains("28.57"))
        assertFalse(report.contains("77.32"))
    }
}
