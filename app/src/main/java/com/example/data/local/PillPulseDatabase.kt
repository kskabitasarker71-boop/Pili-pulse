package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MedicationEntity::class, DoseLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PillPulseDatabase : RoomDatabase() {
    abstract fun medicationDao(): MedicationDao

    companion object {
        const val DATABASE_NAME = "pillpulse.db"

        @Volatile
        private var instance: PillPulseDatabase? = null

        fun getInstance(context: Context): PillPulseDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PillPulseDatabase::class.java,
                    DATABASE_NAME
                ).build().also { instance = it }
            }
        }
    }
}
