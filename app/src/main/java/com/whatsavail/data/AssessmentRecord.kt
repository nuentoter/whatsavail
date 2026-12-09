package com.whatsavail.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Append-only local record of an officer-led screening action.
 * Technical findings are observations, not automatic legal conclusions.
 */
@Entity(
    tableName = "assessment_records",
    indices = [Index(value = ["startedAtMillis"]), Index(value = ["deviceLocalIdentifier"])]
)
data class AssessmentRecordEntity(
    @PrimaryKey val id: String,
    val startedAtMillis: Long,
    val completedAtMillis: Long?,
    val officerReference: String,
    val venueZone: String,
    val authorizationReference: String,
    val assessmentMode: String,
    val radioType: String,
    val deviceLocalIdentifier: String?,
    val deviceDisplayName: String?,
    val findingCode: String,
    val technicalResult: String,
    val connectionState: String,
    val serviceUuids: String,
    val previousRecordDigest: String,
    val recordDigest: String
)

@Dao
interface AssessmentRecordDao {
    @Insert
    suspend fun append(record: AssessmentRecordEntity)

    @Query("SELECT * FROM assessment_records ORDER BY startedAtMillis DESC")
    fun observeAll(): Flow<List<AssessmentRecordEntity>>

    @Query("SELECT COUNT(*) FROM assessment_records")
    fun observeCount(): Flow<Int>

    @Query("SELECT recordDigest FROM assessment_records ORDER BY startedAtMillis DESC, id DESC LIMIT 1")
    suspend fun latestDigest(): String?
}

enum class AssessmentMode(val label: String) {
    PASSIVE("Passive screening"),
    AUTHORIZED_READ_ONLY("Authorized read-only assessment"),
    VENUE_MANAGED_NOTIFICATION("Venue-managed notification test")
}

enum class AssessmentFinding(val label: String) {
    DETECTED("Device detected"),
    CONNECTION_ATTEMPTED("Connection attempted"),
    CONNECTED("Connection established"),
    SERVICES_DISCOVERED("Services discovered"),
    AUTHENTICATION_REQUIRED("Authentication required"),
    READ_ONLY_ACCESS_CONFIRMED("Read-only service access confirmed"),
    INCONCLUSIVE("Assessment inconclusive"),
    NOT_ASSESSED("Not assessed")
}

enum class EvidenceConfidence(val label: String) {
    OBSERVED("Observed"),
    ANDROID_REPORTED("Reported by Android"),
    VERIFIED_BY_OFFICER("Verified by officer"),
    UNVERIFIED("Unverified")
}


object AssessmentRecordFactory {
    fun create(
        id: String,
        startedAtMillis: Long,
        completedAtMillis: Long?,
        officerReference: String,
        venueZone: String,
        authorizationReference: String,
        assessmentMode: AssessmentMode,
        radioType: String,
        deviceLocalIdentifier: String?,
        deviceDisplayName: String?,
        finding: AssessmentFinding,
        technicalResult: String,
        connectionState: String,
        serviceUuids: List<String>,
        previousRecordDigest: String
    ): AssessmentRecordEntity {
        val normalizedUuids = serviceUuids.distinct().sorted()
        val fields = listOf(
            id, startedAtMillis.toString(), completedAtMillis?.toString().orEmpty(),
            officerReference, venueZone, authorizationReference, assessmentMode.name,
            radioType, deviceLocalIdentifier.orEmpty(), deviceDisplayName.orEmpty(),
            finding.name, technicalResult, connectionState, normalizedUuids.joinToString(","),
            previousRecordDigest
        )
        val canonical = fields.joinToString("") { "${it.length}:$it" }
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        return AssessmentRecordEntity(
            id = id,
            startedAtMillis = startedAtMillis,
            completedAtMillis = completedAtMillis,
            officerReference = officerReference,
            venueZone = venueZone,
            authorizationReference = authorizationReference,
            assessmentMode = assessmentMode.name,
            radioType = radioType,
            deviceLocalIdentifier = deviceLocalIdentifier,
            deviceDisplayName = deviceDisplayName,
            findingCode = finding.name,
            technicalResult = technicalResult,
            connectionState = connectionState,
            serviceUuids = normalizedUuids.joinToString(","),
            previousRecordDigest = previousRecordDigest,
            recordDigest = digest
        )
    }
}
