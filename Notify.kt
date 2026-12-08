package com.michael.arcworkout

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object Reminder {
    fun notifyBody(app: Context, id: Int, text: String) {
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("reminder", "Reminder", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(app, 1, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(app, "reminder").setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("ARC Fit").setContentText(text).setContentIntent(open).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(app).notify(id, n) } catch (_: SecurityException) {}
    }

    fun message(items: List<String>) = tr("Waktunya: ", "Time for: ") + planText(items)

    /** Schedules the next daily reminder from inside the app (no Google Calendar involved). */
    fun schedule(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(c, 100, Intent(c, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.cancel(pi)
        if (!Prefs.reminderOn) return
        var t = LocalDateTime.of(LocalDate.now(), LocalTime.of(Prefs.reminderHour, Prefs.reminderMin))
        if (!t.isAfter(LocalDateTime.now().plusSeconds(5))) t = t.plusDays(1)
        val ms = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        else am.set(AlarmManager.RTC_WAKEUP, ms, pi)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val pr = goAsync()
        val app = c.applicationContext
        Reminder.schedule(app) // next day
        Tracker.appScope.launch {
            try {
                val dao = ArcDb.get(app).dao()
                val pd = PlanData(dao.allWorkouts(), dao.allNotes().associate { it.day to it.note }, dao.allOverrides().associate { it.day to it.items })
                val info = pd.info(LocalDate.now())
                if (info.planned.isNotEmpty() && info.status != DayStatus.DONE) {
                    val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.createNotificationChannel(NotificationChannel("reminder", "Reminder", NotificationManager.IMPORTANCE_HIGH))
                    val open = PendingIntent.getActivity(app, 1, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                    val n = NotificationCompat.Builder(app, "reminder")
                        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                        .setContentTitle("ARC Fit • ${pd.streak()} ${tr("hari", "day")}")
                        .setContentText(Reminder.message(info.planned))
                        .setContentIntent(open).setAutoCancel(true).build()
                    try { NotificationManagerCompat.from(app).notify(200, n) } catch (_: SecurityException) {}
                }
                val today = LocalDate.now()
                if (Prefs.dueWeight() && today.dayOfMonth <= 7) Reminder.notifyBody(app, 201, tr("Waktunya timbang berat badan bulan ini", "Time to weigh yourself this month"))
                if (Prefs.dueHeight() && today.monthValue == 1 && today.dayOfMonth <= 7) Reminder.notifyBody(app, 202, tr("Waktunya ukur tinggi badan tahun ini", "Time to measure your height this year"))
                Snapshot.update(app)
            } finally { pr.finish() }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { Reminder.schedule(c.applicationContext); Alarms.scheduleAll(c.applicationContext) }
}

