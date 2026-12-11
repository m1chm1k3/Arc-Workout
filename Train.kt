package com.michael.arcworkout

import android.Manifest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import android.content.Context
import android.content.pm.PackageManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

@Composable
fun TrainScreen(data: PlanData, mode: String?, setMode: (String?) -> Unit) {
    BackHandler(mode != null) { setMode(null) }
    AnimatedContent(
        targetState = mode,
        transitionSpec = {
            if (targetState != null)
                (fadeIn(tween(320)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 10 }) togetherWith fadeOut(tween(180))
            else fadeIn(tween(320)) togetherWith (fadeOut(tween(200)) + slideOutVertically(tween(300)) { it / 10 })
        }, label = "train"
    ) { m ->
        val custom = if (m != null && m.startsWith("X")) Prefs.customs().firstOrNull { "X${it.id}" == m } else null
        when {
            m == "RUN" || m == "WALK" -> LiveScreen(m ?: "RUN", { setMode(null) })
            m == "ARM" -> ArmScreen { setMode(null) }
            m == "SKIP" -> SkipScreen { setMode(null) }
            m == "MANUAL" -> ManualLogScreen { setMode(null) }
            custom != null -> CustomScreen(custom) { setMode(null) }
            else -> TrainMenu(data, setMode)
        }
    }
}

@Composable
private fun TrainRow(t: String, info: DayInfo, star: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TypeBadge(t, 52.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(typeLabel(t), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                if (star) { Spacer(Modifier.width(6.dp)); ArcIcon(Ic.STAR, tint = MaterialTheme.colorScheme.primary, size = 16.dp) }
            }
            Muted(typeHint(t))
        }
        if (info.done.contains(t)) ArcIcon(Ic.CHECK, tint = MaterialTheme.colorScheme.primary, stroke = 2.4f)
        else if (info.planned.contains(t)) Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}

/** Long-press lifts the card (3D "select" look) and reveals Favorite / Delete. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CustomItem(
    c: Custom, info: DayInfo, selected: Boolean,
    onTap: () -> Unit, onLongPress: () -> Unit, onFav: () -> Unit, onDelete: () -> Unit
) {
    val t = "X${c.id}"
    val lift by animateFloatAsState(if (selected) 1f else 0f, spring(0.6f, 380f), label = "lift")
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    Column(Modifier.zIndex(if (selected) 1f else 0f)) {
        Box(
            Modifier.fillMaxWidth()
                .graphicsLayer {
                    val sc = 1f + 0.045f * lift
                    scaleX = sc; scaleY = sc
                    translationY = -10.dp.toPx() * lift
                    rotationX = -5f * lift
                    cameraDistance = 14f * density.density
                    shadowElevation = 26.dp.toPx() * lift
                    shape = RoundedCornerShape(24.dp)
                    clip = false
                }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onClick = onTap,
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onLongPress() }
                )
        ) {
            ArcCard { TrainRow(t, info, star = c.fav) }
        }
        AnimatedVisibility(visible = selected, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ArcButton(onClick = onFav, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    ArcIcon(Ic.STAR, tint = Color.White, size = 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(if (c.fav) tr("Lepas favorit", "Unfavorite") else tr("Favorit", "Favorite"), fontWeight = FontWeight.SemiBold)
                }
                ArcButton(onClick = onDelete, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RED)) {
                    ArcIcon(Ic.CLOSE, tint = Color.White, size = 18.dp, stroke = 2.2f)
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Hapus", "Delete"), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TrainMenu(data: PlanData, setMode: (String?) -> Unit) {
    val info = data.info(LocalDate.now())
    var adding by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var selectedId by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf<Custom?>(null) }
    val customs = remember(tick) { Prefs.customs().sortedByDescending { it.fav } }
    if (adding) AddCustomDialog({ adding = false }) { adding = false; tick++ }
    confirmDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(tr("Hapus \"${c.name}\"?", "Delete \"${c.name}\"?"), fontWeight = FontWeight.Bold) },
            text = { Text(tr("Riwayat latihan yang sudah tersimpan tetap ada.", "Sessions you already saved stay in your history.")) },
            confirmButton = {
                TextButton(onClick = { Prefs.deleteCustom(c.id); confirmDelete = null; selectedId = null; tick++ }) { Text(tr("Hapus", "Delete"), color = RED) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(tr("Batal", "Cancel")) } }
        )
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        ScreenTitle(tr("Latihan", "Train"), icon = Ic.BOLT)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ALL_TYPES.forEachIndexed { i, t ->
                Box(Modifier.appear(i)) { ArcCard(onClick = { setMode(t) }) { TrainRow(t, info) } }
            }
            customs.forEach { c ->
                CustomItem(
                    c, info, selected = selectedId == c.id,
                    onTap = { if (selectedId != null) selectedId = null else setMode("X${c.id}") },
                    onLongPress = { selectedId = c.id },
                    onFav = { Prefs.toggleFavCustom(c.id); selectedId = null; tick++ },
                    onDelete = { confirmDelete = c }
                )
            }
            ArcCard(onClick = { setMode("MANUAL") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Ic.CLOCK, 52.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(tr("Catat manual (tanpa HP)", "Manual log (no phone)"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Muted(tr("Isi setelah olahraga. Tetap masuk streak & pencapaian.", "Fill it in afterwards. Still counts for streak & achievements."))
                    }
                }
            }
            ArcCard(onClick = { adding = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Ic.PLUS, 52.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(tr("Tambah jenis olahraga", "Add activity type"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Muted(tr("Nama, fokus (kaki, tangan, ...), durasi. Tahan lama untuk favorit / hapus.", "Name, focus (legs, arms, ...), duration. Long-press to favorite / delete."))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AddCustomDialog(onDismiss: () -> Unit, onSave: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var focus by remember { mutableStateOf("FULL") }
    var minutes by remember { mutableStateOf("30") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Jenis olahraga baru", "New activity type"), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(tr("Nama (mis. Futsal, Renang)", "Name (e.g. Futsal, Swimming)")) }, modifier = Modifier.fillMaxWidth())
                Muted(tr("Fokus", "Focus"), 12)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FOCUS.forEach { f -> FilterChip(selected = focus == f, onClick = { focus = f }, label = { Text(focusLabel(f)) }) }
                }
                OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit) }, singleLine = true, label = { Text(tr("Durasi biasa (menit)", "Usual duration (min)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { Prefs.addCustom(name.trim(), focus, minutes.toIntOrNull() ?: 30); onSave() }) { Text(tr("Simpan", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Batal", "Cancel")) } }
    )
}

@Composable
private fun CustomScreen(c: Custom, onBack: () -> Unit) {
    KeepScreenOn()
    val ctx = LocalContext.current
    val dao = remember { ArcDb.get(ctx).dao() }
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var startMs by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var stopped by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(running) { while (running) { elapsed = (System.currentTimeMillis() - startMs) / 1000; delay(250) } }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle(c.name, onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ArcCard {
                Muted("${focusLabel(c.focus)}  •  ${tr("target", "target")} ${c.minutes} ${tr("menit", "min")}".uppercase(), 11)
                Text(fmtTime(elapsed), fontSize = 60.sp, fontWeight = FontWeight.Bold)
                if (c.minutes > 0) { Spacer(Modifier.height(8.dp)); ArcProgress(elapsed / (c.minutes * 60f)) }
            }
            if (stopped) {
                OutlinedTextField(notes, { notes = it }, modifier = Modifier.fillMaxWidth(), minLines = 2,
                    label = { Text(tr("Catatan (opsional)", "Notes (optional)")) })
                ArcButton(onClick = {
                    val dur = elapsed; val s = startMs; val n = notes.trim()
                    stopped = false; elapsed = 0; notes = ""; saved = true
                    scope.launch(Dispatchers.IO) {
                        val wk = Workout(type = "X${c.id}", startTs = s, durationSec = dur, note = if (n.isBlank()) c.name else "${c.name} | $n")
                        val id = dao.insertWorkout(wk)
                        Tracker.lastSaved.value = wk.copy(id = id)
                        Snapshot.update(ctx.applicationContext)
                    }
                }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) { Text(tr("Simpan", "Save"), fontWeight = FontWeight.Bold) }
            } else ArcButton(
                onClick = { if (!running) { startMs = System.currentTimeMillis(); elapsed = 0; saved = false; running = true } else { running = false; stopped = true } },
                modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(18.dp),
                colors = if (running) ButtonDefaults.buttonColors(containerColor = RED) else ButtonDefaults.buttonColors()
            ) { Text(if (running) tr("SELESAI", "FINISH") else tr("MULAI", "START"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            if (saved) Text(tr("Tersimpan", "Saved"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}

// ---------------- Run / Walk ----------------
@Composable
private fun LiveScreen(initial: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val st by Tracker.state.collectAsState()
    var type by remember { mutableStateOf(initial) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[Manifest.permission.ACCESS_FINE_LOCATION] == true) { TrackingService.start(ctx, type) }
    }
    val hasLoc = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val accent = MaterialTheme.colorScheme.primary
    val shownType = if (st.active) st.type else type
    val dist = Calc.fuseDistance(shownType, st.distanceM, st.steps)

    Column(Modifier.fillMaxSize()) {
        ScreenTitle(typeLabel(shownType), onBack, typeIc(shownType))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!st.active) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("RUN", "WALK").forEach { k -> FilterChip(selected = type == k, onClick = { type = k }, label = { Row(verticalAlignment = Alignment.CenterVertically) { ArcIcon(typeIc(k), size = 18.dp); Spacer(Modifier.width(6.dp)); Text(typeLabel(k)) } }) }
            }
            ArcCard {
                Muted(tr("DURASI", "DURATION"), 11)
                Text(fmtTime(st.elapsedSec), fontSize = 56.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Modifier.weight(1f), tr("Jarak", "Distance"), fmtKm(dist), "km")
                StatTile(Modifier.weight(1f), "Pace", fmtPace(dist, st.elapsedSec), "/km")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Modifier.weight(1f), tr("Langkah", "Steps"), "${Prefs.estSteps(shownType, dist, st.steps)}")
                StatTile(Modifier.weight(1f), tr("Kecepatan", "Speed"), String.format(Locale.US, "%.1f", st.speedMs * 3.6f), "km/h")
            }
            RouteCanvas(st.points, accent, Modifier.fillMaxWidth().height(200.dp))
            if (st.active) GpsStatus(st.accuracyM)
            if (!st.active && Prefs.stepsPer10m(shownType) <= 0f) Muted(tr("Tip: kalibrasi langkah di Pengaturan supaya jumlah langkah akurat.", "Tip: calibrate your steps in Settings for accurate step counts."), 12)
            if (!hasLoc && !st.active) Muted(tr("Izinkan akses lokasi dan nyalakan GPS untuk merekam rute.", "Allow location access and turn GPS on to record the route."), 12)
            ArcButton(
                onClick = {
                    if (st.active) TrackingService.stop(ctx)
                    else if (hasLoc) TrackingService.start(ctx, type)
                    else launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACTIVITY_RECOGNITION, Manifest.permission.POST_NOTIFICATIONS))
                },
                modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(18.dp),
                colors = if (st.active) ButtonDefaults.buttonColors(containerColor = RED) else ButtonDefaults.buttonColors()
            ) { Text(if (st.active) tr("SELESAI", "FINISH") else tr("MULAI", "START"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GpsStatus(acc: Float) {
    val (col, text) = when {
        acc < 0f -> MaterialTheme.colorScheme.onSurfaceVariant to tr("Mencari sinyal GPS...", "Searching for GPS...")
        acc <= 10f -> MaterialTheme.colorScheme.primary to "GPS ±${acc.toInt()} m"
        acc <= 20f -> Color(0xFFE0A100) to "GPS ±${acc.toInt()} m"
        else -> RED to "GPS ±${acc.toInt()} m"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(col))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, color = col, fontWeight = FontWeight.SemiBold)
        if (acc > 15f) Muted("   " + tr("Sinyal lemah (indoor?): jarak tidak dihitung dari GPS", "Weak signal (indoors?): GPS distance is ignored"), 11)
    }
}

@Composable
fun RouteCanvas(pts: List<Pair<Double, Double>>, color: Color, modifier: Modifier) {
    val bg = MaterialTheme.colorScheme.surfaceVariant
    val dot = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.clip(RoundedCornerShape(22.dp)).background(bg)) { drawRoute(pts, color, dot) }
}

private fun DrawScope.drawRoute(pts: List<Pair<Double, Double>>, color: Color, dot: Color) {
    if (pts.size < 2) return
    val k = cos(Math.toRadians(pts.map { it.first }.average()))
    val xs = pts.map { it.second * k }; val ys = pts.map { -it.first }
    val minX = xs.min(); val minY = ys.min()
    val w = max(xs.max() - minX, 1e-9); val h = max(ys.max() - minY, 1e-9)
    val pad = 28f
    val scale = min((size.width - 2 * pad) / w, (size.height - 2 * pad) / h).toFloat()
    val ox = (size.width - (w * scale).toFloat()) / 2f; val oy = (size.height - (h * scale).toFloat()) / 2f
    fun pt(i: Int) = Offset(ox + ((xs[i] - minX) * scale).toFloat(), oy + ((ys[i] - minY) * scale).toFloat())
    val path = Path().apply { moveTo(pt(0).x, pt(0).y); for (i in 1 until pts.size) lineTo(pt(i).x, pt(i).y) }
    drawPath(path, color, style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(dot, 9f, pt(0)); drawCircle(color, 14f, pt(pts.size - 1))
}

// ---------------- Arm day ----------------
private data class SetRow(val exercise: String, val kg: Double, val reps: Int, val sec: Int)

private fun vibrate(c: Context) {
    val v = c.getSystemService(Vibrator::class.java)
    v?.vibrate(VibrationEffect.createOneShot(600, VibrationEffect.DEFAULT_AMPLITUDE))
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
}

@Composable
private fun ArmScreen(onBack: () -> Unit) {
    KeepScreenOn()
    val ctx = LocalContext.current
    val dao = remember { ArcDb.get(ctx).dao() }
    val scope = rememberCoroutineScope()
    val dumbEx = remember {
        mutableStateListOf("Bicep Curl", "Hammer Curl", "Concentration Curl", "Reverse Curl", "Overhead Triceps Extension",
            "Triceps Kickback", "Shoulder Press", "Lateral Raise", "Front Raise", "Wrist Curl")
    }
    val bodyEx = remember {
        mutableStateListOf("Push Up", "Diamond Push Up", "Wide Push Up", "Pike Push Up", "Decline Push Up", "Archer Push Up", "Bench Dip", "Plank Shoulder Tap")
    }
    val weights = remember { Prefs.dumbbellList() }
    var useWeights by remember { mutableStateOf(true) }
    var ex by remember { mutableStateOf(dumbEx[0]) }
    var kg by remember { mutableDoubleStateOf(weights.first()) }
    var reps by remember { mutableStateOf("") }
    var custom by remember { mutableStateOf("") }
    val sets = remember { mutableStateListOf<SetRow>() }
    var sessionStart by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    var setStart by remember { mutableLongStateOf(0L) }
    var setSec by remember { mutableIntStateOf(0) }
    var restEnd by remember { mutableLongStateOf(0L) }
    var rest by remember { mutableIntStateOf(0) }
    var saved by remember { mutableStateOf(false) }
    val list = if (useWeights) dumbEx else bodyEx
    val loadText = { v: Double -> if (v > 0) "${fmtKg(v)} kg" else tr("Tanpa beban", "Bodyweight") }

    LaunchedEffect(running) { while (running) { setSec = ((System.currentTimeMillis() - setStart) / 1000).toInt(); delay(250) } }
    LaunchedEffect(restEnd) {
        while (System.currentTimeMillis() < restEnd) { rest = ((restEnd - System.currentTimeMillis() + 999) / 1000).toInt(); delay(250) }
        rest = 0
        if (restEnd > 0) vibrate(ctx)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Arm day", onBack, Ic.DUMBBELL)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ArcCard {
                Muted(if (rest > 0) tr("ISTIRAHAT", "REST") else tr("TIMER SET", "SET TIMER"), 11)
                Text(fmtTime(if (rest > 0) rest.toLong() else setSec.toLong()), fontSize = 56.sp, fontWeight = FontWeight.Bold,
                    color = if (rest > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                Muted("$ex  •  ${loadText(if (useWeights) kg else 0.0)}  •  ${tr("set ke", "set")} ${sets.size + 1}")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = useWeights, onClick = { if (!useWeights) { useWeights = true; ex = dumbEx[0]; kg = weights.first() } },
                    label = { Text("Dumbbell") })
                FilterChip(selected = !useWeights, onClick = { if (useWeights) { useWeights = false; ex = bodyEx[0] } },
                    label = { Text(tr("Tanpa dumbbell", "No dumbbell")) })
            }
            Muted(tr("Latihan", "Exercise"), 12)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list.toList()) { e -> FilterChip(selected = ex == e, onClick = { ex = e }, label = { Text(e) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(custom, { custom = it }, singleLine = true, label = { Text(tr("Latihan lain", "Other exercise")) }, modifier = Modifier.weight(1f))
                ArcButton(onClick = { if (custom.isNotBlank()) { list.add(custom.trim()); ex = custom.trim(); custom = "" } }, shape = RoundedCornerShape(12.dp)) { Text("+") }
            }
            if (useWeights) {
                Muted(tr("Beban dumbbell (kg)", "Dumbbell weight (kg)"), 12)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(weights) { w -> FilterChip(selected = kg == w, onClick = { kg = w }, label = { Text(fmtKg(w)) }) }
                }
            }
            OutlinedTextField(reps, { reps = it.filter(Char::isDigit) }, singleLine = true,
                label = { Text(if (useWeights) tr("Reps (opsional)", "Reps (optional)") else tr("Jumlah reps", "Reps")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            ArcButton(
                onClick = {
                    val now = System.currentTimeMillis()
                    if (!running) {
                        if (sessionStart == 0L) sessionStart = now
                        saved = false; setStart = now; setSec = 0; running = true; restEnd = 0L
                    } else {
                        sets.add(SetRow(ex, if (useWeights) kg else 0.0, reps.toIntOrNull() ?: 0, setSec))
                        running = false; reps = ""
                        restEnd = System.currentTimeMillis() + Prefs.restSec * 1000L
                    }
                },
                modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(18.dp),
                colors = if (running) ButtonDefaults.buttonColors(containerColor = RED) else ButtonDefaults.buttonColors()
            ) { Text(if (running) tr("SELESAI SET", "FINISH SET") else tr("MULAI SET", "START SET"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            if (rest > 0) TextButton(onClick = { restEnd = 0L }) { Text(tr("Lewati istirahat", "Skip rest")) }

            sets.reversed().forEachIndexed { i, s ->
                ArcCard {
                    Text("Set ${sets.size - i}  •  ${s.exercise}", fontWeight = FontWeight.SemiBold)
                    Muted("${loadText(s.kg)}  •  ${fmtTime(s.sec.toLong())}" + if (s.reps > 0) "  •  ${s.reps} reps" else "")
                }
            }
            if (saved) Text(tr("Sesi tersimpan", "Session saved"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            if (sets.isNotEmpty() && !running) ArcButton(
                onClick = {
                    val snap = sets.toList(); val start = sessionStart
                    val dur = (System.currentTimeMillis() - start) / 1000
                    sets.clear(); sessionStart = 0L; restEnd = 0L; saved = true
                    scope.launch(Dispatchers.IO) {
                        val wk = Workout(type = "ARM", startTs = start, durationSec = dur, count = snap.size)
                        val id = dao.insertWorkout(wk)
                        dao.insertSets(snap.map { ArmSet(workoutId = id, exercise = it.exercise, weightKg = it.kg, reps = it.reps, durationSec = it.sec) })
                        Tracker.lastSaved.value = wk.copy(id = id)
                        Snapshot.update(ctx.applicationContext)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)
            ) { Text(tr("Simpan sesi", "Save session"), fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ---------------- Skipping ----------------
@Composable
private fun SkipScreen(onBack: () -> Unit) {
    KeepScreenOn()
    val ctx = LocalContext.current
    val dao = remember { ArcDb.get(ctx).dao() }
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var startMs by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var stopped by remember { mutableStateOf(false) }
    var jumps by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(running) { while (running) { elapsed = (System.currentTimeMillis() - startMs) / 1000; delay(250) } }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Skipping", onBack, Ic.ROPE)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ArcCard {
                Muted(tr("DURASI", "DURATION"), 11)
                Text(fmtTime(elapsed), fontSize = 64.sp, fontWeight = FontWeight.Bold)
            }
            if (stopped) {
                OutlinedTextField(jumps, { jumps = it.filter(Char::isDigit) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr("Jumlah lompatan", "Jump count")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                ArcButton(onClick = {
                    val dur = elapsed; val s = startMs; val n = jumps.toIntOrNull() ?: 0
                    stopped = false; elapsed = 0; jumps = ""; saved = true
                    scope.launch(Dispatchers.IO) {
                        val wk = Workout(type = "SKIP", startTs = s, durationSec = dur, count = n)
                        val id = dao.insertWorkout(wk)
                        Tracker.lastSaved.value = wk.copy(id = id)
                        Snapshot.update(ctx.applicationContext)
                    }
                }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) { Text(tr("Simpan", "Save"), fontWeight = FontWeight.Bold) }
            } else ArcButton(
                onClick = {
                    if (!running) { startMs = System.currentTimeMillis(); elapsed = 0; saved = false; running = true }
                    else { running = false; stopped = true }
                },
                modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(18.dp),
                colors = if (running) ButtonDefaults.buttonColors(containerColor = RED) else ButtonDefaults.buttonColors()
            ) { Text(if (running) tr("SELESAI", "FINISH") else tr("MULAI", "START"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            if (saved) Text(tr("Tersimpan", "Saved"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}
