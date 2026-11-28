package com.saroswatroy.nudge

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.data.Settings
import com.saroswatroy.nudge.data.TaskList
import com.saroswatroy.nudge.ui.NudgeRoot
import com.saroswatroy.nudge.ui.theme.NudgeTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            NudgeTheme(settings) {
                NudgeRoot(vm)
            }
        }
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as NudgeApplication).repo
    private val prefs = (application as NudgeApplication).prefs

    val items: StateFlow<List<Item>> =
        repo.items.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val lists: StateFlow<List<TaskList>> =
        repo.lists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val settings: StateFlow<Settings> =
        prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    fun save(item: Item) = viewModelScope.launch { repo.save(item) }
    fun setDone(item: Item, done: Boolean) = viewModelScope.launch { repo.setDone(item, done) }
    fun delete(item: Item) = viewModelScope.launch { repo.delete(item) }
    fun restore(item: Item) = viewModelScope.launch { repo.restore(item) }
    fun saveList(list: TaskList) = viewModelScope.launch { repo.saveList(list) }
    fun deleteList(list: TaskList) = viewModelScope.launch { repo.deleteList(list) }
    fun clearCompleted() = viewModelScope.launch { repo.clearCompleted() }
    fun setTheme(value: Int) = viewModelScope.launch { prefs.setTheme(value) }
    fun setDynamicColor(value: Boolean) = viewModelScope.launch { prefs.setDynamicColor(value) }
    fun dismissBatteryTip() = viewModelScope.launch { prefs.dismissBatteryTip() }

    suspend fun exportJson(): String = repo.exportJson()
    suspend fun importJson(json: String): Int = repo.importJson(json)
}
