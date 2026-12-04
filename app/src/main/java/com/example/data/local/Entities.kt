package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PillForm(val label: String, val unitSingular: String, val unitPlural: String) {
    TABLET("Tablet", "tablet", "tablets"),
    CAPSULE("Capsule", "capsule", "capsules"),
    LIQUID("Liquid", "ml", "ml"),
    DROPS("Drops", "drop", "drops"),
    INHALER("Inhaler", "puff", "puffs"),
    INJECTION("Injection", "dose", "doses");

    companion object {
        fun fromRaw(raw: String): PillForm =
            entries.firstOrNull { it.name == raw } ?: TABLET
    }
}

enum class MealInstruction(val label: String) {
    ANY_TIME("Any time"),
    BEFORE_MEAL("Before meal"),
    WITH_FOOD("With food"),
    AFTER_MEAL("After meal"),
    EMPTY_STOMACH("Empty stomach");

    companion object {
        fun fromRaw(raw: String): MealInstruction =
            entries.firstOrNull { it.name == raw } ?: ANY_TIME
    }
}

enum class ScheduleFrequency(val label: String) {
    DAILY("Every day"),
    SPECIFIC_DAYS("Specific days"),
    INTERVAL("Every X days");

    companion object {
        fun fromRaw(raw: String): ScheduleFrequency =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class DoseStatus(val label: String) {
    PENDING("Pending"),
    TAKEN("Taken"),
    SKIPPED("Skipped");

    companion object {
        fun fromRaw(raw: String): DoseStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Entity(tableName = "medications")
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val dosage: String,
    val doseAmount: Int = 1,
    val form: String = PillForm.TABLET.name,
    val instruction: String = MealInstruction.ANY_TIME.name,
    val colorHex: Long = 0xFF0C6A6CL,
    val reminderTimesCsv: String,
    val frequency: String = ScheduleFrequency.DAILY.name,
    val daysOfWeekCsv: String = "1,2,3,4,5,6,7",
    val intervalDays: Int = 1,
    val startDateKey: String,
    val endDateKey: String? = null,
    val stockCount: Int = 30,
    val refillThreshold: Int = 5,
    val notes: String = "",
    val active: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "dose_logs",
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["medicationId", "dateKey", "scheduledTime"], unique = true),
        Index(value = ["dateKey"])
    ]
)
data class DoseLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val medicationId: Long,
    val dateKey: String,
    val scheduledTime: String,
    val status: String,
    val actionTimeMillis: Long = System.currentTimeMillis()
)
