package com.michael.arcworkout

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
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
        val bg = if (dark) 0xFF0F0F11.toInt() else 0xFFFFFFFF.toInt()
        val border = if (dark) 0xFF2A2A2F.toInt() else 0xFFE4E4E9.toInt()
        val text = if (dark) 0xFFF5F5F7.toInt() else 0xFF111114.toInt()
        val muted = if (dark) 0xFF8E8E98.toInt() else 0xFF6A6A73.toInt()
        val track = if (dark) 0xFF26262B.toInt() else 0xFFE8E8EC.toInt()
    }

    private fun paint(color: Int, size: Float = 0f, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; textAlign = align
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private fun base(p: Pal): Pair<Bitmap, Canvas> {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = RectF(3f, 3f, W - 3f, H - 3f)
        c.drawRoundRect(r, 52f, 52f, paint(p.bg).apply { style = Paint.Style.FILL })
        c.drawRoundRect(r, 52f, 52f, paint(p.border).apply { style = Paint.Style.STROKE; strokeWidth = 4f })
        return bmp to c
    }

    private fun drawStreak(pd: PlanData): Bitmap {
        val p = Pal(Prefs.dark)
        val (bmp, c) = base(p)
        val today = LocalDate.now()
        ShareCard.drawWolf(c, 40f, 34f, 70f, ORANGE, 4.5f)
        c.drawText("STREAK", 128f, 78f, paint(p.muted, 28f, true).apply { letterSpacing = 0.15f })
        val n = pd.streak(today)
        val numP = paint(ORANGE, 84f, true, Paint.Align.RIGHT)
        c.drawText("$n", W - 160f, 98f, numP)
        c.drawText(tr("hari", "days"), W - 56f, 98f, paint(p.muted, 34f, false, Paint.Align.RIGHT))

        val ws = today.with(DayOfWeek.MONDAY)
        val colW = (W - 80f) / 7f
        for (i in 0..6) {
            val d = ws.plusDays(i.toLong())
            val cx = 40f + colW * i + colW / 2f
            val isToday = d == today
            c.drawText(d.dayOfWeek.getDisplayName(TextStyle.SHORT, appLocale()).take(2), cx, 196f,
                paint(if (isToday) ORANGE else p.muted, 28f, isToday, Paint.Align.CENTER))
            val cy = 270f; val r = 36f
            val st = pd.info(d, today).status
            val fill = paint(ORANGE).apply { style = Paint.Style.FILL }
            val ring = { col: Int, w: Float -> paint(col).apply { style = Paint.Style.STROKE; strokeWidth = w } }
            when (st) {
                DayStatus.DONE -> {
                    c.drawCircle(cx, cy, r, fill)
                    val ck = Path().apply { moveTo(cx - 14f, cy + 1f); lineTo(cx - 4f, cy + 11f); lineTo(cx + 15f, cy - 10f) }
                    c.drawPath(ck, paint(0xFFFFFFFF.toInt()).apply { style = Paint.Style.STROKE; strokeWidth = 7f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })
                }
                DayStatus.PARTIAL -> c.drawCircle(cx, cy, r, paint(ORANGE).apply { style = Paint.Style.FILL; alpha = 100 })
                DayStatus.MISSED -> c.drawCircle(cx, cy, r - 2f, ring(RED, 5f))
                DayStatus.EXCUSED -> c.drawCircle(cx, cy, r, paint(p.muted).apply { style = Paint.Style.FILL; alpha = 90 })
                DayStatus.PENDING -> c.drawCircle(cx, cy, r - 2f, ring(ORANGE, 5f))
                DayStatus.UPCOMING -> c.drawCircle(cx, cy, r - 2f, ring(p.track, 4f))
                DayStatus.REST -> c.drawCircle(cx, cy, 6f, paint(p.muted).apply { style = Paint.Style.FILL; alpha = 130 })
            }
        }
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

        ShareCard.drawWolf(c, 40f, 34f, 56f, ORANGE, 4.2f)
        c.drawText("SETS", 112f, 72f, paint(p.muted, 28f, true).apply { letterSpacing = 0.15f })
        c.drawText("$week", 44f, 214f, paint(ORANGE, 120f, true))
        c.drawText(tr("set minggu ini", "sets this week"), 48f, 262f, paint(p.text, 30f))
        c.drawText("${tr("Hari ini", "Today")} $todayN   •   Total $total", 48f, 314f, paint(p.muted, 28f))

        val x0 = 430f; val x1 = W - 44f
        val colW = (x1 - x0) / 7f
        val maxV = maxOf(perDay.maxOrNull() ?: 0, 1)
        val top = 70f; val bottom = 270f
        for (i in 0..6) {
            val cx = x0 + colW * i + colW / 2f
            val bw = colW * 0.56f
            c.drawRoundRect(RectF(cx - bw / 2, top, cx + bw / 2, bottom), bw / 2.5f, bw / 2.5f, paint(p.track).apply { style = Paint.Style.FILL })
            val v = perDay[i]
            if (v > 0) {
                val h = maxOf((bottom - top) * v / maxV, bw)
                c.drawRoundRect(RectF(cx - bw / 2, bottom - h, cx + bw / 2, bottom), bw / 2.5f, bw / 2.5f, paint(ORANGE).apply { style = Paint.Style.FILL })
            }
            val d = ws.plusDays(i.toLong())
            c.drawText(d.dayOfWeek.getDisplayName(TextStyle.SHORT, appLocale()).take(1), cx, 318f,
                paint(if (d == today) ORANGE else p.muted, 26f, d == today, Paint.Align.CENTER))
        }
        return bmp
    }
}
