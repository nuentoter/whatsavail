package com.whatsavail

import org.junit.Assert.assertEquals
import org.junit.Test

class WifiSecurityClassifierTest {
    @Test
    fun openNetworkIsClassifiedAsUnencrypted() {
        assertEquals(WifiSecurity.OPEN, WifiSecurityClassifier.classify("[ESS]"))
    }

    @Test
    fun commonProtectedModesAreClassifiedAsSecured() {
        listOf(
            "[WPA2-PSK-CCMP][ESS]",
            "[WPA3-SAE-CCMP][ESS]",
            "[WEP][ESS]",
            "[OWE_TRANSITION][ESS]"
        ).forEach { capabilities ->
            assertEquals(
                "Expected secured for $capabilities",
                WifiSecurity.SECURED,
                WifiSecurityClassifier.classify(capabilities)
            )
        }
    }

    @Test
    fun missingCapabilitiesAreUnknown() {
        assertEquals(WifiSecurity.UNKNOWN, WifiSecurityClassifier.classify(null))
        assertEquals(WifiSecurity.UNKNOWN, WifiSecurityClassifier.classify(""))
    }
}
