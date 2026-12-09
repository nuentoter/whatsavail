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

    fun describe(capabilities: String?): String {
        if (capabilities.isNullOrBlank() || capabilities.startsWith("Not reported", ignoreCase = true)) {
            return "Android did not provide security capability details."
        }
        val value = capabilities.uppercase()
        val modes = buildList {
            if ("SAE" in value) add("WPA3-Personal (SAE)")
            if ("PSK" in value) add("WPA/WPA2-Personal (PSK)")
            if ("EAP" in value || "IEEE8021X" in value) add("Enterprise authentication (802.1X/EAP)")
            if ("WEP" in value) add("WEP (legacy)")
            if ("OWE" in value) add("Enhanced Open (OWE)")
            if ("DPP" in value) add("Device Provisioning Protocol (DPP)")
            if ("WAPI" in value) add("WAPI")
        }
        return when {
            modes.isNotEmpty() -> modes.distinct().joinToString()
            securityMarkers.any(value::contains) -> "Secured network; the advertised flags do not identify a supported authentication mode."
            else -> "Open network; no authentication mode was advertised in the scan capabilities."
        }
    }
}
