package com.michael.arcworkout

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

@Composable
fun HomeScreen(data: PlanData, onStart: (String) -> Unit, onOpenDay: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val info = data.info(today)
    val streak = data.streak(today)
    val best = data.bestStreak(today)
    val steps by StepTracker.today.collectAsState()
    val shownSteps by animateIntAsState(steps, tween(800), label = "steps")
    val goal = Prefs.stepGoal
    val weekStart = today.with(DayOfWeek.MONDAY)
    val week = data.workouts.filter { !dayOf(it.startTs).isBefore(weekStart) }
    val km = week.filter { it.type == "RUN" || it.type == "WALK" }.sumOf { it.distanceM }
    val mins = week.sumOf { it.durationSec } / 60
    val missed = (1..7).map { today.minusDays(it.toLong()) }.firstOrNull { data.info(it, today).status == DayStatus.MISSED }
    val dateText = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", appLocale()))
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.appear(0), verticalAlignment = Alignment.CenterVertically) {
                WolfLogo(Modifier.size(36.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(tr("Semangat, Michael", "Keep going, Michael"), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Muted(dateText)
                }
            }
        }
        item {
            Box(Modifier.appear(1)) {
                ArcCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.FLAME, 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text("$streak", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                                Text(" ${tr("hari", "days")}", fontSize = 15.sp, color = muted, modifier = Modifier.padding(bottom = 7.dp))
                            }
                            Muted(tr("Streak aktif", "Current streak"), 12)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Muted(tr("Terbaik", "Best"), 12)
                            Text("$best", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (missed != null) item {
            Box(Modifier.appear(2)) {
                ArcCard(onClick = { onOpenDay(missed) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.ALERT, 44.dp, RED)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(tr("Ada hari yang terlewat", "You missed a planned day"), fontWeight = FontWeight.Bold)
                            Muted(tr("Tulis alasannya agar streak tetap aman.", "Write the reason to keep your streak safe."), 12)
                        }
                    }
                }
            }
        }
        item {
            Box(Modifier.appear(3)) {
                ArcCard {
                    Label(tr("Hari ini", "Today"))
                    Spacer(Modifier.height(6.dp))
                    if (info.planned.isEmpty()) Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.CLOCK, 44.dp, muted)
                        Spacer(Modifier.width(12.dp))
                        Text(tr("Hari istirahat", "Rest day"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    info.planned.forEach { t ->
                        val done = info.done.contains(t)
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(typeIc(t), 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(typeLabel(t), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                Muted(typeHint(t), 12)
                            }
                            if (done) Box(Modifier.size(32.dp).clip(CircleShape).background(primary), contentAlignment = Alignment.Center) {
                                ArcIcon(Ic.CHECK, tint = Color.White, size = 18.dp, stroke = 2.4f)
                            } else ArcButton(onClick = { onStart(t) }, shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) { Text(tr("Mulai", "Start"), fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }
        item {
            Box(Modifier.appear(4)) {
                ArcCard {
                    Label(tr("Minggu ini", "This week"))
                    Spacer(Modifier.height(10.dp))
                    Row {
                        (0..6).forEach { i ->
                            val d = weekStart.plusDays(i.toLong())
                            val st = data.info(d, today).status
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, appLocale()).take(2), fontSize = 11.sp, color = muted, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(6.dp))
                                val base = Modifier.size(30.dp).clip(CircleShape)
                                when (st) {
                                    DayStatus.DONE -> Box(base.background(primary), contentAlignment = Alignment.Center) { ArcIcon(Ic.CHECK, tint = Color.White, size = 16.dp, stroke = 2.4f) }
                                    DayStatus.PARTIAL -> Box(base.background(primary.copy(alpha = .35f)))
                                    DayStatus.MISSED -> Box(base.border(2.dp, RED, CircleShape))
                                    DayStatus.EXCUSED -> Box(base.background(muted.copy(alpha = .3f)))
                                    DayStatus.PENDING -> Box(base.border(2.dp, primary, CircleShape))
                                    DayStatus.UPCOMING -> Box(base.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                                    DayStatus.REST -> Box(base, contentAlignment = Alignment.Center) { Box(Modifier.size(5.dp).clip(CircleShape).background(muted.copy(alpha = .5f))) }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Box(Modifier.appear(5)) {
                ArcCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(tr("Langkah hari ini", "Steps today"))
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$shownSteps", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        Text("  / $goal", fontSize = 15.sp, color = muted, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    ArcProgress(steps / goal.toFloat())
                }
            }
        }
        item {
            Row(Modifier.appear(6), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Modifier.weight(1f), tr("Jarak minggu ini", "Distance"), fmtKm(km), "km")
                StatTile(Modifier.weight(1f), tr("Aktif minggu ini", "Active"), "$mins", tr("menit", "min"))
            }
        }
    }
}
