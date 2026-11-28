package com.saroswatroy.nudge.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.ListColors
import com.saroswatroy.nudge.data.ListEmojis
import com.saroswatroy.nudge.data.TaskList

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListsScreen(
    lists: List<TaskList>,
    items: List<Item>,
    onOpenList: (TaskList) -> Unit,
    onSaveList: (TaskList) -> Unit,
) {
    var editing by remember { mutableStateOf<TaskList?>(null) }
    var creating by remember { mutableStateOf(false) }
    val openCounts = remember(items) { items.filter { !it.done }.groupingBy { it.listId }.eachCount() }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 12.dp)) {
                Text("Lists", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tap to open. Press and hold to edit.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(lists, key = { it.id }) { list ->
            val color = Color(list.color)
            val count = openCounts[list.id] ?: 0
            Surface(
                shape = MaterialTheme.shapes.large,
                color = color.copy(alpha = 0.14f),
                modifier = Modifier
                    .heightIn(min = 156.dp)
                    .clip(MaterialTheme.shapes.large)
                    .combinedClickable(onClick = { onOpenList(list) }, onLongClick = { editing = list })
            ) {
                Column(Modifier.padding(18.dp)) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(color.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) { Text(list.emoji, fontSize = 24.sp) }
                    Spacer(Modifier.height(28.dp))
                    Text(
                        list.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        when (count) {
                            0 -> "All done"
                            1 -> "1 open"
                            else -> "$count open"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item(key = "new") {
            Box(
                Modifier
                    .heightIn(min = 156.dp)
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                    .clickable { creating = true },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text("New list", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    }

    if (creating) {
        ListEditor(
            initial = null,
            nextPosition = lists.size,
            onDismiss = { creating = false },
            onSave = { onSaveList(it); creating = false },
            onDelete = null,
        )
    }
    editing?.let { list ->
        ListEditor(
            initial = list,
            nextPosition = lists.size,
            onDismiss = { editing = null },
            onSave = { onSaveList(it); editing = null },
            onDelete = null,
        )
    }
}

@Composable
fun ListDetailScreen(
    list: TaskList,
    items: List<Item>,
    now: Long,
    onBack: () -> Unit,
    onToggle: (Item) -> Unit,
    onOpen: (Item) -> Unit,
    onDelete: (Item) -> Unit,
    onSaveList: (TaskList) -> Unit,
    onDeleteList: (TaskList) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    val open = items.filter { !it.done }
    val done = items.filter { it.done }
    val color = Color(list.color)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "top") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { editing = true }) { Icon(Icons.Rounded.Edit, "Edit list") }
            }
        }
        item(key = "title") {
            Column(Modifier.padding(start = 4.dp, bottom = 8.dp)) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(color.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) { Text(list.emoji, fontSize = 28.sp) }
                Spacer(Modifier.height(14.dp))
                Text(list.name, style = MaterialTheme.typography.displaySmall)
                Text(
                    if (open.isEmpty()) "Nothing open" else "${open.size} open",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (open.isEmpty() && done.isEmpty()) {
            item(key = "empty") {
                EmptyState("Nothing here yet", "Add the first thing with the button below.")
            }
        }
        items(open, key = { it.id }) { item ->
            ItemRow(item, list, now, onToggle, onOpen, onDelete, Modifier.animateItem(), showList = false)
        }
        if (done.isNotEmpty()) {
            item(key = "done_header") {
                TextButton(onClick = { showDone = !showDone }, modifier = Modifier.animateItem()) {
                    Text(if (showDone) "Hide completed" else "Show completed · ${done.size}")
                }
            }
            if (showDone) {
                items(done, key = { it.id }) { item ->
                    ItemRow(item, list, now, onToggle, onOpen, onDelete, Modifier.animateItem(), showList = false)
                }
            }
        }
    }
    }

    if (editing) {
        ListEditor(
            initial = list,
            nextPosition = list.position,
            onDismiss = { editing = false },
            onSave = { onSaveList(it); editing = false },
            onDelete = { editing = false; onDeleteList(list) },
        )
    }
}

@Composable
private fun ListEditor(
    initial: TaskList?,
    nextPosition: Int,
    onDismiss: () -> Unit,
    onSave: (TaskList) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.emoji ?: ListEmojis[3]) }
    var colorIndex by remember {
        mutableIntStateOf(ListColors.indexOf(initial?.color ?: ListColors[0]).coerceAtLeast(0))
    }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete “${initial?.name}”?") },
            text = { Text("Everything in this list will be deleted too. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep it") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New list" else "Edit list") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ListEmojis) { e ->
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (e == emoji) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center
                        ) { Text(e, fontSize = 20.sp) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ListColors.size) { i ->
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(ListColors[i]))
                                .clickable { colorIndex = i },
                            contentAlignment = Alignment.Center
                        ) {
                            if (i == colorIndex) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    val base = initial ?: TaskList(name = "", color = 0, emoji = "", position = nextPosition)
                    onSave(base.copy(name = name.trim(), emoji = emoji, color = ListColors[colorIndex]))
                }
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
