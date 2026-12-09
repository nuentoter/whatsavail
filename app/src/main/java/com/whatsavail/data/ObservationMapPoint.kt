package com.whatsavail.data

data class ObservationLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?
)

data class ObservationMapPoint(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val label: String,
    val sourceType: String,
    val observedAtMillis: Long
)
