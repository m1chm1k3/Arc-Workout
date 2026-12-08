package com.michael.arcworkout

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Walk or run exactly 10 m, count the steps, and every GPS distance is converted to steps from then on. */
@Composable
fun CalibrationCard() {
    val ctx = LocalContext.current
    var type by remember { mutableStateOf("WALK") }
    var running by remember { mutableStateOf(false) }
    var steps by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    val saved = remember(type, tick) { Prefs.stepsPer10m(type) }

    DisposableEffect(running) {
        if (!running) return@DisposableEffect onDispose { }
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val detector = sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        val counter = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        var base = -1f
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (e.sensor.type == Sensor.TYPE_STEP_DETECTOR) steps++
                else { if (base < 0f) base = e.values[0] - 1f; steps = (e.values[0] - base).toInt() }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        val s = detector ?: counter
        if (s != null) sm.registerListener(l, s, SensorManager.SENSOR_DELAY_FASTEST)
        onDispose { sm.unregisterListener(l) }
    }

    ArcCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArcIcon(Ic.TARGET, tint = MaterialTheme.colorScheme.primary, size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(tr("Kalibrasi langkah", "Step calibration"), fontWeight = FontWeight.Bold)
        }
        Muted(tr("Ukur 10 meter: tekan Mulai, jalan/lari tepat 10 m, tekan Selesai. Setelah itu jarak GPS otomatis diubah jadi jumlah langkah.",
            "Measure 10 m: press Start, walk/run exactly 10 m, press Finish. After that GPS distance is converted to steps automatically."), 12)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("WALK", "RUN").forEach { k ->
                FilterChip(type == k, { if (!running) { type = k; done = false; steps = 0 } }, label = { Text(typeLabel(k)) })
            }
        }
        Muted(if (saved > 0f) "${tr("Tersimpan", "Saved")}: ${fmtKg(saved.toDouble())} ${tr("langkah / 10 m", "steps / 10 m")}" else tr("Belum dikalibrasi", "Not calibrated yet"), 13, Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(8.dp))
        Text("$steps", fontSize = 44.sp, fontWeight = FontWeight.Bold)
        Muted(tr("langkah terhitung", "steps counted"), 12)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ArcButton(onClick = {
                if (!running) { steps = 0; done = false; running = true } else { running = false; done = steps > 0 }
            }, shape = RoundedCornerShape(14.dp)) { Text(if (running) tr("Selesai", "Finish") else tr("Mulai", "Start"), fontWeight = FontWeight.SemiBold) }
            if (done && !running) ArcButton(onClick = {
                Prefs.setStepsPer10m(type, steps.toFloat()); done = false; tick++
            }, shape = RoundedCornerShape(14.dp)) { Text(tr("Simpan $steps langkah", "Save $steps steps"), fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(manual, { manual = it.filter { c -> c.isDigit() || c == '.' }
            manual.toFloatOrNull()?.let { v -> if (v in 3f..60f) { Prefs.setStepsPer10m(type, v); tick++ } } },
            label = { Text(tr("Atau ketik langkah per 10 m", "Or type steps per 10 m")) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
    }
}
