package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.MedicationRepository
import com.example.data.local.MedicationEntity
import com.example.util.CalendarDay
import com.example.util.ReminderTime
import java.util.Calendar

object ReminderScheduler {
    private const val PREFS_NAME = "pillpulse_alarm_registry"
    private const val KEY_REQUEST_CODES = "scheduled_request_codes"

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun rescheduleAll(context: Context, medications: List<MedicationEntity>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previousCodes = prefs.getStringSet(KEY_REQUEST_CODES, emptySet()).orEmpty()
        for (codeStr in previousCodes) {
            val code = codeStr.toIntOrNull() ?: continue
            val cancelIntent = Intent(context, ReminderAlarmReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                context,
                code,
                cancelIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }

        val nowMillis = System.currentTimeMillis()
        val newCodes = mutableSetOf<String>()

        for (med in medications) {
            if (!med.active) continue
            val times = ReminderTime.parseList(med.reminderTimesCsv)
            for (time in times) {
                val nextSlot = findNextOccurrence(med, time, nowMillis) ?: continue
                val (day, triggerMillis) = nextSlot
                val requestCode = buildRequestCode(med.id, time)
                newCodes += requestCode.toString()

                val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                    putExtra(ReminderAlarmReceiver.EXTRA_MEDICATION_ID, med.id)
                    putExtra(ReminderAlarmReceiver.EXTRA_DATE_KEY, day.toDateKey())
                    putExtra(ReminderAlarmReceiver.EXTRA_SCHEDULED_TIME, time.toTimeKey())
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                scheduleAlarm(alarmManager, triggerMillis, pendingIntent)
            }
        }

        prefs.edit().putStringSet(KEY_REQUEST_CODES, newCodes).apply()
    }

    fun scheduleNextForMedicationTime(
        context: Context,
        medication: MedicationEntity,
        scheduledTimeKey: String
    ) {
        if (!medication.active) return
        val time = ReminderTime.fromTimeKey(scheduledTimeKey) ?: return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nextSlot = findNextOccurrence(medication, time, System.currentTimeMillis() + 60_000L)
            ?: return
        val (day, triggerMillis) = nextSlot
        val requestCode = buildRequestCode(medication.id, time)

        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(ReminderAlarmReceiver.EXTRA_MEDICATION_ID, medication.id)
            putExtra(ReminderAlarmReceiver.EXTRA_DATE_KEY, day.toDateKey())
            putExtra(ReminderAlarmReceiver.EXTRA_SCHEDULED_TIME, time.toTimeKey())
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarm(alarmManager, triggerMillis, pendingIntent)
    }

    fun scheduleSnooze(
        context: Context,
        medicationId: Long,
        dateKey: String,
        scheduledTime: String,
        delayMinutes: Int = 15
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerMillis = System.currentTimeMillis() + delayMinutes * 60_000L
        val requestCode = -((medicationId * 1000L + 999L).toInt())

        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(ReminderAlarmReceiver.EXTRA_MEDICATION_ID, medicationId)
            putExtra(ReminderAlarmReceiver.EXTRA_DATE_KEY, dateKey)
            putExtra(ReminderAlarmReceiver.EXTRA_SCHEDULED_TIME, scheduledTime)
            putExtra(ReminderAlarmReceiver.EXTRA_IS_SNOOZE, true)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarm(alarmManager, triggerMillis, pendingIntent)
    }

    private fun scheduleAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun findNextOccurrence(
        med: MedicationEntity,
        time: ReminderTime,
        afterMillis: Long
    ): Pair<CalendarDay, Long>? {
        val today = CalendarDay.today()
        val start = CalendarDay.fromDateKey(med.startDateKey) ?: today
        val searchStart = if (start > today) start else today

        for (offset in 0..366) {
            val candidateDay = searchStart.plusDays(offset)
            if (!MedicationRepository.isMedicationScheduledOn(med, candidateDay)) continue
            val cal = candidateDay.toCalendar().apply {
                set(Calendar.HOUR_OF_DAY, time.hour)
                set(Calendar.MINUTE, time.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis > afterMillis) {
                return candidateDay to cal.timeInMillis
            }
        }
        return null
    }

    private fun buildRequestCode(medicationId: Long, time: ReminderTime): Int {
        return ((medicationId * 1440L) + time.toMinutesOfDay()).toInt()
    }
}
