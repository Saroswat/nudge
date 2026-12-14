package com.saroswatroy.nudge

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saroswatroy.nudge.alarm.Summary
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.Settings
import com.saroswatroy.nudge.data.TaskList
import com.saroswatroy.nudge.ui.NudgeRoot
import com.saroswatroy.nudge.ui.theme.NudgeTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val ACTION_NEW_NUDGE = "com.saroswatroy.nudge.NEW"

/** A request from outside the app to start a new reminder: shared text, the shortcut or the widget. */
data class Incoming(val title: String = "", val notes: String = "", val token: Long = System.nanoTime())

class MainActivity : ComponentActivity() {
    private val incoming = mutableStateOf<Incoming?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            NudgeTheme(settings) {
                NudgeRoot(vm, incoming.value, onIncomingHandled = { incoming.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
                if (text.isEmpty() && subject.isEmpty()) return
                val firstLine = (subject.ifEmpty { text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty() }).take(120)
                val rest = if (subject.isNotEmpty()) text else text.removePrefix(firstLine).trim()
                incoming.value = Incoming(title = firstLine, notes = rest.take(2000))
            }
            ACTION_NEW_NUDGE -> incoming.value = Incoming()
        }
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NudgeApplication
    private val repo = app.repo
    private val prefs = app.prefs

    val items: StateFlow<List<Item>> =
        repo.items.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val lists: StateFlow<List<TaskList>> =
        repo.lists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val settings: StateFlow<Settings> =
        prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    fun skip(item: Item) = viewModelScope.launch { repo.skip(item) }
    fun save(item: Item) = viewModelScope.launch { repo.save(item) }

    /** Returns the new streak for repeating reminders (0 otherwise). */
    suspend fun setDone(item: Item, done: Boolean): Int = repo.setDone(item, done)

    fun delete(item: Item) = viewModelScope.launch { repo.delete(item) }
    fun restore(item: Item) = viewModelScope.launch { repo.restore(item) }
    fun saveList(list: TaskList) = viewModelScope.launch { repo.saveList(list) }
    fun deleteList(list: TaskList) = viewModelScope.launch { repo.deleteList(list) }
    fun clearCompleted() = viewModelScope.launch { repo.clearCompleted() }
    fun setTheme(value: Int) = viewModelScope.launch { prefs.setTheme(value) }
    fun setDynamicColor(value: Boolean) = viewModelScope.launch { prefs.setDynamicColor(value) }
    fun dismissBatteryTip() = viewModelScope.launch { prefs.dismissBatteryTip() }
    fun setKeepNudging(value: Boolean) = viewModelScope.launch { prefs.setKeepNudging(value) }
    fun setSummary(enabled: Boolean, minutes: Int) = viewModelScope.launch {
        prefs.setSummary(enabled, minutes)
        Summary.schedule(app, settings.value.copy(summaryEnabled = enabled, summaryMinutes = minutes))
    }

    suspend fun search(query: String): List<Item> = repo.search(query)
    suspend fun exportJson(): String = repo.exportJson()
    suspend fun importJson(json: String): Int = repo.importJson(json)
}
