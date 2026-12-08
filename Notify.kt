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
                        .setContentTitle("Arc Fit • ${pd.streak()} ${tr("hari", "day")}")
                        .setContentText(Reminder.message(info.planned))
                        .setContentIntent(open).setAutoCancel(true).build()
                    try { NotificationManagerCompat.from(app).notify(200, n) } catch (_: SecurityException) {}
                }
                Snapshot.update(app)
            } finally { pr.finish() }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { Reminder.schedule(c.applicationContext) }
}

class WorkoutWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        ids.forEach { m.updateAppWidget(it, build(c)) }
    }
    companion object {
        fun build(c: Context): RemoteViews {
            val sp = c.getSharedPreferences("widget", Context.MODE_PRIVATE)
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setTextViewText(R.id.w_streak, "${sp.getInt("streak", 0)} ${tr("hari streak", "day streak")}")
            v.setTextViewText(R.id.w_today, sp.getString("today", "Arc Fit") ?: "")
            v.setTextViewText(R.id.w_steps, "${sp.getInt("steps", 0)} ${tr("langkah", "steps")}")
            val pi = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            v.setOnClickPendingIntent(R.id.w_root, pi)
            return v
        }
        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            m.getAppWidgetIds(ComponentName(c, WorkoutWidget::class.java)).forEach { m.updateAppWidget(it, build(c)) }
        }
    }
}
