package com.michael.arcworkout

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import java.time.Month
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

@Composable
fun CalendarScreen(data: PlanData, selected: LocalDate, onManual: (LocalDate) -> Unit, onSelect: (LocalDate) -> Unit) {
    val ctx = LocalContext.current
    val dao = remember { ArcDb.get(ctx).dao() }
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    var ym by remember { mutableStateOf(YearMonth.from(selected)) }
    LaunchedEffect(selected) { ym = YearMonth.from(selected) }
    val minYm = YearMonth.of(2000, 1)
    val maxYm = YearMonth.of(2100, 12)
    var picker by remember { mutableStateOf(false) }
    if (picker) MonthPicker(ym, { ym = it; picker = false }, { picker = false }, { ym = YearMonth.from(today); onSelect(today); picker = false })
    val info = data.info(selected, today)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary

    Column {
        ScreenTitle(tr("Kalender", "Calendar"), icon = Ic.CALENDAR)
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                ArcCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (ym > minYm) ym = ym.minusMonths(1) }, enabled = ym > minYm) { ArcIcon(Ic.BACK) }
                        Text(ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", appLocale())).replaceFirstChar { it.uppercase() },
                            fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f).clickable { picker = true }, textAlign = TextAlign.Center)
                        IconButton(onClick = { if (ym < maxYm) ym = ym.plusMonths(1) }, enabled = ym < maxYm) {
                            ArcIcon(Ic.BACK, modifier = Modifier.graphicsLayer { rotationZ = 180f })
                        }
                    }
                    Row {
                        DayOfWeek.entries.forEach { d ->
                            Text(d.getDisplayName(TextStyle.SHORT, appLocale()).take(2), fontSize = 11.sp, color = muted,
                                modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        }
                    }
                    AnimatedContent(
                        targetState = ym,
                        transitionSpec = {
                            val d = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(tween(280)) { d * it / 3 } + fadeIn(tween(280))) togetherWith
                                (slideOutHorizontally(tween(280)) { -d * it / 3 } + fadeOut(tween(160)))
                        }, label = "month"
                    ) { m -> MonthGrid(m, data, today, selected, onSelect) }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Legend(primary, tr("selesai", "done"), true)
                        Legend(RED, tr("terlewat", "missed"), true)
                        Legend(muted.copy(alpha = .5f), tr("beralasan", "excused"), true)
                        Legend(primary, tr("rencana", "planned"), false)
                    }
                }
            }
            item {
                ArcCard {
                    Text(selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", appLocale())), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(statusText(info.status), color = statusColor(info.status), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Label(tr("Rencana (ketuk untuk ubah)", "Plan (tap to change)"))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState())) {
                        allTypes().forEach { t ->
                            FilterChip(selected = info.planned.contains(t), onClick = {
                                val new = allTypes().filter { x -> if (x == t) !info.planned.contains(t) else info.planned.contains(x) }
                                scope.launch(Dispatchers.IO) {
                                    if (new == Prefs.weekly(selected.dayOfWeek)) dao.delOverride(selected.toString())
                                    else dao.upsertOverride(DayOverride(selected.toString(), new.joinToString(",")))
                                    Snapshot.update(ctx.applicationContext)
                                }
                            }, label = { TypeMark(t, 20.dp) })
                        }
                    }
                    if (info.planned.isNotEmpty()) Muted(planText(info.planned), 13, Modifier.padding(top = 6.dp))
                    if (info.done.isNotEmpty()) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArcIcon(Ic.CHECK, tint = primary, size = 18.dp, stroke = 2.4f)
                        Spacer(Modifier.width(6.dp))
                        Text(planText(info.done.toList()), fontSize = 14.sp)
                    }
                    if (info.planned.isNotEmpty() && !selected.isBefore(today)) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArcIcon(Ic.BELL, tint = muted, size = 16.dp)
                        Spacer(Modifier.width(6.dp))
                        Muted("${String.format("%02d:%02d", Prefs.reminderHour, Prefs.reminderMin)}  ${Reminder.message(info.planned)}", 13)
                    }
                    Spacer(Modifier.height(14.dp))
                    var note by remember(selected, info.note) { mutableStateOf(info.note ?: "") }
                    val needs = info.status == DayStatus.MISSED
                    OutlinedTextField(note, { note = it }, modifier = Modifier.fillMaxWidth(), minLines = 2, shape = RoundedCornerShape(16.dp),
                        label = { Text(if (needs) tr("Alasan wajib diisi", "Reason required") else tr("Catatan / alasan", "Note / reason")) }, isError = needs)
                    Spacer(Modifier.height(10.dp))
                    ArcButton(onClick = {
                        scope.launch(Dispatchers.IO) {
                            if (note.isBlank()) dao.delNote(selected.toString()) else dao.upsertNote(DayNote(selected.toString(), note.trim()))
                            Snapshot.update(ctx.applicationContext)
                        }
                    }) { Text(tr("Simpan catatan", "Save note"), fontWeight = FontWeight.SemiBold) }
                    if (!selected.isAfter(today)) {
                        Spacer(Modifier.height(8.dp))
                        androidx.compose.material3.OutlinedButton(onClick = { onManual(selected) }, shape = RoundedCornerShape(14.dp)) {
                            Text(tr("Catat olahraga manual untuk hari ini", "Log a workout manually for this day"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, text: String, filled: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).then(if (filled) Modifier.background(color) else Modifier.border(1.5.dp, color, CircleShape)))
        Spacer(Modifier.width(5.dp))
        Muted(text, 11)
    }
}

@Composable
private fun MonthGrid(ym: YearMonth, data: PlanData, today: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val offset = ym.atDay(1).dayOfWeek.value - 1
    val len = ym.lengthOfMonth()
    Column {
        var r = 0
        while (r * 7 - offset + 1 <= len) {
            Row {
                for (c in 0 until 7) {
                    val n = r * 7 + c - offset + 1
                    if (n in 1..len) {
                        val date = ym.atDay(n)
                        DayCell(date, data.info(date, today), date == selected, date == today) { onSelect(date) }
                    } else Spacer(Modifier.weight(1f).aspectRatio(1f))
                }
            }
            r++
        }
    }
}

@Composable
private fun RowScope.DayCell(date: LocalDate, info: DayInfo, selected: Boolean, isToday: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val onBg = MaterialTheme.colorScheme.onBackground
    val target = when (info.status) {
        DayStatus.DONE -> primary
        DayStatus.PARTIAL -> primary.copy(alpha = .35f)
        DayStatus.MISSED -> RED.copy(alpha = .30f)
        DayStatus.EXCUSED -> Color.Gray.copy(alpha = .30f)
        else -> Color.Transparent
    }
    val bg by animateColorAsState(target, tween(250), label = "cell")
    var m = Modifier.weight(1f).aspectRatio(1f).padding(3.dp).clip(CircleShape).background(bg)
    if (info.status == DayStatus.UPCOMING || info.status == DayStatus.PENDING) m = m.border(1.dp, primary.copy(alpha = .7f), CircleShape)
    if (selected) m = m.border(2.dp, onBg, CircleShape) else if (isToday) m = m.border(2.dp, primary, CircleShape)
    Box(m.clickable { onClick() }, contentAlignment = Alignment.Center) {
        Text("${date.dayOfMonth}", fontSize = 13.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (info.status == DayStatus.DONE) Color.White else onBg)
    }
}

@Composable
private fun statusColor(s: DayStatus): Color = when (s) {
    DayStatus.DONE, DayStatus.PARTIAL, DayStatus.PENDING, DayStatus.UPCOMING -> MaterialTheme.colorScheme.primary
    DayStatus.MISSED -> RED
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun statusText(s: DayStatus) = when (s) {
    DayStatus.UPCOMING -> tr("Akan datang", "Upcoming")
    DayStatus.REST -> tr("Istirahat", "Rest")
    DayStatus.DONE -> tr("Selesai", "Done")
    DayStatus.PARTIAL -> tr("Sebagian selesai", "Partly done")
    DayStatus.PENDING -> tr("Belum dikerjakan hari ini", "Not done yet today")
    DayStatus.EXCUSED -> tr("Tidak dikerjakan (ada alasan)", "Skipped (with reason)")
    DayStatus.MISSED -> tr("Terlewat, tulis alasannya", "Missed, write the reason")
}

@Composable
private fun MonthPicker(cur: YearMonth, onPick: (YearMonth) -> Unit, onDismiss: () -> Unit, onToday: () -> Unit) {
    var year by remember { mutableStateOf(cur.year) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onToday) { Text(tr("Hari ini", "Today")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Tutup", "Close")) } },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (year > 2000) year-- }) { ArcIcon(Ic.BACK) }
                Text("$year", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                IconButton(onClick = { if (year < 2100) year++ }) { ArcIcon(Ic.BACK, modifier = Modifier.graphicsLayer { rotationZ = 180f }) }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (r in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in 0 until 4) {
                        val m = r * 4 + c + 1
                        FilterChip(selected = year == cur.year && m == cur.monthValue, onClick = { onPick(YearMonth.of(year, m)) },
                            label = { Text(Month.of(m).getDisplayName(TextStyle.SHORT, appLocale()), maxLines = 1) }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    )
}
