package com.lumaos.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceRoundingAndOtaStorageTest {
    @Test fun voicePlannerRoundsLongerDistancesToFiftyMetres() {
        val planner = VoicePlanner()
        assertEquals("In 600 metres, Turn left", planner.prompt(Progress(nextInstruction = "Turn left", turnDistanceM = 612.0, gpsLost = false, stepIndex = 1)))
        assertEquals("In 150 metres, Turn left", planner.prompt(Progress(nextInstruction = "Turn left", turnDistanceM = 154.0, gpsLost = false, stepIndex = 1)))
        assertEquals("Turn left", planner.prompt(Progress(nextInstruction = "Turn left", turnDistanceM = 28.0, gpsLost = false, stepIndex = 1)))
    }

    @Test fun sharedPartitionHeadroomRequiresTwoCopiesPlusSafetyMargin() {
        val apkBytes = 66_000_000L
        assertTrue(hasEnoughStorage(availableBytes = 100_000_000L, apkSizeBytes = apkBytes, copies = 1))
        assertFalse(hasEnoughStorage(availableBytes = 100_000_000L, apkSizeBytes = apkBytes, copies = 2))
        assertTrue(hasEnoughStorage(availableBytes = 160_000_000L, apkSizeBytes = apkBytes, copies = 2))
    }
}
