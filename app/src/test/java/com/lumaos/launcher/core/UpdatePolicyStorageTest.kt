package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyStorageTest {
    @Test fun storageCheckEnforcesHeadroom() {
        val apk = 66_000_000L
        assertFalse(hasEnoughStorage(apk, apk, copies = 1))
        assertTrue(hasEnoughStorage(apk + 25_000_000L, apk, copies = 1))
        assertFalse(hasEnoughStorage(apk * 2, apk, copies = 2))
        assertTrue(hasEnoughStorage(apk * 2 + 25_000_000L, apk, copies = 2))
        assertFalse(hasEnoughStorage(-1L, apk))
        assertFalse(hasEnoughStorage(100_000_000L, 0L))
    }

    @Test fun releaseNotesStripInternalMetadataAndTruncate() {
        val raw = """
            LumaOS versionCode: 36

            Independent signed OTA release.

            • Improved Google Maps live guidance
            • Fixed daylight theme contrast

            Commit: abcdef123456
        """.trimIndent()
        val cleaned = cleanReleaseNotes(raw)
        assertFalse(cleaned.contains("versionCode"))
        assertFalse(cleaned.contains("Independent signed OTA release."))
        assertFalse(cleaned.contains("Commit:"))
        assertTrue(cleaned.contains("Improved Google Maps live guidance"))
        assertTrue(cleaned.contains("Fixed daylight theme contrast"))

        val longText = "A".repeat(200)
        val truncated = cleanReleaseNotes(longText, maxChars = 50)
        assertEquals(50, truncated.length)
        assertTrue(truncated.endsWith("…"))
    }

    @Test fun downloadReasonMessagesAreHumanReadable() {
        assertTrue(formatDownloadReason(1006).contains("storage", ignoreCase = true))
        assertTrue(formatDownloadReason(2).contains("network", ignoreCase = true))
        assertTrue(formatDownloadReason(3).contains("Wi-Fi", ignoreCase = true))
        assertTrue(formatDownloadReason(1008).contains("interrupted", ignoreCase = true))
        assertTrue(formatDownloadReason(99999).isNotBlank())
    }
}
