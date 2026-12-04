package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.backup.BackupMetadata
import com.example.backup.BackupPreferences
import com.example.backup.EncryptedBackupManager
import com.example.data.DayAdherenceState
import com.example.data.MedicationRepository
import com.example.data.ScheduledDose
import com.example.data.local.DoseLogEntity
import com.example.data.local.DoseStatus
import com.example.data.local.MealInstruction
import com.example.data.local.MedicationEntity
import com.example.data.local.PillForm
import com.example.data.local.ScheduleFrequency
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderScheduler
import com.example.util.CalendarDay
import com.example.util.ReminderTime
import com.example.util.YearMonthKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PillPulseUiState(
    val medications: List<MedicationEntity> = emptyList(),
    val doseLogs: List<DoseLogEntity> = emptyList(),
    val selectedDate: CalendarDay = CalendarDay.today(),
    val selectedDayDoses: List<ScheduledDose> = emptyList(),
    val calendarMonth: YearMonthKey = YearMonthKey.current(),
    val calendarSelectedDay: CalendarDay = CalendarDay.today(),
    val calendarDayDoses: List<ScheduledDose> = emptyList(),
    val monthAdherenceMap: Map<CalendarDay, DayAdherenceState> = emptyMap(),
    val takenSelectedCount: Int = 0,
    val totalSelectedCount: Int = 0,
    val adherenceStreakDays: Int = 0,
    val lowStockMedications: List<MedicationEntity> = emptyList(),
    val backupMetadata: BackupMetadata = BackupMetadata(),
    val isBusy: Boolean = false
)

data class MedicationDraft(
    val id: Long = 0L,
    val name: String = "",
    val dosage: String = "",
    val doseAmount: Int = 1,
    val form: PillForm = PillForm.TABLET,
    val instruction: MealInstruction = MealInstruction.ANY_TIME,
    val colorHex: Long = 0xFF0C6A6CL,
    val reminderTimes: List<ReminderTime> = listOf(ReminderTime(8, 0)),
    val frequency: ScheduleFrequency = ScheduleFrequency.DAILY,
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val intervalDays: Int = 2,
    val startDateKey: String = CalendarDay.today().toDateKey(),
    val stockCount: Int = 30,
    val refillThreshold: Int = 5,
    val notes: String = "",
    val active: Boolean = true
) {
    fun toEntity(existingCreatedAt: Long? = null): MedicationEntity {
        val sortedTimes = reminderTimes.distinct().sorted().joinToString(",") { it.toTimeKey() }
        val sortedDays = daysOfWeek.sorted().ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }.joinToString(",")
        return MedicationEntity(
            id = id,
            name = name.trim(),
            dosage = dosage.trim().ifBlank { "1 dose" },
            doseAmount = doseAmount.coerceAtLeast(1),
            form = form.name,
            instruction = instruction.name,
            colorHex = colorHex,
            reminderTimesCsv = sortedTimes.ifBlank { "08:00" },
            frequency = frequency.name,
            daysOfWeekCsv = sortedDays,
            intervalDays = intervalDays.coerceAtLeast(1),
            startDateKey = startDateKey,
            endDateKey = null,
            stockCount = stockCount.coerceAtLeast(0),
            refillThreshold = refillThreshold.coerceAtLeast(0),
            notes = notes.trim(),
            active = active,
            createdAtMillis = existingCreatedAt ?: System.currentTimeMillis()
        )
    }

    companion object {
        fun fromEntity(entity: MedicationEntity): MedicationDraft = MedicationDraft(
            id = entity.id,
            name = entity.name,
            dosage = entity.dosage,
            doseAmount = entity.doseAmount,
            form = PillForm.fromRaw(entity.form),
            instruction = MealInstruction.fromRaw(entity.instruction),
            colorHex = entity.colorHex,
            reminderTimes = ReminderTime.parseList(entity.reminderTimesCsv).ifEmpty {
                listOf(ReminderTime(8, 0))
            },
            frequency = ScheduleFrequency.fromRaw(entity.frequency),
            daysOfWeek = entity.daysOfWeekCsv.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .toSet()
                .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) },
            intervalDays = entity.intervalDays,
            startDateKey = entity.startDateKey,
            stockCount = entity.stockCount,
            refillThreshold = entity.refillThreshold,
            notes = entity.notes,
            active = entity.active
        )
    }
}

class PillPulseViewModel(
    private val repository: MedicationRepository,
    private val backupPreferences: BackupPreferences,
    private val appContext: Context
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(CalendarDay.today())
    private val _calendarMonth = MutableStateFlow(YearMonthKey.current())
    private val _calendarSelectedDay = MutableStateFlow(CalendarDay.today())
    private val _isBusy = MutableStateFlow(false)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val dateSelections = combine(
        _selectedDate,
        _calendarMonth,
        _calendarSelectedDay,
        _isBusy
    ) { selectedDate, calMonth, calDay, busy ->
        SelectionState(selectedDate, calMonth, calDay, busy)
    }

    val uiState: StateFlow<PillPulseUiState> = combine(
        repository.medications,
        repository.doseLogs,
        backupPreferences.metadata,
        dateSelections
    ) { meds, logs, backupMeta, selection ->
        val today = CalendarDay.today()
        val selectedSchedule = MedicationRepository.buildScheduleForDay(meds, logs, selection.selectedDate)
        val calDaySchedule = MedicationRepository.buildScheduleForDay(meds, logs, selection.calendarSelectedDay)

        val monthLength = selection.calendarMonth.lengthOfMonth()
        val adherenceMap = buildMap {
            for (d in 1..monthLength) {
                val day = CalendarDay(selection.calendarMonth.year, selection.calendarMonth.month, d)
                put(day, MedicationRepository.adherenceForDay(meds, logs, day, today))
            }
        }

        val streak = computeStreakDays(meds, logs, today)
        val lowStock = meds.filter { it.active && it.stockCount <= it.refillThreshold }

        PillPulseUiState(
            medications = meds,
            doseLogs = logs,
            selectedDate = selection.selectedDate,
            selectedDayDoses = selectedSchedule,
            calendarMonth = selection.calendarMonth,
            calendarSelectedDay = selection.calendarSelectedDay,
            calendarDayDoses = calDaySchedule,
            monthAdherenceMap = adherenceMap,
            takenSelectedCount = selectedSchedule.count { it.status == DoseStatus.TAKEN },
            totalSelectedCount = selectedSchedule.size,
            adherenceStreakDays = streak,
            lowStockMedications = lowStock,
            backupMetadata = backupMeta,
            isBusy = selection.isBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PillPulseUiState()
    )

    fun selectDate(day: CalendarDay) {
        _selectedDate.value = day
    }

    fun selectCalendarDay(day: CalendarDay) {
        _calendarSelectedDay.value = day
        _calendarMonth.value = YearMonthKey(day.year, day.month)
    }

    fun shiftCalendarMonth(delta: Int) {
        _calendarMonth.value = _calendarMonth.value.plusMonths(delta)
    }

    fun jumpCalendarToToday() {
        val today = CalendarDay.today()
        _calendarMonth.value = YearMonthKey(today.year, today.month)
        _calendarSelectedDay.value = today
    }

    fun markDoseTaken(dose: ScheduledDose) {
        viewModelScope.launch {
            repository.markDoseTaken(
                medicationId = dose.medication.id,
                dateKey = dose.dateKey,
                scheduledTime = dose.reminderTime.toTimeKey()
            )
            _events.tryEmit("${dose.medication.name} marked as taken")
        }
    }

    fun markDoseSkipped(dose: ScheduledDose) {
        viewModelScope.launch {
            repository.markDoseSkipped(
                medicationId = dose.medication.id,
                dateKey = dose.dateKey,
                scheduledTime = dose.reminderTime.toTimeKey()
            )
            _events.tryEmit("${dose.medication.name} skipped")
        }
    }

    fun undoDose(dose: ScheduledDose) {
        viewModelScope.launch {
            repository.resetDoseToPending(
                medicationId = dose.medication.id,
                dateKey = dose.dateKey,
                scheduledTime = dose.reminderTime.toTimeKey()
            )
        }
    }

    fun saveMedication(draft: MedicationDraft, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val existing = if (draft.id > 0L) repository.getMedicationById(draft.id) else null
            val entity = draft.toEntity(existing?.createdAtMillis)
            repository.saveMedication(entity)
            val allMeds = repository.getAllMedicationsOnce()
            ReminderScheduler.rescheduleAll(appContext, allMeds)
            _events.tryEmit(
                if (draft.id == 0L) "${entity.name} added & reminders scheduled"
                else "${entity.name} updated"
            )
            onSaved()
        }
    }

    fun toggleMedicationActive(med: MedicationEntity) {
        viewModelScope.launch {
            repository.toggleMedicationActive(med)
            val allMeds = repository.getAllMedicationsOnce()
            ReminderScheduler.rescheduleAll(appContext, allMeds)
            _events.tryEmit(
                if (!med.active) "${med.name} resumed" else "${med.name} paused"
            )
        }
    }

    fun deleteMedication(med: MedicationEntity) {
        viewModelScope.launch {
            repository.deleteMedication(med.id)
            val allMeds = repository.getAllMedicationsOnce()
            ReminderScheduler.rescheduleAll(appContext, allMeds)
            _events.tryEmit("${med.name} deleted")
        }
    }

    fun refillMedication(med: MedicationEntity, addedCount: Int) {
        viewModelScope.launch {
            repository.refillMedication(med.id, addedCount)
            _events.tryEmit("Added $addedCount to ${med.name}")
        }
    }

    fun exportEncryptedBackup(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val meds = repository.getAllMedicationsOnce()
                val logs = repository.getAllDoseLogsOnce()
                val encryptedJson = withContext(Dispatchers.Default) {
                    EncryptedBackupManager.createEncryptedBackupJson(meds, logs, passphrase)
                }
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(encryptedJson.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Unable to open destination file.")
                }
                backupPreferences.recordBackup(
                    timestampMillis = System.currentTimeMillis(),
                    label = "${meds.size} meds, ${logs.size} logs"
                )
                _events.tryEmit("Encrypted backup saved (${meds.size} medications)")
            } catch (e: Exception) {
                _events.tryEmit(e.message ?: "Backup export failed")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importEncryptedBackup(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val raw = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Unable to read selected backup file.")
                }
                val restored = withContext(Dispatchers.Default) {
                    EncryptedBackupManager.decryptBackupJson(raw, passphrase)
                }
                repository.replaceAllData(restored.medications, restored.doseLogs)
                val allMeds = repository.getAllMedicationsOnce()
                ReminderScheduler.rescheduleAll(appContext, allMeds)
                backupPreferences.recordBackup(
                    timestampMillis = System.currentTimeMillis(),
                    label = "Restored ${restored.medications.size} meds"
                )
                _events.tryEmit(
                    "Restored ${restored.medications.size} medications & ${restored.doseLogs.size} logs"
                )
            } catch (e: Exception) {
                _events.tryEmit(e.message ?: "Restore failed")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun sendTestNotification() {
        if (!NotificationHelper.hasNotificationPermission(appContext)) {
            _events.tryEmit("Grant notification permission first to receive alerts")
            return
        }
        val firstActive = uiState.value.medications.firstOrNull { it.active }
        if (firstActive != null) {
            val firstTime = ReminderTime.parseList(firstActive.reminderTimesCsv).firstOrNull()?.toTimeKey()
                ?: "08:00"
            NotificationHelper.showDoseReminderNotification(
                context = appContext,
                medication = firstActive,
                dateKey = CalendarDay.today().toDateKey(),
                scheduledTime = firstTime,
                isTest = true
            )
        } else {
            NotificationHelper.showSampleTestNotification(appContext)
        }
        _events.tryEmit("Test reminder notification sent")
    }

    private fun computeStreakDays(
        medications: List<MedicationEntity>,
        doseLogs: List<DoseLogEntity>,
        today: CalendarDay
    ): Int {
        var streak = 0
        for (offset in 0..90) {
            val day = today.plusDays(-offset)
            val state = MedicationRepository.adherenceForDay(medications, doseLogs, day, today)
            if (offset == 0 && state == DayAdherenceState.UPCOMING) {
                continue
            }
            if (state == DayAdherenceState.ALL_TAKEN) {
                streak++
            } else if (state != DayAdherenceState.NONE) {
                break
            }
        }
        return streak
    }

    private data class SelectionState(
        val selectedDate: CalendarDay,
        val calendarMonth: YearMonthKey,
        val calendarSelectedDay: CalendarDay,
        val isBusy: Boolean
    )
}
