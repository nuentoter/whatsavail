package com.whatsavail

enum class WifiSecurity(val label: String) {
    OPEN("Open / unencrypted"),
    SECURED("Secured"),
    UNKNOWN("Security unknown")
}

data class WifiNetwork(
    val localIdentifier: String,
    val ssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val security: WifiSecurity,
    val observedAtMillis: Long,
    val advertisedCapabilities: String = "Not reported"
)
