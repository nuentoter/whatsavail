package com.whatsavail

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Bundle
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.whatsavail.data.AssessmentRecordDao
import com.whatsavail.data.BluetoothHistoryItem
import com.whatsavail.data.WifiHistoryItem
import com.whatsavail.data.WifiObservationRepository
import com.whatsavail.data.WhatsAvailDatabase
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.text.DateFormat
import java.util.Date

private enum class AppTab(val label: String, val marker: String) {
    Map("Map", "M"),
    Nearby("Nearby", "N"),
    History("History", "H"),
    Security("Security", "SEC"),
    Settings("Settings", "S")
}

class MainActivity : ComponentActivity() {
    private lateinit var wifiScanner: AndroidWifiScanner
    private lateinit var bluetoothScanner: AndroidBluetoothScanner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        HttpRequestUtil.setOkHttpClient(
            OkHttpClient.Builder()
                .cache(Cache(File(cacheDir, "map-tile-cache"), 64L * 1024L * 1024L))
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", "WhatsAvail/0.1.0 (Android local-first radio observation map)")
                        .build()
                    chain.proceed(request)
                }
                .build()
        )
        wifiScanner = AndroidWifiScanner(this)
        bluetoothScanner = AndroidBluetoothScanner(this)
        val database = WhatsAvailDatabase.getInstance(this)
        val repository = WifiObservationRepository(
            database.wifiObservationDao(),
            database.bluetoothObservationDao(),
            database
        )
        setContent {
            val preferences = remember { getSharedPreferences("appearance", MODE_PRIVATE) }
            var themeMode by remember { mutableStateOf(preferences.getString("mode", "system") ?: "system") }
            var colorTheme by remember { mutableStateOf(preferences.getString("palette", "ocean") ?: "ocean") }
            WhatsAvailTheme(themeMode, colorTheme) {
                WhatsAvailApp(
                    wifiScanner, bluetoothScanner, repository, database.assessmentRecordDao(),
                    themeMode, colorTheme
                ) { mode, palette ->
                    themeMode = mode
                    colorTheme = palette
                    preferences.edit().putString("mode", mode).putString("palette", palette).apply()
                }
            }
        }
    }

    override fun onStop() {
        wifiScanner.stop()
        bluetoothScanner.stop()
        super.onStop()
    }

    override fun onDestroy() {
        wifiScanner.close()
        bluetoothScanner.close()
        super.onDestroy()
    }
}

@Composable
private fun WhatsAvailApp(
    wifiScanner: AndroidWifiScanner,
    bluetoothScanner: AndroidBluetoothScanner,
    repository: WifiObservationRepository,
    assessmentDao: AssessmentRecordDao,
    themeMode: String,
    colorTheme: String,
    onAppearanceChange: (String, String) -> Unit
) {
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
                AppTab.Map -> MapPage(repository, wifiScanner, bluetoothScanner)
                AppTab.Nearby -> NearbyPage(wifiScanner, bluetoothScanner, repository)
                AppTab.History -> HistoryPage(repository)
                AppTab.Security -> SecurityPage(assessmentDao)
                AppTab.Settings -> SettingsPage(repository, themeMode, colorTheme, onAppearanceChange)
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
private fun NearbyPage(
    wifiScanner: AndroidWifiScanner,
    bluetoothScanner: AndroidBluetoothScanner,
    repository: WifiObservationRepository
) {
    val context = LocalContext.current
    val locationProvider = remember(context) { ObservationLocationProvider(context) }
    val scope = rememberCoroutineScope()
    var scanMessage by rememberSaveable {
        mutableStateOf("No Wi-Fi scan has been run yet.")
    }
    var isScanning by rememberSaveable { mutableStateOf(false) }
    var networks by remember { mutableStateOf(emptyList<WifiNetwork>()) }
    var bluetoothMessage by rememberSaveable { mutableStateOf("Bluetooth has not been scanned yet.") }
    var bluetoothObservations by remember { mutableStateOf(emptyList<BluetoothObservation>()) }
    var bluetoothScanning by rememberSaveable { mutableStateOf(false) }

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
                    val freshnessMessage = when {
                        !outcome.requestAccepted ->
                            "Android declined a fresh scan request (often due to scan throttling). Showing the latest results Android makes available; they may be cached."
                        !outcome.resultsUpdated ->
                            "Android did not report fresh results. The list may contain cached observations."
                        else -> "Wi-Fi results updated just now."
                    }
                    scanMessage = freshnessMessage
                    if (outcome.networks.isNotEmpty()) {
                        scope.launch {
                            runCatching { repository.record(outcome.networks, locationProvider.getRecentLocation()) }
                                .onSuccess {
                                    scanMessage = "$freshnessMessage Saved available sightings to local history."
                                }
                                .onFailure {
                                    scanMessage = "$freshnessMessage Could not save local history: ${it.message ?: "unknown database error"}"
                                }
                        }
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

    fun beginBluetoothScan() {
        if (android.os.Build.VERSION.SDK_INT < 31) {
            val locationManager = context.getSystemService(LocationManager::class.java)
            val locationEnabled = if (android.os.Build.VERSION.SDK_INT >= 28) {
                locationManager.isLocationEnabled
            } else {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
            if (!locationEnabled) {
                bluetoothMessage = "Turn on Location in Android settings before Bluetooth discovery on this Android version."
                return
            }
        }
        bluetoothObservations = emptyList()
        bluetoothScanning = true
        bluetoothMessage = "Scanning for Bluetooth advertisements and discoverable Classic devices…"
        bluetoothScanner.start { result ->
            bluetoothScanning = false
            result.fold(
                onSuccess = { outcome ->
                    bluetoothObservations = outcome.observations
                    bluetoothMessage = "${outcome.message} Found ${outcome.observations.size} device signal(s)."
                    if (outcome.observations.isNotEmpty()) {
                        scope.launch {
                            runCatching { repository.recordBluetooth(outcome.observations, locationProvider.getRecentLocation()) }
                                .onSuccess {
                                    bluetoothMessage += " Saved to local history."
                                }
                                .onFailure {
                                    bluetoothMessage += " Could not save history: ${it.message ?: "database error"}"
                                }
                        }
                    }
                },
                onFailure = { error ->
                    bluetoothMessage = error.message ?: "Bluetooth discovery could not be completed."
                }
            )
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it }
        if (granted) beginBluetoothScan()
        else bluetoothMessage = "Bluetooth scan and nearby-device permissions are needed for Bluetooth discovery. No pairing or connection is performed."
    }

    PageColumn {
        PageHeading("Nearby", "Discover Wi-Fi and Bluetooth signals visible to this phone.")
        InfoCard(
            "Privacy",
            "WhatsAvail reads nearby Wi-Fi scan metadata and Bluetooth advertisements/discovery results. It does not join networks, pair, connect, collect passwords, or inspect traffic. Radio addresses are transformed locally before storage."
        )

        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            InfoCard(
                "Why location permission?",
                "Android requires location permission for nearby Wi-Fi scan results. WhatsAvail does not upload your location or observations."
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

        InfoCard(
            "Bluetooth discovery",
            "Looks for BLE advertisements and Bluetooth Classic devices that are discoverable to this phone. BLE connectability is shown when Android reports it; Classic discovery does not prove that a device accepts connections. Connectable does not mean unprotected or pairing-free. WhatsAvail never pairs, connects, or probes."
        )
        Button(
            onClick = {
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    val required = arrayOf(
                        Manifest.permission.BLUETOOTH_SCAN,
                        Manifest.permission.BLUETOOTH_CONNECT
                    )
                    val missing = required.filter {
                        context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
                    }
                    if (missing.isEmpty()) beginBluetoothScan()
                    else bluetoothPermissionLauncher.launch(missing.toTypedArray())
                } else if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                } else {
                    beginBluetoothScan()
                }
            },
            enabled = !bluetoothScanning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (bluetoothScanning) "Scanning Bluetooth…" else "Scan nearby Bluetooth")
        }
        Text(
            bluetoothMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        bluetoothObservations.forEach { observation ->
            BluetoothObservationCard(observation)
        }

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
            "Open means unencrypted, not necessarily public. Signal strength is measured at this phone; a map pin marks the observation location, not the transmitter's exact position.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BluetoothObservationCard(observation: BluetoothObservation) {
    var showProbeDetails by remember { mutableStateOf(false) }
    if (showProbeDetails) {
        AlertDialog(
            onDismissRequest = { showProbeDetails = false },
            title = { Text("Passive Bluetooth probe") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Device: ${observation.displayName}")
                    Text("Radio: ${observation.kind.label}")
                    Text("Connectability: ${observation.connectability.label}")
                    Text("Advertised service UUIDs: ${if (observation.serviceUuids.isEmpty()) "None reported" else observation.serviceUuids.joinToString()}")
                    Text("Manufacturer company IDs: ${if (observation.manufacturerIds.isEmpty()) "None reported" else observation.manufacturerIds.joinToString { "0x%04X".format(it) }}")
                    Text("Authentication type: Unknown. Bluetooth discovery metadata cannot establish whether pairing, a PIN, or authentication is required.")
                    Text("This probe only examines metadata already received by Android. It does not connect, pair, challenge, or test access.")
                }
            },
            confirmButton = { TextButton(onClick = { showProbeDetails = false }) { Text("Close") } }
        )
    }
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
            Text(observation.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(observation.kind.label, style = MaterialTheme.typography.bodyMedium)
            Text(observation.connectability.label, style = MaterialTheme.typography.bodyMedium)
            observation.rssiDbm?.let { Text("$it dBm", style = MaterialTheme.typography.bodyMedium) }
            if (observation.serviceUuids.isNotEmpty()) {
                Text(
                    "${observation.serviceUuids.size} advertised service UUID(s)",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                "Observed ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(observation.observedAtMillis))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = { showProbeDetails = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Probe device")
            }
        }
    }
}

@Composable
private fun WifiNetworkCard(network: WifiNetwork) {
    var showProbeDetails by remember { mutableStateOf(false) }
    if (showProbeDetails) {
        AlertDialog(
            onDismissRequest = { showProbeDetails = false },
            title = { Text("Passive Wi-Fi probe") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Network: ${network.ssid}")
                    Text("Security classification: ${network.security.label}")
                    Text("Advertised capabilities: ${network.advertisedCapabilities}")
                    Text("Interpretation: ${WifiSecurityClassifier.describe(network.advertisedCapabilities)}")
                    Text("This is based on the access point's broadcast scan information. WhatsAvail does not attempt authentication or connect to the network.")
                }
            },
            confirmButton = { TextButton(onClick = { showProbeDetails = false }) { Text("Close") } }
        )
    }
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
            Button(onClick = { showProbeDetails = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Probe security")
            }
        }
    }
}

@Composable
private fun HistoryPage(repository: WifiObservationRepository) {
    val history by repository.history.collectAsState(initial = emptyList())
    val bluetoothHistory by repository.bluetoothHistory.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showClearConfirmation by rememberSaveable { mutableStateOf(false) }
    val totalSignals = history.size + bluetoothHistory.size

    PageColumn {
        PageHeading("History", "Wi-Fi and Bluetooth signals this phone has observed.")
        if (totalSignals == 0) {
            InfoCard("No saved observations yet", "Run a Wi-Fi or Bluetooth scan in Nearby. Results are stored only on this device.")
        } else {
            Text("$totalSignals known signal${if (totalSignals == 1) "" else "s"}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (history.isNotEmpty()) {
                Text("Wi-Fi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                history.forEach { item -> WifiHistoryCard(item) }
            }
            if (bluetoothHistory.isNotEmpty()) {
                Text("Bluetooth", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                bluetoothHistory.forEach { item -> BluetoothHistoryCard(item) }
            }
            Button(onClick = { showClearConfirmation = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Clear all local history")
            }
        }
    }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("Clear all local history?") },
            text = { Text("This permanently deletes saved Wi-Fi and Bluetooth sightings from this device. It does not change any radio or network settings.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirmation = false
                    scope.launch { repository.clearHistory() }
                }) { Text("Clear history") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirmation = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun BluetoothHistoryCard(item: BluetoothHistoryItem) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(item.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(if (item.kind == "BLE") "Bluetooth LE" else "Bluetooth Classic", style = MaterialTheme.typography.bodyMedium)
            Text(
                BluetoothConnectability.entries.firstOrNull { it.name == item.connectability }?.label
                    ?: BluetoothConnectability.UNKNOWN.label,
                style = MaterialTheme.typography.bodyMedium
            )
            item.lastRssiDbm?.let { Text("$it dBm", style = MaterialTheme.typography.bodyMedium) }
            Text("${item.sightingCount} sighting${if (item.sightingCount == 1) "" else "s"} · ${item.serviceUuidList().size} advertised service UUID(s)", style = MaterialTheme.typography.bodySmall)
            Text("Last seen ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.lastSeenAtMillis))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WifiHistoryCard(item: WifiHistoryItem) {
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
            Text(item.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "${item.securityLabel} · ${item.lastRssiDbm} dBm",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "${item.sightingCount} sighting${if (item.sightingCount == 1) "" else "s"} · ${item.frequencyMhz} MHz",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Last seen ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.lastSeenAtMillis))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MapPage(repository: WifiObservationRepository, wifiScanner: AndroidWifiScanner, bluetoothScanner: AndroidBluetoothScanner) {
    val context = LocalContext.current
    val mapPoints by repository.mapPoints.collectAsState(initial = emptyList())
    val locationProvider = remember(context) { ObservationLocationProvider(context) }
    var locationPermissionGranted by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    var currentLocation by remember { mutableStateOf<com.whatsavail.data.ObservationLocation?>(null) }
    var mapStyle by remember { mutableStateOf<Style?>(null) }
    var liveScanning by rememberSaveable { mutableStateOf(false) }
    var liveStatus by rememberSaveable { mutableStateOf("Live scanning is off.") }
    val scope = rememberCoroutineScope()
    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        liveScanning = true
        if (!grants.values.all { it }) liveStatus = "Bluetooth permission denied; Wi-Fi scanning may still run."
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        locationPermissionGranted =
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        currentLocation = if (locationPermissionGranted) locationProvider.getRecentLocation() else null
    }
    LaunchedEffect(Unit) {
        if (!locationPermissionGranted) {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            )
        } else {
            currentLocation = locationProvider.getRecentLocation()
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(liveScanning) {
        if (!liveScanning) return@LaunchedEffect
        liveStatus = "Live scanning · checking nearby radios…"
        while (liveScanning) {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    wifiScanner.start { result ->
                        result.onSuccess { outcome ->
                            if (outcome.networks.isNotEmpty()) scope.launch {
                                runCatching { repository.record(outcome.networks, locationProvider.getRecentLocation()) }
                            }
                            liveStatus = if (outcome.resultsUpdated) "Wi-Fi refreshed · " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
                                else "Wi-Fi may be cached · Android scan limits apply."
                        }.onFailure { if (liveScanning) liveStatus = it.message ?: "Wi-Fi scan unavailable." }
                    }
                } else liveStatus = "Location permission is required for Wi-Fi scan results."
                val bluetoothAllowed = android.os.Build.VERSION.SDK_INT < 31 ||
                    (context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED)
                if (bluetoothAllowed) {
                    bluetoothScanner.start { result ->
                        result.onSuccess { outcome ->
                            if (outcome.observations.isNotEmpty()) scope.launch {
                                runCatching { repository.recordBluetooth(outcome.observations, locationProvider.getRecentLocation()) }
                            }
                            liveStatus = outcome.message + " · " + outcome.observations.size + " Bluetooth signal(s)"
                        }.onFailure { if (liveScanning) liveStatus = it.message ?: "Bluetooth scan unavailable." }
                    }
                }
            }
            kotlinx.coroutines.delay(30_000L)
        }
    }
    val mapView = remember(context) {
        MapView(context).apply {
            onCreate(null)
            getMapAsync { map ->
                map.setStyle(Style.Builder().fromUri("asset://styles/osm-raster-style.json")) { loadedStyle ->
                    map.cameraPosition = CameraPosition.Builder()
                        .target(currentLocation?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(39.8283, -98.5795))
                        .zoom(if (currentLocation != null) 13.0 else 3.5)
                        .build()
                    mapStyle = loadedStyle
                }
            }
        }
    }

    LaunchedEffect(mapStyle, currentLocation) {
        val location = currentLocation ?: return@LaunchedEffect
        mapStyle ?: return@LaunchedEffect
        mapView.getMapAsync { map ->
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(location.latitude, location.longitude))
                .zoom(13.0)
                .build()
        }
    }

    LaunchedEffect(mapStyle, currentLocation) {
        val style = mapStyle ?: return@LaunchedEffect
        val location = currentLocation ?: return@LaunchedEffect
        val feature = JsonObject().apply {
            addProperty("type", "Feature")
            add("geometry", JsonObject().apply {
                addProperty("type", "Point")
                add("coordinates", JsonArray().apply {
                    add(location.longitude)
                    add(location.latitude)
                })
            })
        }
        val collection = JsonObject().apply {
            addProperty("type", "FeatureCollection")
            add("features", JsonArray().apply { add(feature) })
        }.toString()
        val source = style.getSourceAs<GeoJsonSource>("current-location-point")
        if (source == null) {
            style.addSource(GeoJsonSource("current-location-point", collection))
            style.addLayer(
                CircleLayer("current-location-circle", "current-location-point").withProperties(
                    PropertyFactory.circleColor("#2563EB"),
                    PropertyFactory.circleRadius(9f),
                    PropertyFactory.circleStrokeColor("#FFFFFF"),
                    PropertyFactory.circleStrokeWidth(2.5f)
                )
            )
        } else {
            source.setGeoJson(collection)
        }
    }

    LaunchedEffect(mapStyle, mapPoints) {
        val style = mapStyle ?: return@LaunchedEffect
        val collection = JsonObject().apply {
            addProperty("type", "FeatureCollection")
            add("features", JsonArray().apply {
                mapPoints.forEach { point ->
                    add(JsonObject().apply {
                        addProperty("type", "Feature")
                        add("geometry", JsonObject().apply {
                            addProperty("type", "Point")
                            add("coordinates", JsonArray().apply {
                                add(point.longitude)
                                add(point.latitude)
                            })
                        })
                        add("properties", JsonObject().apply {
                            addProperty("label", point.label)
                            addProperty("sourceType", point.sourceType)
                            addProperty("observedAtMillis", point.observedAtMillis)
                            point.accuracyMeters?.let { addProperty("accuracyMeters", it) }
                        })
                    })
                }
            })
        }.toString()
        val source = style.getSourceAs<GeoJsonSource>("observation-points")
        if (source == null) {
            style.addSource(GeoJsonSource("observation-points", collection))
            style.addLayer(
                CircleLayer("observation-circles", "observation-points").withProperties(
                    PropertyFactory.circleColor("#2563EB"),
                    PropertyFactory.circleRadius(6f),
                    PropertyFactory.circleStrokeColor("#FFFFFF"),
                    PropertyFactory.circleStrokeWidth(1.5f)
                )
            )
        } else {
            source.setGeoJson(collection)
        }
    }

    DisposableEffect(mapView, lifecycle) {
        var started = false
        var resumed = false
        var destroyed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    if (!started) { mapView.onStart(); started = true }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (!started) { mapView.onStart(); started = true }
                    if (!resumed) { mapView.onResume(); resumed = true }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (resumed) { mapView.onPause(); resumed = false }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (resumed) { mapView.onPause(); resumed = false }
                    if (started) { mapView.onStop(); started = false }
                }
                Lifecycle.Event.ON_DESTROY -> {
                    if (resumed) { mapView.onPause(); resumed = false }
                    if (started) { mapView.onStop(); started = false }
                    mapView.onDestroy()
                    destroyed = true
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (!destroyed) {
                if (resumed) mapView.onPause()
                if (started) mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        Surface(
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(10.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shape = MaterialTheme.shapes.medium
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = {
                        if (liveScanning) {
                            liveScanning = false
                            wifiScanner.stop()
                            bluetoothScanner.stop()
                            liveStatus = "Live scanning stopped."
                        } else if (android.os.Build.VERSION.SDK_INT >= 31) {
                            val required = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                            val missing = required.filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
                            if (missing.isEmpty()) liveScanning = true else bluetoothPermissionLauncher.launch(missing.toTypedArray())
                        } else liveScanning = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (liveScanning) "Stop live map scanning" else "Start live map scanning") }
                Text(liveStatus, style = MaterialTheme.typography.labelMedium)
                Text(
                    "Runs only while WhatsAvail is open. Android may throttle Wi-Fi refreshes; pins show observation locations, not exact transmitter positions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!locationPermissionGranted) {
            Card(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Location access is off", style = MaterialTheme.typography.titleMedium)
                    Text("Allow location to center the map on this phone and attach recent observation coordinates. Your location stays on this device.", style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = {
                            locationPermissionLauncher.launch(
                                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Allow location access") }
                }
            }
        } else if (currentLocation == null) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = MaterialTheme.shapes.small
            ) {
                Text("Location allowed · waiting for a recent fix", modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            shape = MaterialTheme.shapes.small
        ) {
            Text(
                "${mapPoints.size} mapped sightings · pins show where this phone observed signals",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelSmall
            )
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .clickable {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/copyright")))
                },
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            shape = MaterialTheme.shapes.small
        ) {
            Text(
                "© OpenStreetMap contributors",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun SettingsPage(repository: WifiObservationRepository, themeMode: String, colorTheme: String, onAppearanceChange: (String, String) -> Unit) {
    val context = LocalContext.current
    val observationCount by repository.observationCount.collectAsState(initial = 0)
    var locationPermissionGranted by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        locationPermissionGranted =
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }
    val bluetoothPermissionsGranted = android.os.Build.VERSION.SDK_INT < 31 ||
        (context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED)
    fun openAndroidAppSettings() {
        context.startActivity(
            Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        )
    }
    PageColumn {
        PageHeading("Settings", "Privacy and app preferences.")
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Text("Display mode", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (value, label) ->
                        TextButton(onClick = { onAppearanceChange(value, colorTheme) }) {
                            Text(if (themeMode == value) "✓ $label" else label)
                        }
                    }
                }
                Text("Color theme", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("ocean" to "Ocean", "forest" to "Forest", "sunset" to "Sunset", "violet" to "Violet").forEach { (value, label) ->
                        TextButton(onClick = { onAppearanceChange(themeMode, value) }) {
                            Text(if (colorTheme == value) "✓ $label" else label)
                        }
                    }
                }
                Text("Changes apply immediately and are saved on this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        InfoCard(
            "Stored on this device",
            "WhatsAvail has no account, cloud sync, crowdsourced database, analytics, or advertising SDK."
        )
        InfoCard(
            "Local observation history",
            "$observationCount saved Wi-Fi and Bluetooth observation records. Clear them together from the History tab."
        )
        InfoCard(
            "No background scanning",
            "Scanning is started by you and runs only while the app is in the foreground."
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Permissions", style = MaterialTheme.typography.titleMedium)
                Text("Location: ${if (locationPermissionGranted) "Allowed" else "Not allowed"}", style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = {
                        locationPermissionLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (locationPermissionGranted) "Manage location permission" else "Grant location permission")
                }
                Text("Nearby devices: ${if (bluetoothPermissionsGranted) "Allowed" else "Not granted yet"}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Android asks for Bluetooth access when you start a Bluetooth scan. Use Android app settings to review or change any permission.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { openAndroidAppSettings() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Android app settings")
                }
            }
        }
    }
}
