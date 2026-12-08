package com.michael.arcworkout

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Bridge for the main app "ARC Office".
 * Read-only, local, no server:  content://com.michael.arc.workout.provider/summary  ->  one row, column "json".
 */
class OfficeProvider : ContentProvider() {
    override fun onCreate(): Boolean = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val ctx = context!!
        val json = runBlocking(Dispatchers.IO) { OfficeData.json(ctx) }
        return MatrixCursor(arrayOf("json")).apply { addRow(arrayOf<Any>(json)) }
    }
    override fun getType(uri: Uri): String = "vnd.android.cursor.item/vnd.com.michael.arc.workout.summary"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}

object OfficeData {
    private fun period(w: List<Workout>, from: LocalDate, to: LocalDate): JSONObject {
        val s = Calc.stats(w, from, to)
        return JSONObject().put("sessions", s.sessions).put("activeDays", s.activeDays).put("minutes", s.minutes)
            .put("km", s.km).put("kcal", s.kcal).put("sets", s.sets).put("jumps", s.jumps)
    }

    suspend fun json(c: Context): String {
        val dao = ArcDb.get(c).dao()
        val w = dao.allWorkouts()
        val pd = PlanData(w, dao.allNotes().associate { it.day to it.note }, dao.allOverrides().associate { it.day to it.items }, dao.allSets())
        val today = LocalDate.now()
        val info = pd.info(today)
        val o = JSONObject()
        o.put("app", "ARC Fit").put("contract", 1).put("updated", System.currentTimeMillis()).put("owner", Prefs.name)
        o.put("streak", pd.streak(today)).put("bestStreak", pd.bestStreak(today))
        o.put("today", JSONObject().put("status", info.status.name).put("planned", JSONArray(info.planned)).put("done", JSONArray(info.done.toList())))
        o.put("week", period(w, today.with(DayOfWeek.MONDAY), today))
        o.put("month", period(w, YearMonth.from(today).atDay(1), today))
        o.put("year", period(w, LocalDate.of(today.year, 1, 1), today))
        o.put("days", JSONArray((0..59).map { i ->
            val d = today.minusDays(i.toLong())
            JSONObject().put("d", d.toString()).put("s", pd.info(d, today).status.name)
        }))
        o.put("body", JSONArray(Prefs.bodyLog().map { JSONObject().put("ts", it.ts).put("kind", it.kind).put("value", it.value) }))
        return o.toString()
    }
}
