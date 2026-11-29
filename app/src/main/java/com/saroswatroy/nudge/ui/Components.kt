package com.saroswatroy.nudge.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.Repeat
import com.saroswatroy.nudge.data.TaskList
import com.saroswatroy.nudge.ui.theme.Coral
import com.saroswatroy.nudge.ui.theme.Marigold
import com.saroswatroy.nudge.util.DateText
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CheckCircle(checked: Boolean, color: Color, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val fill by animateColorAsState(if (checked) color else Color.Transparent, label = "checkFill")
    val tickScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
        label = "tick"
    )
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .border(2.dp, color, CircleShape)
                .background(fill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(17.dp)
                    .graphicsLayer { scaleX = tickScale; scaleY = tickScale; alpha = tickScale }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemRow(
    item: Item,
    list: TaskList?,
    now: Long,
    onToggle: (Item) -> Unit,
    onOpen: (Item) -> Unit,
    onDelete: (Item) -> Unit,
    modifier: Modifier = Modifier,
    showList: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.currentValue) {
        when (state.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggle(item)
                state.reset()
            }
            SwipeToDismissBoxValue.EndToStart -> onDelete(item)
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }
    val accent = list?.let { Color(it.color) } ?: MaterialTheme.colorScheme.primary

    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            val direction = state.dismissDirection
            val bg = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.secondaryContainer
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                else -> Color.Transparent
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.large)
                    .background(bg)
                    .padding(horizontal = 24.dp),
                contentAlignment = if (direction == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Icon(
                        Icons.Rounded.Check, "Complete", tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    SwipeToDismissBoxValue.EndToStart -> Icon(
                        Icons.Rounded.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    else -> Unit
                }
            }
        }
    ) {
        Surface(
            onClick = { onOpen(item) },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CheckCircle(
                    checked = item.done,
                    color = accent,
                    onToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggle(item)
                    }
                )
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.notes.isNotBlank()) {
                        Text(
                            item.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val hasMeta = item.dueAt != null || (showList && list != null) || item.checklist.isNotEmpty()
                    if (hasMeta) {
                        Spacer(Modifier.height(6.dp))
                        MetaLine(item, list, now, showList)
                    }
                }
                if (item.priority > 0 && !item.done) {
                    Icon(Icons.Rounded.Flag, "Important", tint = Coral, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun MetaLine(item: Item, list: TaskList?, now: Long, showList: Boolean) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item.dueAt?.let { due ->
            val overdue = !item.done && due < now
            val tint = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, null, tint = tint, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    DateText.due(context, due, now),
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = if (overdue) FontWeight.SemiBold else FontWeight.Medium
                )
            }
            if (item.repeat != Repeat.NONE) {
                Icon(
                    Icons.Rounded.Repeat, com.saroswatroy.nudge.util.Recurrence.describe(com.saroswatroy.nudge.util.Rule(item.repeat, item.repeatInterval, item.repeatDays)),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp)
                )
            }
        }
        if (item.repeat != Repeat.NONE && item.streak >= 2 && !item.done) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalFireDepartment, "Streak", tint = Marigold, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(2.dp))
                Text("${item.streak}", style = MaterialTheme.typography.labelSmall, color = Marigold, fontWeight = FontWeight.SemiBold)
            }
        }
        if (item.checklist.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Checklist, "Checklist", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    "${item.checklist.count { it.done }}/${item.checklist.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showList && list != null) {
            Text(
                "${list.emoji} ${list.name}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, count: Int, tone: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(start = 4.dp, top = 18.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(tone))
        Spacer(Modifier.width(10.dp))
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text("$count", style = MaterialTheme.typography.labelMedium, color = tone)
    }
}

@Composable
fun ProgressRing(fraction: Float, modifier: Modifier = Modifier, color: Color, track: Color) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(stiffness = Spring.StiffnessLow), label = "ring")
    Canvas(modifier) {
        val stroke = 7.dp.toPx()
        drawArc(track, 0f, 360f, false, style = Stroke(stroke))
        drawArc(color, -90f, 360f * animated, false, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/** A small drawn sun: shown when the day is clear. */
@Composable
fun SunIllustration(modifier: Modifier = Modifier) {
    val rays = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension * 0.22f
        drawCircle(Marigold.copy(alpha = 0.18f), radius = r * 2.1f, center = c)
        drawCircle(Marigold, radius = r, center = c)
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            val start = Offset(c.x + (r * 1.45f) * cos(a).toFloat(), c.y + (r * 1.45f) * sin(a).toFloat())
            val end = Offset(c.x + (r * 1.8f) * cos(a).toFloat(), c.y + (r * 1.8f) * sin(a).toFloat())
            drawLine(rays, start, end, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, minuteOfDay: Int = currentMinuteOfDay()) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SkyIllustration(minuteOfDay, Modifier.size(150.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
