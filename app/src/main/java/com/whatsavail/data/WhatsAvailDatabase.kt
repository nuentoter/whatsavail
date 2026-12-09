package com.whatsavail.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction

@Database(
    entities = [WifiObservationEntity::class, BluetoothObservationEntity::class, AssessmentRecordEntity::class],
    version = 5,
    exportSchema = false
)
abstract class WhatsAvailDatabase : RoomDatabase() {
    abstract fun wifiObservationDao(): WifiObservationDao
    abstract fun bluetoothObservationDao(): BluetoothObservationDao
    abstract fun assessmentRecordDao(): AssessmentRecordDao

    suspend fun clearAllObservations() {
        withTransaction {
            wifiObservationDao().clearAll()
            bluetoothObservationDao().clearAll()
        }
    }

    companion object {
        @Volatile
        private var instance: WhatsAvailDatabase? = null

        fun getInstance(context: Context): WhatsAvailDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WhatsAvailDatabase::class.java,
                    "whatsavail-local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
    }
}
