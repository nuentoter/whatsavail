package com.whatsavail.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "wifi_observations",
    indices = [
        Index(value = ["localIdentifier", "observedAtMillis"], unique = true),
        Index(value = ["observedAtMillis"])
    ]
)
data class WifiObservationEntity(
    @PrimaryKey val id: String,
    val localIdentifier: String,
    val displayName: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val securityLabel: String,
    val observedAtMillis: Long,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?
)
