package com.whatsavail.data

import com.whatsavail.BluetoothObservation
import com.whatsavail.WifiNetwork
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

class WifiObservationRepository(
    private val wifiDao: WifiObservationDao,
    private val bluetoothDao: BluetoothObservationDao,
    private val database: WhatsAvailDatabase
) {
    val history: Flow<List<WifiHistoryItem>> = wifiDao.observeHistory()
    val bluetoothHistory: Flow<List<BluetoothHistoryItem>> = bluetoothDao.observeHistory()
    val observationCount: Flow<Int> = combine(
        wifiDao.observeObservationCount(),
        bluetoothDao.observeObservationCount()
    ) { wifiCount, bluetoothCount -> wifiCount + bluetoothCount }

    suspend fun record(networks: List<WifiNetwork>) {
        if (networks.isEmpty()) return
        wifiDao.insertAll(
            networks.map { network ->
                WifiObservationEntity(
                    id = UUID.randomUUID().toString(),
                    localIdentifier = network.localIdentifier,
                    displayName = network.ssid,
                    rssiDbm = network.rssiDbm,
                    frequencyMhz = network.frequencyMhz,
                    securityLabel = network.security.label,
                    observedAtMillis = network.observedAtMillis
                )
            }
        )
    }

    suspend fun recordBluetooth(observations: List<BluetoothObservation>) {
        if (observations.isEmpty()) return
        bluetoothDao.insertAll(
            observations.map { observation ->
                BluetoothObservationEntity(
                    id = UUID.randomUUID().toString(),
                    localIdentifier = observation.localIdentifier,
                    kind = observation.kind.name,
                    displayName = observation.displayName,
                    rssiDbm = observation.rssiDbm,
                    serviceUuids = observation.serviceUuids.distinct().take(16).joinToString("|"),
                    observedAtMillis = observation.observedAtMillis
                )
            }
        )
    }

    suspend fun clearHistory() = database.clearAllObservations()
}
