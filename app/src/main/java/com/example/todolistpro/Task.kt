package com.example.todolistpro

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Cat(val name: String, val color: Int)

data class Task(
    val id: Long,
    var title: String,
    var category: String,
    var dueDate: Long?,   // midnight of the due day in milliseconds, or null
    var done: Boolean = false
)

fun formatDate(millis: Long): String =
    SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(millis))

fun startOfToday(): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

// Saves and loads the list of categories (name + colour) as JSON text
object CategoryStore {
    private const val PREFS = "todo_prefs"
    private const val KEY = "categories_json"

    private val palette = intArrayOf(
        0xFF3F51B5.toInt(), 0xFFF57C00.toInt(), 0xFF2E7D32.toInt(), 0xFF8E24AA.toInt(),
        0xFF00897B.toInt(), 0xFFD81B60.toInt(), 0xFF6D4C41.toInt(), 0xFF039BE5.toInt()
    )

    private fun defaults() = mutableListOf(
        Cat("Study", palette[0]),
        Cat("Work", palette[1]),
        Cat("Personal", palette[2])
    )

    // Picks the first palette colour that no category is using yet
    fun nextColor(list: List<Cat>): Int =
        palette.firstOrNull { c -> list.none { it.color == c } } ?: palette[list.size % palette.size]

    fun save(context: Context, list: List<Cat>) {
        val array = JSONArray()
        for (c in list) {
            array.put(JSONObject().apply {
                put("name", c.name)
                put("color", c.color)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, array.toString())
            .apply()
    }

    fun load(context: Context): MutableList<Cat> {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return defaults()
        val list = mutableListOf<Cat>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                list.add(Cat(o.getString("name"), o.getInt("color")))
            }
        } catch (e: JSONException) {
            return defaults()
        }
        return if (list.isEmpty()) defaults() else list
    }
}

// Saves and loads the task list using SharedPreferences (as JSON text)
object TaskStorage {
    private const val PREFS = "todo_prefs"
    private const val KEY = "tasks_json"

    fun save(context: Context, tasks: List<Task>) {
        val array = JSONArray()
        for (t in tasks) {
            array.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("category", t.category)
                put("due", t.dueDate ?: -1L)
                put("done", t.done)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, array.toString())
            .apply()
    }

    fun load(context: Context): MutableList<Task> {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return mutableListOf()
        val list = mutableListOf<Task>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val due = o.getLong("due")
                list.add(
                    Task(
                        id = o.getLong("id"),
                        title = o.getString("title"),
                        category = o.getString("category"),
                        dueDate = if (due < 0) null else due,
                        done = o.getBoolean("done")
                    )
                )
            }
        } catch (e: JSONException) {
            // Corrupted data: start with an empty list instead of crashing
        }
        return list
    }
}
