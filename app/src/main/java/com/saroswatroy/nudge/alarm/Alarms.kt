package com.saroswatroy.nudge.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.saroswatroy.nudge.MainActivity
import com.saroswatroy.nudge.R
import com.saroswatroy.nudge.app
import com.saroswatroy.nudge.data.Item
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val EXTRA_ID = "item_id"
private const val EXTRA_MINUTES = "minutes"
private const val ACTION_DONE = "com.saroswatroy.nudge.DONE"
private const val ACTION_SNOOZE = "com.saroswatroy.nudge.SNOOZE"

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

object AlarmScheduler {
    fun schedule(context: Context, item: Item) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(context, item.id)
        val due = item.dueAt
        if (item.done || due == null || due <= System.currentTimeMillis()) {
            am.cancel(pi)
            return
        }
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pi)
        }
    }

    fun cancel(context: Context, id: Long) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context, id))
        NotificationManagerCompat.from(context).cancel(id.toInt())
    }

    private fun alarmIntent(context: Context, id: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id.toInt(),
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

object Notifications {
    const val CHANNEL = "reminders"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL,
            context.getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_description)
            enableVibration(true)
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun show(context: Context, item: Item, listLabel: String?) {
        if (!canPost(context)) return
        val base = item.id.toInt() * 10
        val open = PendingIntent.getActivity(
            context, base,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun action(action: String, minutes: Int, offset: Int) = PendingIntent.getBroadcast(
            context, base + offset,
            Intent(context, ActionReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_ID, item.id)
                .putExtra(EXTRA_MINUTES, minutes),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = item.notes.ifBlank { listLabel ?: "You asked me to remind you." }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_nudge)
            .setColor(ContextCompat.getColor(context, R.color.coral))
            .setContentTitle(item.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Done", action(ACTION_DONE, 0, 1))
            .addAction(0, "In 10 min", action(ACTION_SNOOZE, 10, 2))
            .addAction(0, "In 1 hour", action(ACTION_SNOOZE, 60, 3))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(item.id.toInt(), notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        if (id < 0) return
        val pending = goAsync()
        receiverScope.launch {
            try {
                val repo = context.app.repo
                val item = repo.item(id)
                if (item != null && !item.done) {
                    val list = item.listId?.let { repo.list(it) }
                    Notifications.show(context, item, list?.let { "${it.emoji}  ${it.name}" })
                    repo.refreshWidget()
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        if (id < 0) return
        NotificationManagerCompat.from(context).cancel(id.toInt())
        val pending = goAsync()
        receiverScope.launch {
            try {
                val repo = context.app.repo
                val item = repo.item(id) ?: return@launch
                when (intent.action) {
                    ACTION_DONE -> repo.setDone(item, true)
                    ACTION_SNOOZE -> repo.snooze(item, intent.getIntExtra(EXTRA_MINUTES, 10))
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        receiverScope.launch {
            try {
                context.app.repo.rescheduleAll()
                context.app.repo.refreshWidget()
            } finally {
                pending.finish()
            }
        }
    }
}
