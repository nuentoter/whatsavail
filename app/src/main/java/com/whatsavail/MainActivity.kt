package com.whatsavail

import android.Manifest
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

private enum class AppTab(val label: String, val marker: String) {
    Map("Map", "M"),
    Nearby("Nearby", "N"),
    History("History", "H"),
    Settings("Settings", "S")
}

class MainActivity : ComponentActivity() {
    private lateinit var wifiScanner: AndroidWifiScanner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifiScanner = AndroidWifiScanner(this)
        setContent {
            MaterialTheme {
                WhatsAvailApp(wifiScanner)
            }
        }
    }

    override fun onStop() {
        wifiScanner.stop()
        super.onStop()
    }

    override fun onDestroy() {
        wifiScanner.close()
        super.onDestroy()
    }
}

@Composable
private fun WhatsAvailApp(wifiScanner: AndroidWifiScanner) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Map) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Text(tab.marker, fontWeight = FontWeight.Bold) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            when (selectedTab) {
                AppTab.Map -> MapPlaceholder()
                AppTab.Nearby -> NearbyPage(wifiScanner)
                AppTab.History -> HistoryPlaceholder()
                AppTab.Settings -> SettingsPlaceholder()
            }
        }
    }
}

@Composable
private fun PageColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        content()
    }
}

@Composable
private fun PageHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InfoCard(title: String, description: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun NearbyPage(wifiScanner: AndroidWifiScanner) {
    val context = LocalContext.current
    var scanMessage by rememberSaveable {
        mutableStateOf("No Wi-Fi scan has been run yet.")
    }
    var isScanning by rememberSaveable { mutableStateOf(false) }
    var networks by rememberSaveable { mutableStateOf(emptyList<WifiNetwork>()) }

    fun beginScan() {
        val locationManager = context.getSystemService(LocationManager::class.java)
        val locationEnabled = if (android.os.Build.VERSION.SDK_INT >= 28) {
            locationManager.isLocationEnabled
        } else {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }

        if (!locationEnabled) {
            scanMessage = "Turn on Location in Android settings before scanning. Android requires it to provide nearby Wi-Fi scan results."
            return
        }

        val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)
        if (!wifiManager.isWifiEnabled) {
            scanMessage = "Wi-Fi is turned off. Turn it on, then scan again."
            return
        }

        isScanning = true
        scanMessage = "Requesting a Wi-Fi scan from Android…"
        wifiScanner.start { result ->
            isScanning = false
            result.fold(
                onSuccess = { outcome ->
                    networks = outcome.networks
                    scanMessage = when {
                        !outcome.requestAccepted ->
                            "Android declined a fresh scan request (often due to scan throttling). Showing the latest results Android makes available; they may be cached."
                        !outcome.resultsUpdated ->
                            "Android did not report fresh results. The list may contain cached observations."
                        else -> "Wi-Fi results updated just now."
                    }
                },
                onFailure = { error ->
                    scanMessage = error.message ?: "The Wi-Fi scan could not be completed."
                }
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) beginScan()
        else scanMessage = "Location permission is needed for Android Wi-Fi scan results. You can still use the other app sections."
    }

    PageColumn {
        PageHeading("Nearby", "Discover Wi-Fi signals visible to this phone.")
        InfoCard(
            "Privacy",
            "WhatsAvail reads Android's Wi-Fi scan metadata only. It does not connect to networks, collect passwords, or inspect network traffic. No raw access-point address is shown or saved."
        )

        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            InfoCard(
                "Why location permission?",
                "Android requires location permission for nearby Wi-Fi scan results. WhatsAvail uses an available phone location only in a later mapping feature; denying it prevents Wi-Fi discovery on this Android version."
            )
            Button(
                onClick = {
                    permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Grant location permission")
            }
        } else {
            Button(
                onClick = { beginScan() },
                enabled = !isScanning,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isScanning) "Scanning…" else "Scan nearby Wi-Fi")
            }
        }

        Text(
            scanMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (networks.isNotEmpty()) {
            Text(
                "${networks.size} access point${if (networks.size == 1) "" else "s"}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            networks.forEach { network ->
                WifiNetworkCard(network)
            }
        } else if (!isScanning && scanMessage != "No Wi-Fi scan has been run yet.") {
            InfoCard(
                "No results to show",
                "Android may have returned no nearby networks, or it may have withheld fresh results because of scan throttling. Try again later."
            )
        }

        Text(
            "Open means unencrypted, not necessarily public. Signal strength is measured at this phone; a future map pin will mark the observation location, not the transmitter's exact position.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WifiNetworkCard(network: WifiNetwork) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(network.ssid, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(network.security.label, style = MaterialTheme.typography.bodyMedium)
                Text("${network.rssiDbm} dBm", style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                "${network.frequencyMhz} MHz · observed ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(network.observedAtMillis))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MapPlaceholder() {
    PageColumn {
        PageHeading("WhatsAvail", "See the wireless signals around you.")
        InfoCard(
            "Your local signal map",
            "The map will show where this phone observed nearby signals. A marker represents the observation location, not the exact transmitter location."
        )
        InfoCard(
            "Map coming in milestone 5",
            "WhatsAvail will use the OpenStreetMap ecosystem with visible map attribution."
        )
        Text(
            "Local-only by design. Observations stay on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HistoryPlaceholder() {
    PageColumn {
        PageHeading("History", "Your previously observed signals.")
        InfoCard(
            "Nothing recorded yet",
            "Wi-Fi discovery is now available, but local history and saved sightings arrive in milestone 4."
        )
    }
}

@Composable
private fun SettingsPlaceholder() {
    PageColumn {
        PageHeading("Settings", "Privacy and app preferences.")
        InfoCard(
            "Stored on this device",
            "WhatsAvail has no account, cloud sync, crowdsourced database, analytics, or advertising SDK."
        )
        InfoCard(
            "No background scanning",
            "Scanning is started by you and runs only while the app is in the foreground."
        )
        InfoCard(
            "Permissions",
            "Wi-Fi discovery uses Android's location permission because the platform requires it for scan results. Bluetooth permissions will be requested when Bluetooth discovery is introduced."
        )
    }
}
