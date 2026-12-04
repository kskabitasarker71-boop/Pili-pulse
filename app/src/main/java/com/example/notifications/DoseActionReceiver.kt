package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.data.MedicationRepository
import com.example.data.local.PillPulseDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DoseActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medicationId = intent.getLongExtra(EXTRA_MEDICATION_ID, -1L)
        val dateKey = intent.getStringExtra(EXTRA_DATE_KEY) ?: return
        val scheduledTime = intent.getStringExtra(EXTRA_SCHEDULED_TIME) ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (medicationId <= 0L) return

        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_MARK_TAKEN -> {
                        val repo = MedicationRepository(
                            PillPulseDatabase.getInstance(context).medicationDao()
                        )
                        repo.markDoseTaken(medicationId, dateKey, scheduledTime)
                    }
                    ACTION_SNOOZE -> {
                        ReminderScheduler.scheduleSnooze(
                            context = context,
                            medicationId = medicationId,
                            dateKey = dateKey,
                            scheduledTime = scheduledTime,
                            delayMinutes = 15
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_TAKEN = "com.example.action.MARK_TAKEN"
        const val ACTION_SNOOZE = "com.example.action.SNOOZE"
        const val EXTRA_MEDICATION_ID = "extra_medication_id"
        const val EXTRA_DATE_KEY = "extra_date_key"
        const val EXTRA_SCHEDULED_TIME = "extra_scheduled_time"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
