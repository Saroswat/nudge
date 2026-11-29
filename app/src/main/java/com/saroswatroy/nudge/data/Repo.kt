package com.saroswatroy.nudge.data

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.saroswatroy.nudge.alarm.AlarmScheduler
import com.saroswatroy.nudge.util.Recurrence
import com.saroswatroy.nudge.util.rule
import com.saroswatroy.nudge.widget.NudgeWidget
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

class Repo(private val context: Context, private val dao: NudgeDao) {

    val items: Flow<List<Item>> = dao.observeItems()
    val lists: Flow<List<TaskList>> = dao.observeLists()

    suspend fun item(id: Long): Item? = dao.item(id)
    suspend fun list(id: Long): TaskList? = dao.list(id)

    suspend fun save(item: Item): Long {
        val id = if (item.id == 0L) dao.insert(item) else {
            dao.update(item); item.id
        }
        AlarmScheduler.schedule(context, item.copy(id = id))
        refreshWidget()
        return id
    }

    /**
     * Completing a repeating item rolls it forward to its next occurrence and grows its streak.
     * Returns the streak after the change (0 for one-off items).
     */
    suspend fun setDone(item: Item, done: Boolean): Int {
        val due = item.dueAt
        val now = System.currentTimeMillis()
        return if (done && item.repeat != Repeat.NONE && due != null) {
            val (next, steps) = Recurrence.nextWithSteps(due, item.rule, now)
            // Completed within its own occurrence: the streak continues. Missed one or more: start again.
            val streak = if (steps <= 1) item.streak + 1 else 1
            save(item.copy(dueAt = next, streak = streak, checklist = item.checklist.map { it.copy(done = false) }))
            streak
        } else {
            save(item.copy(done = done, completedAt = if (done) now else null))
            0
        }
    }

    suspend fun snooze(item: Item, minutes: Int) {
        snoozeUntil(item, System.currentTimeMillis() + minutes * 60_000L)
    }

    suspend fun snoozeUntil(item: Item, at: Long) {
        save(item.copy(dueAt = at, done = false))
    }

    suspend fun search(query: String): List<Item> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val lists = dao.allLists().associateBy { it.id }
        return dao.allItems().filter { item ->
            item.title.lowercase().contains(q) ||
                item.notes.lowercase().contains(q) ||
                item.checklist.any { it.text.lowercase().contains(q) } ||
                (item.listId?.let { lists[it]?.name?.lowercase()?.contains(q) } ?: false)
        }.sortedWith(compareBy<Item> { it.done }.thenBy { it.dueAt ?: Long.MAX_VALUE })
    }

    suspend fun delete(item: Item) {
        AlarmScheduler.cancel(context, item.id)
        dao.delete(item)
        refreshWidget()
    }

    suspend fun restore(item: Item) {
        dao.insert(item)
        AlarmScheduler.schedule(context, item)
        refreshWidget()
    }

    suspend fun saveList(list: TaskList): Long =
        if (list.id == 0L) dao.insertList(list) else {
            dao.updateList(list); list.id
        }

    suspend fun deleteList(list: TaskList) {
        dao.itemsInList(list.id).forEach { AlarmScheduler.cancel(context, it.id) }
        dao.deleteItemsInList(list.id)
        dao.deleteList(list)
        refreshWidget()
    }

    suspend fun clearCompleted() {
        dao.clearCompleted()
        refreshWidget()
    }

    suspend fun rescheduleAll() {
        dao.allItems().forEach { AlarmScheduler.schedule(context, it) }
    }

    /** Open items that are overdue or due today, soonest first. */
    suspend fun dueToday(): List<Item> {
        val zone = ZoneId.systemDefault()
        val endOfToday = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return dao.allItems()
            .filter { !it.done && it.dueAt != null && it.dueAt < endOfToday }
            .sortedBy { it.dueAt }
    }

    suspend fun exportJson(): String = Backup.toJson(dao.allLists(), dao.allItems())

    suspend fun importJson(json: String): Int {
        val (lists, items) = Backup.fromJson(json)
        dao.allItems().forEach { AlarmScheduler.cancel(context, it.id) }
        dao.replaceAll(lists, items)
        rescheduleAll()
        refreshWidget()
        return items.size
    }

    suspend fun refreshWidget() {
        runCatching { NudgeWidget().updateAll(context) }
    }
}
