package com.saroswatroy.nudge.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saroswatroy.nudge.alarm.EXTRA_DUE
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.saroswatroy.nudge.alarm.EXTRA_ID
import com.saroswatroy.nudge.app
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.Settings
import com.saroswatroy.nudge.ui.theme.NudgeTheme
import com.saroswatroy.nudge.util.DateText
import com.saroswatroy.nudge.util.millis
import com.saroswatroy.nudge.util.nextDay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.ZonedDateTime

/** A small sheet opened from a reminder notification to snooze it to a chosen time. */
class SnoozeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        val expected = intent.getLongExtra(EXTRA_DUE, -1L)
        val repo = app.repo
        var item by mutableStateOf<Item?>(null)
        lifecycleScope.launch {
            item = repo.item(id)?.takeIf { !it.done && it.dueAt == expected }
            if (item == null) finish()
        }
        setContent {
            val settings by app.prefs.settings.collectAsStateWithLifecycle(Settings())
            NudgeTheme(settings) {
                item?.let { current ->
                    SnoozeSheet(
                        item = current,
                        onPick = { at ->
                            lifecycleScope.launch {
                                repo.snoozeUntil(current, at)
                                finish()
                            }
                        },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }
}

private data class SnoozeOption(val label: String, val icon: ImageVector, val at: Long)

private fun snoozeOptions(now: ZonedDateTime = ZonedDateTime.now()): List<SnoozeOption> {
    val clean = now.withSecond(0).withNano(0)
    val out = mutableListOf(
        SnoozeOption("In 10 minutes", Icons.Rounded.Timer, clean.plusMinutes(10).millis()),
        SnoozeOption("In 1 hour", Icons.Rounded.Timer, clean.plusHours(1).millis()),
    )
    if (now.hour < 17 || (now.hour == 17 && now.minute < 30)) {
        out += SnoozeOption("This evening", Icons.Rounded.DarkMode, clean.withHour(18).withMinute(0).millis())
    } else if (now.hour < 20) {
        out += SnoozeOption("Later tonight", Icons.Rounded.DarkMode, clean.withHour(21).withMinute(0).millis())
    }
    out += SnoozeOption("Tomorrow morning", Icons.Rounded.WbSunny, clean.plusDays(1).withHour(9).withMinute(0).millis())
    val monday = nextDay(now.toLocalDate(), DayOfWeek.MONDAY, includeToday = false)
    // On Sundays "next week" is tomorrow morning, which is already offered.
    if (monday != now.toLocalDate().plusDays(1)) {
        out += SnoozeOption("Next week", Icons.Rounded.DateRange, monday.atTime(9, 0).atZone(now.zone).millis())
    }
    return out
}

@Composable
private fun SnoozeSheet(item: Item, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    val options = remember { snoozeOptions() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
        ) {
            Column(Modifier.navigationBarsPadding().padding(top = 24.dp, bottom = 16.dp)) {
                Text(
                    "Snooze",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(Modifier.height(12.dp))
                options.forEach { option ->
                    OptionRow(option.icon, option.label, DateText.due(context, option.at)) { onPick(option.at) }
                }
                OptionRow(Icons.Rounded.CalendarMonth, "Pick a date and time", null) { picking = true }
            }
        }
    }

    if (picking) {
        DateTimePicker(
            initial = item.dueAt,
            onPicked = { picking = false; onPick(it) },
            onDismiss = { picking = false }
        )
    }
}

@Composable
private fun OptionRow(icon: ImageVector, label: String, detail: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
