package com.michael.arcworkout

import android.location.Location
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
import java.time.format.DateTimeFormatter

/** Seconds per kilometre for every completed km. */
fun splits(pts: List<RoutePoint>): List<Long> {
    if (pts.size < 2) return emptyList()
    val res = ArrayList<Long>()
    var cum = 0.0; var next = 1000.0; var lastTs = pts.first().ts
    val a = FloatArray(1)
    for (i in 1 until pts.size) {
        val p0 = pts[i - 1]; val p1 = pts[i]
        Location.distanceBetween(p0.lat, p0.lon, p1.lat, p1.lon, a)
        val seg = a[0].toDouble(); val prev = cum; cum += seg
        while (seg > 0 && cum >= next) {
            val f = (next - prev) / seg
            val t = p0.ts + ((p1.ts - p0.ts) * f).toLong()
            res.add((t - lastTs) / 1000); lastTs = t; next += 1000
        }
    }
    return res
}

@Composable
fun HistoryContent(data: PlanData) {
    val ctx = LocalContext.current
    val dao = remember { ArcDb.get(ctx).dao() }
    val list = data.workouts
    val moves = list.filter { it.type == "RUN" || it.type == "WALK" }
    val longest = moves.maxByOrNull { it.distanceM }
    val best = moves.filter { it.distanceM >= 1000 }.minByOrNull { it.durationSec / (it.distanceM / 1000.0) }
    val mostSteps = moves.maxByOrNull { it.steps }

    Column {
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Muted(tr("Belum ada aktivitas. Mulai sesi pertamamu!", "No activity yet. Start your first session!"), 14)
            }
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                ArcCard {
                    Row(verticalAlignment = Alignment.CenterVertically) { ArcIcon(Ic.TROPHY, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp)); Text(tr("Rekor pribadi", "Personal records"), fontWeight = FontWeight.Bold, fontSize = 17.sp) }
                    Spacer(Modifier.height(6.dp))
                    Text("${tr("Jarak terjauh", "Longest")}: ${longest?.let { fmtKm(it.distanceM) + " km" } ?: "–"}")
                    Text("${tr("Pace terbaik", "Best pace")}: ${best?.let { fmtPace(it.distanceM, it.durationSec) + " /km" } ?: "–"}")
                    Text("${tr("Langkah terbanyak", "Most steps")}: ${mostSteps?.takeIf { it.steps > 0 }?.steps ?: "–"}")
                    Text("${tr("Total sesi", "Total sessions")}: ${list.size}")
                }
            }
            items(list, key = { it.id }) { WorkoutCard(it, dao) }
        }
    }
}

@Composable
private fun WorkoutCard(w: Workout, dao: ArcDao) {
    var open by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val date = remember(w.startTs, Prefs.lang) {
        dayOf(w.startTs).format(DateTimeFormatter.ofPattern("EEE, d MMM", appLocale())) + " • " +
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).let { f -> f.format(java.util.Date(w.startTs)) + "–" + f.format(java.util.Date(w.startTs + w.durationSec * 1000)) } +
            (if (isManual(w)) " • " + tr("manual", "manual") else "")
    }
    ArcCard(onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypeBadge(w.type, 44.dp); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(workoutLabel(w), fontWeight = FontWeight.Bold)
                Muted(date, 12)
            }
            when (w.type) {
                "RUN", "WALK" -> Text("${fmtKm(w.distanceM)} km", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                "ARM" -> Text("${w.count} set", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                "SKIP" -> Text("${w.count} ${tr("lompatan", "jumps")}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                else -> Text(fmtTime(w.durationSec), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
        val sub = when (w.type) {
            "RUN", "WALK" -> "${fmtTime(w.durationSec)}  •  ${fmtPace(w.distanceM, w.durationSec)} /km  •  ${w.steps} ${tr("langkah", "steps")}"
            else -> "${fmtTime(w.durationSec)}"
        }
        Muted(sub, 12, Modifier.padding(top = 8.dp))
        if (open) {
            Spacer(Modifier.height(10.dp))
            when {
                w.type == "ARM" -> {
                    val sets by produceState(emptyList<ArmSet>(), w.id) { value = dao.sets(w.id) }
                    sets.forEachIndexed { i, s ->
                        Text("${i + 1}. ${s.exercise} — ${if (s.weightKg > 0) fmtKg(s.weightKg) + " kg" else tr("tanpa beban", "bodyweight")} • ${fmtTime(s.durationSec.toLong())}" + if (s.reps > 0) " • ${s.reps} reps" else "",
                            modifier = Modifier.padding(vertical = 2.dp), fontSize = 14.sp)
                    }
                }
                w.type == "SKIP" -> {}
                !(w.type == "RUN" || w.type == "WALK") -> { if (cleanNote(w).contains(" | ")) Muted(cleanNote(w).substringAfter(" | "), 13) }
                else -> {
                    val pts by produceState(emptyList<RoutePoint>(), w.id) { value = dao.points(w.id) }
                    if (pts.size >= 2) {
                        RouteMap(pts, Modifier.fillMaxWidth().height(240.dp))
                        val sp = splits(pts)
                        if (sp.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Split", fontWeight = FontWeight.SemiBold)
                            sp.forEachIndexed { i, s -> Text("Km ${i + 1}  —  ${fmtPaceSec(s)} /km", fontSize = 14.sp, modifier = Modifier.padding(vertical = 1.dp)) }
                        }
                    } else Muted(if (isManual(w)) tr("Dicatat manual (tanpa rute GPS).", "Logged manually (no GPS route).") else tr("Tidak ada data rute.", "No route data."), 12)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArcButton(onClick = { scope.launch { ShareCard.share(ctx, w) } }, shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    ArcIcon(Ic.SHARE, tint = androidx.compose.ui.graphics.Color.White, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Bagikan", "Share"), fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    scope.launch(Dispatchers.IO) { dao.delPoints(w.id); dao.delSets(w.id); dao.delWorkout(w.id) }
                }) { Text(tr("Hapus", "Delete"), color = RED) }
            }
        }
    }
}

@Composable
private fun RouteMap(points: List<RoutePoint>, modifier: Modifier) {
    val ctx = LocalContext.current
    val map = remember {
        MapView(ctx).apply { setTileSource(TileSourceFactory.MAPNIK); setMultiTouchControls(true); controller.setZoom(15.0) }
    }
    DisposableEffect(Unit) { map.onResume(); onDispose { map.onPause(); map.onDetach() } }
    AndroidView(factory = { map }, modifier = modifier.clip(RoundedCornerShape(18.dp)), update = { m ->
        m.overlays.clear()
        val gp = points.map { GeoPoint(it.lat, it.lon) }
        val line = Polyline().apply {
            setPoints(gp)
            outlinePaint.color = 0xFFFF6A13.toInt()
            outlinePaint.strokeWidth = 12f
        }
        m.overlays.add(line)
        val bb = BoundingBox.fromGeoPoints(gp)
        m.post { m.zoomToBoundingBox(bb, false, 60) }
        m.invalidate()
    })
}
