package com.saroswatroy.nudge.data

import org.json.JSONArray
import org.json.JSONObject

object Backup {
    private const val FORMAT = "nudge-backup"

    fun toJson(lists: List<TaskList>, items: List<Item>): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", 2)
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
                        .put("anchorAt", it.anchorAt ?: JSONObject.NULL)
                        .put("occurrenceAt", it.occurrenceAt ?: JSONObject.NULL)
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

        require(root.getInt("version") in 1..2) { "Unsupported backup version." }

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
                anchorAt = o.longOrNull("anchorAt"),
                occurrenceAt = o.longOrNull("occurrenceAt"),
                repeat = Repeat.valueOf(o.getString("repeat")),
                priority = o.optInt("priority", 0),
                done = o.optBoolean("done", false),
                completedAt = o.longOrNull("completedAt"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                repeatInterval = o.optInt("repeatInterval", 1),
                repeatDays = o.optInt("repeatDays", 0),
                streak = o.optInt("streak", 0),
                checklist = o.optString("checklist", "").let { raw ->
                    if (raw.isEmpty()) emptyList() else {
                        val steps = JSONArray(raw)
                        List(steps.length()) { index ->
                            val step = steps.getJSONObject(index)
                            Step(step.getString("t"), step.getBoolean("d"))
                        }
                    }
                },
            )
        }
        val ids = lists.map { it.id }.toSet()
        require(ids.size == lists.size && lists.all { it.id > 0 && it.name.isNotBlank() }) {
            "Invalid or duplicate list in backup."
        }
        require(items.map { it.id }.toSet().size == items.size && items.all { item ->
            item.id > 0 && item.title.isNotBlank() && item.repeatInterval in 1..99 &&
                item.repeatDays in 0..127 && item.streak >= 0 &&
                (item.listId == null || item.listId in ids) &&
                (item.repeat == Repeat.NONE || item.dueAt != null) &&
                listOfNotNull(item.dueAt, item.anchorAt, item.occurrenceAt).all { it in 0..253402300799999L }
        }) { "Invalid reminder, duplicate ID or missing list in backup." }
        return lists to items
    }
}
