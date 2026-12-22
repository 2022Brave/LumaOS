package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class ExternalGuidanceParsingTest {
    private fun sample(
        pkg: String = "com.google.android.apps.maps",
        category: String? = "navigation",
        channel: String = "navigation_notification_channel",
        ongoing: Boolean = true,
        summary: Boolean = false,
        title: String = "450 m · Turn right onto NH 48",
        detail: String = "18 min · 12 km · ETA 14:35",
        time: Long = 100L
    ) = NotificationSample(pkg, "$pkg-nav", category, channel, ongoing, summary, title, detail, time)

    @Test fun recognizesLegacyMapmyIndiaPackage() {
        val g = GuidanceReducer.parse(sample(pkg = "com.mapmyindia.maps"))
        assertNotNull(g)
        assertEquals(Provider.MAPPLS, g?.provider)
    }

    @Test fun parsesTurnByTurnChannelWithoutCategory() {
        val g = GuidanceReducer.parse(sample(category = null, channel = "turn_by_turn_alerts", title = "Take the flyover", detail = "Delhi-Dehradun Expressway"))
        assertNotNull(g)
        assertEquals(Provider.GOOGLE, g?.provider)
    }

    @Test fun parsesIndianHighwayPhasingAndFlyoverFallback() {
        val g = GuidanceReducer.parse(sample(category = null, channel = "other", title = "Take the flyover in 300 m", detail = "Towards Haridwar"))
        assertNotNull(g)
        assertEquals(Provider.GOOGLE, g?.provider)
    }

    @Test fun extractsExplicitExternalTelemetryOnly() {
        val g = Guidance(Provider.GOOGLE, "k", "450 m · Turn right", "18 min · ETA 14:35", 1L)
        val t = parseExternalTelemetry(g)
        assertEquals("450 m", t.distanceLabel)
        assertEquals("18 min", t.durationLabel)
        assertEquals("14:35", t.etaLabel)

        val bare = Guidance(Provider.WAZE, "k2", "Follow route", "Via service road", 2L)
        val empty = parseExternalTelemetry(bare)
        assertNull(empty.distanceLabel)
        assertNull(empty.durationLabel)
        assertNull(empty.etaLabel)
    }

    @Test fun sessionExposesActiveProvidersWithoutBreakingExplicitFilter() {
        val samples = listOf(
            sample(pkg = "com.google.android.apps.maps", time = 10L),
            sample(pkg = "com.waze", time = 20L)
        )
        val filtered = GuidanceReducer.session(samples, preferred = Provider.MAPPLS)
        assertTrue(filtered.active)
        assertNull(filtered.guidance)
        assertEquals(setOf(Provider.GOOGLE, Provider.WAZE), filtered.activeProviders)

        val auto = GuidanceReducer.session(samples, preferred = null)
        assertEquals(Provider.WAZE, auto.guidance?.provider)
        assertEquals(setOf(Provider.GOOGLE, Provider.WAZE), auto.activeProviders)
    }

    @Test fun refreshHealthToleratesTransientFailuresBeforeClearing() {
        val health = GuidanceRefreshHealth(staleAfter = 3)
        assertFalse(health.failed())
        assertFalse(health.failed())
        health.recovered()
        assertFalse(health.failed())
        assertFalse(health.failed())
        assertTrue(health.failed())
    }
}
