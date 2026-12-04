package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.MealInstruction
import com.example.data.local.MedicationEntity
import com.example.data.local.PillForm
import com.example.util.ReminderTime

object NotificationHelper {
    const val CHANNEL_ID = "pillpulse_reminders"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.notification_channel_name)
            val description = context.getString(R.string.notification_channel_desc)
            val channel = NotificationChannel(
                CHANNEL_ID,
                name,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                this.description = description
                enableVibration(true)
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showDoseReminderNotification(
        context: Context,
        medication: MedicationEntity,
        dateKey: String,
        scheduledTime: String,
        isTest: Boolean = false
    ) {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) return

        val notificationId = ((medication.id * 1000L) +
            (ReminderTime.fromTimeKey(scheduledTime)?.toMinutesOfDay() ?: 0)).toInt()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val form = PillForm.fromRaw(medication.form)
        val unitLabel = if (medication.doseAmount == 1) form.unitSingular else form.unitPlural
        val instructionLabel = MealInstruction.fromRaw(medication.instruction).label
        val timeDisplay = ReminderTime.fromTimeKey(scheduledTime)?.format12Hour() ?: scheduledTime

        val title = if (isTest) {
            "Test Reminder: ${medication.name}"
        } else {
            "Time for ${medication.name}"
        }
        val body = buildString {
            append("${medication.dosage} · ${medication.doseAmount} $unitLabel")
            append(" · $timeDisplay")
            if (instructionLabel != MealInstruction.ANY_TIME.label) {
                append(" ($instructionLabel)")
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (!isTest) {
            val takenIntent = Intent(context, DoseActionReceiver::class.java).apply {
                action = DoseActionReceiver.ACTION_MARK_TAKEN
                putExtra(DoseActionReceiver.EXTRA_MEDICATION_ID, medication.id)
                putExtra(DoseActionReceiver.EXTRA_DATE_KEY, dateKey)
                putExtra(DoseActionReceiver.EXTRA_SCHEDULED_TIME, scheduledTime)
                putExtra(DoseActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val takenPendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId * 10 + 1,
                takenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val snoozeIntent = Intent(context, DoseActionReceiver::class.java).apply {
                action = DoseActionReceiver.ACTION_SNOOZE
                putExtra(DoseActionReceiver.EXTRA_MEDICATION_ID, medication.id)
                putExtra(DoseActionReceiver.EXTRA_DATE_KEY, dateKey)
                putExtra(DoseActionReceiver.EXTRA_SCHEDULED_TIME, scheduledTime)
                putExtra(DoseActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val snoozePendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId * 10 + 2,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            builder.addAction(
                0,
                context.getString(R.string.action_mark_taken),
                takenPendingIntent
            )
            builder.addAction(
                0,
                context.getString(R.string.action_snooze_15),
                snoozePendingIntent
            )
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between check and post
        }
    }

    fun showSampleTestNotification(context: Context) {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            999001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle("PillPulse Reminders Active")
            .setContentText("Push notifications are working on your device. Scheduled doses will alert you right on time.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(999001, notification)
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }
}
