package com.whatsavail.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WifiObservationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(observations: List<WifiObservationEntity>)

    @Query(
        """
        SELECT
            localIdentifier,
            (
                SELECT latest.displayName FROM wifi_observations AS latest
                WHERE latest.localIdentifier = wifi_observations.localIdentifier
                ORDER BY latest.observedAtMillis DESC, latest.id DESC LIMIT 1
            ) AS displayName,
            (
                SELECT latest.securityLabel FROM wifi_observations AS latest
                WHERE latest.localIdentifier = wifi_observations.localIdentifier
                ORDER BY latest.observedAtMillis DESC, latest.id DESC LIMIT 1
            ) AS securityLabel,
            MAX(observedAtMillis) AS lastSeenAtMillis,
            COUNT(*) AS sightingCount,
            (
                SELECT latest.rssiDbm FROM wifi_observations AS latest
                WHERE latest.localIdentifier = wifi_observations.localIdentifier
                ORDER BY latest.observedAtMillis DESC, latest.id DESC LIMIT 1
            ) AS lastRssiDbm,
            (
                SELECT latest.frequencyMhz FROM wifi_observations AS latest
                WHERE latest.localIdentifier = wifi_observations.localIdentifier
                ORDER BY latest.observedAtMillis DESC, latest.id DESC LIMIT 1
            ) AS frequencyMhz
        FROM wifi_observations
        GROUP BY localIdentifier
        ORDER BY lastSeenAtMillis DESC
        """
    )
    fun observeHistory(): Flow<List<WifiHistoryItem>>

    @Query(
        """
        SELECT id, latitude, longitude, accuracyMeters,
               displayName AS label, 'Wi-Fi' AS sourceType, observedAtMillis
        FROM wifi_observations
        WHERE latitude IS NOT NULL AND longitude IS NOT NULL
        ORDER BY observedAtMillis DESC
        """
    )
    fun observeMapPoints(): Flow<List<ObservationMapPoint>>

    @Query("SELECT COUNT(*) FROM wifi_observations")
    fun observeObservationCount(): Flow<Int>

    @Query("DELETE FROM wifi_observations")
    suspend fun clearAll()
}
