package com.saroswatroy.nudge.data

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.saroswatroy.nudge.alarm.AlarmScheduler
import com.saroswatroy.nudge.util.Recurrence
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

    /** Completing a repeating item rolls it forward to its next occurrence. */
    suspend fun setDone(item: Item, done: Boolean) {
        val due = item.dueAt
        if (done && item.repeat != Repeat.NONE && due != null) {
            save(item.copy(dueAt = Recurrence.next(due, item.repeat, System.currentTimeMillis())))
        } else {
            save(item.copy(done = done, completedAt = if (done) System.currentTimeMillis() else null))
        }
    }

    suspend fun snooze(item: Item, minutes: Int) {
        save(item.copy(dueAt = System.currentTimeMillis() + minutes * 60_000L, done = false))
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
