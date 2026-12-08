package com.michael.arcworkout

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

data class TrackState(
    val active: Boolean = false,
    val type: String = "RUN",
    val startTs: Long = 0,
    val elapsedSec: Long = 0,
    val distanceM: Double = 0.0,
    val steps: Int = 0,
    val speedMs: Float = 0f,
    val points: List<Pair<Double, Double>> = emptyList(),
    val accuracyM: Float = -1f
)

object Tracker {
    val state = MutableStateFlow(TrackState())
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** Last finished session, shown in the summary dialog (with share button). */
    val lastSaved = MutableStateFlow<Workout?>(null)
}

/** Daily step counter from the phone's step sensor. */
object StepTracker : SensorEventListener {
    val today = MutableStateFlow(0)
    private var ctx: Context? = null
    private var lastWrite = 0L

    fun start(c: Context) {
        if (ctx != null) return
        ctx = c.applicationContext
        val sp = ctx!!.getSharedPreferences("steps", Context.MODE_PRIVATE)
        if (sp.getString("day", "") == LocalDate.now().toString()) today.value = sp.getInt("last", 0)
        val sm = ctx!!.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    override fun onSensorChanged(e: SensorEvent) {
        val c = ctx ?: return
        val sp = c.getSharedPreferences("steps", Context.MODE_PRIVATE)
        val total = e.values[0].toInt()
        val day = LocalDate.now().toString()
        var base = sp.getInt("base", total)
        var carry = sp.getInt("carry", 0)
        if (sp.getString("day", "") != day) { base = total; carry = 0 }
        else if (total < base) { carry = sp.getInt("last", 0); base = 0 } // phone rebooted
        val steps = carry + (total - base)
        sp.edit().putString("day", day).putInt("base", base).putInt("carry", carry).putInt("last", steps).apply()
        today.value = steps
        val now = System.currentTimeMillis()
        if (now - lastWrite > 15_000) {
            lastWrite = now
            Tracker.appScope.launch { ArcDb.get(c).dao().upsertStepDay(StepDay(day, steps)) }
        }
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
}

class TrackingService : Service(), LocationListener, SensorEventListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ticker: Job? = null
    private var last: Location? = null
    private var stepBase = -1f
    private val times = ArrayList<Long>()
    private var type = "RUN"
    private var stepsSeen = false
    private var curSteps = 0
    private var stepsAtLast = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") finish() else begin(intent?.getStringExtra("type") ?: "RUN")
        return START_NOT_STICKY
    }

    private fun begin(type: String) {
        if (Tracker.state.value.active) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("track", "Tracking", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, "track")
            .setContentTitle("ARC Fit")
            .setContentText(tr("Merekam rute dan langkah…", "Recording route and steps…"))
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true).setContentIntent(pi).build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)

        this.type = type; last = null; stepsSeen = false; curSteps = 0; stepsAtLast = 0; stepBase = -1f; times.clear()
        Tracker.state.value = TrackState(active = true, type = type, startTs = System.currentTimeMillis())
        try {
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
        } catch (e: SecurityException) { Tracker.state.value = TrackState(); stopSelf(); return }
        val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        ticker = scope.launch {
            while (isActive) {
                delay(1000)
                Tracker.state.update { it.copy(elapsedSec = (System.currentTimeMillis() - it.startTs) / 1000) }
            }
        }
    }

    private fun finish() {
        release()
        val s = Tracker.state.value
        val pts = s.points.toList(); val ts = ArrayList(times)
        Tracker.state.value = TrackState()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        if (s.active && s.elapsedSec >= 10) {
            val app = applicationContext
            val dao = ArcDb.get(app).dao()
            Tracker.appScope.launch {
                val dist = Calc.fuseDistance(s.type, s.distanceM, s.steps)
                val w = Workout(type = s.type, startTs = s.startTs, durationSec = s.elapsedSec, distanceM = dist,
                    steps = Prefs.estSteps(s.type, dist, s.steps))
                val id = dao.insertWorkout(w)
                dao.insertPoints(pts.mapIndexed { i, p -> RoutePoint(workoutId = id, lat = p.first, lon = p.second, ts = ts.getOrElse(i) { s.startTs }) })
                Tracker.lastSaved.value = w.copy(id = id)
                Snapshot.update(app)
            }
        }
    }

    private fun release() {
        ticker?.cancel()
        try { (getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(this) } catch (_: Exception) {}
        (getSystemService(Context.SENSOR_SERVICE) as SensorManager).unregisterListener(this)
    }

    override fun onLocationChanged(loc: Location) {
        Tracker.state.update { it.copy(accuracyM = if (loc.hasAccuracy()) loc.accuracy else -1f) }
        if (!loc.hasAccuracy() || loc.accuracy > 15f) return          // weak fix (typical indoors)
        val prev = last
        if (prev == null) {
            if (loc.accuracy <= 12f) accept(loc, 0.0)
            return
        }
        val d = prev.distanceTo(loc).toDouble()
        val dt = maxOf((loc.elapsedRealtimeNanos - prev.elapsedRealtimeNanos) / 1e9, 0.5)
        val maxSpeed = if (type == "WALK") 4.5 else 9.5
        if (d / dt > maxSpeed) return                                   // GPS jump
        val noise = maxOf(6.0, (prev.accuracy + loc.accuracy) * 0.6)
        if (d < noise) return                                           // inside the error circle: drift or standing still
        if (stepsSeen && curSteps - stepsAtLast < 2) return            // no footsteps, so not really moving
        accept(loc, d)
    }

    private fun accept(loc: Location, d: Double) {
        last = loc; stepsAtLast = curSteps
        times.add(System.currentTimeMillis())
        Tracker.state.update { it.copy(distanceM = it.distanceM + d, speedMs = loc.speed, points = it.points + (loc.latitude to loc.longitude)) }
    }

    override fun onSensorChanged(e: SensorEvent) {
        val v = e.values[0]
        if (stepBase < 0) stepBase = v
        curSteps = (v - stepBase).toInt(); stepsSeen = true
        Tracker.state.update { it.copy(steps = curSteps) }
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    @Deprecated("legacy") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
    override fun onProviderEnabled(p: String) {}
    override fun onProviderDisabled(p: String) {}
    override fun onDestroy() { release(); scope.cancel(); super.onDestroy() }

    companion object {
        fun start(c: Context, type: String) =
            ContextCompat.startForegroundService(c, Intent(c, TrackingService::class.java).putExtra("type", type))
        fun stop(c: Context) { c.startService(Intent(c, TrackingService::class.java).setAction("STOP")) }
    }
}
