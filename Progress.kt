package com.michael.arcworkout

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object Nav {
    var progressSeg by mutableStateOf(0)
    var manualDate by mutableStateOf<LocalDate?>(null)
}

private data class Badge(val ic: Ic, val title: String, val desc: String, val value: Double, val target: Double)

@Composable
fun ProgressScreen(data: PlanData) {
    val seg = Nav.progressSeg
    Column {
        ScreenTitle(tr("Progres", "Progress"), icon = Ic.CHART)
        Segmented(listOf(tr("Pencapaian", "Achievements"), tr("Riwayat", "History"), tr("Tubuh", "Body")), seg) { Nav.progressSeg = it }
        Spacer(Modifier.height(10.dp))
        AnimatedContent(targetState = seg, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "seg") { s ->
            when (s) { 0 -> Dashboard(data); 1 -> HistoryContent(data); else -> BodyScreen() }
        }
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            val bg by animateColorAsState(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent, tween(250), label = "segbg")
            val fg by animateColorAsState(if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, tween(250), label = "segfg")
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
        }
    }
}

/** Smooth orange line with a soft gradient fading downwards. */
@Composable
private fun LineChart(values: List<Float>, labels: List<String>, modifier: Modifier = Modifier) {
    val prog = remember { Animatable(0f) }
    LaunchedEffect(values) { prog.snapTo(0f); prog.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outline
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val maxV = max(values.maxOrNull() ?: 0f, 1f) * 1.15f
    Column(modifier) {
        Canvas(Modifier.weight(1f).fillMaxWidth()) {
            val n = values.size
            val w = size.width; val h = size.height
            val padTop = 10.dp.toPx(); val padRight = 8.dp.toPx()
            val chartH = h - padTop - 4.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 14f))
            for (g in 0..2) {
                val y = padTop + chartH * g / 2f
                drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx(), pathEffect = dash)
            }
            if (n >= 2) {
                val stepX = (w - padRight) / (n - 1)
                fun px(i: Int) = i * stepX
                fun py(v: Float) = padTop + chartH * (1f - v / maxV)
                val line = Path().apply {
                    moveTo(px(0), py(values[0]))
                    for (i in 1 until n) {
                        val mx = (px(i - 1) + px(i)) / 2f
                        cubicTo(mx, py(values[i - 1]), mx, py(values[i]), px(i), py(values[i]))
                    }
                }
                val fill = Path().apply {
                    addPath(line)
                    lineTo(px(n - 1), h); lineTo(0f, h); close()
                }
                clipRect(left = 0f, top = 0f, right = w * prog.value, bottom = h) {
                    drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = .38f), color.copy(alpha = 0f)), startY = padTop, endY = h))
                    drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                if (prog.value > .98f) {
                    val ex = px(n - 1); val ey = py(values.last())
                    drawCircle(color.copy(alpha = .25f), 12.dp.toPx(), Offset(ex, ey))
                    drawCircle(color, 6.dp.toPx(), Offset(ex, ey))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, end = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { Text(it, fontSize = 11.sp, color = muted) }
        }
    }
}

@Composable
private fun DonutChart(parts: List<Pair<Float, Color>>, top: String, bottom: String, modifier: Modifier = Modifier) {
    val prog = remember { Animatable(0f) }
    LaunchedEffect(parts) { prog.snapTo(0f); prog.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }
    val track = MaterialTheme.colorScheme.outline
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 20.dp.toPx()
            val d = min(size.width, size.height) - sw
            val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(sw))
            val total = parts.sumOf { it.first.toDouble() }.toFloat()
            if (total > 0f) {
                val gap = if (parts.count { it.first > 0f } > 1) 4f else 0f
                var start = -90f
                parts.forEach { (v, col) ->
                    if (v > 0f) {
                        val sweep = v / total * 360f * prog.value
                        drawArc(col, start, max(sweep - gap, 0.5f), false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Butt))
                        start += sweep
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(top, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Muted(bottom, 12)
        }
    }
}

@Composable
private fun RecordRow(ic: Ic, title: String, sub: String, kcal: Double) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(ic, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Muted(sub, 12)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(String.format(Locale.US, "%.0f", kcal), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Muted("kkal", 11)
        }
    }
}

@Composable
private fun Dashboard(data: PlanData) {
    val today = LocalDate.now()
    val kgBody = Prefs.weightKg.toDouble()
    val w = data.workouts
    val runs = w.filter { it.type == "RUN" }
    val walks = w.filter { it.type == "WALK" }
    val arms = w.filter { it.type == "ARM" }
    val skips = w.filter { it.type == "SKIP" }
    val moves = runs + walks
    val totalKm = moves.sumOf { it.distanceM } / 1000.0
    val totalMin = w.sumOf { it.durationSec } / 60
    val setCount = arms.sumOf { it.count }
    val jumps = skips.sumOf { it.count }
    val streak = data.streak(today)
    val best = data.bestStreak(today)
    val longestKm = (moves.maxOfOrNull { it.distanceM } ?: 0.0) / 1000.0

    val kcalRun = runs.sumOf { Calc.kcal(it, kgBody) }
    val kcalWalk = walks.sumOf { Calc.kcal(it, kgBody) }
    val kcalArm = arms.sumOf { Calc.kcal(it, kgBody) }
    val kcalSkip = skips.sumOf { Calc.kcal(it, kgBody) }
    val customW = w.filter { it.type.startsWith("X") }
    val kcalCustom = customW.sumOf { Calc.kcal(it, kgBody) }
    val kcalTotal = kcalRun + kcalWalk + kcalArm + kcalSkip + kcalCustom
    val reps = data.sets.sumOf { it.reps }
    val volume = data.sets.sumOf { Calc.volume(it, kgBody) }
    val effective = data.sets.count { it.reps >= 8 }
    val tiers = listOf(50, 200, 500, 1000)
    val tierNames = listOf("Starter", "Building", "Strong", "Elite", "Max")
    val tier = tiers.count { effective >= it }
    val tierFrom = if (tier == 0) 0 else tiers[tier - 1]
    val tierTo = if (tier < tiers.size) tiers[tier] else tiers.last()
    val tierProg = if (tier >= tiers.size) 1f else (effective - tierFrom).toFloat() / (tierTo - tierFrom)

    val xp = w.sumOf { x ->
        when (x.type) {
            "RUN", "WALK" -> (10 + x.distanceM / 1000.0 * 8).toInt()
            "ARM" -> 15 + x.count * 2
            else -> 10 + x.count / 50
        }
    }
    val level = floor(sqrt(xp / 60.0)).toInt() + 1
    val curXp = 60 * (level - 1) * (level - 1)
    val nextXp = 60 * level * level
    val levelProg = (xp - curXp).toFloat() / (nextXp - curXp)
    val names = listOf("Rookie", "Mover", "Athlete", "Warrior", "Elite", "Legend")
    val rank = names[minOf((level - 1) / 2, names.size - 1)]

    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val minsByDay = days.map { d -> w.filter { dayOf(it.startTs) == d }.sumOf { it.durationSec }.toFloat() / 60f }
    val dayLabels = days.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, appLocale()).take(2) }
    val ws0 = today.with(DayOfWeek.MONDAY)
    val weeks = (7 downTo 0).map { ws0.minusWeeks(it.toLong()) }
    val kmByWeek = weeks.map { ws ->
        moves.filter { val d = dayOf(it.startTs); !d.isBefore(ws) && d.isBefore(ws.plusWeeks(1)) }.sumOf { it.distanceM }.toFloat() / 1000f
    }
    val weekLabels = weeks.map { "${it.dayOfMonth}" }

    val cRun = MaterialTheme.colorScheme.primary
    val parts = listOf(
        runs.size.toFloat() to cRun, walks.size.toFloat() to Color(0xFFFFA45C),
        arms.size.toFloat() to Color(0xFFB84A00), skips.size.toFloat() to Color(0xFF8E8E98), customW.size.toFloat() to Color(0xFF5E5E66)
    )

    val badges = listOf(
        Badge(Ic.STAR, tr("Langkah pertama", "First step"), tr("Selesaikan 1 sesi", "Complete 1 session"), w.size.toDouble(), 1.0),
        Badge(Ic.STAR, tr("Konsisten", "Consistent"), tr("10 sesi", "10 sessions"), w.size.toDouble(), 10.0),
        Badge(Ic.TROPHY, tr("Veteran", "Veteran"), tr("50 sesi", "50 sessions"), w.size.toDouble(), 50.0),
        Badge(Ic.FLAME, tr("Api menyala", "On fire"), tr("Streak 3 hari", "3-day streak"), best.toDouble(), 3.0),
        Badge(Ic.FLAME, tr("Seminggu penuh", "Full week"), tr("Streak 7 hari", "7-day streak"), best.toDouble(), 7.0),
        Badge(Ic.FLAME, tr("Tak terhentikan", "Unstoppable"), tr("Streak 30 hari", "30-day streak"), best.toDouble(), 30.0),
        Badge(Ic.ROUTE, tr("Penjelajah", "Explorer"), tr("Total 25 km", "25 km total"), totalKm, 25.0),
        Badge(Ic.ROUTE, tr("Jarak jauh", "Long haul"), tr("Total 100 km", "100 km total"), totalKm, 100.0),
        Badge(Ic.STEPS, tr("Lima kilo", "The 5K"), tr("5 km dalam satu sesi", "5 km in one session"), longestKm, 5.0),
        Badge(Ic.DUMBBELL, tr("Pemanasan lengan", "Arm warm-up"), tr("50 set arm day", "50 arm sets"), setCount.toDouble(), 50.0),
        Badge(Ic.DUMBBELL, tr("Lengan baja", "Iron arms"), tr("200 set arm day", "200 arm sets"), setCount.toDouble(), 200.0),
        Badge(Ic.ROPE, tr("Lompat tali", "Jump master"), tr("1.000 lompatan", "1,000 jumps"), jumps.toDouble(), 1000.0)
    )
    val unlocked = badges.count { it.value >= it.target }

    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Box(Modifier.appear(0)) {
                ArcCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.TROPHY, 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Level $level", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Muted(rank, 13)
                        }
                        Muted("$xp / $nextXp XP", 12)
                    }
                    Spacer(Modifier.height(14.dp))
                    ArcProgress(levelProg)
                }
            }
        }
        item {
            Row(Modifier.appear(1), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Modifier.weight(1f), "Streak", "$streak", tr("hari", "days"))
                StatTile(Modifier.weight(1f), tr("Streak terbaik", "Best streak"), "$best", tr("hari", "days"))
            }
        }
        item {
            Row(Modifier.appear(2), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Modifier.weight(1f), tr("Total jarak", "Distance"), String.format(Locale.US, "%.1f", totalKm), "km")
                StatTile(Modifier.weight(1f), tr("Total waktu", "Time"), String.format(Locale.US, "%.1f", totalMin / 60.0), tr("jam", "h"))
            }
        }
        item { Box(Modifier.appear(3)) { TrendCard(w) } }
        item { Box(Modifier.appear(4)) { SummaryCard(data) } }
        item {
            Box(Modifier.appear(5)) {
                ArcCard {
                    Label(tr("Komposisi latihan", "Training mix"))
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DonutChart(parts, "${w.size}", tr("sesi", "sessions"), Modifier.size(160.dp))
                        Spacer(Modifier.width(20.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("RUN", "WALK", "ARM", "SKIP", "X").forEachIndexed { i, t ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(parts[i].second))
                                    Spacer(Modifier.width(8.dp))
                                    Text("${typeLabel(t)}  ", fontSize = 14.sp)
                                    Text("${parts[i].first.toInt()}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Box(Modifier.appear(6)) {
                ArcCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.FLAME, 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Label(tr("Energi terpakai (kalori terbakar)", "Energy used (calories burned)"))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(String.format(Locale.US, "%.0f", kcalTotal), fontSize = 34.sp, fontWeight = FontWeight.Bold)
                                Text(" kkal", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    RecordRow(Ic.ROUTE, tr("Lari", "Run"), "${runs.size}x  •  ${String.format(Locale.US, "%.1f", runs.sumOf { it.distanceM } / 1000.0)} km", kcalRun)
                    RecordRow(Ic.STEPS, tr("Jalan", "Walk"), "${walks.size}x  •  ${String.format(Locale.US, "%.1f", walks.sumOf { it.distanceM } / 1000.0)} km", kcalWalk)
                    RecordRow(Ic.DUMBBELL, "Arm day", "${arms.size}x  •  $setCount set  •  $reps reps", kcalArm)
                    RecordRow(Ic.ROPE, "Skipping", "${skips.size}x  •  $jumps ${tr("lompatan", "jumps")}", kcalSkip)
                    if (customW.isNotEmpty()) RecordRow(Ic.BOLT, tr("Lainnya", "Other"), "${customW.size}x  •  ${customW.sumOf { it.durationSec } / 60} ${tr("menit", "min")}", kcalCustom)
                    Muted(tr("Estimasi dari berat badan ${String.format(Locale.US, "%.0f", kgBody)} kg. Untuk menambah massa otot dan berat, tambahkan angka ini ke kebutuhan makan harianmu.", "Estimated from ${String.format(Locale.US, "%.0f", kgBody)} kg body weight. To build muscle and gain weight, add this to your daily food needs."), 11, Modifier.padding(top = 4.dp))
                }
            }
        }
        item {
            Box(Modifier.appear(7)) {
                ArcCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.DUMBBELL, 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Label(tr("Potensi otot lengan", "Arm muscle potential"))
                            Text(tierNames[tier], fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        }
                        Muted("$effective ${tr("set efektif", "effective sets")}", 12)
                    }
                    Spacer(Modifier.height(12.dp))
                    ArcProgress(tierProg)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) { Muted(tr("Volume angkat", "Lifted volume"), 12); Text("${String.format(Locale.US, "%.0f", volume)} kg", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                        Column(Modifier.weight(1f)) { Muted("Total reps", 12); Text("$reps", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                        Column(Modifier.weight(1f)) { Muted("Total set", 12); Text("$setCount", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                    }
                    Muted(tr("Set efektif = set dengan minimal 8 reps. Push up dihitung sekitar 64% berat badan per rep. Ini perkiraan stimulus, bukan hasil ukur otot.",
                        "Effective set = a set of 8+ reps. A push-up counts as ~64% of body weight per rep. This is an estimate of stimulus, not a muscle measurement."), 11, Modifier.padding(top = 8.dp))
                }
            }
        }
        item { Box(Modifier.appear(8)) { HeightCard(jumps, skips.size) } }
        item {
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Lencana", "Badges"), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Muted("$unlocked / ${badges.size}", 13)
            }
        }
        items(badges) { b ->
            val done = b.value >= b.target
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            ArcCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(if (done) b.ic else Ic.LOCK, 48.dp, if (done) MaterialTheme.colorScheme.primary else muted)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.title, fontWeight = FontWeight.Bold)
                        Muted(b.desc, 12)
                        if (!done) {
                            Spacer(Modifier.height(8.dp))
                            ArcProgress((b.value / b.target).toFloat())
                        }
                    }
                    if (done) ArcIcon(Ic.CHECK, tint = MaterialTheme.colorScheme.primary, stroke = 2.4f)
                }
            }
        }
    }
}


// ---------------------------------------------------------------- trend with time ranges
private fun buckets(w: List<Workout>, range: Int, metric: Int, today: LocalDate): Pair<List<Float>, List<String>> {
    val start = when (range) {
        0 -> today.minusDays(6)
        1 -> today.minusDays(29)
        2 -> today.minusMonths(3).plusDays(1)
        3 -> LocalDate.of(today.year, 1, 1)
        4 -> today.minusYears(1).plusDays(1)
        else -> w.minOfOrNull { dayOf(it.startTs) } ?: today.minusDays(29)
    }
    val days = ChronoUnit.DAYS.between(start, today).toInt() + 1
    fun v(x: Workout): Double = when (metric) {
        0 -> x.durationSec / 60.0
        1 -> if (x.type == "RUN" || x.type == "WALK") x.distanceM / 1000.0 else 0.0
        else -> Calc.kcal(x)
    }
    val inRange = w.filter { val d = dayOf(it.startTs); !d.isBefore(start) && !d.isAfter(today) }
    val vals = ArrayList<Float>()
    val labels = ArrayList<String>()
    when {
        days <= 35 -> for (i in 0 until days) {
            val d = start.plusDays(i.toLong())
            vals.add(inRange.filter { dayOf(it.startTs) == d }.sumOf { v(it) }.toFloat()); labels.add("${d.dayOfMonth}")
        }
        days <= 130 -> {
            var s0 = start
            while (!s0.isAfter(today)) {
                val e0 = s0.plusDays(6); val a = s0
                vals.add(inRange.filter { val d = dayOf(it.startTs); !d.isBefore(a) && !d.isAfter(e0) }.sumOf { v(it) }.toFloat())
                labels.add("${s0.dayOfMonth}/${s0.monthValue}"); s0 = s0.plusDays(7)
            }
        }
        else -> {
            var ym = YearMonth.from(start)
            val end = YearMonth.from(today)
            while (!ym.isAfter(end)) {
                val cur = ym
                vals.add(inRange.filter { YearMonth.from(dayOf(it.startTs)) == cur }.sumOf { v(it) }.toFloat())
                labels.add(ym.month.getDisplayName(TextStyle.SHORT, appLocale())); ym = ym.plusMonths(1)
            }
        }
    }
    val n = labels.size
    val shown = if (n <= 7) labels.toList() else (0..5).map { labels[it * (n - 1) / 5] }
    return vals to shown
}

@Composable
private fun TrendCard(w: List<Workout>) {
    var range by rememberSaveable { mutableStateOf(1) }
    var metric by rememberSaveable { mutableStateOf(0) }
    val today = LocalDate.now()
    val ranges = listOf("1W", "1M", "3M", "YTD", "1Y", "ALL")
    val metrics = listOf(tr("Menit", "Minutes"), "Km", tr("Kalori", "Calories"))
    val (vals, labels) = remember(w, range, metric) { buckets(w, range, metric, today) }
    ArcCard {
        Label(tr("Tren", "Trend"))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            metrics.forEachIndexed { i, m -> FilterChip(selected = metric == i, onClick = { metric = i }, label = { Text(m) }) }
        }
        Spacer(Modifier.height(12.dp))
        LineChart(vals, labels, Modifier.fillMaxWidth().height(170.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ranges.forEachIndexed { i, r ->
                val sel = range == i
                val bg by animateColorAsState(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent, tween(200), label = "rbg")
                val fg by animateColorAsState(if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, tween(200), label = "rfg")
                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(bg)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { range = i }
                    .padding(horizontal = 12.dp, vertical = 7.dp)) { Text(r, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

// ---------------------------------------------------------------- monthly / yearly summary
@Composable
private fun MiniStat(modifier: Modifier, label: String, value: String, cur: Double, prev: Double) {
    Column(modifier) {
        Muted(label, 11)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        val txt = if (prev <= 0.0) (if (cur > 0) "new" else "–") else String.format(Locale.US, "%+.0f%%", (cur - prev) / prev * 100)
        val col = if (prev <= 0.0 || cur >= prev) MaterialTheme.colorScheme.primary else RED
        Text(txt, fontSize = 11.sp, color = col, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SummaryCard(data: PlanData) {
    var mode by rememberSaveable { mutableStateOf(0) }
    var back by rememberSaveable { mutableStateOf(0) }
    val today = LocalDate.now()
    val from: LocalDate; val to: LocalDate; val pFrom: LocalDate; val pTo: LocalDate; val title: String
    if (mode == 0) {
        val ym = YearMonth.from(today).minusMonths(back.toLong())
        from = ym.atDay(1); to = ym.atEndOfMonth()
        val p = ym.minusMonths(1); pFrom = p.atDay(1); pTo = p.atEndOfMonth()
        title = ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", appLocale())).replaceFirstChar { it.uppercase() }
    } else {
        val y = today.year - back
        from = LocalDate.of(y, 1, 1); to = LocalDate.of(y, 12, 31); pFrom = LocalDate.of(y - 1, 1, 1); pTo = LocalDate.of(y - 1, 12, 31)
        title = "$y"
    }
    val cur = Calc.stats(data.workouts, from, to)
    val prev = Calc.stats(data.workouts, pFrom, pTo)
    ArcCard {
        Label(tr("Ringkasan", "Summary"))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(tr("Bulan", "Month"), tr("Tahun", "Year")).forEachIndexed { i, l ->
                FilterChip(selected = mode == i, onClick = { mode = i; back = 0 }, label = { Text(l) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { back++ }) { ArcIcon(Ic.BACK) }
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            IconButton(onClick = { if (back > 0) back-- }, enabled = back > 0) { ArcIcon(Ic.BACK, modifier = Modifier.graphicsLayer { rotationZ = 180f }) }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            MiniStat(Modifier.weight(1f), tr("Sesi", "Sessions"), "${cur.sessions}", cur.sessions.toDouble(), prev.sessions.toDouble())
            MiniStat(Modifier.weight(1f), tr("Hari aktif", "Active days"), "${cur.activeDays}", cur.activeDays.toDouble(), prev.activeDays.toDouble())
            MiniStat(Modifier.weight(1f), tr("Menit", "Minutes"), "${cur.minutes}", cur.minutes.toDouble(), prev.minutes.toDouble())
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            MiniStat(Modifier.weight(1f), "Km", String.format(Locale.US, "%.1f", cur.km), cur.km, prev.km)
            MiniStat(Modifier.weight(1f), tr("Kalori", "Calories"), String.format(Locale.US, "%.0f", cur.kcal), cur.kcal, prev.kcal)
            MiniStat(Modifier.weight(1f), tr("Set / lompat", "Sets / jumps"), "${cur.sets} / ${cur.jumps}", (cur.sets + cur.jumps).toDouble(), (prev.sets + prev.jumps).toDouble())
        }
        Muted(if (mode == 0) tr("Dibanding bulan sebelumnya", "Compared with the previous month") else tr("Dibanding tahun sebelumnya (ringkasan akhir tahun)", "Compared with the previous year (year-end summary)"), 11, Modifier.padding(top = 10.dp))
    }
}

// ---------------------------------------------------------------- skipping / height potential
@Composable
private fun HeightCard(jumps: Int, skipSessions: Int) {
    val tiers = listOf(1000, 5000, 20000, 60000)
    val names = listOf("Starter", "Building", "Strong", "Elite", "Max")
    val tier = tiers.count { jumps >= it }
    val from = if (tier == 0) 0 else tiers[tier - 1]
    val to = if (tier < tiers.size) tiers[tier] else tiers.last()
    val prog = if (tier >= tiers.size) 1f else (jumps - from).toFloat() / (to - from)
    val hs = Prefs.bodyLog().filter { it.kind == "H" }.sortedBy { it.ts }
    ArcCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Ic.ROPE, 56.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Label(tr("Stimulus pertumbuhan tinggi", "Height growth stimulus"))
                Text(names[tier], fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Muted("$jumps ${tr("lompatan", "jumps")}", 12)
        }
        Spacer(Modifier.height(12.dp))
        ArcProgress(prog)
        if (hs.isNotEmpty()) {
            val d = hs.last().value - hs.first().value
            Muted("${tr("Tinggi terakhir", "Latest height")}: ${String.format(Locale.US, "%.1f", hs.last().value)} cm" +
                if (hs.size > 1) "  (${String.format(Locale.US, "%+.1f", d)} cm ${tr("sejak catatan pertama", "since the first entry")})" else "", 12, Modifier.padding(top = 10.dp))
        }
        Muted(tr("Skipping memberi beban ringan pada tulang dan melatih postur, tapi tinggi akhir terutama ditentukan genetik, nutrisi, dan tidur. Ini indikator konsistensi, bukan prediksi tinggi.",
            "Skipping gives light bone loading and trains posture, but final height is mostly set by genetics, nutrition and sleep. This is a consistency indicator, not a height prediction."), 11, Modifier.padding(top = 8.dp))
    }
}

// ---------------------------------------------------------------- body tracking
@Composable
private fun NumberDialog(title: String, unit: String, onSave: (Double) -> Unit, onDismiss: () -> Unit) {
    var v by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(v, { v = it.filter { c -> c.isDigit() || c == '.' } }, singleLine = true, label = { Text(unit) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(enabled = v.toDoubleOrNull() != null, onClick = { onSave(v.toDouble()) }) { Text(tr("Simpan", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Batal", "Cancel")) } }
    )
}

@Composable
private fun BodyScreen() {
    var tick by remember { mutableStateOf(0) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val log = remember(tick) { Prefs.bodyLog() }
    val zone = java.time.ZoneId.systemDefault()
    fun day(ts: Long) = java.time.Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()
    val ws = log.filter { it.kind == "W" }.sortedBy { it.ts }
    val hs = log.filter { it.kind == "H" }.sortedBy { it.ts }

    dialog?.let { k ->
        if (k == "W") NumberDialog(tr("Berat badan bulan ini", "This month's weight"), "kg", { v -> if (v in 20.0..250.0) { Prefs.addBody("W", v); tick++ }; dialog = null }) { dialog = null }
        else NumberDialog(tr("Tinggi badan tahun ini", "This year's height"), "cm", { v -> if (v in 50.0..250.0) { Prefs.addBody("H", v); tick++ }; dialog = null }) { dialog = null }
    }

    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Box(Modifier.appear(0)) {
                ArcCard {
                    Label(tr("Berat badan (timbang tiap bulan)", "Weight (weigh monthly)"))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(if (ws.isEmpty()) "–" else String.format(Locale.US, "%.1f", ws.last().value), fontSize = 38.sp, fontWeight = FontWeight.Bold)
                        Text(" kg", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 7.dp))
                        Spacer(Modifier.weight(1f))
                        if (ws.size > 1) {
                            val d = ws.last().value - ws[ws.size - 2].value
                            Text(String.format(Locale.US, "%+.1f kg", d), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (ws.size >= 2) {
                        Spacer(Modifier.height(10.dp))
                        val last = ws.takeLast(12)
                        LineChart(last.map { it.value.toFloat() }, last.map { day(it.ts).month.getDisplayName(TextStyle.SHORT, appLocale()) }.let { l -> if (l.size <= 7) l else (0..5).map { l[it * (l.size - 1) / 5] } }, Modifier.fillMaxWidth().height(150.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    if (Prefs.dueWeight()) Muted(tr("Bulan ini belum ditimbang.", "Not weighed this month yet."), 12)
                    ArcButton(onClick = { dialog = "W" }, shape = RoundedCornerShape(14.dp)) { Text(tr("Catat berat", "Log weight"), fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        item {
            Box(Modifier.appear(1)) {
                ArcCard {
                    Label(tr("Tinggi badan (ukur tiap tahun)", "Height (measure yearly)"))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(if (hs.isEmpty()) "–" else String.format(Locale.US, "%.1f", hs.last().value), fontSize = 38.sp, fontWeight = FontWeight.Bold)
                        Text(" cm", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 7.dp))
                        Spacer(Modifier.weight(1f))
                        if (hs.size > 1) Text(String.format(Locale.US, "%+.1f cm", hs.last().value - hs[hs.size - 2].value), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                    if (hs.size >= 2) {
                        Spacer(Modifier.height(10.dp))
                        val last = hs.takeLast(8)
                        LineChart(last.map { it.value.toFloat() }, last.map { "${day(it.ts).year}" }.let { l -> if (l.size <= 7) l else (0..5).map { l[it * (l.size - 1) / 5] } }, Modifier.fillMaxWidth().height(150.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    if (Prefs.dueHeight()) Muted(tr("Tahun ini belum diukur.", "Not measured this year yet."), 12)
                    ArcButton(onClick = { dialog = "H" }, shape = RoundedCornerShape(14.dp)) { Text(tr("Catat tinggi", "Log height"), fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        item { Text(tr("Riwayat catatan", "Log history"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        items(log.sortedByDescending { it.ts }) { e ->
            ArcCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${if (e.kind == "W") tr("Berat", "Weight") else tr("Tinggi", "Height")}: ${String.format(Locale.US, "%.1f", e.value)} ${if (e.kind == "W") "kg" else "cm"}", fontWeight = FontWeight.SemiBold)
                        Muted(day(e.ts).format(DateTimeFormatter.ofPattern("d MMM yyyy", appLocale())), 12)
                    }
                    TextButton(onClick = { Prefs.deleteBody(e); tick++ }) { Text(tr("Hapus", "Delete"), color = RED) }
                }
            }
        }
    }
}
