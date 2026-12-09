package com.whatsavail.data

import androidx.room.ColumnInfo

data class BluetoothHistoryItem(
    val localIdentifier: String,
    val kind: String,
    val displayName: String,
    val connectability: String,
    @ColumnInfo(name = "lastSeenAtMillis") val lastSeenAtMillis: Long,
    @ColumnInfo(name = "sightingCount") val sightingCount: Int,
    @ColumnInfo(name = "lastRssiDbm") val lastRssiDbm: Int?,
    val serviceUuids: String
) {
    fun serviceUuidList(): List<String> =
        serviceUuids.split('|').filter(String::isNotBlank)
}
