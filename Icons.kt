package com.michael.arcworkout

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

enum class Ic { HOME, BOLT, CALENDAR, CHART, SLIDERS, ROUTE, STEPS, DUMBBELL, ROPE, FLAME, CHECK, ALERT, BELL, BACK, TROPHY, CLOCK, DOWNLOAD, GLOBE, STAR, LOCK, TARGET, PLAY, CLOSE, SHARE, PLUS }

fun typeIc(t: String): Ic = when (t) { "RUN" -> Ic.ROUTE; "WALK" -> Ic.STEPS; "ARM" -> Ic.DUMBBELL; "SKIP" -> Ic.ROPE; else -> Ic.BOLT }

private fun path(b: Path.() -> Unit): Path = Path().apply(b)

/** Minimal line icons drawn on a 24x24 grid. */
fun DrawScope.drawIc(ic: Ic, color: Color, sw: Float) {
    val s = size.minDimension / 24f
    val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    scale(s, pivot = Offset.Zero) {
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
        fun p(b: Path.() -> Unit) = drawPath(path(b), color, style = st)
        fun circle(cx: Float, cy: Float, r: Float, fill: Boolean = false) = drawCircle(color, r, Offset(cx, cy), style = if (fill) Fill else st)
        when (ic) {
            Ic.HOME -> {
                p { moveTo(4f, 11f); lineTo(12f, 4f); lineTo(20f, 11f) }
                p { moveTo(6f, 9.5f); lineTo(6f, 20f); lineTo(18f, 20f); lineTo(18f, 9.5f) }
                p { moveTo(10f, 20f); lineTo(10f, 14.5f); lineTo(14f, 14.5f); lineTo(14f, 20f) }
            }
            Ic.BOLT -> p { moveTo(13.5f, 3f); lineTo(5f, 13.5f); lineTo(11f, 13.5f); lineTo(10.5f, 21f); lineTo(19f, 10.5f); lineTo(13f, 10.5f); close() }
            Ic.CALENDAR -> {
                drawRoundRect(color, Offset(4f, 5f), Size(16f, 15f), CornerRadius(3.5f), style = st)
                line(4f, 10f, 20f, 10f); line(8.5f, 3f, 8.5f, 7f); line(15.5f, 3f, 15.5f, 7f)
            }
            Ic.CHART -> { line(6f, 20f, 6f, 13f); line(12f, 20f, 12f, 5f); line(18f, 20f, 18f, 10f) }
            Ic.SLIDERS -> {
                line(4f, 7f, 20f, 7f); line(4f, 12f, 20f, 12f); line(4f, 17f, 20f, 17f)
                circle(9f, 7f, 2.4f, true); circle(15f, 12f, 2.4f, true); circle(8f, 17f, 2.4f, true)
            }
            Ic.ROUTE -> {
                circle(6f, 18f, 2.2f); circle(18f, 6f, 2.2f)
                p { moveTo(8.2f, 18f); cubicTo(14f, 18f, 9f, 12f, 12f, 12f); cubicTo(15f, 12f, 10f, 6f, 15.8f, 6f) }
            }
            Ic.STEPS -> p { moveTo(4f, 19f); lineTo(9f, 19f); lineTo(9f, 14f); lineTo(14f, 14f); lineTo(14f, 9f); lineTo(19f, 9f); lineTo(19f, 5f) }
            Ic.DUMBBELL -> {
                line(7f, 12f, 17f, 12f); line(7f, 8f, 7f, 16f); line(4.5f, 10f, 4.5f, 14f); line(17f, 8f, 17f, 16f); line(19.5f, 10f, 19.5f, 14f)
            }
            Ic.ROPE -> {
                line(5f, 10f, 5f, 15f); line(19f, 10f, 19f, 15f)
                p { moveTo(5f, 15f); cubicTo(5f, 24f, 19f, 24f, 19f, 15f) }
            }
            Ic.FLAME -> p {
                moveTo(12f, 3f); cubicTo(13f, 8f, 18f, 10f, 18f, 15f); cubicTo(18f, 18.5f, 15.5f, 21f, 12f, 21f)
                cubicTo(8.5f, 21f, 6f, 18.5f, 6f, 15f); cubicTo(6f, 12.5f, 7.5f, 11f, 9f, 9.5f)
                cubicTo(9.5f, 11f, 10.5f, 12f, 11.5f, 12f); cubicTo(11f, 9f, 11f, 6f, 12f, 3f); close()
            }
            Ic.CHECK -> p { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) }
            Ic.ALERT -> {
                p { moveTo(12f, 4f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close() }
                line(12f, 10f, 12f, 14f); circle(12f, 16.8f, 0.7f, true)
            }
            Ic.BELL -> {
                p {
                    moveTo(6f, 16f); lineTo(6f, 11f); cubicTo(6f, 7.5f, 8.5f, 5f, 12f, 5f); cubicTo(15.5f, 5f, 18f, 7.5f, 18f, 11f)
                    lineTo(18f, 16f); lineTo(20f, 18f); lineTo(4f, 18f); close()
                }
                p { moveTo(10f, 20.5f); cubicTo(10.5f, 21.6f, 13.5f, 21.6f, 14f, 20.5f) }
            }
            Ic.BACK -> { line(19f, 12f, 5f, 12f); p { moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f) } }
            Ic.TROPHY -> {
                p { moveTo(7f, 4f); lineTo(17f, 4f); lineTo(17f, 10f); cubicTo(17f, 13f, 14.8f, 15f, 12f, 15f); cubicTo(9.2f, 15f, 7f, 13f, 7f, 10f); close() }
                p { moveTo(7f, 6f); cubicTo(2.5f, 6f, 3f, 11f, 7.3f, 11f) }
                p { moveTo(17f, 6f); cubicTo(21.5f, 6f, 21f, 11f, 16.7f, 11f) }
                line(12f, 15f, 12f, 19f); line(8f, 20f, 16f, 20f)
            }
            Ic.CLOCK -> { circle(12f, 12f, 8.5f); p { moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f) } }
            Ic.DOWNLOAD -> { line(12f, 4f, 12f, 15f); p { moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f) }; line(5f, 19.5f, 19f, 19.5f) }
            Ic.GLOBE -> {
                circle(12f, 12f, 8.5f); line(3.5f, 12f, 20.5f, 12f)
                p { moveTo(12f, 3.5f); cubicTo(7.5f, 8f, 7.5f, 16f, 12f, 20.5f) }
                p { moveTo(12f, 3.5f); cubicTo(16.5f, 8f, 16.5f, 16f, 12f, 20.5f) }
            }
            Ic.STAR -> p {
                for (i in 0 until 10) {
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    val r = if (i % 2 == 0) 9f else 4f
                    val x = 12f + (r * cos(a)).toFloat(); val y = 12.8f + (r * sin(a)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            Ic.LOCK -> {
                drawRoundRect(color, Offset(6f, 11f), Size(12f, 9f), CornerRadius(2.5f), style = st)
                p { moveTo(8.5f, 11f); lineTo(8.5f, 8f); cubicTo(8.5f, 3.5f, 15.5f, 3.5f, 15.5f, 8f); lineTo(15.5f, 11f) }
            }
            Ic.TARGET -> { circle(12f, 12f, 8.5f); circle(12f, 12f, 4.5f); circle(12f, 12f, 0.9f, true) }
            Ic.PLAY -> p { moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close() }
            Ic.CLOSE -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
            Ic.PLUS -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
            Ic.SHARE -> {
                circle(18f, 5.5f, 2.6f); circle(6f, 12f, 2.6f); circle(18f, 18.5f, 2.6f)
                line(8.3f, 10.8f, 15.7f, 6.7f); line(8.3f, 13.2f, 15.7f, 17.3f)
            }
        }
    }
}

@Composable
fun ArcIcon(ic: Ic, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp = 24.dp, stroke: Float = 1.8f) {
    androidx.compose.foundation.Canvas(modifier.size(size)) { drawIc(ic, tint, stroke) }
}

// ---------------- Wolf logo (line art) ----------------
/** Wolf head, line art on a 100x100 grid. Shared by the Compose logo, the share card and the launcher icon. */
object WolfData {
    val strokes: List<Pair<List<Pair<Float, Float>>, Boolean>> = listOf(
        listOf(50.0f to 37.0f, 38.0f to 31.0f, 26.0f to 3.0f, 20.0f to 35.0f, 8.0f to 51.0f, 16.0f to 53.0f, 11.0f to 63.0f, 23.0f to 64.0f, 31.0f to 79.0f, 44.0f to 94.0f, 50.0f to 97.0f, 56.0f to 94.0f, 69.0f to 79.0f, 77.0f to 64.0f, 89.0f to 63.0f, 84.0f to 53.0f, 92.0f to 51.0f, 80.0f to 35.0f, 74.0f to 3.0f, 62.0f to 31.0f) to true,
        listOf(24.0f to 50.0f, 43.0f to 60.0f) to false,
        listOf(76.0f to 50.0f, 57.0f to 60.0f) to false,
        listOf(45.0f to 67.0f, 50.0f to 86.0f, 55.0f to 67.0f) to false
    )
}

private fun wolfPaths(): List<Path> = WolfData.strokes.map { (pts, closed) ->
    path {
        pts.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
        if (closed) close()
    }
}

@Composable
fun WolfLogo(modifier: Modifier = Modifier, progress: Float = 1f, color: Color = ORANGE, strokeW: Float = 3.4f) {
    val paths = remember { wolfPaths() }
    Canvas(modifier) {
        val s = size.minDimension / 100f
        val st = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(s, pivot = Offset.Zero) {
            val pm = PathMeasure()
            val brush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(color.copy(alpha = 1f), Color(0xFFFF8A3D), Color(0xFFE5520A)), startY = 0f, endY = 100f)
            paths.forEach { p ->
                if (progress >= 0.999f) drawPath(p, brush, style = st)
                else {
                    pm.setPath(p, false)
                    val seg = Path()
                    pm.getSegment(0f, pm.length * progress, seg, true)
                    drawPath(seg, brush, style = st)
                }
            }
        }
    }
}
