package com.whatsavail.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WifiHistoryProjectionTest {
    @Test
    fun historyItemKeepsGroupedSightingCountAndLatestSignal() {
        val item = WifiHistoryItem(
            localIdentifier = "opaque-install-local-id",
            displayName = "Cafe Wi-Fi",
            securityLabel = "Secured",
            lastSeenAtMillis = 1_800_000_000_000,
            sightingCount = 4,
            lastRssiDbm = -52,
            frequencyMhz = 5180
        )

        assertEquals(4, item.sightingCount)
        assertEquals(-52, item.lastRssiDbm)
        assertEquals(5180, item.frequencyMhz)
    }
}
