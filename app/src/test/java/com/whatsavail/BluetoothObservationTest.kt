package com.whatsavail

import org.junit.Assert.assertEquals
import org.junit.Test

class BluetoothObservationTest {
    @Test
    fun radioKindsRemainDistinct() {
        assertEquals("Bluetooth LE", BluetoothRadioKind.BLE.label)
        assertEquals("Bluetooth Classic", BluetoothRadioKind.CLASSIC.label)
    }

    @Test
    fun observationDoesNotRequireNameRssiOrLocation() {
        val observation = BluetoothObservation(
            localIdentifier = "opaque-id",
            displayName = "Unnamed BLE device",
            kind = BluetoothRadioKind.BLE,
            rssiDbm = null,
            serviceUuids = emptyList(),
            connectability = BluetoothConnectability.UNKNOWN,
            observedAtMillis = 1_800_000_000_000
        )
        assertEquals(null, observation.rssiDbm)
        assertEquals(emptyList<String>(), observation.serviceUuids)
        assertEquals(BluetoothConnectability.UNKNOWN, observation.connectability)
    }
}
