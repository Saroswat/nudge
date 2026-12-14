package com.saroswatroy.nudge.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.saroswatroy.nudge.alarm.Notifications
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.TaskList
import com.saroswatroy.nudge.ui.theme.Marigold
import com.saroswatroy.nudge.util.DateText
import com.saroswatroy.nudge.util.Reliability
import com.saroswatroy.nudge.util.toLocalDate
import java.time.LocalDate

data class Section(val key: String, val title: String, val items: List<Item>, val tone: Color)

@Composable
private fun buildSections(items: List<Item>, now: Long): List<Section> {
    val scheme = MaterialTheme.colorScheme
    return remember(items, now, scheme) {
        val today = LocalDate.now()
        val open = items.filter { !it.done }
        val overdue = open.filter { it.dueAt != null && it.dueAt < now }.sortedBy { it.dueAt }
        val rest = open.filter { it !in overdue }
        val dueToday = rest.filter { it.dueAt != null && it.dueAt.toLocalDate() == today }
        val tomorrow = rest.filter { it.dueAt != null && it.dueAt.toLocalDate() == today.plusDays(1) }
        val later = rest.filter { it.dueAt != null && it.dueAt.toLocalDate() > today.plusDays(1) }
        val someday = rest.filter { it.dueAt == null }
        listOf(
            Section("overdue", "Overdue", overdue, scheme.error),
            Section("today", "Today", dueToday, scheme.primary),
            Section("tomorrow", "Tomorrow", tomorrow, Marigold),
            Section("later", "Coming up", later, scheme.tertiary),
            Section("someday", "Anytime", someday, scheme.secondary),
        ).filter { it.items.isNotEmpty() }
    }
}

@Composable
fun HomeScreen(
    items: List<Item>,
    lists: List<TaskList>,
    now: Long,
    onToggle: (Item) -> Unit,
    onOpen: (Item) -> Unit,
    onDelete: (Item) -> Unit,
    onClearCompleted: () -> Unit,
    batteryTipDismissed: Boolean,
    onDismissBatteryTip: () -> Unit,
    onSearch: () -> Unit = {},
) {
    val listById = remember(lists) { lists.associateBy { it.id } }
    var selectedDayText by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedDay = selectedDayText?.let { LocalDate.parse(it) }?.takeIf { !it.isBefore(LocalDate.now()) }
    val allSections = buildSections(items, now)
    val dayTone = MaterialTheme.colorScheme.primary
    val sections = if (selectedDay == null) allSections else remember(items, selectedDay, dayTone) {
        val forDay = items.filter { !it.done && it.dueAt != null && it.dueAt.toLocalDate() == selectedDay }.sortedBy { it.dueAt }
        val title = selectedDay.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.getDefault()))
        listOf(Section("day", title, forDay, dayTone))
    }
    val completed = remember(items) { items.filter { it.done }.sortedByDescending { it.completedAt ?: 0L } }
    var showCompleted by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header") { Header(items, now, onSearch) }
        item(key = "week") {
            WeekStrip(
                items = items,
                selected = selectedDay,
                onSelect = { selectedDayText = it?.toString() },
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        item(key = "notify") { NotificationPrompt() }
        item(key = "reliability") { ReliabilityPrompt(items, batteryTipDismissed, onDismissBatteryTip) }

        if (selectedDay != null && sections.first().items.isEmpty()) {
            item(key = "day_empty") {
                Text(
                    "Nothing planned for ${selectedDay.format(java.time.format.DateTimeFormatter.ofPattern("EEEE", java.util.Locale.getDefault()))} yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 18.dp)
                )
            }
        } else if (sections.isEmpty()) {
            item(key = "empty") {
                val minute = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
                    .let { it.hour * 60 + it.minute }
                val fresh = completed.isEmpty()
                val (title, body) = when (phaseOf(minute)) {
                    DayPhase.Dawn -> (if (fresh) "A fresh start" else "All clear") to
                        (if (fresh) "Tap New nudge and just type naturally, like “Call mum tomorrow at 6pm”." else "Nothing waiting on you this morning.")
                    DayPhase.Day -> (if (fresh) "A clean slate" else "All clear") to
                        (if (fresh) "Tap New nudge and just type naturally, like “Call mum tomorrow at 6pm”." else "Nothing waiting on you. Enjoy it.")
                    DayPhase.Evening -> (if (fresh) "A quiet evening" else "All done for today") to
                        (if (fresh) "Tap New nudge and just type naturally, like “Gym tomorrow at 7am”." else "Nothing left for today. Time to switch off.")
                    DayPhase.Night -> "Rest easy" to
                        (if (fresh) "Nothing to remember right now. Add something for tomorrow, like “Dentist at 9am”." else "Nothing due. Tomorrow's a fresh start.")
                }
                EmptyState(title = title, body = body, minuteOfDay = minute)
            }
        }

        sections.filter { it.items.isNotEmpty() }.forEach { section ->
            item(key = "h_${section.key}") {
                SectionHeader(section.title, section.items.size, section.tone, Modifier.animateItem())
            }
            items(section.items, key = { it.id }) { item ->
                ItemRow(
                    item = item,
                    list = item.listId?.let { listById[it] },
                    now = now,
                    onToggle = onToggle,
                    onOpen = onOpen,
                    onDelete = onDelete,
                    modifier = Modifier.animateItem()
                )
            }
        }

        if (completed.isNotEmpty() && selectedDay == null) {
            item(key = "h_done") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp).animateItem(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showCompleted = !showCompleted }) {
                        Text("Completed · ${completed.size}")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            if (showCompleted) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null, modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    AnimatedVisibility(showCompleted) {
                        TextButton(onClick = onClearCompleted) { Text("Clear all") }
                    }
                }
            }
            if (showCompleted) {
                items(completed, key = { it.id }) { item ->
                    ItemRow(
                        item = item,
                        list = item.listId?.let { listById[it] },
                        now = now,
                        onToggle = onToggle,
                        onOpen = onOpen,
                        onDelete = onDelete,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun Header(items: List<Item>, now: Long, onSearch: () -> Unit) {
    val today = LocalDate.now()
    val dueToday = items.count { !it.done && it.dueAt != null && it.dueAt.toLocalDate() <= today }
    val doneToday = items.count { it.done && it.completedAt != null && it.completedAt.toLocalDate() == today }
    val total = dueToday + doneToday

    Column(Modifier.padding(top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    DateText.headerDate(now),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Text(DateText.greeting(now), style = MaterialTheme.typography.displaySmall)
            }
            IconButton(onClick = onSearch) {
                Icon(Icons.Rounded.Search, contentDescription = "Search")
            }
        }

        if (total > 0) {
            Spacer(Modifier.height(20.dp))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center) {
                        ProgressRing(
                            fraction = if (total == 0) 0f else doneToday.toFloat() / total,
                            modifier = Modifier.size(54.dp),
                            color = MaterialTheme.colorScheme.primary,
                            track = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        )
                        Text(
                            "$doneToday",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            "$doneToday of $total done today",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            encouragement(dueToday, doneToday),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

private fun encouragement(left: Int, done: Int): String = when {
    left == 0 -> "Everything's handled. Nicely done."
    done == 0 && left == 1 -> "Just one thing on the list."
    done == 0 -> "$left things lined up. One at a time."
    left == 1 -> "One to go. Nearly there."
    else -> "$left to go. You've got momentum."
}

@Composable
private fun NotificationPrompt() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(Notifications.canPost(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = Notifications.canPost(context) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = Notifications.canPost(context)
        asked = true
    }
    AnimatedVisibility(visible = !granted) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.NotificationsActive, null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Let Nudge nudge you",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        "Turn on notifications so reminders reach you on time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                    )
                }
                Spacer(Modifier.width(10.dp))
                FilledTonalButton(onClick = {
                    if (asked || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    } else {
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }) { Text("Turn on") }
            }
        }
    }
}

@Composable
private fun ReliabilityPrompt(items: List<Item>, dismissed: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var unrestricted by remember { mutableStateOf(Reliability.batteryUnrestricted(context)) }
    var exact by remember { mutableStateOf(Reliability.exactAlarmsAllowed(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        unrestricted = Reliability.batteryUnrestricted(context)
        exact = Reliability.exactAlarmsAllowed(context)
    }
    val hasTimed = items.any { !it.done && it.dueAt != null }
    val showExact = hasTimed && !exact
    val showBattery = hasTimed && !showExact && !dismissed && !unrestricted && Reliability.isAggressiveMaker()

    AnimatedVisibility(visible = showExact || showBattery) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    if (showExact) "Reminders may run late" else "Keep reminders on time",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (showExact) "Allow Nudge to set exact alarms so every reminder arrives at the minute you chose."
                    else "This phone pauses apps to save battery. In App info, set ${Reliability.batteryHint()}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (!showExact) TextButton(onClick = onDismiss) { Text("Not now") }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(onClick = {
                        if (showExact) Reliability.openExactAlarmSettings(context)
                        else Reliability.openAppBatterySettings(context)
                    }) { Text("Fix it") }
                }
            }
        }
    }
}
