package com.nimavaziri.noto.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nimavaziri.noto.data.local.NotoDatabase
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Re-registers pending task reminders after:
 * - Device reboot (ACTION_BOOT_COMPLETED)
 * - App update (ACTION_MY_PACKAGE_REPLACED)
 * - System clock / DST / time-zone change (ACTION_TIME_SET, ACTION_TIMEZONE_CHANGED)
 */
class ReminderRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = NotoDatabase.getInstance(context).notoDao()
                val zone = ZoneId.systemDefault()
                val pendingTasks = dao.getPendingReminderTasks()
                for (task in pendingTasks) {
                    TaskReminderScheduler.schedule(context, task, zone)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
