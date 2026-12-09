package com.whatsavail

object WifiSecurityClassifier {
    private val securityMarkers = listOf(
        "WEP", "WPA", "RSN", "SAE", "OWE", "EAP", "DPP", "WAPI"
    )

    fun classify(capabilities: String?): WifiSecurity {
        if (capabilities.isNullOrBlank()) return WifiSecurity.UNKNOWN
        val normalized = capabilities.uppercase()
        return if (securityMarkers.any(normalized::contains)) {
            WifiSecurity.SECURED
        } else {
            WifiSecurity.OPEN
        }
    }
}
