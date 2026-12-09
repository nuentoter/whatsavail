package com.whatsavail.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WifiObservationEntity::class],
    version = 1,
    exportSchema = false
)
abstract class WhatsAvailDatabase : RoomDatabase() {
    abstract fun wifiObservationDao(): WifiObservationDao

    companion object {
        @Volatile
        private var instance: WhatsAvailDatabase? = null

        fun getInstance(context: Context): WhatsAvailDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WhatsAvailDatabase::class.java,
                    "whatsavail-local.db"
                ).build().also { instance = it }
            }
    }
}
