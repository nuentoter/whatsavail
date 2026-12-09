package com.whatsavail

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private enum class AppTab(val label: String, val marker: String) {
    Map("Map", "M"),
    Nearby("Nearby", "N"),
    History("History", "H"),
    Settings("Settings", "S")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                WhatsAvailApp()
            }
        }
    }
}

@Composable
private fun WhatsAvailApp() {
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
                AppTab.Nearby -> NearbyPlaceholder()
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
private fun NearbyPlaceholder() {
    PageColumn {
        PageHeading("Nearby", "Discover Wi-Fi and Bluetooth signals.")
        InfoCard(
            "Ready when you are",
            "The next milestone adds a user-started Wi-Fi scan. Bluetooth discovery will follow after that."
        )
        Text(
            "No scan has been run yet.",
            style = MaterialTheme.typography.bodyMedium,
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
            "Once discovery and local storage are implemented, sightings will appear here. You will be able to review and clear your local history."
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
            "Scanning will be started by you and will run only while the app is in the foreground."
        )
        InfoCard(
            "Permissions",
            "Wi-Fi, Bluetooth, and location permissions will be requested only when their features are introduced and explained."
        )
    }
}
