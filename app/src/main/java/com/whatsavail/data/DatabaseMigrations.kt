package com.whatsavail.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS bluetooth_observations (
                id TEXT NOT NULL,
                localIdentifier TEXT NOT NULL,
                kind TEXT NOT NULL,
                displayName TEXT NOT NULL,
                rssiDbm INTEGER,
                serviceUuids TEXT NOT NULL,
                observedAtMillis INTEGER NOT NULL,
                PRIMARY KEY(id)
            )
            """.trimIndent()
        )
        database.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS
            index_bluetooth_observations_localIdentifier_kind_observedAtMillis
            ON bluetooth_observations(localIdentifier, kind, observedAtMillis)
            """.trimIndent()
        )
        database.execSQL(
            """
            CREATE INDEX IF NOT EXISTS
            index_bluetooth_observations_observedAtMillis
            ON bluetooth_observations(observedAtMillis)
            """.trimIndent()
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE wifi_observations ADD COLUMN latitude REAL")
        database.execSQL("ALTER TABLE wifi_observations ADD COLUMN longitude REAL")
        database.execSQL("ALTER TABLE wifi_observations ADD COLUMN accuracyMeters REAL")
        database.execSQL("ALTER TABLE bluetooth_observations ADD COLUMN latitude REAL")
        database.execSQL("ALTER TABLE bluetooth_observations ADD COLUMN longitude REAL")
        database.execSQL("ALTER TABLE bluetooth_observations ADD COLUMN accuracyMeters REAL")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE bluetooth_observations ADD COLUMN connectability TEXT NOT NULL DEFAULT 'UNKNOWN'"
        )
    }
}


val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS assessment_records (
                id TEXT NOT NULL,
                startedAtMillis INTEGER NOT NULL,
                completedAtMillis INTEGER,
                officerReference TEXT NOT NULL,
                venueZone TEXT NOT NULL,
                authorizationReference TEXT NOT NULL,
                assessmentMode TEXT NOT NULL,
                radioType TEXT NOT NULL,
                deviceLocalIdentifier TEXT,
                deviceDisplayName TEXT,
                findingCode TEXT NOT NULL,
                technicalResult TEXT NOT NULL,
                connectionState TEXT NOT NULL,
                serviceUuids TEXT NOT NULL,
                previousRecordDigest TEXT NOT NULL,
                recordDigest TEXT NOT NULL,
                PRIMARY KEY(id)
            )
            """.trimIndent()
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_assessment_records_startedAtMillis ON assessment_records(startedAtMillis)"
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_assessment_records_deviceLocalIdentifier ON assessment_records(deviceLocalIdentifier)"
        )
    }
}
