package com.example.backup

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.backupDataStore: DataStore<Preferences> by preferencesDataStore(name = "pillpulse_backup_prefs")

data class BackupMetadata(
    val lastBackupAtMillis: Long = 0L,
    val lastBackupLabel: String = ""
)

class BackupPreferences(private val context: Context) {
    private val keyLastAt = longPreferencesKey("last_backup_at")
    private val keyLastLabel = stringPreferencesKey("last_backup_label")

    val metadata: Flow<BackupMetadata> = context.backupDataStore.data.map { prefs ->
        BackupMetadata(
            lastBackupAtMillis = prefs[keyLastAt] ?: 0L,
            lastBackupLabel = prefs[keyLastLabel] ?: ""
        )
    }

    suspend fun recordBackup(timestampMillis: Long, label: String) {
        context.backupDataStore.edit { prefs ->
            prefs[keyLastAt] = timestampMillis
            prefs[keyLastLabel] = label
        }
    }
}
