package com.nimavaziri.noto.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nimavaziri.noto.MainActivity
import com.nimavaziri.noto.R
import com.nimavaziri.noto.data.local.TaskEntity
import com.nimavaziri.noto.domain.time.RecurrenceRule
import com.nimavaziri.noto.domain.time.ReminderTimeCalculator
import java.time.ZoneId

enum class ScheduleOutcome {
    SCHEDULED_EXACT,
    SCHEDULED_INEXACT_FALLBACK,
    SKIPPED_PAST_OR_NONE
}

object TaskReminderScheduler {

    const val REMINDER_CHANNEL_ID = "noto_task_reminders_high_v2"
    const val ACTION_FIRE_REMINDER = "com.nimavaziri.noto.ACTION_FIRE_REMINDER"
    const val ACTION_MARK_TASK_DONE = "com.nimavaziri.noto.ACTION_MARK_TASK_DONE"
    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TASK_TITLE = "extra_task_title"

    /**
     * Creates a high-importance local NotificationChannel with sound, vibration, and lock-screen visibility
     * when the user sets or tests a task reminder.
     */
    fun ensureChannelCreatedOnFirstReminder(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(REMINDER_CHANNEL_ID) == null) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 250L, 150L, 250L)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(soundUri, audioAttrs)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun schedule(
        context: Context,
        task: TaskEntity,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScheduleOutcome {
        val rule = RecurrenceRule.fromStorage(task.recurrenceRule)
        val triggerUtc = ReminderTimeCalculator.resolveScheduledAlarmUtcMillis(
            storedReminderUtcMillis = task.reminderInstantUtcMillis,
            dueDateIso = task.dueDateIso,
            localHour = task.reminderLocalHour,
            localMinute = task.reminderLocalMinute,
            rule = rule,
            currentZone = zoneId
        ) ?: run {
            cancel(context, task.id)
            return ScheduleOutcome.SKIPPED_PAST_OR_NONE
        }

        ensureChannelCreatedOnFirstReminder(context)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context, task.id, task.title)

        val canUseExact = task.requestExactAlarm && (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        )

        return try {
            if (canUseExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerUtc,
                    pendingIntent
                )
                ScheduleOutcome.SCHEDULED_EXACT
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerUtc,
                    pendingIntent
                )
                ScheduleOutcome.SCHEDULED_INEXACT_FALLBACK
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerUtc,
                pendingIntent
            )
            ScheduleOutcome.SCHEDULED_INEXACT_FALLBACK
        }
    }

    /**
     * Immediately fires a real Android system notification so the user can confirm
     * notification delivery, sound, and permission on their phone.
     */
    fun sendImmediateTestNotification(context: Context, message: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        ensureChannelCreatedOnFirstReminder(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            999_001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_noto_mark)
            .setContentTitle("${context.getString(R.string.app_name)} • ${context.getString(R.string.task_reminder)}")
            .setContentText(message)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()
        NotificationManagerCompat.from(context).notify(999_001, notification)
        return true
    }

    fun cancel(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun buildPendingIntent(context: Context, taskId: Long, title: String): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TASK_TITLE, title)
        }
        return PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
