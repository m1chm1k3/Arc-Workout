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

    fun dumbbellList(): List<Double> =
        dumbbells.split(",").mapNotNull { it.trim().toDoubleOrNull() }.distinct().ifEmpty { listOf(2.5) }

    fun exportAll(): JSONObject = JSONObject().also { o -> sp.all.forEach { (k, v) -> if (v != null) o.put(k, v) } }
    fun importAll(j: JSONObject) {
        val e = sp.edit()
        j.keys().forEach { k ->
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
