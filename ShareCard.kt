package com.michael.arcworkout

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/** Builds a shareable image (route, pace, distance, time, steps...) signed "by Arc Fit". */
object ShareCard {
    private val ORANGE = 0xFFFF6A13.toInt()
    private const val W = 1080
    private const val H = 1350

    fun summary(w: Workout): List<Pair<String, String>> {
        val kcal = String.format(Locale.US, "%.0f", Calc.kcal(w))
        return when (w.type) {
            "RUN", "WALK" -> listOf(
                tr("Jarak", "Distance") to "${fmtKm(w.distanceM)} km",
                tr("Waktu", "Time") to fmtTime(w.durationSec),
                "Pace" to "${fmtPace(w.distanceM, w.durationSec)} /km",
                tr("Langkah", "Steps") to "${w.steps}",
                tr("Kalori", "Calories") to "$kcal kkal"
            )
            "ARM" -> listOf(
                "Set" to "${w.count}",
                tr("Durasi", "Duration") to fmtTime(w.durationSec),
                tr("Kalori", "Calories") to "$kcal kkal"
            )
            "SKIP" -> listOf(
                tr("Durasi", "Duration") to fmtTime(w.durationSec),
                tr("Lompatan", "Jumps") to "${w.count}",
                tr("Kalori", "Calories") to "$kcal kkal"
            )
            else -> listOf(
                tr("Durasi", "Duration") to fmtTime(w.durationSec),
                tr("Kalori", "Calories") to "$kcal kkal"
            )
        }
    }

    private val hm = java.text.SimpleDateFormat("HH:mm", Locale.US)
    fun startStr(w: Workout): String = hm.format(java.util.Date(w.startTs))
    fun endStr(w: Workout): String = hm.format(java.util.Date(w.startTs + w.durationSec * 1000))
    fun timeLine(w: Workout): String = "${startStr(w)} – ${endStr(w)}"

    fun shareText(w: Workout): String =
        "ARC Fit • ${Prefs.name} • ${workoutLabel(w)} • ${timeLine(w)} • " + summary(w).joinToString(" • ") { "${it.first} ${it.second}" } + "\nby ARC Fit"

    suspend fun share(ctx: Context, w: Workout) = withContext(Dispatchers.IO) {
        val dao = ArcDb.get(ctx).dao()
        val pts = if (w.type == "RUN" || w.type == "WALK") dao.points(w.id) else emptyList()
        val sets = if (w.type == "ARM") dao.sets(w.id) else emptyList()
        val uri = save(ctx, render(w, pts, sets))
        withContext(Dispatchers.Main) {
            val i = Intent(Intent.ACTION_SEND).apply {
                if (uri != null) { type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                else type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText(w))
            }
            ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun save(ctx: Context, bmp: Bitmap): Uri? = runCatching {
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "ArcFit_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ArcFit")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)!!
        ctx.contentResolver.openOutputStream(uri)!!.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        uri
    }.getOrNull()

    fun drawWolf(c: Canvas, x: Float, y: Float, size: Float, color: Int, sw: Float) {
        val s = size / 100f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = sw; this.color = color
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        WolfData.strokes.forEach { (pts, closed) ->
            val path = Path()
            pts.forEachIndexed { i, (px, py) -> if (i == 0) path.moveTo(x + px * s, y + py * s) else path.lineTo(x + px * s, y + py * s) }
            if (closed) path.close()
            c.drawPath(path, p)
        }
    }

    private fun txt(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) {
        c.drawText(s, x, y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; textAlign = align
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        })
    }

    private fun render(w: Workout, pts: List<RoutePoint>, sets: List<ArmSet>): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val white = 0xFFF5F5F7.toInt(); val gray = 0xFF8E8E98.toInt()
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, H.toFloat(), 0xFF0A0A0B.toInt(), 0xFF19191C.toInt(), Shader.TileMode.CLAMP)
        })
        // header
        drawWolf(c, 60f, 50f, 86f, ORANGE, 5f)
        txt(c, "ARC", 170f, 112f, 54f, white, true)
        txt(c, "Fit", 292f, 112f, 54f, ORANGE, true)
        val date = dayOf(w.startTs).format(DateTimeFormatter.ofPattern("d MMM yyyy", appLocale()))
        txt(c, date, W - 60f, 112f, 34f, gray, false, Paint.Align.RIGHT)
        txt(c, workoutLabel(w).uppercase(), 60f, 214f, 72f, white, true)
        txt(c, "${Prefs.name}  •  ${timeLine(w)}", 60f, 262f, 36f, gray)

        // main panel
        val panel = RectF(60f, 300f, W - 60f, 930f)
        c.drawRoundRect(panel, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF121215.toInt() })
        c.drawRoundRect(panel, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = 0xFF2A2A2F.toInt() })
        when (w.type) {
            "RUN", "WALK" -> drawRoute(c, panel, pts)
            "ARM" -> {
                val grouped = sets.groupBy { it.exercise }
                var y = panel.top + 100f
                grouped.entries.take(6).forEach { (name, list) ->
                    val reps = list.sumOf { it.reps }
                    val kg = list.firstOrNull { it.weightKg > 0 }?.let { " • ${fmtKg(it.weightKg)} kg" } ?: ""
                    txt(c, name, panel.left + 50f, y, 44f, white, true)
                    txt(c, "${list.size} set • $reps reps$kg", panel.left + 50f, y + 48f, 34f, gray)
                    y += 120f
                }
                if (grouped.isEmpty()) txt(c, "${w.count} set", panel.centerX(), panel.centerY(), 90f, ORANGE, true, Paint.Align.CENTER)
            }
            "SKIP" -> {
                txt(c, "${w.count}", panel.centerX(), panel.centerY() + 30f, 190f, ORANGE, true, Paint.Align.CENTER)
                txt(c, tr("lompatan", "jumps"), panel.centerX(), panel.centerY() + 100f, 44f, gray, false, Paint.Align.CENTER)
            }
            else -> {
                txt(c, fmtTime(w.durationSec), panel.centerX(), panel.centerY() + 30f, 150f, ORANGE, true, Paint.Align.CENTER)
                txt(c, workoutLabel(w), panel.centerX(), panel.centerY() + 100f, 44f, gray, false, Paint.Align.CENTER)
            }
        }

        // stats
        val stats = summary(w).take(if (w.type == "RUN" || w.type == "WALK") 4 else 3)
        val colW = (W - 120f) / stats.size
        stats.forEachIndexed { i, (label, value) ->
            val cx = 60f + colW * i + colW / 2f
            txt(c, value, cx, 1060f, if (value.length > 8) 46f else 60f, white, true, Paint.Align.CENTER)
            txt(c, label.uppercase(), cx, 1108f, 28f, gray, false, Paint.Align.CENTER)
        }

        // footer
        c.drawLine(60f, 1200f, W - 60f, 1200f, Paint().apply { color = 0xFF2A2A2F.toInt(); strokeWidth = 3f })
        drawWolf(c, W / 2f - 160f, 1228f, 62f, ORANGE, 4f)
        txt(c, "by ARC Fit", W / 2f - 82f, 1276f, 46f, white, true)
        return bmp
    }

    private fun drawRoute(c: Canvas, panel: RectF, pts: List<RoutePoint>) {
        val grid = Paint().apply { color = 0xFF1C1C20.toInt(); strokeWidth = 2f }
        var gx = panel.left + 60f
        while (gx < panel.right) { c.drawLine(gx, panel.top + 20f, gx, panel.bottom - 20f, grid); gx += 90f }
        var gy = panel.top + 60f
        while (gy < panel.bottom) { c.drawLine(panel.left + 20f, gy, panel.right - 20f, gy, grid); gy += 90f }
        if (pts.size < 2) {
            txt(c, tr("Tanpa data rute", "No route data"), panel.centerX(), panel.centerY(), 40f, 0xFF8E8E98.toInt(), false, Paint.Align.CENTER)
            return
        }
        val k = cos(Math.toRadians(pts.map { it.lat }.average()))
        val xs = pts.map { it.lon * k }; val ys = pts.map { -it.lat }
        val minX = xs.min(); val minY = ys.min()
        val w = max(xs.max() - minX, 1e-9); val h = max(ys.max() - minY, 1e-9)
        val pad = 90f
        val sc = min((panel.width() - 2 * pad) / w, (panel.height() - 2 * pad) / h).toFloat()
        val ox = panel.left + (panel.width() - (w * sc).toFloat()) / 2f
        val oy = panel.top + (panel.height() - (h * sc).toFloat()) / 2f
        fun px(i: Int) = ox + ((xs[i] - minX) * sc).toFloat()
        fun py(i: Int) = oy + ((ys[i] - minY) * sc).toFloat()
        val path = Path().apply { moveTo(px(0), py(0)); for (i in 1 until pts.size) lineTo(px(i), py(i)) }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 14f; color = ORANGE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        c.drawPath(path, Paint(line).apply { strokeWidth = 34f; alpha = 45 })
        c.drawPath(path, line)
        c.drawCircle(px(0), py(0), 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F5F7.toInt() })
        c.drawCircle(px(pts.size - 1), py(pts.size - 1), 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ORANGE })
    }
}

@Composable
fun SummaryDialog(w: Workout, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = { ArcIcon(typeIc(w.type), tint = MaterialTheme.colorScheme.primary, size = 32.dp) },
        title = { Text(tr("Sesi selesai", "Session complete"), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(workoutLabel(w), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                listOf(tr("Mulai", "Start") to ShareCard.startStr(w), tr("Selesai", "Finish") to ShareCard.endStr(w)).forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Muted(k, 14, Modifier.weight(1f))
                        Text(v, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
                ShareCard.summary(w).forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Muted(k, 14, Modifier.weight(1f))
                        Text(v, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            ArcButton(onClick = { scope.launch { ShareCard.share(ctx, w) } }) {
                ArcIcon(Ic.SHARE, tint = androidx.compose.ui.graphics.Color.White, size = 20.dp)
                Spacer(Modifier.width(8.dp))
                Text(tr("Bagikan", "Share"), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Tutup", "Close")) } }
    )
}
