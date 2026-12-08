package com.michael.arcworkout

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

data class Custom(val id: Int, val name: String, val focus: String, val minutes: Int, val fav: Boolean = false)
data class AlarmItem(val id: Int, val hour: Int, val min: Int, val days: Int, val on: Boolean, val label: String)
data class BodyEntry(val ts: Long, val kind: String, val value: Double)

val FOCUS = listOf("ARM", "LEG", "CHEST", "BACK", "CORE", "FULL", "CARDIO")
fun focusLabel(f: String): String = when (f) {
    "ARM" -> tr("Tangan / lengan", "Arms"); "LEG" -> tr("Kaki", "Legs"); "CHEST" -> tr("Dada", "Chest")
    "BACK" -> tr("Punggung", "Back"); "CORE" -> tr("Perut / core", "Core"); "FULL" -> tr("Seluruh tubuh", "Full body")
    else -> "Cardio"
}

fun tr(id: String, en: String): String = if (Prefs.lang == "id") id else en
fun appLocale(): Locale = if (Prefs.lang == "id") Locale("id", "ID") else Locale.US

object Prefs {
    private lateinit var sp: SharedPreferences
    var lang by mutableStateOf("id")
    var dark by mutableStateOf(true)

    fun init(c: Context) {
        sp = c.getSharedPreferences("aw", Context.MODE_PRIVATE)
        if (!sp.contains("start")) sp.edit().putString("start", LocalDate.now().toString()).apply()
        reload()
    }
    fun reload() {
        lang = sp.getString("lang", "id") ?: "id"
        dark = sp.getBoolean("dark", true)
    }
    fun changeLang(v: String) { lang = v; sp.edit().putString("lang", v).apply() }
    fun changeDark(v: Boolean) { dark = v; sp.edit().putBoolean("dark", v).apply() }

    val start: LocalDate get() = LocalDate.parse(sp.getString("start", LocalDate.now().toString()))

    fun weekly(d: DayOfWeek): List<String> {
        val def = if (d == DayOfWeek.SATURDAY) "RUN" else "ARM,SKIP"
        val s = sp.getString("plan_${d.value}", def) ?: def
        return if (s.isBlank()) emptyList() else s.split(",")
    }
    fun setWeekly(d: DayOfWeek, items: List<String>) {
        sp.edit().putString("plan_${d.value}", items.joinToString(",")).apply()
    }

    var reminderOn: Boolean
        get() = sp.getBoolean("rem_on", true)
        set(v) { sp.edit().putBoolean("rem_on", v).apply() }
    var reminderHour: Int
        get() = sp.getInt("rem_h", 16)
        set(v) { sp.edit().putInt("rem_h", v).apply() }
    var reminderMin: Int
        get() = sp.getInt("rem_m", 0)
        set(v) { sp.edit().putInt("rem_m", v).apply() }
    var restSec: Int
        get() = sp.getInt("rest", 60)
        set(v) { sp.edit().putInt("rest", v).apply() }
    var stepGoal: Int
        get() = sp.getInt("goal", 8000)
        set(v) { sp.edit().putInt("goal", v).apply() }
    var dumbbells: String
        get() = sp.getString("dumbbells", "2.5,3,3.5") ?: "2.5,3,3.5"
        set(v) { sp.edit().putString("dumbbells", v).apply() }

    var weightKg: Float
        get() = sp.getFloat("weight", 60f)
        set(v) { sp.edit().putFloat("weight", v).apply() }
    fun stepsPer10m(type: String): Float = sp.getFloat("spm_$type", 0f)
    fun setStepsPer10m(type: String, v: Float) { sp.edit().putFloat("spm_$type", v).apply() }
    /** Steps estimated from GPS distance when the user calibrated their stride, otherwise the raw sensor count. */
    fun estSteps(type: String, distM: Double, sensor: Int): Int {
        val s = stepsPer10m(type)
        return if (s > 0f && distM > 0) (distM / 10.0 * s).roundToInt() else sensor
    }

    fun dumbbellList(): List<Double> =
        dumbbells.split(",").mapNotNull { it.trim().toDoubleOrNull() }.distinct().ifEmpty { listOf(2.5) }

    var name: String
        get() = sp.getString("uname", "Michael") ?: "Michael"
        set(v) { sp.edit().putString("uname", v).apply() }

    // ---- custom workout types (format: id|focus|minutes|fav|name, older lines without fav still load)
    fun customs(): List<Custom> = (sp.getString("customs", "") ?: "").lines().filter { it.isNotBlank() }.mapNotNull { l ->
        val p = l.split("|", limit = 5)
        val id = p.getOrNull(0)?.toIntOrNull()
        when {
            id == null -> null
            p.size >= 5 -> Custom(id, p[4], p[1], p[2].toIntOrNull() ?: 0, p[3] == "1")
            p.size == 4 -> Custom(id, p[3], p[1], p[2].toIntOrNull() ?: 0)
            else -> null
        }
    }
    private fun saveCustoms(l: List<Custom>) {
        sp.edit().putString("customs", l.joinToString("\n") { "${it.id}|${it.focus}|${it.minutes}|${if (it.fav) 1 else 0}|${it.name.replace("|", " ").replace("\n", " ")}" }).apply()
    }
    fun addCustom(name: String, focus: String, minutes: Int) {
        saveCustoms(customs() + Custom((customs().maxOfOrNull { it.id } ?: 0) + 1, name, focus, minutes))
    }
    fun toggleFavCustom(id: Int) { saveCustoms(customs().map { if (it.id == id) it.copy(fav = !it.fav) else it }) }
    fun deleteCustom(id: Int) {
        saveCustoms(customs().filter { it.id != id })
        DayOfWeek.entries.forEach { d -> setWeekly(d, weekly(d).filter { it != "X$id" }) }
    }

    // ---- alarms
    fun alarms(): List<AlarmItem> = (sp.getString("alarms", "") ?: "").lines().filter { it.isNotBlank() }.mapNotNull { l ->
        val p = l.split("|", limit = 6)
        runCatching { AlarmItem(p[0].toInt(), p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4] == "1", p[5]) }.getOrNull()
    }
    fun saveAlarms(l: List<AlarmItem>) {
        sp.edit().putString("alarms", l.joinToString("\n") { "${it.id}|${it.hour}|${it.min}|${it.days}|${if (it.on) 1 else 0}|${it.label.replace("|", " ").replace("\n", " ")}" }).apply()
    }

    // ---- body log: weight (W, monthly) and height (H, yearly)
    fun bodyLog(): List<BodyEntry> = (sp.getString("bodylog", "") ?: "").lines().filter { it.isNotBlank() }.mapNotNull { l ->
        val p = l.split("|")
        runCatching { BodyEntry(p[0].toLong(), p[1], p[2].toDouble()) }.getOrNull()
    }
    private fun saveBody(l: List<BodyEntry>) {
        sp.edit().putString("bodylog", l.joinToString("\n") { "${it.ts}|${it.kind}|${it.value}" }).apply()
    }
    fun addBody(kind: String, value: Double) {
        saveBody(bodyLog() + BodyEntry(System.currentTimeMillis(), kind, value))
        if (kind == "W") weightKg = value.toFloat()
    }
    fun deleteBody(e: BodyEntry) { saveBody(bodyLog().filter { !(it.ts == e.ts && it.kind == e.kind) }) }
    private fun lastTs(kind: String): LocalDate? = bodyLog().filter { it.kind == kind }.maxOfOrNull { it.ts }
        ?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
    fun dueWeight(): Boolean { val l = lastTs("W") ?: return true; val n = LocalDate.now(); return l.year != n.year || l.month != n.month }
    fun dueHeight(): Boolean { val l = lastTs("H") ?: return true; return l.year != LocalDate.now().year }

    fun exportAll(): JSONObject = JSONObject().also { o -> sp.all.forEach { (k, v) -> if (v != null) o.put(k, v) } }
    fun importAll(j: JSONObject) {
        val e = sp.edit()
        j.keys().forEach { k ->
            if (k == "weight" || k.startsWith("spm_")) { e.putFloat(k, (j.get(k) as Number).toFloat()); return@forEach }
            when (val v = j.get(k)) {
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
                is String -> e.putString(k, v)
                else -> {}
            }
        }
        e.apply(); reload()
    }
}
