package com.michael.arcworkout

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.widget.RemoteViews
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

class StreakWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val pr = goAsync()
        val app = c.applicationContext
        Tracker.appScope.launch { try { Widgets.refreshAll(app) } finally { pr.finish() } }
    }
}

class SetsWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val pr = goAsync()
        val app = c.applicationContext
        Tracker.appScope.launch { try { Widgets.refreshAll(app) } finally { pr.finish() } }
    }
}

/** Both widgets are 4x2 and are drawn as a bitmap so they look identical on every launcher. */
object Widgets {
    private const val W = 840
    private const val H = 360
    private val ORANGE = 0xFFFF6A13.toInt()
    private val RED = 0xFFE5484D.toInt()

    suspend fun refreshAll(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        val a = m.getAppWidgetIds(ComponentName(c, StreakWidget::class.java))
        val b = m.getAppWidgetIds(ComponentName(c, SetsWidget::class.java))
        if (a.isEmpty() && b.isEmpty()) return
        val dao = ArcDb.get(c).dao()
        val pd = PlanData(dao.allWorkouts(), dao.allNotes().associate { it.day to it.note }, dao.allOverrides().associate { it.day to it.items })
        if (a.isNotEmpty()) { val v = views(c, drawStreak(pd)); a.forEach { m.updateAppWidget(it, v) } }
        if (b.isNotEmpty()) { val v = views(c, drawSets(pd)); b.forEach { m.updateAppWidget(it, v) } }
    }

    private fun views(c: Context, bmp: Bitmap): RemoteViews {
        val v = RemoteViews(c.packageName, R.layout.widget)
        v.setImageViewBitmap(R.id.w_img, bmp)
        val pi = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        v.setOnClickPendingIntent(R.id.w_root, pi)
        return v
    }

    private class Pal(dark: Boolean) {
        val bgTop = if (dark) 0xFF18181C.toInt() else 0xFFFFFFFF.toInt()
        val bgBottom = if (dark) 0xFF0C0C0E.toInt() else 0xFFF1F1F4.toInt()
        val border = if (dark) 0xFF2C2C32.toInt() else 0xFFE2E2E8.toInt()
        val text = if (dark) 0xFFF5F5F7.toInt() else 0xFF111114.toInt()
        val muted = if (dark) 0xFF8E8E98.toInt() else 0xFF6A6A73.toInt()
        val track = if (dark) 0xFF2A2A30.toInt() else 0xFFE4E4EA.toInt()
    }

    private fun paint(color: Int, size: Float = 0f, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; textAlign = align
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private const val PAD = 48f

    private fun base(p: Pal): Pair<Bitmap, Canvas> {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = RectF(3f, 3f, W - 3f, H - 3f)
        c.drawRoundRect(r, 56f, 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(0f, 0f, 0f, H.toFloat(), p.bgTop, p.bgBottom, Shader.TileMode.CLAMP)
        })
        c.drawRoundRect(r, 56f, 56f, paint(p.border).apply { style = Paint.Style.STROKE; strokeWidth = 4f })
        return bmp to c
    }

    /** Same header on both widgets: logo + "ARC Fit" on the left, a title on the right, a divider below. */
    private fun header(c: Canvas, p: Pal, right: String) {
        ShareCard.drawWolf(c, PAD, 34f, 62f, ORANGE, 4.4f)
        val arc = paint(p.text, 36f, true)
        c.drawText("ARC ", PAD + 80f, 82f, arc)
        c.drawText("Fit", PAD + 80f + arc.measureText("ARC "), 82f, paint(ORANGE, 36f, true))
        c.drawText(right, W - PAD, 80f, paint(p.muted, 26f, true, Paint.Align.RIGHT).apply { letterSpacing = 0.12f })
        c.drawLine(PAD, 116f, W - PAD, 116f, paint(p.track).apply { strokeWidth = 3f })
    }

    private fun drawStreak(pd: PlanData): Bitmap {
        val p = Pal(Prefs.dark)
        val (bmp, c) = base(p)
        val today = LocalDate.now()
        val n = pd.streak(today)
        header(c, p, "${n} ${tr("HARI STREAK", "DAY STREAK")}")

        val ws = today.with(DayOfWeek.MONDAY)
        val colW = (W - 2 * PAD) / 7f
        var done = 0; var planned = 0
        for (i in 0..6) {
            val d = ws.plusDays(i.toLong())
            val cx = PAD + colW * i + colW / 2f
            val isToday = d == today
            val st = pd.info(d, today).status
            if (st != DayStatus.REST) planned++
            if (st == DayStatus.DONE || st == DayStatus.PARTIAL) done++
            c.drawText(d.dayOfWeek.getDisplayName(TextStyle.SHORT, appLocale()).take(2), cx, 168f,
                paint(if (isToday) ORANGE else p.muted, 25f, isToday, Paint.Align.CENTER))
            val cy = 240f; val r = 34f
            val fill = paint(ORANGE).apply { style = Paint.Style.FILL }
            fun ring(col: Int, w: Float) = paint(col).apply { style = Paint.Style.STROKE; strokeWidth = w }
            when (st) {
                DayStatus.DONE -> {
                    c.drawCircle(cx, cy, r, fill)
                    val ck = Path().apply { moveTo(cx - 13f, cy + 1f); lineTo(cx - 3f, cy + 11f); lineTo(cx + 14f, cy - 9f) }
                    c.drawPath(ck, paint(0xFFFFFFFF.toInt()).apply { style = Paint.Style.STROKE; strokeWidth = 6.5f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })
                }
                DayStatus.PARTIAL -> c.drawCircle(cx, cy, r, paint(ORANGE).apply { style = Paint.Style.FILL; alpha = 110 })
                DayStatus.MISSED -> c.drawCircle(cx, cy, r - 2f, ring(RED, 5f))
                DayStatus.EXCUSED -> c.drawCircle(cx, cy, r, paint(p.muted).apply { style = Paint.Style.FILL; alpha = 90 })
                DayStatus.PENDING -> c.drawCircle(cx, cy, r - 2f, ring(ORANGE, 5f))
                DayStatus.UPCOMING -> c.drawCircle(cx, cy, r - 2f, ring(p.track, 4f))
                DayStatus.REST -> c.drawCircle(cx, cy, 6f, paint(p.muted).apply { style = Paint.Style.FILL; alpha = 130 })
            }
            if (st != DayStatus.DONE && st != DayStatus.REST)
                c.drawText("${d.dayOfMonth}", cx, cy + 10f, paint(if (st == DayStatus.PENDING) ORANGE else p.muted, 26f, false, Paint.Align.CENTER))
            if (isToday) c.drawCircle(cx, cy, r + 9f, ring(ORANGE, 3f).apply { alpha = 120 })
        }
        c.drawText("${tr("Minggu ini", "This week")}: $done / $planned", W / 2f, 326f, paint(p.muted, 26f, false, Paint.Align.CENTER))
        return bmp
    }

    private fun drawSets(pd: PlanData): Bitmap {
        val p = Pal(Prefs.dark)
        val (bmp, c) = base(p)
        val today = LocalDate.now()
        val ws = today.with(DayOfWeek.MONDAY)
        val arm = pd.workouts.filter { it.type == "ARM" }
        val perDay = (0..6).map { i -> val d = ws.plusDays(i.toLong()); arm.filter { dayOf(it.startTs) == d }.sumOf { it.count } }
        val week = perDay.sum()
        val todayN = arm.filter { dayOf(it.startTs) == today }.sumOf { it.count }
        val total = arm.sumOf { it.count }
        header(c, p, "ARM DAY SETS")

        // three equal stat blocks
        val blocks = listOf(tr("HARI INI", "TODAY") to todayN, tr("MINGGU INI", "THIS WEEK") to week, "TOTAL" to total)
        val bw = (W - 2 * PAD) / 3f
        blocks.forEachIndexed { i, (label, v) ->
            val cx = PAD + bw * i + bw / 2f
            c.drawText("$v", cx, 196f, paint(if (i == 1) ORANGE else p.text, 66f, true, Paint.Align.CENTER))
            c.drawText(label, cx, 232f, paint(p.muted, 22f, false, Paint.Align.CENTER).apply { letterSpacing = 0.1f })
            if (i > 0) c.drawLine(PAD + bw * i, 150f, PAD + bw * i, 236f, paint(p.track).apply { strokeWidth = 3f })
        }

        // seven equal bars
        val colW = (W - 2 * PAD) / 7f
        val maxV = maxOf(perDay.maxOrNull() ?: 0, 1)
        val top = 262f; val bottom = 312f
        for (i in 0..6) {
            val cx = PAD + colW * i + colW / 2f
            val bwid = colW * 0.5f
            c.drawRoundRect(RectF(cx - bwid / 2, top, cx + bwid / 2, bottom), bwid / 2.5f, bwid / 2.5f, paint(p.track).apply { style = Paint.Style.FILL })
            val v = perDay[i]
            if (v > 0) {
                val h = maxOf((bottom - top) * v / maxV, bwid * 0.8f)
                c.drawRoundRect(RectF(cx - bwid / 2, bottom - h, cx + bwid / 2, bottom), bwid / 2.5f, bwid / 2.5f, paint(ORANGE).apply { style = Paint.Style.FILL })
            }
            val d = ws.plusDays(i.toLong())
            c.drawText(d.dayOfWeek.getDisplayName(TextStyle.SHORT, appLocale()).take(2), cx, 342f,
                paint(if (d == today) ORANGE else p.muted, 22f, d == today, Paint.Align.CENTER))
        }
        return bmp
    }
}
