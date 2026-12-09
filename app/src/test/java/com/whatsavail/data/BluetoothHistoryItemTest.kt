package com.whatsavail.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BluetoothHistoryItemTest {
    @Test
    fun serviceUuidListParsesStoredValues() {
        val item = BluetoothHistoryItem(
            localIdentifier = "opaque",
            kind = "BLE",
            displayName = "Sensor",
            lastSeenAtMillis = 100L,
            sightingCount = 3,
            lastRssiDbm = -61,
            serviceUuids = "0000180f-0000-1000-8000-00805f9b34fb|0000180a-0000-1000-8000-00805f9b34fb",
            connectability = "CONNECTABLE"
        )

        assertEquals(
            listOf(
                "0000180f-0000-1000-8000-00805f9b34fb",
                "0000180a-0000-1000-8000-00805f9b34fb"
            ),
            item.serviceUuidList()
        )
        assertEquals("CONNECTABLE", item.connectability)
    }

    @Test
    fun emptyServiceUuidStorageProducesEmptyList() {
        val item = BluetoothHistoryItem(
            localIdentifier = "opaque",
            kind = "CLASSIC",
            displayName = "Bluetooth device",
            lastSeenAtMillis = 100L,
            sightingCount = 1,
            lastRssiDbm = null,
            serviceUuids = "",
            connectability = "DISCOVERABLE"
        )

        assertEquals(emptyList<String>(), item.serviceUuidList())
    }
}
