package com.saroswatroy.nudge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.Repeat
import com.saroswatroy.nudge.data.TaskList
import com.saroswatroy.nudge.util.DateText
import com.saroswatroy.nudge.util.NaturalParser
import com.saroswatroy.nudge.util.quickTimes
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSheet(
    request: EditRequest,
    lists: List<TaskList>,
    onDismiss: () -> Unit,
    onSave: (Item) -> Unit,
    onDelete: (Item) -> Unit,
) {
    val existing = request.item
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(existing?.title ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var showNotes by remember { mutableStateOf(notes.isNotEmpty()) }
    var manualDue by remember { mutableStateOf(existing?.dueAt) }
    var manualSet by remember { mutableStateOf(existing != null) }
    var repeat by remember { mutableStateOf(existing?.repeat ?: Repeat.NONE) }
    var listId by remember { mutableStateOf(existing?.listId ?: request.presetList) }
    var priority by remember { mutableIntStateOf(existing?.priority ?: 0) }
    var ignoreParse by remember { mutableStateOf(existing != null) }
    var picker by remember { mutableIntStateOf(0) } // 0 none, 1 date, 2 time
    var pickedDate by remember { mutableStateOf<LocalDate?>(null) }

    val parsed = remember(title) { NaturalParser.parse(title) }
    val useParsed = !ignoreParse && !manualSet && parsed.found
    val due: Long? = if (useParsed) parsed.dueAt else manualDue
    val rule: Repeat = if (useParsed && parsed.repeat != null) parsed.repeat else repeat
    val quick = remember { quickTimes() }

    /** Once the person touches a manual control, lock in what the parser found. */
    fun adoptParse() {
        if (useParsed) {
            manualDue = parsed.dueAt
            parsed.repeat?.let { repeat = it }
            title = parsed.title
        }
        manualSet = true
    }

    fun save() {
        if (title.isBlank()) return
        val finalTitle = if (useParsed) parsed.title else title.trim()
        val stillPending = due != null && due > System.currentTimeMillis()
        val base = existing ?: Item(title = finalTitle)
        onSave(
            base.copy(
                title = finalTitle,
                notes = notes.trim(),
                dueAt = due,
                repeat = if (due == null) Repeat.NONE else rule,
                listId = listId,
                priority = priority,
                done = if (existing != null && stillPending && due != existing.dueAt) false else base.done,
                completedAt = if (existing != null && stillPending && due != existing.dueAt) null else base.completedAt,
            )
        )
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (existing == null) {
            delay(200)
            runCatching { focus.requestFocus() }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (existing == null) "New nudge" else "Edit nudge",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = { save() },
                    enabled = title.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
                ) { Text(if (existing == null) "Add" else "Save") }
            }
            Spacer(Modifier.height(14.dp))

            BasicTextField(
                value = title,
                onValueChange = { title = it },
                textStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                decorationBox = { inner ->
                    Box {
                        if (title.isEmpty()) {
                            Text(
                                "What should I remind you about?",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        inner()
                    }
                }
            )

            AnimatedVisibility(visible = useParsed) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.AutoAwesome, null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        val label = parsed.dueAt?.let { DateText.due(context, it) } ?: ""
                        val rep = parsed.repeat?.let { " · ${it.label}" } ?: ""
                        Text(
                            label + rep,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        IconButton(onClick = { ignoreParse = true }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Rounded.Close, "Ignore suggested time",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (showNotes) {
                BasicTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box {
                            if (notes.isEmpty()) {
                                Text(
                                    "Add a note",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                            inner()
                        }
                    }
                )
            } else {
                TextButton(onClick = { showNotes = true }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                    Icon(Icons.Rounded.Notes, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add a note")
                }
            }

            Label("When")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quick) { q ->
                    NudgeChip(
                        selected = due == q.at,
                        label = q.label,
                        onClick = {
                            adoptParse()
                            manualDue = q.at
                        }
                    )
                }
                item {
                    NudgeChip(
                        selected = false,
                        label = "Pick a time",
                        icon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp)) },
                        onClick = {
                            adoptParse()
                            picker = 1
                        }
                    )
                }
                if (due != null) {
                    item {
                        NudgeChip(selected = false, label = "No date", onClick = {
                            adoptParse()
                            manualDue = null
                            repeat = Repeat.NONE
                        })
                    }
                }
            }
            AnimatedVisibility(visible = due != null) {
                Text(
                    due?.let { DateText.due(context, it) } ?: "",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                )
            }

            AnimatedVisibility(visible = due != null) {
                Column {
                    Label("Repeat")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(Repeat.entries) { r ->
                            NudgeChip(selected = rule == r, label = r.label, onClick = {
                                adoptParse()
                                repeat = r
                            })
                        }
                    }
                }
            }

            Label("List")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    NudgeChip(selected = listId == null, label = "None", onClick = { listId = null })
                }
                items(lists, key = { it.id }) { l ->
                    NudgeChip(
                        selected = listId == l.id,
                        label = "${l.emoji}  ${l.name}",
                        accent = Color(l.color),
                        onClick = { listId = l.id }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            NudgeChip(
                selected = priority > 0,
                label = "Important",
                icon = { Icon(Icons.Rounded.Flag, null, Modifier.size(16.dp)) },
                onClick = { priority = if (priority > 0) 0 else 1 }
            )

            if (existing != null) {
                Spacer(Modifier.height(20.dp))
                TextButton(onClick = { onDelete(existing) }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                    Text("Delete this nudge", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (picker == 1) {
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val initial = (due ?: System.currentTimeMillis()).let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = initial,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc
            }
        )
        DatePickerDialog(
            onDismissRequest = { picker = 0 },
            confirmButton = {
                TextButton(onClick = {
                    pickedDate = dateState.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    } ?: LocalDate.now()
                    picker = 2
                }) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = { picker = 0 }) { Text("Cancel") } }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (picker == 2) {
        val start = due?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime() } ?: LocalTime.of(9, 0)
        val timeState = rememberTimePickerState(
            initialHour = start.hour,
            initialMinute = start.minute,
            is24Hour = android.text.format.DateFormat.is24HourFormat(context)
        )
        AlertDialog(
            onDismissRequest = { picker = 0 },
            title = { Text("What time?") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val d = pickedDate ?: LocalDate.now()
                    manualDue = d.atTime(timeState.hour, timeState.minute)
                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    manualSet = true
                    picker = 0
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { picker = 0 }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp, start = 2.dp)
    )
}

@Composable
private fun NudgeChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    accent: Color? = null,
    icon: (@Composable () -> Unit)? = null,
) {
    val selColor = accent?.copy(alpha = 0.22f) ?: MaterialTheme.colorScheme.primaryContainer
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = icon,
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = selColor,
            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onSurface,
        )
    )
}
