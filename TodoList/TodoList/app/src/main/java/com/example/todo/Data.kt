package com.example.todo

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

data class Task(
    val id: Int,
    val title: String,
    val done: Boolean = false,
    val remindAt: Long? = null,
    val notified: Boolean = false,
)

/** All tasks live on the device. The UI and the receivers share this object. */
object TaskRepository {
    val tasks = mutableStateListOf<Task>()
    private lateinit var prefs: SharedPreferences
    private lateinit var app: Context

    fun init(context: Context) {
        app = context.applicationContext
        prefs = app.getSharedPreferences("todo", Context.MODE_PRIVATE)
        val json = JSONArray(prefs.getString("tasks", "[]"))
        tasks.clear()
        for (i in 0 until json.length()) {
            val o = json.getJSONObject(i)
            tasks.add(
                Task(
                    id = o.getInt("id"),
                    title = o.getString("title"),
                    done = o.getBoolean("done"),
                    remindAt = if (o.has("remindAt")) o.getLong("remindAt") else null,
                    notified = o.optBoolean("notified"),
                )
            )
        }
    }

    private fun nextId(): Int {
        val id = prefs.getInt("nextId", 1)
        prefs.edit().putInt("nextId", id + 1).apply()
        return id
    }

    private fun save() {
        val json = JSONArray()
        tasks.forEach { t ->
            json.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("done", t.done)
                    .put("notified", t.notified)
                    .apply { t.remindAt?.let { put("remindAt", it) } }
            )
        }
        prefs.edit().putString("tasks", json.toString()).apply()
    }

    fun find(id: Int) = tasks.firstOrNull { it.id == id }

    fun add(title: String, remindAt: Long?) {
        val task = Task(nextId(), title, remindAt = remindAt)
        tasks.add(0, task)
        save()
        Reminders.schedule(app, task)
    }

    fun setDone(id: Int, done: Boolean) {
        val i = tasks.indexOfFirst { it.id == id }
        if (i < 0) return
        tasks[i] = tasks[i].copy(done = done)
        save()
        if (done) Reminders.cancel(app, id) else Reminders.schedule(app, tasks[i])
    }

    fun markNotified(id: Int) {
        val i = tasks.indexOfFirst { it.id == id }
        if (i < 0) return
        tasks[i] = tasks[i].copy(notified = true)
        save()
    }

    fun remove(id: Int): Task? {
        val task = find(id) ?: return null
        tasks.remove(task)
        save()
        Reminders.cancel(app, id)
        return task
    }

    fun restore(task: Task) {
        // A new id gives the row fresh swipe state after Undo.
        val copy = task.copy(id = nextId())
        tasks.add(0, copy)
        save()
        Reminders.schedule(app, copy)
    }
}

class TodoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Reminders.createChannel(this)
        TaskRepository.init(this)
    }
}
