package com.whatsavail.data

import androidx.room.ColumnInfo

data class WifiHistoryItem(
    val localIdentifier: String,
    val displayName: String,
    val securityLabel: String,
    @ColumnInfo(name = "lastSeenAtMillis") val lastSeenAtMillis: Long,
    @ColumnInfo(name = "sightingCount") val sightingCount: Int,
    @ColumnInfo(name = "lastRssiDbm") val lastRssiDbm: Int,
    val frequencyMhz: Int
)
