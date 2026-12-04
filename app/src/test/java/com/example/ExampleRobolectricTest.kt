package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.backup.EncryptedBackupManager
import com.example.data.DayAdherenceState
import com.example.data.MedicationRepository
import com.example.data.local.DoseLogEntity
import com.example.data.local.DoseStatus
import com.example.data.local.MedicationEntity
import com.example.data.local.ScheduleFrequency
import com.example.util.CalendarDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PillPulse", appName)
    }

    @Test
    fun `schedule frequency specific days and interval match expected dates`() {
        val start = CalendarDay(2026, 12, 1) // Tuesday (ISO 2)
        val wednesday = CalendarDay(2026, 12, 2) // ISO 3
        val thursday = CalendarDay(2026, 12, 3) // ISO 4

        val specificMed = MedicationEntity(
            id = 1L,
            name = "Vitamin D",
            dosage = "2000 IU",
            reminderTimesCsv = "08:00",
            frequency = ScheduleFrequency.SPECIFIC_DAYS.name,
            daysOfWeekCsv = "2,4",
            startDateKey = start.toDateKey()
        )
        assertTrue(MedicationRepository.isMedicationScheduledOn(specificMed, start))
        assertFalse(MedicationRepository.isMedicationScheduledOn(specificMed, wednesday))
        assertTrue(MedicationRepository.isMedicationScheduledOn(specificMed, thursday))

        val intervalMed = MedicationEntity(
            id = 2L,
            name = "Weekly B12",
            dosage = "1000 mcg",
            reminderTimesCsv = "09:00",
            frequency = ScheduleFrequency.INTERVAL.name,
            intervalDays = 2,
            startDateKey = start.toDateKey()
        )
        assertTrue(MedicationRepository.isMedicationScheduledOn(intervalMed, start))
        assertFalse(MedicationRepository.isMedicationScheduledOn(intervalMed, wednesday))
        assertTrue(MedicationRepository.isMedicationScheduledOn(intervalMed, thursday))
    }

    @Test
    fun `adherence calculation distinguishes all taken partial and missed`() {
        val day = CalendarDay(2026, 12, 1)
        val today = CalendarDay(2026, 12, 3)
        val med = MedicationEntity(
            id = 10L,
            name = "Amoxicillin",
            dosage = "500 mg",
            reminderTimesCsv = "08:00,20:00",
            startDateKey = day.toDateKey()
        )

        val partialLogs = listOf(
            DoseLogEntity(
                id = 1L,
                medicationId = 10L,
                dateKey = day.toDateKey(),
                scheduledTime = "08:00",
                status = DoseStatus.TAKEN.name
            )
        )
        assertEquals(
            DayAdherenceState.PARTIAL,
            MedicationRepository.adherenceForDay(listOf(med), partialLogs, day, today)
        )

        val fullLogs = partialLogs + DoseLogEntity(
            id = 2L,
            medicationId = 10L,
            dateKey = day.toDateKey(),
            scheduledTime = "20:00",
            status = DoseStatus.TAKEN.name
        )
        assertEquals(
            DayAdherenceState.ALL_TAKEN,
            MedicationRepository.adherenceForDay(listOf(med), fullLogs, day, today)
        )
    }

    @Test
    fun `encrypted backup roundtrip preserves medications and dose logs`() {
        val meds = listOf(
            MedicationEntity(
                id = 5L,
                name = "Lisinopril",
                dosage = "10 mg",
                reminderTimesCsv = "08:00",
                startDateKey = "2026-12-01",
                stockCount = 28
            )
        )
        val logs = listOf(
            DoseLogEntity(
                id = 12L,
                medicationId = 5L,
                dateKey = "2026-12-02",
                scheduledTime = "08:00",
                status = DoseStatus.TAKEN.name
            )
        )

        val encrypted = EncryptedBackupManager.createEncryptedBackupJson(meds, logs, "SecretPass123")
        assertFalse(encrypted.contains("Lisinopril"))

        val restored = EncryptedBackupManager.decryptBackupJson(encrypted, "SecretPass123")
        assertEquals(1, restored.medications.size)
        assertEquals("Lisinopril", restored.medications.first().name)
        assertEquals(28, restored.medications.first().stockCount)
        assertEquals(1, restored.doseLogs.size)
        assertEquals(DoseStatus.TAKEN.name, restored.doseLogs.first().status)
    }
}
