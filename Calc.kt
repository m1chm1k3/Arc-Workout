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
            else -> 11.0
        }
    }

    fun kcal(w: Workout, kg: Double = Prefs.weightKg.toDouble()): Double = met(w) * kg * (w.durationSec / 3600.0)

    /** Lifted volume. Bodyweight sets count as ~64% of body weight per rep (push-up style). */
    fun volume(s: ArmSet, kg: Double = Prefs.weightKg.toDouble()): Double =
        s.reps * (if (s.weightKg > 0) s.weightKg else kg * 0.64)
}
