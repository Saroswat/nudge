package com.saroswatroy.nudge.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class Repeat(val label: String) {
    NONE("Once"),
    DAILY("Daily"),
    WEEKDAYS("Weekdays"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
}

@Entity(tableName = "lists")
data class TaskList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int,
    val emoji: String,
    val position: Int = 0,
)

@Entity(tableName = "items", indices = [Index("listId"), Index("dueAt")])
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val listId: Long? = null,
    val dueAt: Long? = null,
    val repeat: Repeat = Repeat.NONE,
    val priority: Int = 0,
    val done: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

class Converters {
    @TypeConverter
    fun fromRepeat(r: Repeat): String = r.name

    @TypeConverter
    fun toRepeat(s: String): Repeat = runCatching { Repeat.valueOf(s) }.getOrDefault(Repeat.NONE)
}

@Dao
abstract class NudgeDao {
    @Query(
        "SELECT * FROM items ORDER BY done ASC, " +
            "CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END, dueAt ASC, priority DESC, createdAt DESC"
    )
    abstract fun observeItems(): Flow<List<Item>>

    @Query("SELECT * FROM lists ORDER BY position ASC, id ASC")
    abstract fun observeLists(): Flow<List<TaskList>>

    @Query("SELECT * FROM items")
    abstract suspend fun allItems(): List<Item>

    @Query("SELECT * FROM lists ORDER BY position ASC, id ASC")
    abstract suspend fun allLists(): List<TaskList>

    @Query("SELECT * FROM items WHERE id = :id")
    abstract suspend fun item(id: Long): Item?

    @Query("SELECT * FROM lists WHERE id = :id")
    abstract suspend fun list(id: Long): TaskList?

    @Query("SELECT * FROM items WHERE listId = :listId")
    abstract suspend fun itemsInList(listId: Long): List<Item>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(item: Item): Long

    @Update
    abstract suspend fun update(item: Item)

    @Delete
    abstract suspend fun delete(item: Item)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertList(list: TaskList): Long

    @Update
    abstract suspend fun updateList(list: TaskList)

    @Delete
    abstract suspend fun deleteList(list: TaskList)

    @Query("DELETE FROM items WHERE listId = :listId")
    abstract suspend fun deleteItemsInList(listId: Long)

    @Query("DELETE FROM items WHERE done = 1")
    abstract suspend fun clearCompleted()

    @Query("DELETE FROM items")
    abstract suspend fun wipeItems()

    @Query("DELETE FROM lists")
    abstract suspend fun wipeLists()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertItems(items: List<Item>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertLists(lists: List<TaskList>)

    @Transaction
    open suspend fun replaceAll(lists: List<TaskList>, items: List<Item>) {
        wipeItems()
        wipeLists()
        insertLists(lists)
        insertItems(items)
    }
}

@Database(entities = [Item::class, TaskList::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class NudgeDb : RoomDatabase() {
    abstract fun dao(): NudgeDao

    companion object {
        fun create(context: Context): NudgeDb =
            Room.databaseBuilder(context, NudgeDb::class.java, "nudge.db")
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        val seed = listOf(
                            Triple("Personal", ListColors[0], "🏡"),
                            Triple("Work", ListColors[3], "💼"),
                            Triple("Groceries", ListColors[1], "🛒"),
                        )
                        seed.forEachIndexed { i, (name, color, emoji) ->
                            db.execSQL(
                                "INSERT INTO lists (name, color, emoji, position) VALUES (?, ?, ?, ?)",
                                arrayOf<Any>(name, color, emoji, i)
                            )
                        }
                    }
                })
                .build()
    }
}

/** Hand-picked list colours: warm, muted, and legible in both themes. */
val ListColors: List<Int> = listOf(
    0xFFE8604C.toInt(), // coral
    0xFF6F9A7E.toInt(), // sage
    0xFF8E6AA0.toInt(), // plum
    0xFF4A7FA7.toInt(), // ocean
    0xFFE3A23B.toInt(), // marigold
    0xFFD9668E.toInt(), // rose
    0xFF6B7A86.toInt(), // slate
    0xFF8A9A3B.toInt(), // moss
)

val ListEmojis: List<String> = listOf(
    "🏡", "💼", "🛒", "🎯", "📚", "💪", "✈️", "🎁", "💡", "🧾", "🌱", "🐾", "🎵", "🍳", "🧘", "❤️"
)
