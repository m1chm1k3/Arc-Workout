package com.michael.arcworkout

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Real alarm clock: exact, rings over the lock screen, repeats on chosen days, snooze 5 min. */
object Alarms {
    fun next(a: AlarmItem, from: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        for (i in 0..7) {
            val d = from.toLocalDate().plusDays(i.toLong())
            val t = LocalDateTime.of(d, LocalTime.of(a.hour, a.min))
            if (!t.isAfter(from)) continue
            if (a.days == 0 || ((a.days shr (d.dayOfWeek.value - 1)) and 1) == 1) return t
        }
        return null
    }

    private fun firePi(c: Context, id: Int, label: String): PendingIntent = PendingIntent.getBroadcast(
        c, 2000 + id, Intent(c, AlarmReceiver::class.java).putExtra("id", id).putExtra("label", label),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun showPi(c: Context, id: Int): PendingIntent =
        PendingIntent.getActivity(c, 3000 + id, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    fun schedule(c: Context, a: AlarmItem) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = firePi(c, a.id, a.label)
        am.cancel(pi)
        if (!a.on) return
        val t = next(a) ?: return
        am.setAlarmClock(AlarmManager.AlarmClockInfo(t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), showPi(c, a.id)), pi)
    }

    fun scheduleAll(c: Context) { Prefs.alarms().forEach { schedule(c, it) } }

    fun cancel(c: Context, id: Int) {
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(firePi(c, id, ""))
    }

    fun snooze(c: Context, label: String, minutes: Int = 5) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAlarmClock(AlarmManager.AlarmClockInfo(System.currentTimeMillis() + minutes * 60_000L, showPi(c, 999)), firePi(c, 999, label))
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getIntExtra("id", 0)
        val label = i.getStringExtra("label") ?: ""
        ContextCompat.startForegroundService(c, Intent(c, AlarmService::class.java).putExtra("label", label))
        val list = Prefs.alarms()
        val a = list.firstOrNull { it.id == id } ?: return
        if (a.days == 0) Prefs.saveAlarms(list.map { if (it.id == id) it.copy(on = false) else it }) else Alarms.schedule(c, a)
    }
}

class AlarmService : Service() {
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        val label = i?.getStringExtra("label") ?: ""
        when (i?.action) {
            "STOP" -> { stopAll(); return START_NOT_STICKY }
            "SNOOZE" -> { Alarms.snooze(this, label); stopAll(); return START_NOT_STICKY }
        }
        ring(label)
        return START_NOT_STICKY
    }

    private fun act(action: String, rc: Int, label: String) = PendingIntent.getService(
        this, rc, Intent(this, AlarmService::class.java).setAction(action).putExtra("label", label),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun ring(label: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("alarm", "Alarm", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); enableVibration(false) })
        val full = PendingIntent.getActivity(
            this, 1, Intent(this, AlarmActivity::class.java).putExtra("label", label).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, "alarm")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (label.isBlank()) "ARC Fit" else label)
            .setContentText(tr("Alarm berbunyi", "Alarm ringing"))
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true).setFullScreenIntent(full, true).setContentIntent(full)
            .addAction(0, tr("Tunda 5 mnt", "Snooze 5 min"), act("SNOOZE", 2, label))
            .addAction(0, tr("Matikan", "Stop"), act("STOP", 3, label)).build()
        ServiceCompat.startForeground(this, 2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(this@AlarmService, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                isLooping = true; prepare(); start()
            }
        } catch (_: Exception) {}
        getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 0))
        handler.postDelayed({ stopAll() }, 5 * 60_000L)
    }

    private fun stopAll() {
        handler.removeCallbacksAndMessages(null)
        try { player?.stop(); player?.release() } catch (_: Exception) {}
        player = null
        getSystemService(Vibrator::class.java)?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { stopAll(); super.onDestroy() }
}

class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val label = intent.getStringExtra("label") ?: ""
        fun send(action: String) {
            startService(Intent(this, AlarmService::class.java).setAction(action).putExtra("label", label))
            finish()
        }
        setContent {
            ArcTheme {
                var now by remember { mutableStateOf(LocalTime.now()) }
                LaunchedEffect(Unit) { while (true) { now = LocalTime.now(); delay(1000) } }
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    WolfLogo(Modifier.size(110.dp))
                    Spacer(Modifier.height(28.dp))
                    Text(String.format("%02d:%02d", now.hour, now.minute), fontSize = 72.sp, fontWeight = FontWeight.Bold)
                    if (label.isNotBlank()) Text(label, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(48.dp))
                    ArcButton(onClick = { send("STOP") }, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                        Text(tr("Matikan", "Stop"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { send("SNOOZE") }, modifier = Modifier.fillMaxWidth().height(60.dp)) {
                        Text(tr("Tunda 5 menit", "Snooze 5 min"), fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
