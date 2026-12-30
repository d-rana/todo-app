package com.example.todo

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build

private const val CHANNEL = "reminders"
private const val ACTION_REMIND = "com.example.todo.REMIND"
private const val ACTION_DONE = "com.example.todo.DONE"

object Reminders {
    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Task reminders", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    private fun broadcast(context: Context, action: String, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, ReminderReceiver::class.java).setAction(action).putExtra("id", id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun canBeExact(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** AlarmManager is part of Android, so this works with no internet. */
    fun schedule(context: Context, task: Task) {
        val time = task.remindAt ?: return
        if (task.done || task.notified) return
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = broadcast(context, ACTION_REMIND, task.id)
        if (canBeExact(context)) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending)
        }
    }

    fun cancel(context: Context, id: Int) {
        context.getSystemService(AlarmManager::class.java)
            .cancel(broadcast(context, ACTION_REMIND, id))
        context.getSystemService(NotificationManager::class.java).cancel(id)
    }

    fun show(context: Context, task: Task) {
        val open = PendingIntent.getActivity(
            context,
            task.id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val done = Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_check),
            "Mark done",
            broadcast(context, ACTION_DONE, task.id),
        ).build()
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_check)
            .setContentTitle("Reminder")
            .setContentText(task.title)
            .setContentIntent(open)
            .addAction(done)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(task.id, notification)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", -1)
        val task = TaskRepository.find(id) ?: return
        when (intent.action) {
            ACTION_REMIND -> if (!task.done) {
                Reminders.show(context, task)
                TaskRepository.markNotified(id)
            }
            ACTION_DONE -> TaskRepository.setDone(id, true)
        }
    }
}

/** Alarms are lost on reboot, so set them again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        TaskRepository.tasks.forEach { Reminders.schedule(context, it) }
    }
}
