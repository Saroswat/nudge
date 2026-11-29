package com.saroswatroy.nudge.data

import org.json.JSONArray
import org.json.JSONObject

object Backup {
    private const val FORMAT = "nudge-backup"

    fun toJson(lists: List<TaskList>, items: List<Item>): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("lists", JSONArray().apply {
            lists.forEach {
                put(
                    JSONObject()
                        .put("id", it.id)
                        .put("name", it.name)
                        .put("color", it.color)
                        .put("emoji", it.emoji)
                        .put("position", it.position)
                )
            }
        })
        root.put("items", JSONArray().apply {
            items.forEach {
                put(
                    JSONObject()
                        .put("id", it.id)
                        .put("title", it.title)
                        .put("notes", it.notes)
                        .put("listId", it.listId ?: JSONObject.NULL)
                        .put("dueAt", it.dueAt ?: JSONObject.NULL)
                        .put("repeat", it.repeat.name)
                        .put("priority", it.priority)
                        .put("done", it.done)
                        .put("completedAt", it.completedAt ?: JSONObject.NULL)
                        .put("createdAt", it.createdAt)
                        .put("repeatInterval", it.repeatInterval)
                        .put("repeatDays", it.repeatDays)
                        .put("streak", it.streak)
                        .put("checklist", Converters().fromSteps(it.checklist))
                )
            }
        })
        return root.toString(2)
    }

    fun fromJson(text: String): Pair<List<TaskList>, List<Item>> {
        val root = JSONObject(text)
        require(root.optString("format") == FORMAT) { "This file isn't a Nudge backup." }

        fun JSONObject.longOrNull(key: String): Long? = if (isNull(key) || !has(key)) null else getLong(key)

        val listsJson = root.getJSONArray("lists")
        val lists = (0 until listsJson.length()).map { i ->
            val o = listsJson.getJSONObject(i)
            TaskList(
                id = o.getLong("id"),
                name = o.getString("name"),
                color = o.getInt("color"),
                emoji = o.optString("emoji", "📌"),
                position = o.optInt("position", i),
            )
        }
        val itemsJson = root.getJSONArray("items")
        val items = (0 until itemsJson.length()).map { i ->
            val o = itemsJson.getJSONObject(i)
            Item(
                id = o.getLong("id"),
                title = o.getString("title"),
                notes = o.optString("notes", ""),
                listId = o.longOrNull("listId"),
                dueAt = o.longOrNull("dueAt"),
                repeat = runCatching { Repeat.valueOf(o.optString("repeat", "NONE")) }.getOrDefault(Repeat.NONE),
                priority = o.optInt("priority", 0),
                done = o.optBoolean("done", false),
                completedAt = o.longOrNull("completedAt"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                repeatInterval = o.optInt("repeatInterval", 1).coerceAtLeast(1),
                repeatDays = o.optInt("repeatDays", 0),
                streak = o.optInt("streak", 0),
                checklist = stepsFromJson(o.optString("checklist", "")),
            )
        }
        return lists to items
    }
}
