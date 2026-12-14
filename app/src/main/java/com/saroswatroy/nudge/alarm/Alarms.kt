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
import com.saroswatroy.nudge.data.Settings
import com.saroswatroy.nudge.ui.SnoozeActivity
import com.saroswatroy.nudge.util.DateText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime

const val EXTRA_ID = "item_id"
const val EXTRA_DUE = "item_due"
private const val EXTRA_MINUTES = "minutes"
private const val EXTRA_NAG = "nag"
private const val ACTION_DONE = "com.saroswatroy.nudge.DONE"
private const val ACTION_SNOOZE = "com.saroswatroy.nudge.SNOOZE"
private const val ACTION_NAG = "com.saroswatroy.nudge.NAG"
private const val NAG_EVERY_MS = 5 * 60_000L
private const val NAG_MAX = 12
private const val SUMMARY_ID = 900_001

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun exactOk(am: AlarmManager) =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()

private fun setAlarm(am: AlarmManager, at: Long, pi: PendingIntent) {
    if (exactOk(am)) {
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            return
        } catch (_: SecurityException) {
            // Exact timing can be revoked between checking and scheduling.
        }
    }
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
}

object AlarmScheduler {
    fun schedule(context: Context, item: Item) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        // Any change to a reminder ends a running "keep nudging" loop.
        am.cancel(nagIntent(context, item.id, 0))
        val pi = alarmIntent(context, item.id)
        val due = item.dueAt
        if (item.done || due == null || due <= System.currentTimeMillis()) {
            am.cancel(pi)
            return
        }
        setAlarm(am, due, pi)
    }

    fun cancel(context: Context, id: Long) {
        context.getSystemService(AlarmManager::class.java)?.apply {
            cancel(alarmIntent(context, id))
            cancel(nagIntent(context, id, 0))
        }
        NotificationManagerCompat.from(context).cancel(id.toInt())
    }

    fun scheduleNag(context: Context, id: Long, count: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        setAlarm(am, System.currentTimeMillis() + NAG_EVERY_MS, nagIntent(context, id, count))
    }

    private fun alarmIntent(context: Context, id: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id.toInt(),
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun nagIntent(context: Context, id: Long, count: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id.toInt() * 10 + 5,
            Intent(context, ReminderReceiver::class.java)
                .setAction(ACTION_NAG)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_NAG, count),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

object Notifications {
    const val CHANNEL = "reminders"
    const val SUMMARY_CHANNEL = "summary"

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_name), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_description)
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(SUMMARY_CHANNEL, "Morning summary", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A short look at what's due today"
            }
        )
    }

    fun canPost(context: Context, channel: String = CHANNEL): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) return false
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        val importance = nm.getNotificationChannel(channel)?.importance ?: return false
        return nm.areNotificationsEnabled() && importance != NotificationManager.IMPORTANCE_NONE
    }

    fun test(context: Context): Boolean {
        if (!canPost(context)) return false
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_nudge)
            .setContentTitle("Nudge test")
            .setContentText("This is how your reminder notifications appear.")
            .setAutoCancel(true)
            .setTimeoutAfter(30_000L)
            .setContentIntent(openApp(context, -2))
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(-2, notification)
            true
        } catch (_: SecurityException) { false }
    }

    fun showOverdue(context: Context, count: Int) {
        if (count == 0 || !canPost(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_nudge)
            .setContentTitle(if (count == 1) "1 overdue reminder" else "$count overdue reminders")
            .setContentText("Your phone restarted. Open Nudge to review outstanding tasks.")
            .setContentIntent(openApp(context, -3))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(-3, notification)
        } catch (_: SecurityException) { }
    }

    private fun openApp(context: Context, code: Int) = PendingIntent.getActivity(
        context, code,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun show(context: Context, item: Item, listLabel: String?, nagCount: Int = 0) {
        if (!canPost(context)) return
        val base = item.id.toInt() * 10

        fun action(action: String, minutes: Int, offset: Int) = PendingIntent.getBroadcast(
            context, base + offset,
            Intent(context, ActionReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_ID, item.id)
                .putExtra(EXTRA_DUE, item.dueAt ?: -1L)
                .putExtra(EXTRA_MINUTES, minutes),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozeMenu = PendingIntent.getActivity(
            context, base + 3,
            Intent(context, SnoozeActivity::class.java)
                .putExtra(EXTRA_DUE, item.dueAt ?: -1L)
                .putExtra(EXTRA_ID, item.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val steps = item.checklist
        val stepsLine = if (steps.isNotEmpty()) "${steps.count { it.done }} of ${steps.size} steps done" else null
        val body = listOfNotNull(item.notes.ifBlank { null }, stepsLine).joinToString(" · ")
            .ifBlank { listLabel ?: "You asked me to remind you." }

        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_nudge)
            .setColor(ContextCompat.getColor(context, R.color.coral))
            .setContentTitle(item.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, base))
            .addAction(0, "Done", action(ACTION_DONE, 0, 1))
            .addAction(0, "In 10 min", action(ACTION_SNOOZE, 10, 2))
            .addAction(0, "Snooze…", snoozeMenu)
        if (nagCount > 0) builder.setSubText("Still waiting")
        try {
            NotificationManagerCompat.from(context).notify(item.id.toInt(), builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }

    fun showSummary(context: Context, due: List<Item>) {
        if (!canPost(context, SUMMARY_CHANNEL) || due.isEmpty()) return
        val now = System.currentTimeMillis()
        val overdue = due.count { (it.dueAt ?: now) < now }
        val title = when (due.size) {
            1 -> "1 thing today"
            else -> "${due.size} things today"
        } + if (overdue > 0) " · $overdue overdue" else ""
        val first = due.firstOrNull { (it.dueAt ?: 0) >= now } ?: due.first()
        val text = "First up: ${first.title}" + (first.dueAt?.let { " at ${DateText.time(context, it)}" } ?: "")
        val style = NotificationCompat.InboxStyle().setBigContentTitle(title)
        due.take(6).forEach { item ->
            style.addLine(item.dueAt?.let { "${DateText.time(context, it)}  ${item.title}" } ?: item.title)
        }
        if (due.size > 6) style.setSummaryText("+${due.size - 6} more")
        val notification = NotificationCompat.Builder(context, SUMMARY_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_nudge)
            .setColor(ContextCompat.getColor(context, R.color.coral))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(style)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, SUMMARY_ID))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(SUMMARY_ID, notification)
        } catch (_: SecurityException) {
        }
    }
}

object Summary {
    fun schedule(context: Context, settings: Settings) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, SUMMARY_ID,
            Intent(context, SummaryReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
        if (!settings.summaryEnabled) return
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val time = java.time.LocalTime.ofSecondOfDay(settings.summaryMinutes * 60L)
        var at = now.toLocalDate().atTime(time).atZone(zone)
        if (!at.isAfter(now)) at = now.toLocalDate().plusDays(1).atTime(time).atZone(zone)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), pi)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        if (id < 0) return
        val nag = if (intent.action == ACTION_NAG) intent.getIntExtra(EXTRA_NAG, 1) else 0
        val pending = goAsync()
        receiverScope.launch {
            try {
                val repo = context.app.repo
                val item = repo.item(id)
                val stillDue = item != null && !item.done && (item.dueAt ?: Long.MAX_VALUE) <= System.currentTimeMillis()
                if (item != null && stillDue) {
                    val list = item.listId?.let { repo.list(it) }
                    val settings = context.app.prefs.settings.first()
                    if (nag > 0 && (!settings.keepNudging || item.priority <= 0)) return@launch
                    Notifications.show(context, item, list?.let { "${it.emoji}  ${it.name}" }, nag)
                    repo.refreshWidget()
                    if (settings.keepNudging && item.priority > 0 && nag < NAG_MAX) {
                        AlarmScheduler.scheduleNag(context, id, nag + 1)
                    }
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
        val expected = intent.getLongExtra(EXTRA_DUE, -1L)
        val pending = goAsync()
        receiverScope.launch {
            try {
                val repo = context.app.repo
                val item = repo.item(id) ?: return@launch
                if (item.done || item.dueAt != expected) return@launch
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

class SummaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        receiverScope.launch {
            try {
                val settings = context.app.prefs.settings.first()
                if (settings.summaryEnabled) {
                    Notifications.showSummary(context, context.app.repo.dueToday())
                }
                Summary.schedule(context, settings)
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
                if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
                    val now = System.currentTimeMillis()
                    val count = context.app.repo.dueToday().count { (it.dueAt ?: Long.MAX_VALUE) <= now }
                    Notifications.showOverdue(context, count)
                }
                context.app.repo.refreshWidget()
                Summary.schedule(context, context.app.prefs.settings.first())
            } finally {
                pending.finish()
            }
        }
    }
}
