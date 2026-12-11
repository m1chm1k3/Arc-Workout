package com.michael.arcworkout

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

val ALL_TYPES = listOf("RUN", "WALK", "ARM", "SKIP")
fun allTypes(): List<String> = ALL_TYPES + Prefs.customs().map { "X${it.id}" }

fun typeLabel(t: String) = when (t) {
    "RUN" -> tr("Lari", "Run"); "WALK" -> tr("Jalan", "Walk"); "ARM" -> "Arm day"; "SKIP" -> "Skipping"
    else -> Prefs.customs().firstOrNull { "X${it.id}" == t }?.name ?: tr("Lainnya", "Other")
}
fun workoutLabel(w: Workout): String =
    if (w.type.startsWith("X")) (Prefs.customs().firstOrNull { "X${it.id}" == w.type }?.name ?: cleanNote(w).substringBefore(" | ").ifBlank { tr("Lainnya", "Other") })
    else typeLabel(w.type)
fun planText(items: List<String>) = items.joinToString(" + ") { typeLabel(it) }
fun typeHint(t: String) = when (t) {
    "RUN" -> tr("GPS, jarak, pace, langkah, rute", "GPS, distance, pace, steps, route")
    "WALK" -> tr("GPS, jarak, langkah, rute", "GPS, distance, steps, route")
    "ARM" -> tr("Dumbbell: timer per set & istirahat", "Dumbbells: set timer & rest")
    "SKIP" -> tr("Timer + jumlah lompatan", "Timer + jump count")
    else -> Prefs.customs().firstOrNull { "X${it.id}" == t }?.let { "${focusLabel(it.focus)}  •  ${it.minutes} ${tr("menit", "min")}" } ?: ""
}

enum class DayStatus { UPCOMING, REST, DONE, PARTIAL, PENDING, EXCUSED, MISSED }
data class DayInfo(val date: LocalDate, val planned: List<String>, val done: Set<String>, val note: String?, val status: DayStatus)

fun dayOf(ts: Long): LocalDate = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate()

class PlanData(val workouts: List<Workout>, val notes: Map<String, String>, val overrides: Map<String, String>, val sets: List<ArmSet> = emptyList()) {
    private val doneByDay: Map<String, Set<String>> =
        workouts.groupBy { dayOf(it.startTs).toString() }.mapValues { e -> e.value.map { it.type }.toSet() }

    fun planned(d: LocalDate): List<String> {
        val o = overrides[d.toString()]
        val raw = if (o != null) (if (o.isBlank()) emptyList() else o.split(",")) else Prefs.weekly(d.dayOfWeek)
        val ok = Prefs.customs().map { "X${it.id}" }.toSet()
        return raw.filter { !it.startsWith("X") || it in ok }
    }

    fun info(d: LocalDate, today: LocalDate = LocalDate.now()): DayInfo {
        val p = planned(d)
        val done = doneByDay[d.toString()] ?: emptySet()
        val note = notes[d.toString()]
        val st = when {
            d.isAfter(today) -> if (p.isEmpty()) DayStatus.REST else DayStatus.UPCOMING
            done.isNotEmpty() -> if (p.isEmpty() || done.containsAll(p)) DayStatus.DONE else DayStatus.PARTIAL
            p.isEmpty() -> DayStatus.REST
            note != null -> DayStatus.EXCUSED
            d == today -> DayStatus.PENDING
            d.isBefore(Prefs.start) -> DayStatus.REST
            else -> DayStatus.MISSED
        }
        return DayInfo(d, p, done, note, st)
    }

    fun bestStreak(today: LocalDate = LocalDate.now()): Int {
        var s = 0
        var best = 0
        var d = Prefs.start
        while (!d.isAfter(today)) {
            when (info(d, today).status) {
                DayStatus.DONE, DayStatus.PARTIAL -> { s++; if (s > best) best = s }
                DayStatus.MISSED -> s = 0
                else -> {}
            }
            d = d.plusDays(1)
        }
        return best
    }

    /** Streak: DONE/PARTIAL days count, rest and excused days (with a reason note) pause it, a missed day breaks it. */
    fun streak(today: LocalDate = LocalDate.now()): Int {
        var s = 0
        var d = today
        val start = Prefs.start
        while (!d.isBefore(start)) {
            when (info(d, today).status) {
                DayStatus.DONE, DayStatus.PARTIAL -> s++
                DayStatus.MISSED -> return s
                else -> {}
            }
            d = d.minusDays(1)
        }
        return s
    }
}

@Composable
fun rememberPlanData(): PlanData {
    val dao = ArcDb.get(LocalContext.current).dao()
    val w by dao.workoutsFlow().collectAsState(emptyList<Workout>())
    val n by dao.notesFlow().collectAsState(emptyList<DayNote>())
    val o by dao.overridesFlow().collectAsState(emptyList<DayOverride>())
    val st by dao.setsFlow().collectAsState(emptyList<ArmSet>())
    return remember(w, n, o, st) { PlanData(w, n.associate { it.day to it.note }, o.associate { it.day to it.items }, st) }
}

/** Keeps the home-screen widgets fresh. */
object Snapshot {
    fun launch(c: Context) {
        val app = c.applicationContext
        Tracker.appScope.launch { update(app) }
    }
    suspend fun update(c: Context) { Widgets.refreshAll(c) }
}
