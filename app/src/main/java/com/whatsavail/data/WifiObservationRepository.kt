package com.whatsavail.data

import com.whatsavail.LocalIdentifierHasher
import com.whatsavail.WifiNetwork
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class WifiObservationRepository(
    private val dao: WifiObservationDao,
    private val identifierHasher: LocalIdentifierHasher = LocalIdentifierHasher()
) {
    val history: Flow<List<WifiHistoryItem>> = dao.observeHistory()
    val observationCount: Flow<Int> = dao.observeObservationCount()

    suspend fun record(networks: List<WifiNetwork>) {
        if (networks.isEmpty()) return
        dao.insertAll(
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

    suspend fun clearHistory() = dao.clearAll()
}
