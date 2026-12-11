package com.nimavaziri.noto.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nimavaziri.noto.MainActivity
import com.nimavaziri.noto.R
import com.nimavaziri.noto.data.local.NotoDatabase
import com.nimavaziri.noto.data.repository.NotoRepository
import com.nimavaziri.noto.domain.time.RecurrenceRule
import com.nimavaziri.noto.domain.time.ReminderTimeCalculator
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(TaskReminderScheduler.EXTRA_TASK_ID, -1L)
        val fallbackTitle = intent.getStringExtra(TaskReminderScheduler.EXTRA_TASK_TITLE).orEmpty()
        if (taskId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = NotoDatabase.getInstance(context).notoDao()

                // Inline "Mark Complete" action tapped directly from Android Notification!
                if (intent.action == TaskReminderScheduler.ACTION_MARK_TASK_DONE) {
                    val repo = NotoRepository(dao)
                    val spawned = repo.setTaskCompleted(taskId, true)
                    NotificationManagerCompat.from(context).cancel(taskId.toInt())
                    TaskReminderScheduler.cancel(context, taskId)
                    if (spawned != null && spawned.reminderInstantUtcMillis != null) {
                        TaskReminderScheduler.schedule(context, spawned)
                    }
                    return@launch
                }

                val task = dao.getTaskById(taskId)
                if (task != null && !task.isCompleted) {
                    postReminderNotification(context, task.id, task.title.ifBlank { fallbackTitle })

                    // If recurring, advance reminder to next wall-clock occurrence
                    val rule = RecurrenceRule.fromStorage(task.recurrenceRule)
                    if (rule != RecurrenceRule.NONE &&
                        task.reminderLocalHour != null &&
                        task.reminderLocalMinute != null
                    ) {
                        val zone = ZoneId.systemDefault()
                        val today = LocalDate.now(zone)
                        val nextDate = ReminderTimeCalculator.nextDueDate(
                            currentDueIso = task.dueDateIso ?: today.toString(),
                            rule = rule,
                            today = today
                        )
                        if (nextDate != null) {
                            val nextUtc = ReminderTimeCalculator.computeWallClockInstantUtcMillis(
                                dueDateIso = nextDate.toString(),
                                localHour = task.reminderLocalHour,
                                localMinute = task.reminderLocalMinute,
                                zoneId = zone
                            )
                            val updated = task.copy(
                                dueDateIso = nextDate.toString(),
                                reminderInstantUtcMillis = nextUtc,
                                timeZoneId = zone.id,
                                updatedAt = System.currentTimeMillis()
                            )
                            dao.updateTask(updated)
                            TaskReminderScheduler.schedule(context, updated, zone)
                        }
                    }
                } else if (task == null && fallbackTitle.isNotBlank()) {
                    postReminderNotification(context, taskId, fallbackTitle)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postReminderNotification(context: Context, taskId: Long, title: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        TaskReminderScheduler.ensureChannelCreatedOnFirstReminder(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val markDoneIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = TaskReminderScheduler.ACTION_MARK_TASK_DONE
            putExtra(TaskReminderScheduler.EXTRA_TASK_ID, taskId)
        }
        val markDonePi = PendingIntent.getBroadcast(
            context,
            (taskId.toInt() + 500_000),
            markDoneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, TaskReminderScheduler.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_noto_mark)
            .setContentTitle("${context.getString(R.string.app_name)} • ${context.getString(R.string.task_reminder)}")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(title))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .addAction(
                R.drawable.ic_noto_mark,
                context.getString(R.string.mark_complete),
                markDonePi
            )
            .build()

        NotificationManagerCompat.from(context).notify(taskId.toInt(), notification)
    }
}
