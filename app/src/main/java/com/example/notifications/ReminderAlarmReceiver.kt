package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.DoseStatus
import com.example.data.local.PillPulseDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medicationId = intent.getLongExtra(EXTRA_MEDICATION_ID, -1L)
        val dateKey = intent.getStringExtra(EXTRA_DATE_KEY) ?: return
        val scheduledTime = intent.getStringExtra(EXTRA_SCHEDULED_TIME) ?: return
        val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
        if (medicationId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = PillPulseDatabase.getInstance(context).medicationDao()
                val medication = dao.getMedicationById(medicationId)
                if (medication != null && medication.active) {
                    val existingLog = dao.getDoseLog(medicationId, dateKey, scheduledTime)
                    val status = existingLog?.let { DoseStatus.fromRaw(it.status) } ?: DoseStatus.PENDING
                    if (status == DoseStatus.PENDING) {
                        NotificationHelper.showDoseReminderNotification(
                            context = context,
                            medication = medication,
                            dateKey = dateKey,
                            scheduledTime = scheduledTime
                        )
                    }
                    if (!isSnooze) {
                        ReminderScheduler.scheduleNextForMedicationTime(
                            context = context,
                            medication = medication,
                            scheduledTimeKey = scheduledTime
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_MEDICATION_ID = "extra_medication_id"
        const val EXTRA_DATE_KEY = "extra_date_key"
        const val EXTRA_SCHEDULED_TIME = "extra_scheduled_time"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    }
}
