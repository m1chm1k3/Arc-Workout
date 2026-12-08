package com.michael.arcworkout

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(data: PlanData, onStart: (String) -> Unit, onOpenDay: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val info = data.info(today)
    val streak = data.streak(today)
    val steps by StepTracker.today.collectAsState()
    val goal = Prefs.stepGoal
    val weekStart = today.with(DayOfWeek.MONDAY)
    val week = data.workouts.filter { !dayOf(it.startTs).isBefore(weekStart) }
    val km = week.filter { it.type == "RUN" || it.type == "WALK" }.sumOf { it.distanceM }
    val mins = week.sumOf { it.durationSec } / 60
    val missed = (1..7).map { today.minusDays(it.toLong()) }.firstOrNull { data.info(it, today).status == DayStatus.MISSED }
    val dateText = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", appLocale()))

    Column {
        ScreenTitle("Arc Workout")
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text(tr("Semangat, Michael 💪", "Let's go, Michael 💪"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Muted(dateText)
            }
            item {
                ArcCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🔥", fontSize = 40.sp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("$streak ${tr("hari beruntun", "day streak")}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Muted(tr("Hari istirahat & hari dengan alasan tidak memutus streak", "Rest days & excused days don't break your streak"), 12)
                        }
                    }
                }
            }
            if (missed != null) item {
                ArcCard(onClick = { onOpenDay(missed) }) {
                    Text("⚠️ ${tr("Kemarin-kemarin ada yang terlewat", "You missed a planned day")}", fontWeight = FontWeight.Bold)
                    Muted(tr("Tulis alasannya agar streak tetap aman. Ketuk di sini.", "Write the reason to keep your streak safe. Tap here."))
                }
            }
            item {
                ArcCard {
                    Text(tr("HARI INI", "TODAY"), fontSize = 11.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    if (info.planned.isEmpty()) Text(tr("Hari istirahat 😌", "Rest day 😌"), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    info.planned.forEach { t ->
                        val done = info.done.contains(t)
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(typeEmoji(t), fontSize = 24.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(typeLabel(t), fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                            if (done) Text("✅", fontSize = 20.sp)
                            else Button(onClick = { onStart(t) }, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) { Text(tr("Mulai", "Start")) }
                        }
                    }
                }
            }
            item {
                ArcCard {
                    Muted(tr("LANGKAH HARI INI", "STEPS TODAY"), 11)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$steps", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        Text("  / $goal", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (steps / goal.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                        trackColor = MaterialTheme.colorScheme.outline
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(Modifier.weight(1f), tr("Jarak minggu ini", "Distance this week"), fmtKm(km), "km")
                    StatTile(Modifier.weight(1f), tr("Aktif minggu ini", "Active this week"), "$mins", tr("menit", "min"))
                }
            }
        }
    }
}
