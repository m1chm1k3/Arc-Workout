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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

private data class Badge(val ic: Ic, val title: String, val desc: String, val value: Double, val target: Double)

@Composable
fun ProgressScreen(data: PlanData) {
    var seg by rememberSaveable { mutableStateOf(0) }
    Column {
        ScreenTitle(tr("Progres", "Progress"), icon = Ic.CHART)
        Segmented(listOf(tr("Pencapaian", "Achievements"), tr("Riwayat", "History")), seg) { seg = it }
        Spacer(Modifier.height(10.dp))
        AnimatedContent(targetState = seg, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "seg") { s ->
            if (s == 0) Dashboard(data) else HistoryContent(data)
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

@Composable
private fun BarChart(values: List<Float>, labels: List<String>, modifier: Modifier = Modifier) {
    val prog = remember { Animatable(0f) }
    LaunchedEffect(values) { prog.snapTo(0f); prog.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outline
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val maxV = max(values.maxOrNull() ?: 0f, 1f)
    Column(modifier) {
        Canvas(Modifier.weight(1f).fillMaxWidth()) {
            val n = values.size
            val gap = 10.dp.toPx()
            val bw = (size.width - gap * (n - 1)) / n
            values.forEachIndexed { i, v ->
                val x = i * (bw + gap)
                drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), CornerRadius(bw / 2.5f))
                if (v > 0f) {
                    val h = max(size.height * (v / maxV) * prog.value, 8.dp.toPx() * prog.value)
                    drawRoundRect(color, Offset(x, size.height - h), Size(bw, h), CornerRadius(bw / 2.5f))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            labels.forEach { Text(it, fontSize = 11.sp, color = muted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun Dashboard(data: PlanData) {
    val today = LocalDate.now()
    val w = data.workouts
    val moves = w.filter { it.type == "RUN" || it.type == "WALK" }
    val totalKm = moves.sumOf { it.distanceM } / 1000.0
    val totalMin = w.sumOf { it.durationSec } / 60
    val sets = w.filter { it.type == "ARM" }.sumOf { it.count }
    val jumps = w.filter { it.type == "SKIP" }.sumOf { it.count }
    val streak = data.streak(today)
    val best = data.bestStreak(today)
    val longestKm = (moves.maxOfOrNull { it.distanceM } ?: 0.0) / 1000.0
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
        Badge(Ic.DUMBBELL, tr("Pemanasan lengan", "Arm warm-up"), tr("50 set arm day", "50 arm sets"), sets.toDouble(), 50.0),
        Badge(Ic.DUMBBELL, tr("Lengan baja", "Iron arms"), tr("200 set arm day", "200 arm sets"), sets.toDouble(), 200.0),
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
                StatTile(Modifier.weight(1f), tr("Streak", "Streak"), "$streak", tr("hari", "days"))
                StatTile(Modifier.weight(1f), tr("Streak terbaik", "Best streak"), "$best", tr("hari", "days"))
            }
        }
        item {
            Row(Modifier.appear(2), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Modifier.weight(1f), tr("Total jarak", "Distance"), String.format(Locale.US, "%.1f", totalKm), "km")
                StatTile(Modifier.weight(1f), tr("Total waktu", "Time"), String.format(Locale.US, "%.1f", totalMin / 60.0), tr("jam", "h"))
            }
        }
        item {
            Row(Modifier.appear(3), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Modifier.weight(1f), tr("Set arm day", "Arm sets"), "$sets")
                StatTile(Modifier.weight(1f), tr("Lompatan", "Jumps"), "$jumps")
            }
        }
        item {
            Box(Modifier.appear(4)) {
                ArcCard {
                    Label(tr("Aktif 7 hari terakhir (menit)", "Active last 7 days (min)"))
                    Spacer(Modifier.height(12.dp))
                    BarChart(minsByDay, dayLabels, Modifier.fillMaxWidth().height(150.dp))
                }
            }
        }
        item {
            Box(Modifier.appear(5)) {
                ArcCard {
                    Label(tr("Jarak per minggu (km)", "Distance per week (km)"))
                    Spacer(Modifier.height(12.dp))
                    BarChart(kmByWeek, weekLabels, Modifier.fillMaxWidth().height(150.dp))
                }
            }
        }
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
