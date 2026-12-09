package com.whatsavail.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bluetooth_observations",
    indices = [
        Index(value = ["localIdentifier", "kind", "observedAtMillis"], unique = true),
        Index(value = ["observedAtMillis"])
    ]
)
data class BluetoothObservationEntity(
    @PrimaryKey val id: String,
    val localIdentifier: String,
    val kind: String,
    val displayName: String,
    val rssiDbm: Int?,
    val serviceUuids: String,
    @ColumnInfo(defaultValue = "'UNKNOWN'") val connectability: String,
    val observedAtMillis: Long,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?
)
