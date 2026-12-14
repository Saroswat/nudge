package com.saroswatroy.nudge.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.Repeat
import com.saroswatroy.nudge.data.Step
import com.saroswatroy.nudge.data.TaskList
import com.saroswatroy.nudge.util.DateText
import com.saroswatroy.nudge.util.NaturalParser
import com.saroswatroy.nudge.util.Recurrence
import com.saroswatroy.nudge.util.Rule
import com.saroswatroy.nudge.util.advanceOccurrence
import com.saroswatroy.nudge.util.rule
import com.saroswatroy.nudge.util.dayBit
import com.saroswatroy.nudge.util.has
import com.saroswatroy.nudge.util.quickTimes
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private enum class RepeatUnit(val label: String) { Days("Days"), Weeks("Weeks"), Months("Months"), Years("Years") }

private fun Repeat.unit(): RepeatUnit? = when (this) {
    Repeat.DAILY -> RepeatUnit.Days
    Repeat.WEEKLY -> RepeatUnit.Weeks
    Repeat.MONTHLY, Repeat.MONTHLY_LAST -> RepeatUnit.Months
    Repeat.YEARLY -> RepeatUnit.Years
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSheet(
    request: EditRequest,
    lists: List<TaskList>,
    onDismiss: () -> Unit,
    onSave: (Item) -> Unit,
    onDelete: (Item) -> Unit,
    onSkip: (Item) -> Unit,
) {
    val existing = request.item
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(existing?.title ?: request.initialTitle) }
    var notes by remember { mutableStateOf(existing?.notes ?: request.initialNotes) }
    var showNotes by remember { mutableStateOf(notes.isNotEmpty()) }
    var steps by remember { mutableStateOf(existing?.checklist ?: emptyList()) }
    var focusNewStep by remember { mutableStateOf(false) }
    var manualDue by remember { mutableStateOf(existing?.dueAt) }
    var manualSet by remember { mutableStateOf(existing != null) }
    var repeat by remember { mutableStateOf(existing?.repeat ?: Repeat.NONE) }
    var interval by remember { mutableIntStateOf(existing?.repeatInterval?.coerceAtLeast(1) ?: 1) }
    var days by remember { mutableIntStateOf(existing?.repeatDays ?: 0) }
    var customOpen by remember {
        mutableStateOf(existing != null && (existing.repeatInterval > 1 || existing.repeatDays != 0 || existing.repeat == Repeat.MONTHLY_LAST))
    }
    var listId by remember { mutableStateOf(existing?.listId ?: request.presetList) }
    var priority by remember { mutableIntStateOf(existing?.priority ?: 0) }
    var ignoreParse by remember { mutableStateOf(existing != null) }
    var picking by remember { mutableStateOf(false) }

    val parsed = remember(title) { NaturalParser.parse(title) }
    val useParsed = !ignoreParse && !manualSet && parsed.found
    val due: Long? = if (useParsed) parsed.dueAt else manualDue
    val rule: Rule = if (useParsed && parsed.rule != null) parsed.rule!! else Rule(repeat, interval, days)
    var clock by remember(title, due) { mutableStateOf(System.currentTimeMillis()) }
    val issue = when {
        !ignoreParse && !manualSet && parsed.warning != null -> parsed.warning
        due != null && due != existing?.dueAt && due <= clock -> "This time has passed. Pick a future time or save without a date."
        else -> null
    }
    val quick = remember { quickTimes() }

    /** Once the person touches a manual control, lock in what the parser found. */
    fun adoptParse() {
        if (useParsed) {
            manualDue = parsed.dueAt
            parsed.rule?.let {
                repeat = it.repeat
                interval = it.interval
                days = it.days
                customOpen = it.interval > 1 || it.days != 0 || it.repeat == Repeat.MONTHLY_LAST
            }
            title = parsed.title
        }
        manualSet = true
    }

    fun save() {
        clock = System.currentTimeMillis()
        if (title.isBlank() || issue != null || (due != null && due != existing?.dueAt && due <= clock)) return
        val finalTitle = if (useParsed) parsed.title else title.trim()
        val stillPending = due != null && due > System.currentTimeMillis()
        val base = existing ?: Item(title = finalTitle)
        val sameSeries = existing != null && due != null && due == existing.dueAt && rule == existing.rule
        val rescheduled = existing != null && stillPending && due != existing.dueAt
        onSave(
            base.copy(
                title = finalTitle,
                notes = notes.trim(),
                dueAt = due,
                anchorAt = if (sameSeries) base.anchorAt else null,
                occurrenceAt = if (sameSeries) base.occurrenceAt else null,
                repeat = if (due == null) Repeat.NONE else rule.repeat,
                repeatInterval = if (due == null) 1 else rule.interval,
                repeatDays = if (due == null || rule.repeat != Repeat.WEEKLY) 0 else rule.days,
                streak = if (due == null || rule.repeat == Repeat.NONE) 0 else base.streak,
                checklist = steps.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() },
                listId = listId,
                priority = priority,
                done = if (rescheduled) false else base.done,
                completedAt = if (rescheduled) null else base.completedAt,
            )
        )
    }

    val speechAvailable = remember {
        context.packageManager.queryIntentActivities(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), 0).isNotEmpty()
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (!heard.isNullOrEmpty()) {
            val spoken = heard.replaceFirstChar { it.uppercase() }
            title = if (title.isBlank()) spoken else "${title.trimEnd()} $heard"
            if (existing == null) {
                manualSet = false
                ignoreParse = false
            }
        }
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
                    enabled = title.isNotBlank() && issue == null,
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
                ) { Text(if (existing == null) "Add" else "Save") }
            }
            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.Top) {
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
                    modifier = Modifier.weight(1f).padding(top = 8.dp).focusRequester(focus),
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
                if (speechAvailable) {
                    Spacer(Modifier.width(10.dp))
                    FilledTonalIconButton(onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_PROMPT, "What should I remind you about?")
                        try {
                            speech.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                        }
                    }) { Icon(Icons.Rounded.Mic, contentDescription = "Speak your reminder") }
                }
            }

            if (issue != null) {
                Text(issue, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                TextButton(onClick = {
                    ignoreParse = true
                    manualSet = true
                    manualDue = null
                    repeat = Repeat.NONE
                    days = 0
                    interval = 1
                }) { Text("Keep as an undated task") }
            }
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
                        val rep = parsed.rule?.let { " · ${Recurrence.describe(it)}" } ?: ""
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

            if (existing != null && existing.streak >= 2 && existing.repeat != Repeat.NONE) {
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = Color(0xFFE3A23B), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${existing.streak} in a row",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (!showNotes) {
                    TextButton(onClick = { showNotes = true }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Notes, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add a note")
                    }
                }
                if (steps.isEmpty()) {
                    TextButton(
                        onClick = { steps = listOf(Step("")); focusNewStep = true },
                        contentPadding = PaddingValues(horizontal = 0.dp)
                    ) {
                        Icon(Icons.Rounded.Checklist, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add a checklist")
                    }
                }
            }

            if (steps.isNotEmpty()) {
                Label("Checklist · ${steps.count { it.done }}/${steps.size}")
                steps.forEachIndexed { i, step ->
                    val stepFocus = remember(i) { FocusRequester() }
                    if (focusNewStep && i == steps.lastIndex) {
                        LaunchedEffect(steps.size) {
                            delay(80)
                            runCatching { stepFocus.requestFocus() }
                            focusNewStep = false
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = step.done,
                            onCheckedChange = { checked ->
                                steps = steps.toMutableList().also { it[i] = step.copy(done = checked) }
                            }
                        )
                        BasicTextField(
                            value = step.text,
                            onValueChange = { t -> steps = steps.toMutableList().also { it[i] = step.copy(text = t) } },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = if (step.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (step.done) TextDecoration.LineThrough else null
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(onNext = {
                                if (i == steps.lastIndex && step.text.isNotBlank()) {
                                    steps = steps + Step("")
                                    focusNewStep = true
                                }
                            }),
                            modifier = Modifier.weight(1f).focusRequester(stepFocus),
                            decorationBox = { inner ->
                                Box {
                                    if (step.text.isEmpty()) {
                                        Text(
                                            "Step ${i + 1}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                        IconButton(onClick = { steps = steps.toMutableList().also { it.removeAt(i) } }) {
                            Icon(Icons.Rounded.Close, "Remove step", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                TextButton(
                    onClick = { steps = steps + Step(""); focusNewStep = true },
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add a step")
                }
            }

            Label("When")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quick) { q ->
                    NudgeChip(selected = due == q.at, label = q.label, onClick = {
                        adoptParse()
                        manualDue = q.at
                    })
                }
                item {
                    NudgeChip(
                        selected = false,
                        label = "Pick a time",
                        icon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp)) },
                        onClick = {
                            adoptParse()
                            picking = true
                        }
                    )
                }
                if (due != null) {
                    item {
                        NudgeChip(selected = false, label = "No date", onClick = {
                            adoptParse()
                            manualDue = null
                            repeat = Repeat.NONE
                            interval = 1
                            days = 0
                            customOpen = false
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
                    val presets = listOf(Repeat.NONE, Repeat.DAILY, Repeat.WEEKDAYS, Repeat.WEEKLY, Repeat.MONTHLY, Repeat.YEARLY)
                    val isCustom = customOpen || rule.interval > 1 || rule.days != 0 || rule.repeat == Repeat.MONTHLY_LAST
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { r ->
                            NudgeChip(selected = !isCustom && rule.repeat == r, label = r.label, onClick = {
                                adoptParse()
                                repeat = r
                                interval = 1
                                days = 0
                                customOpen = false
                            })
                        }
                        item {
                            NudgeChip(selected = isCustom, label = "Custom", onClick = {
                                adoptParse()
                                customOpen = true
                                if (repeat == Repeat.NONE || repeat == Repeat.WEEKDAYS) repeat = Repeat.WEEKLY
                            })
                        }
                    }
                    AnimatedVisibility(visible = isCustom) {
                        CustomRepeat(
                            rule = rule,
                            onChange = { r ->
                                adoptParse()
                                repeat = r.repeat
                                interval = r.interval
                                days = r.days
                                customOpen = true
                            }
                        )
                    }
                    if (rule.repeat != Repeat.NONE) {
                        Text(
                            Recurrence.describe(rule),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                        )
                    }
                }
            }

            if (existing != null && !existing.done && existing.repeat != Repeat.NONE &&
                existing.dueAt != null && due == existing.dueAt && rule == existing.rule &&
                title == existing.title && notes == existing.notes && steps == existing.checklist &&
                priority == existing.priority && listId == existing.listId) {
                val next = existing.advanceOccurrence(System.currentTimeMillis(), completed = false)
                TextButton(onClick = { onSkip(existing) }) {
                    Text("Skip this occurrence · Next " + DateText.due(context, requireNotNull(next.dueAt)))
                }
                Text("Skipping resets the streak and checklist.", style = MaterialTheme.typography.bodySmall)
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

    if (picking) {
        DateTimePicker(
            initial = due,
            onPicked = {
                manualDue = it
                manualSet = true
                picking = false
            },
            onDismiss = { picking = false }
        )
    }
}

@Composable
private fun CustomRepeat(rule: Rule, onChange: (Rule) -> Unit) {
    val unit = rule.repeat.unit() ?: RepeatUnit.Weeks
    Column(Modifier.padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Every", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(12.dp))
            FilledTonalIconButton(
                onClick = { onChange(rule.copy(interval = (rule.interval - 1).coerceAtLeast(1))) },
                enabled = rule.interval > 1,
                modifier = Modifier.size(40.dp)
            ) { Icon(Icons.Rounded.Remove, "Fewer") }
            Text(
                "${rule.interval}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            FilledTonalIconButton(
                onClick = { onChange(rule.copy(interval = (rule.interval + 1).coerceAtMost(99))) },
                modifier = Modifier.size(40.dp)
            ) { Icon(Icons.Rounded.Add, "More") }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RepeatUnit.values().toList()) { u ->
                NudgeChip(selected = unit == u, label = u.label, onClick = {
                    val r = when (u) {
                        RepeatUnit.Days -> Repeat.DAILY
                        RepeatUnit.Weeks -> Repeat.WEEKLY
                        RepeatUnit.Months -> Repeat.MONTHLY
                        RepeatUnit.Years -> Repeat.YEARLY
                    }
                    onChange(Rule(r, rule.interval, if (r == Repeat.WEEKLY) rule.days else 0))
                })
            }
        }
        if (unit == RepeatUnit.Weeks) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.values().forEach { day ->
                    val on = rule.days.has(day)
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                            .toggleable(value = on, role = Role.Checkbox) {
                                onChange(rule.copy(days = rule.days xor dayBit(day)))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (unit == RepeatUnit.Months) {
            Spacer(Modifier.height(12.dp))
            NudgeChip(
                selected = rule.repeat == Repeat.MONTHLY_LAST,
                label = "On the last day of the month",
                onClick = {
                    onChange(rule.copy(repeat = if (rule.repeat == Repeat.MONTHLY_LAST) Repeat.MONTHLY else Repeat.MONTHLY_LAST))
                }
            )
        }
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
