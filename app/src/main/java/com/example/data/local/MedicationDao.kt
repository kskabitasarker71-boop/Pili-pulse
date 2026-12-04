package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications ORDER BY active DESC, createdAtMillis ASC")
    fun observeAllMedications(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM dose_logs ORDER BY dateKey DESC, scheduledTime ASC")
    fun observeAllDoseLogs(): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM medications ORDER BY id ASC")
    suspend fun getAllMedicationsOnce(): List<MedicationEntity>

    @Query("SELECT * FROM dose_logs ORDER BY id ASC")
    suspend fun getAllDoseLogsOnce(): List<DoseLogEntity>

    @Query("SELECT * FROM medications WHERE id = :id LIMIT 1")
    suspend fun getMedicationById(id: Long): MedicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedication(medication: MedicationEntity): Long

    @Update
    suspend fun updateMedication(medication: MedicationEntity)

    @Query("DELETE FROM medications WHERE id = :id")
    suspend fun deleteMedicationById(id: Long)

    @Query(
        "SELECT * FROM dose_logs WHERE medicationId = :medicationId AND dateKey = :dateKey AND scheduledTime = :scheduledTime LIMIT 1"
    )
    suspend fun getDoseLog(
        medicationId: Long,
        dateKey: String,
        scheduledTime: String
    ): DoseLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDoseLog(log: DoseLogEntity): Long

    @Query(
        "DELETE FROM dose_logs WHERE medicationId = :medicationId AND dateKey = :dateKey AND scheduledTime = :scheduledTime"
    )
    suspend fun deleteDoseLog(
        medicationId: Long,
        dateKey: String,
        scheduledTime: String
    )

    @Query("UPDATE medications SET stockCount = MAX(0, stockCount + :delta) WHERE id = :medicationId")
    suspend fun adjustStock(medicationId: Long, delta: Int)

    @Query("DELETE FROM dose_logs")
    suspend fun clearAllDoseLogs()

    @Query("DELETE FROM medications")
    suspend fun clearAllMedications()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedications(medications: List<MedicationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDoseLogs(logs: List<DoseLogEntity>)

    @Transaction
    suspend fun replaceAllData(
        medications: List<MedicationEntity>,
        logs: List<DoseLogEntity>
    ) {
        clearAllDoseLogs()
        clearAllMedications()
        if (medications.isNotEmpty()) {
            insertMedications(medications)
        }
        if (logs.isNotEmpty()) {
            insertDoseLogs(logs)
        }
    }
}
