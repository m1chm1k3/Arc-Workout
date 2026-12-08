package com.michael.arcworkout

/** Rough fitness estimates (MET based). They are estimates, not measurements. */
object Calc {
    private val RUN = listOf(6.4 to 6.0, 8.0 to 8.3, 9.7 to 9.8, 11.3 to 11.0, 12.9 to 11.8, 14.5 to 12.8, 16.0 to 14.5)
    private val WALK = listOf(2.7 to 2.3, 4.0 to 3.0, 4.8 to 3.5, 5.6 to 4.3, 6.4 to 5.0, 7.2 to 6.3)

    private fun interp(x: Double, pts: List<Pair<Double, Double>>): Double {
        if (x <= pts.first().first) return pts.first().second
        for (i in 1 until pts.size) {
            val (x1, y1) = pts[i]; val (x0, y0) = pts[i - 1]
            if (x <= x1) return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
        }
        return pts.last().second
    }

    fun met(w: Workout): Double {
        val speed = if (w.durationSec > 0) (w.distanceM / 1000.0) / (w.durationSec / 3600.0) else 0.0
        return when (w.type) {
            "RUN" -> interp(speed, RUN)
            "WALK" -> interp(speed, WALK)
            "ARM" -> 4.0
            "SKIP" -> 11.0
            else -> when (Prefs.customs().firstOrNull { "X${it.id}" == w.type }?.focus) {
                "CARDIO" -> 7.0; "FULL" -> 6.0; "LEG" -> 5.5; "CORE" -> 3.8; "ARM", "CHEST", "BACK" -> 4.0; else -> 4.5
            }
        }
    }

    /**
     * GPS is unreliable on short or indoor movement. When the user calibrated their stride, the step-based distance
     * is used whenever GPS is clearly off (far too short or far too long compared to the steps counted).
     */
    fun fuseDistance(type: String, gpsM: Double, sensorSteps: Int): Double {
        val spm = Prefs.stepsPer10m(type)
        if (spm <= 0f || sensorSteps <= 0) return gpsM
        val stepM = sensorSteps / spm * 10.0
        return if (gpsM < stepM * 0.5 || gpsM > stepM * 1.4) stepM else gpsM
    }

    data class Stats(val sessions: Int, val activeDays: Int, val minutes: Long, val km: Double, val kcal: Double, val sets: Int, val jumps: Int)

    fun stats(w: List<Workout>, from: java.time.LocalDate, to: java.time.LocalDate): Stats {
        val l = w.filter { val d = dayOf(it.startTs); !d.isBefore(from) && !d.isAfter(to) }
        return Stats(
            l.size, l.map { dayOf(it.startTs) }.distinct().size, l.sumOf { it.durationSec } / 60,
            l.filter { it.type == "RUN" || it.type == "WALK" }.sumOf { it.distanceM } / 1000.0,
            l.sumOf { kcal(it) }, l.filter { it.type == "ARM" }.sumOf { it.count }, l.filter { it.type == "SKIP" }.sumOf { it.count }
        )
    }

    fun kcal(w: Workout, kg: Double = Prefs.weightKg.toDouble()): Double = met(w) * kg * (w.durationSec / 3600.0)

    /** Lifted volume. Bodyweight sets count as ~64% of body weight per rep (push-up style). */
    fun volume(s: ArmSet, kg: Double = Prefs.weightKg.toDouble()): Double =
        s.reps * (if (s.weightKg > 0) s.weightKg else kg * 0.64)
}
