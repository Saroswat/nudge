package com.saroswatroy.nudge.ui

import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.saroswatroy.nudge.util.DateText
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saroswatroy.nudge.alarm.Notifications
import com.saroswatroy.nudge.data.Backup
import com.saroswatroy.nudge.BuildConfig
import com.saroswatroy.nudge.MainViewModel
import com.saroswatroy.nudge.R
import com.saroswatroy.nudge.data.Settings
import com.saroswatroy.nudge.ui.theme.Coral
import com.saroswatroy.nudge.util.Reliability
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.AlarmOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, vm: MainViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingImport by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var pickingSummaryTime by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                val json = vm.exportJson()
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(json.toByteArray()) }
                }
            }.isSuccess
            snackbar.showSnackbar(if (ok) "Backup saved" else "Couldn't save the backup")
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val preview = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = java.io.ByteArrayOutputStream()
                    requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val size = input.read(buffer)
                            if (size < 0) break
                            require(bytes.size() + size <= 16 * 1024 * 1024) { "Backup exceeds 16 MB." }
                            bytes.write(buffer, 0, size)
                        }
                    }
                    val json = bytes.toByteArray().decodeToString()
                    val (lists, items) = Backup.fromJson(json)
                    json to "${items.size} reminders · ${lists.size} lists · ${items.count { it.done }} completed"
                }
            }
            preview.onSuccess { pendingImport = it }
                .onFailure { snackbar.showSnackbar("Cannot read this backup. Your data is unchanged.") }
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 40.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(24.dp))

        Group("Appearance") {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                RowIcon(Icons.Rounded.Palette)
                Spacer(Modifier.width(14.dp))
                Text("Theme", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                listOf("System", "Light", "Dark").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = settings.theme == i,
                        onClick = { vm.setTheme(i) },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = 3)
                    ) { Text(label) }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Match my wallpaper", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Use your phone's Material You colours",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = settings.dynamicColor, onCheckedChange = { vm.setDynamicColor(it) })
                }
            }
        }

        Group("Notifications") {
            SwitchRow(
                Icons.Rounded.NotificationsActive,
                "Keep nudging",
                "Up to 12 extra alerts, about five minutes apart. Battery settings may delay them.",
                settings.keepNudging
            ) { vm.setKeepNudging(it) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SwitchRow(
                Icons.Rounded.WbSunny,
                "Morning summary",
                "A short look at your day, only when something is due",
                settings.summaryEnabled
            ) { vm.setSummary(it, settings.summaryMinutes) }
            if (settings.summaryEnabled) {
                ActionRow(
                    Icons.Rounded.Schedule,
                    "Summary time",
                    DateText.time(context, java.time.LocalDate.now().atTime(settings.summaryMinutes / 60, settings.summaryMinutes % 60)
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
                ) { pickingSummaryTime = true }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ActionRow(Icons.Rounded.Notifications, "Notification settings", "Sound, vibration and lock screen") {
                context.startActivity(
                    Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
        }

        Group("Reliability") {
            ReliabilityRows()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ActionRow(Icons.Rounded.NotificationsActive, "Send a test notification", "Check sound and visibility on this phone") {
                val sent = Notifications.test(context)
                scope.launch {
                    snackbar.showSnackbar(if (sent) "Test sent. Check your notifications." else "Enable reminder notifications first.")
                }
            }
        }

        Group("Your data") {
            ActionRow(Icons.Rounded.Download, "Export backup", "Lists and reminders in a readable JSON file. Store it privately.") {
                exportLauncher.launch("nudge-backup-${LocalDate.now()}.json")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ActionRow(Icons.Rounded.Upload, "Restore from backup", "Replace everything with a saved file") {
                importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ActionRow(Icons.Rounded.CleaningServices, "Clear completed", "Remove everything you've ticked off") {
                confirmClear = true
            }
        }

        Spacer(Modifier.height(16.dp))
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                RowIcon(Icons.Rounded.Lock)
                Spacer(Modifier.width(14.dp))
                Text(
                    "Everything stays on this phone. No account, no tracking, no internet access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(36.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(Coral),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_launcher_foreground), null,
                    tint = Color(0xFFFFF8F1), modifier = Modifier.size(96.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("Nudge", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Designed by Saroswat Roy",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
    }
    }

    pendingImport?.let { (json, counts) ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Restore this backup?") },
            text = { Text("$counts\n\nThis replaces all current lists and reminders. Settings stay unchanged. Export a copy first if you want to keep them.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        val result = runCatching { vm.importJson(json) }
                        snackbar.showSnackbar(
                            result.fold(
                                onSuccess = { "Restored $it reminders" },
                                onFailure = { it.message ?: "That file couldn't be restored" }
                            )
                        )
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } }
        )
    }

    if (pickingSummaryTime) {
        TimeOfDayPicker(
            initialMinutes = settings.summaryMinutes,
            onPicked = {
                pickingSummaryTime = false
                vm.setSummary(true, it)
            },
            onDismiss = { pickingSummaryTime = false }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear completed?") },
            text = { Text("Everything you've ticked off will be removed for good.") },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearCompleted() }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 10.dp)
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.Top) { content() }
    }
}

@Composable
private fun RowIcon(icon: ImageVector) {
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            RowIcon(icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReliabilityRows() {
    val context = LocalContext.current
    var alerts by remember { mutableStateOf(Notifications.canPost(context)) }
    var unrestricted by remember { mutableStateOf(Reliability.batteryUnrestricted(context)) }
    var exact by remember { mutableStateOf(Reliability.exactAlarmsAllowed(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        alerts = Notifications.canPost(context)
        unrestricted = Reliability.batteryUnrestricted(context)
        exact = Reliability.exactAlarmsAllowed(context)
    }
    ActionRow(
        Icons.Rounded.Notifications, "Reminder notifications",
        if (alerts) "Enabled · Tap for sound and vibration" else "Blocked · Tap to review notification settings"
    ) {
        val intent = if (androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            Intent(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(AndroidSettings.EXTRA_CHANNEL_ID, Notifications.CHANNEL)
        } else Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
        context.startActivity(intent.putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName))
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ActionRow(
        Icons.Rounded.BatteryChargingFull,
        "Battery use",
        if (unrestricted) "Unrestricted"
        else "Optimised. If reminders arrive late, set ${Reliability.batteryHint()}"
    ) { Reliability.openAppBatterySettings(context) }
    if (!exact) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ActionRow(Icons.Rounded.AlarmOn, "Exact timing is off", "Tap to allow alarms at the exact minute") {
            Reliability.openExactAlarmSettings(context)
        }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}
