package com.example

import android.app.Application
import com.example.backup.BackupPreferences
import com.example.data.MedicationRepository
import com.example.data.local.PillPulseDatabase
import com.example.notifications.NotificationHelper

class PillPulseApplication : Application() {
    val database: PillPulseDatabase by lazy { PillPulseDatabase.getInstance(this) }
    val repository: MedicationRepository by lazy { MedicationRepository(database.medicationDao()) }
    val backupPreferences: BackupPreferences by lazy { BackupPreferences(this) }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
    }
}
