package com.whatsavail

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import com.whatsavail.data.ObservationLocation

/**
 * Uses only a recent Android last-known fix. It does not request continuous updates,
 * start background tracking, or prevent observations from being saved without a fix.
 */
class ObservationLocationProvider(context: Context) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(LocationManager::class.java)

    fun getRecentLocation(): ObservationLocation? {
        if (
            appContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            appContext.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) return null

        val now = System.currentTimeMillis()
        val candidates = buildList {
            for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
                try {
                    locationManager.getLastKnownLocation(provider)?.let(::add)
                } catch (_: SecurityException) {
                    // Permission can be revoked while the app is open.
                } catch (_: IllegalArgumentException) {
                    // Provider is not available on this device.
                }
            }
        }
        val best = candidates
            .filter { now - it.time in 0..MAX_LOCATION_AGE_MILLIS }
            .maxByOrNull(Location::getTime)
            ?: return null

        return ObservationLocation(
            latitude = best.latitude,
            longitude = best.longitude,
            accuracyMeters = if (best.hasAccuracy()) best.accuracy else null,
            capturedAtMillis = best.time
        )
    }

    private companion object {
        const val MAX_LOCATION_AGE_MILLIS = 10 * 60 * 1000L
    }
}
