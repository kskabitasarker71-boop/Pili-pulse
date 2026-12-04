package com.example.data

import com.example.data.local.DoseLogEntity
import com.example.data.local.DoseStatus
import com.example.data.local.MedicationDao
import com.example.data.local.MedicationEntity
import com.example.data.local.ScheduleFrequency
import com.example.util.CalendarDay
import com.example.util.ReminderTime
import kotlinx.coroutines.flow.Flow

data class ScheduledDose(
    val medication: MedicationEntity,
    val dateKey: String,
    val reminderTime: ReminderTime,
    val status: DoseStatus,
    val actionTimeMillis: Long?
)

enum class DayAdherenceState {
    NONE,
    UPCOMING,
    ALL_TAKEN,
    PARTIAL,
    MISSED
}

class MedicationRepository(private val dao: MedicationDao) {

    val medications: Flow<List<MedicationEntity>> = dao.observeAllMedications()
    val doseLogs: Flow<List<DoseLogEntity>> = dao.observeAllDoseLogs()

    suspend fun getAllMedicationsOnce(): List<MedicationEntity> = dao.getAllMedicationsOnce()

    suspend fun getAllDoseLogsOnce(): List<DoseLogEntity> = dao.getAllDoseLogsOnce()

    suspend fun getMedicationById(id: Long): MedicationEntity? = dao.getMedicationById(id)

    suspend fun saveMedication(medication: MedicationEntity): Long {
        return if (medication.id == 0L) {
            dao.insertMedication(medication)
        } else {
            dao.updateMedication(medication)
            medication.id
        }
    }

    suspend fun toggleMedicationActive(medication: MedicationEntity) {
        dao.updateMedication(medication.copy(active = !medication.active))
    }

    suspend fun deleteMedication(id: Long) {
        dao.deleteMedicationById(id)
    }

    suspend fun refillMedication(id: Long, addedPills: Int) {
        if (addedPills > 0) {
            dao.adjustStock(id, addedPills)
        }
    }

    suspend fun markDoseTaken(medicationId: Long, dateKey: String, scheduledTime: String) {
        val med = dao.getMedicationById(medicationId) ?: return
        val existing = dao.getDoseLog(medicationId, dateKey, scheduledTime)
        val previousStatus = existing?.let { DoseStatus.fromRaw(it.status) } ?: DoseStatus.PENDING

        dao.upsertDoseLog(
            DoseLogEntity(
                id = existing?.id ?: 0L,
                medicationId = medicationId,
                dateKey = dateKey,
                scheduledTime = scheduledTime,
                status = DoseStatus.TAKEN.name,
                actionTimeMillis = System.currentTimeMillis()
            )
        )

        if (previousStatus != DoseStatus.TAKEN) {
            dao.adjustStock(medicationId, -med.doseAmount.coerceAtLeast(1))
        }
    }

    suspend fun markDoseSkipped(medicationId: Long, dateKey: String, scheduledTime: String) {
        val med = dao.getMedicationById(medicationId) ?: return
        val existing = dao.getDoseLog(medicationId, dateKey, scheduledTime)
        val previousStatus = existing?.let { DoseStatus.fromRaw(it.status) } ?: DoseStatus.PENDING

        dao.upsertDoseLog(
            DoseLogEntity(
                id = existing?.id ?: 0L,
                medicationId = medicationId,
                dateKey = dateKey,
                scheduledTime = scheduledTime,
                status = DoseStatus.SKIPPED.name,
                actionTimeMillis = System.currentTimeMillis()
            )
        )

        if (previousStatus == DoseStatus.TAKEN) {
            dao.adjustStock(medicationId, med.doseAmount.coerceAtLeast(1))
        }
    }

    suspend fun resetDoseToPending(medicationId: Long, dateKey: String, scheduledTime: String) {
        val med = dao.getMedicationById(medicationId) ?: return
        val existing = dao.getDoseLog(medicationId, dateKey, scheduledTime) ?: return
        val previousStatus = DoseStatus.fromRaw(existing.status)

        dao.deleteDoseLog(medicationId, dateKey, scheduledTime)

        if (previousStatus == DoseStatus.TAKEN) {
            dao.adjustStock(medicationId, med.doseAmount.coerceAtLeast(1))
        }
    }

    suspend fun replaceAllData(medications: List<MedicationEntity>, logs: List<DoseLogEntity>) {
        dao.replaceAllData(medications, logs)
    }

    companion object {
        fun isMedicationScheduledOn(med: MedicationEntity, day: CalendarDay): Boolean {
            if (!med.active) return false
            val start = CalendarDay.fromDateKey(med.startDateKey) ?: return false
            if (day < start) return false
            val end = med.endDateKey?.let { CalendarDay.fromDateKey(it) }
            if (end != null && day > end) return false

            return when (ScheduleFrequency.fromRaw(med.frequency)) {
                ScheduleFrequency.DAILY -> true
                ScheduleFrequency.SPECIFIC_DAYS -> {
                    val allowedDays = med.daysOfWeekCsv.split(",")
                        .mapNotNull { it.trim().toIntOrNull() }
                        .toSet()
                    day.dayOfWeekIso() in allowedDays
                }
                ScheduleFrequency.INTERVAL -> {
                    val step = med.intervalDays.coerceAtLeast(1)
                    val diff = start.daysUntil(day)
                    diff >= 0 && diff % step == 0
                }
            }
        }

        fun buildScheduleForDay(
            medications: List<MedicationEntity>,
            doseLogs: List<DoseLogEntity>,
            day: CalendarDay
        ): List<ScheduledDose> {
            val dateKey = day.toDateKey()
            val logsByKey = doseLogs
                .filter { it.dateKey == dateKey }
                .associateBy { "${it.medicationId}_${it.scheduledTime}" }

            val doses = mutableListOf<ScheduledDose>()
            for (med in medications) {
                if (!isMedicationScheduledOn(med, day)) continue
                val times = ReminderTime.parseList(med.reminderTimesCsv)
                for (time in times) {
                    val timeKey = time.toTimeKey()
                    val log = logsByKey["${med.id}_$timeKey"]
                    val status = log?.let { DoseStatus.fromRaw(it.status) } ?: DoseStatus.PENDING
                    doses += ScheduledDose(
                        medication = med,
                        dateKey = dateKey,
                        reminderTime = time,
                        status = status,
                        actionTimeMillis = log?.actionTimeMillis
                    )
                }
            }
            return doses.sortedWith(
                compareBy<ScheduledDose> { it.reminderTime.toMinutesOfDay() }
                    .thenBy { it.medication.name.lowercase() }
            )
        }

        fun adherenceForDay(
            medications: List<MedicationEntity>,
            doseLogs: List<DoseLogEntity>,
            day: CalendarDay,
            today: CalendarDay = CalendarDay.today()
        ): DayAdherenceState {
            val schedule = buildScheduleForDay(medications, doseLogs, day)
            if (schedule.isEmpty()) return DayAdherenceState.NONE
            val takenCount = schedule.count { it.status == DoseStatus.TAKEN }
            val skippedCount = schedule.count { it.status == DoseStatus.SKIPPED }
            return when {
                takenCount == schedule.size -> DayAdherenceState.ALL_TAKEN
                day > today -> DayAdherenceState.UPCOMING
                takenCount > 0 -> DayAdherenceState.PARTIAL
                skippedCount == schedule.size || day < today -> DayAdherenceState.MISSED
                else -> DayAdherenceState.UPCOMING
            }
        }
    }
}
