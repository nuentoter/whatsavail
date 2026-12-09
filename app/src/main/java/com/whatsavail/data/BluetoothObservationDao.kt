package com.whatsavail.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BluetoothObservationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(observations: List<BluetoothObservationEntity>)

    @Query(
        """
        SELECT
            localIdentifier,
            kind,
            (
                SELECT latest.displayName FROM bluetooth_observations AS latest
                WHERE latest.localIdentifier = bluetooth_observations.localIdentifier
                  AND latest.kind = bluetooth_observations.kind
                ORDER BY latest.observedAtMillis DESC, latest.id DESC LIMIT 1
            ) AS displayName,
            (
                SELECT latest.connectability FROM bluetooth_observations AS latest
                WHERE latest.localIdentifier = bluetooth_observations.localIdentifier
                  AND latest.kind = bluetooth_observations.kind
                ORDER BY latest.observedAtMillis DESC, latest.id DESC LIMIT 1
            ) AS connectability,
            MAX(observedAtMillis) AS lastSeenAtMillis,
            COUNT(*) AS sightingCount,
            (
                SELECT latest.rssiDbm FROM bluetooth_observations AS latest
                WHERE latest.localIdentifier = bluetooth_observations.localIdentifier
                  AND latest.kind = bluetooth_observations.kind
                ORDER BY latest.observedAtMillis DESC, latest.id DESC LIMIT 1
            ) AS lastRssiDbm,
            (
                SELECT latest.serviceUuids FROM bluetooth_observations AS latest
                WHERE latest.localIdentifier = bluetooth_observations.localIdentifier
                  AND latest.kind = bluetooth_observations.kind
                ORDER BY latest.observedAtMillis DESC, latest.id DESC LIMIT 1
            ) AS serviceUuids
        FROM bluetooth_observations
        GROUP BY localIdentifier, kind
        ORDER BY lastSeenAtMillis DESC
        """
    )
    fun observeHistory(): Flow<List<BluetoothHistoryItem>>

    @Query(
        """
        SELECT id, latitude, longitude, accuracyMeters,
               displayName AS label, kind AS sourceType, observedAtMillis
        FROM bluetooth_observations
        WHERE latitude IS NOT NULL AND longitude IS NOT NULL
        ORDER BY observedAtMillis DESC
        """
    )
    fun observeMapPoints(): Flow<List<ObservationMapPoint>>

    @Query("SELECT COUNT(*) FROM bluetooth_observations")
    fun observeObservationCount(): Flow<Int>

    @Query("DELETE FROM bluetooth_observations")
    suspend fun clearAll()
}
