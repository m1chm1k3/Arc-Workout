package com.michael.arcworkout

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val DUMB_EX = listOf("Bicep Curl", "Hammer Curl", "Concentration Curl", "Reverse Curl", "Overhead Triceps Extension",
    "Triceps Kickback", "Shoulder Press", "Lateral Raise", "Front Raise", "Wrist Curl")
private val BODY_EX = listOf("Push Up", "Diamond Push Up", "Wide Push Up", "Pike Push Up", "Decline Push Up", "Archer Push Up", "Bench Dip", "Plank Shoulder Tap")

private data class MSet(val exercise: String, val kg: Double, val reps: Int, val sec: Int)

fun isManual(w: Workout): Boolean = w.note.startsWith("M:")
fun cleanNote(w: Workout): String = w.note.removePrefix("M:")

/** Log a workout afterwards (no phone during training). Counts for streak, quests, achievements and widgets. Only the GPS route is missing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualLogScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val dao = remember { ArcDb.get(ctx).dao() }
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    var type by remember { mutableStateOf("ARM") }
    var date by remember { mutableStateOf(Nav.manualDate?.takeIf { !it.isAfter(today) } ?: today) }
    var start by remember { mutableStateOf<LocalTime?>(null) }
    var minutes by remember { mutableStateOf("") }
    var km by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var jumps by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val sets = remember { mutableStateListOf<MSet>() }
    var useWeights by remember { mutableStateOf(true) }
    var ex by remember { mutableStateOf(DUMB_EX[0]) }
    val weights = remember { Prefs.dumbbellList() }
    var kg by remember { mutableDoubleStateOf(weights.first()) }
    var reps by remember { mutableStateOf("") }
    var setSec by remember { mutableStateOf("") }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { Nav.manualDate = null }

    if (showDate) {
        val ds = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    ds.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        date = if (d.isAfter(today)) today else d
                    }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text(tr("Batal", "Cancel")) } }
        ) { DatePicker(state = ds) }
    }
    if (showTime) {
        val base = start ?: LocalTime.of(17, 0)
        val ts = rememberTimePickerState(base.hour, base.minute, true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = { TextButton(onClick = { start = LocalTime.of(ts.hour, ts.minute); showTime = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text(tr("Batal", "Cancel")) } },
            text = { TimePicker(state = ts) }
        )
    }

    val isMove = type == "RUN" || type == "WALK"
    val dur = minutes.toLongOrNull() ?: 0L
    val canSave = dur > 0 && (type != "ARM" || sets.isNotEmpty())
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Number)
    val decKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    Column(Modifier.fillMaxSize()) {
        ScreenTitle(tr("Catat manual", "Manual log"), onBack, Ic.PLUS)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ArcCard {
                Muted(tr("Olahraga tanpa HP? Isi setelah selesai. Tetap masuk streak, quest, widget, dan pencapaian. Hanya rute GPS yang tidak ada.",
                    "Trained without your phone? Log it afterwards. It still counts for streak, quests, widgets and achievements. Only the GPS route is missing."), 13)
            }
            Muted(tr("Jenis", "Type"), 12)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                allTypes().forEach { t -> FilterChip(selected = type == t, onClick = { type = t; saved = false }, label = { Text(typeLabel(t)) }) }
            }
            Muted(tr("Kapan", "When"), 12)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = date == today, onClick = { date = today }, label = { Text(tr("Hari ini", "Today")) })
                FilterChip(selected = date == today.minusDays(1), onClick = { date = today.minusDays(1) }, label = { Text(tr("Kemarin", "Yesterday")) })
                OutlinedButton(onClick = { showDate = true }, shape = RoundedCornerShape(12.dp)) {
                    Text(date.format(DateTimeFormatter.ofPattern("d MMM yyyy", appLocale())))
                }
                OutlinedButton(onClick = { showTime = true }, shape = RoundedCornerShape(12.dp)) {
                    Text(tr("Mulai", "Start") + ": " + (start?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: if (date == today) tr("otomatis", "auto") else "17:00"))
                }
            }
            OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit) }, singleLine = true, keyboardOptions = numKb, modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("Durasi total (menit)", "Total duration (min)")) })

            if (isMove) {
                OutlinedTextField(km, { km = it.filter { c -> c.isDigit() || c == '.' } }, singleLine = true, keyboardOptions = decKb, modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr("Jarak (km), opsional", "Distance (km), optional")) })
                OutlinedTextField(steps, { steps = it.filter(Char::isDigit) }, singleLine = true, keyboardOptions = numKb, modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr("Langkah, opsional (kosong = dihitung dari kalibrasi)", "Steps, optional (empty = from calibration)")) })
            }
            if (type == "SKIP") OutlinedTextField(jumps, { jumps = it.filter(Char::isDigit) }, singleLine = true, keyboardOptions = numKb, modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("Jumlah lompatan", "Jump count")) })
            if (type.startsWith("X")) OutlinedTextField(notes, { notes = it }, modifier = Modifier.fillMaxWidth(), minLines = 2,
                label = { Text(tr("Catatan (opsional)", "Notes (optional)")) })

            if (type == "ARM") {
                ArcCard {
                    Text(tr("Set yang dilakukan", "Sets done"), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = useWeights, onClick = { useWeights = true; ex = DUMB_EX[0]; kg = weights.first() }, label = { Text("Dumbbell") })
                        FilterChip(selected = !useWeights, onClick = { useWeights = false; ex = BODY_EX[0] }, label = { Text(tr("Tanpa dumbbell", "No dumbbell")) })
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (if (useWeights) DUMB_EX else BODY_EX).forEach { e -> FilterChip(selected = ex == e, onClick = { ex = e }, label = { Text(e) }) }
                    }
                    if (useWeights) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            weights.forEach { w -> FilterChip(selected = kg == w, onClick = { kg = w }, label = { Text("${fmtKg(w)} kg") }) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(reps, { reps = it.filter(Char::isDigit) }, singleLine = true, keyboardOptions = numKb, modifier = Modifier.weight(1f), label = { Text("Reps") })
                        OutlinedTextField(setSec, { setSec = it.filter(Char::isDigit) }, singleLine = true, keyboardOptions = numKb, modifier = Modifier.weight(1f), label = { Text(tr("Detik/set", "Sec/set")) })
                    }
                    Spacer(Modifier.height(8.dp))
                    ArcButton(onClick = {
                        sets.add(MSet(ex, if (useWeights) kg else 0.0, reps.toIntOrNull() ?: 0, setSec.toIntOrNull() ?: 0))
                        reps = ""; setSec = ""
                    }, shape = RoundedCornerShape(14.dp)) { Text(tr("+ Tambah set", "+ Add set"), fontWeight = FontWeight.SemiBold) }
                    sets.forEachIndexed { i, s ->
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${i + 1}. ${s.exercise}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Muted("${if (s.kg > 0) fmtKg(s.kg) + " kg" else tr("tanpa beban", "bodyweight")}  •  ${s.reps} reps" + if (s.sec > 0) "  •  ${s.sec}s" else "", 12)
                            }
                            TextButton(onClick = { sets.removeAt(i) }) { Text(tr("Hapus", "Delete"), color = RED) }
                        }
                    }
                }
            }

            if (saved) Text(tr("Tersimpan. Streak dan pencapaian sudah diperbarui.", "Saved. Streak and achievements are updated."), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            ArcButton(
                enabled = canSave,
                onClick = {
                    val st = start ?: if (date == today) null else LocalTime.of(17, 0)
                    val startDt = if (st != null) date.atTime(st) else LocalDateTime.now().minusSeconds(dur * 60)
                    val startTs = startDt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val dist = (km.toDoubleOrNull() ?: 0.0) * 1000.0
                    val w = Workout(
                        type = type, startTs = startTs, durationSec = dur * 60,
                        distanceM = if (isMove) dist else 0.0,
                        steps = if (isMove) (steps.toIntOrNull() ?: Prefs.estSteps(type, dist, 0)) else 0,
                        count = when { type == "ARM" -> sets.size; type == "SKIP" -> jumps.toIntOrNull() ?: 0; else -> 0 },
                        note = if (type.startsWith("X")) "M:" + typeLabel(type) + (if (notes.isNotBlank()) " | " + notes.trim() else "") else "M:"
                    )
                    val snap = sets.toList()
                    minutes = ""; km = ""; steps = ""; jumps = ""; notes = ""; sets.clear(); start = null; saved = true
                    scope.launch(Dispatchers.IO) {
                        val id = dao.insertWorkout(w)
                        if (type == "ARM") dao.insertSets(snap.map { ArmSet(workoutId = id, exercise = it.exercise, weightKg = it.kg, reps = it.reps, durationSec = it.sec) })
                        Tracker.lastSaved.value = w.copy(id = id)
                        Snapshot.update(ctx.applicationContext)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp)
            ) { Text(tr("Simpan", "Save"), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(16.dp))
        }
    }
}
