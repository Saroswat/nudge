package com.saroswatroy.nudge.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.saroswatroy.nudge.Incoming
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saroswatroy.nudge.MainViewModel
import com.saroswatroy.nudge.data.Item
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab(val label: String, val selected: ImageVector, val idle: ImageVector) {
    Today("Today", Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle),
    Lists("Lists", Icons.Rounded.GridView, Icons.Outlined.GridView),
    Settings("Settings", Icons.Rounded.Tune, Icons.Outlined.Tune),
}

data class EditRequest(
    val item: Item?,
    val presetList: Long?,
    val initialTitle: String = "",
    val initialNotes: String = "",
)

private val StreakMilestones = setOf(3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 365)

@Composable
fun NudgeRoot(vm: MainViewModel, incoming: Incoming? = null, onIncomingHandled: () -> Unit = {}) {
    val items by vm.items.collectAsStateWithLifecycle()
    val lists by vm.lists.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    var openListId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<EditRequest?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }

    var searching by rememberSaveable { mutableStateOf(false) }
    var celebrating by remember { mutableStateOf(false) }
    var justCompleted by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(incoming) {
        val request = incoming ?: return@LaunchedEffect
        tab = Tab.Today
        openListId = null
        searching = false
        editing = EditRequest(null, null, request.title, request.notes)
        onIncomingHandled()
    }

    // Celebrate when the last thing due today gets ticked off.
    val openDueToday = remember(items, now) {
        val zone = java.time.ZoneId.systemDefault()
        val end = java.time.LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        items.count { !it.done && it.dueAt != null && it.dueAt < end }
    }
    var previousDue by remember { mutableIntStateOf(-1) }
    LaunchedEffect(openDueToday) {
        if (previousDue > 0 && openDueToday == 0 && justCompleted) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            celebrating = true
            launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar("Day cleared. Everything for today is done.")
            }
        }
        previousDue = openDueToday
        justCompleted = false
    }

    BackHandler(enabled = searching) { searching = false }
    BackHandler(enabled = !searching && openListId != null) { openListId = null }
    BackHandler(enabled = !searching && openListId == null && tab != Tab.Today) { tab = Tab.Today }

    val onToggle: (Item) -> Unit = { item ->
        val completing = !item.done
        if (completing) justCompleted = true
        scope.launch {
            val streak = vm.setDone(item, completing)
            if (completing && streak in StreakMilestones) {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar("$streak in a row for “${item.title}”. Keep it going.")
            }
        }
    }
    val onOpen: (Item) -> Unit = { editing = EditRequest(it, null) }
    val onDelete: (Item) -> Unit = { item ->
        vm.delete(item)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = "Deleted “${item.title}”",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) vm.restore(item)
        }
    }

    val openList = lists.firstOrNull { it.id == openListId }
    val showFab = !searching && (openList != null || tab != Tab.Settings)
    val config = LocalConfiguration.current
    val wide = config.screenWidthDp >= 840 || config.screenWidthDp > config.screenHeightDp
    val useRail = wide && openList == null

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (openList == null && !useRail) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(if (tab == t) t.selected else t.idle, contentDescription = null) },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(visible = showFab, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                ExtendedFloatingActionButton(
                    onClick = { editing = EditRequest(null, openList?.id) },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("New nudge") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large,
                )
            }
        }
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            if (useRail) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Spacer(Modifier.weight(1f))
                    Tab.entries.forEach { t ->
                        NavigationRailItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(if (tab == t) t.selected else t.idle, contentDescription = null) },
                            label = { Text(t.label) },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val screen: Any = if (searching) "search" else openList?.id ?: tab
            Crossfade(targetState = screen, label = "screen") { target ->
                when {
                    target == "search" -> SearchScreen(
                        vm = vm,
                        lists = lists,
                        items = items,
                        now = now,
                        onBack = { searching = false },
                        onToggle = onToggle,
                        onOpen = onOpen,
                        onDelete = onDelete,
                    )
                    target is Long && openList != null -> ListDetailScreen(
                        list = openList,
                        items = items.filter { it.listId == openList.id },
                        now = now,
                        onBack = { openListId = null },
                        onToggle = onToggle,
                        onOpen = onOpen,
                        onDelete = onDelete,
                        onSaveList = vm::saveList,
                        onDeleteList = {
                            openListId = null
                            vm.deleteList(it)
                        },
                    )
                    target == Tab.Lists -> ListsScreen(
                        lists = lists,
                        items = items,
                        onOpenList = { openListId = it.id },
                        onSaveList = vm::saveList,
                    )
                    target == Tab.Settings -> SettingsScreen(
                        settings = settings,
                        vm = vm,
                        snackbar = snackbar,
                    )
                    else -> HomeScreen(
                        items = items,
                        lists = lists,
                        now = now,
                        onToggle = onToggle,
                        onOpen = onOpen,
                        onDelete = onDelete,
                        onClearCompleted = vm::clearCompleted,
                        batteryTipDismissed = settings.batteryTipDismissed,
                        onDismissBatteryTip = vm::dismissBatteryTip,
                        onSearch = { searching = true },
                    )
                }
            }
        }
        }
    }
    if (celebrating) Celebration(onFinished = { celebrating = false })
    }

    editing?.let { request ->
        EditSheet(
            request = request,
            onSkip = {
                vm.skip(it)
                editing = null
            },
            lists = lists,
            onDismiss = { editing = null },
            onSave = {
                vm.save(it)
                editing = null
            },
            onDelete = {
                editing = null
                onDelete(it)
            }
        )
    }
}
