package com.michael.arcworkout

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.format.TextStyle

private fun daysText(days: Int): String = when (days) {
    0 -> tr("Sekali", "Once")
    127 -> tr("Setiap hari", "Every day")
    else -> DayOfWeek.entries.filter { ((days shr (it.value - 1)) and 1) == 1 }.joinToString(" ") { it.getDisplayName(TextStyle.SHORT, appLocale()) }
}

@Composable
fun AlarmsCard() {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(Prefs.alarms()) }
    var editing by remember { mutableStateOf<AlarmItem?>(null) }
    var creating by remember { mutableStateOf(false) }
    fun commit(l: List<AlarmItem>) { Prefs.saveAlarms(l); list = l; Alarms.scheduleAll(ctx) }
    val needFullScreen = Build.VERSION.SDK_INT >= 34 &&
        !(ctx.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() ?: true)

    if (creating || editing != null) AlarmDialog(
        initial = editing,
        onSave = { a ->
            commit(if (list.any { it.id == a.id }) list.map { if (it.id == a.id) a else it } else list + a)
            creating = false; editing = null
        },
        onDelete = editing?.let { e -> { Alarms.cancel(ctx, e.id); commit(list.filter { it.id != e.id }); editing = null } },
        onDismiss = { creating = false; editing = null }
    )

    ArcCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArcIcon(Ic.BELL, tint = MaterialTheme.colorScheme.primary, size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Text("Alarm", fontWeight = FontWeight.Bold)
        }
        Muted(tr("Alarm sungguhan: bunyi keras, menyala di layar kunci, bisa tunda 5 menit. Cocok untuk bangun pagi sebelum lari.",
            "A real alarm: rings loudly, shows over the lock screen, snooze 5 min. Great for waking up before a run."), 12)
        Spacer(Modifier.height(8.dp))
        list.forEach { a ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { editing = a }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(String.format("%02d:%02d", a.hour, a.min), fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        color = if (a.on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    Muted((if (a.label.isBlank()) "" else a.label + "  •  ") + daysText(a.days), 12)
                }
                Switch(a.on, { on -> commit(list.map { if (it.id == a.id) it.copy(on = on) else it }) })
            }
        }
        if (needFullScreen) {
            Muted(tr("Izinkan alarm tampil layar penuh agar muncul di layar kunci.", "Allow full-screen alarms so it shows on the lock screen."), 12, Modifier.padding(top = 6.dp))
            TextButton(onClick = {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(tr("Buka pengaturan", "Open settings")) }
        }
        Spacer(Modifier.height(6.dp))
        ArcButton(onClick = { creating = true }, shape = RoundedCornerShape(14.dp)) {
            ArcIcon(Ic.PLUS, tint = Color.White, size = 18.dp, stroke = 2.2f)
            Spacer(Modifier.width(6.dp))
            Text(tr("Tambah alarm", "Add alarm"), fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmDialog(initial: AlarmItem?, onSave: (AlarmItem) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    val st = rememberTimePickerState(initial?.hour ?: 5, initial?.min ?: 0, true)
    var days by remember { mutableStateOf(initial?.days ?: 0) }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onSave(AlarmItem(initial?.id ?: ((Prefs.alarms().maxOfOrNull { it.id } ?: 0) + 1), st.hour, st.minute, days, true, label.trim()))
            }) { Text(tr("Simpan", "Save")) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(tr("Hapus", "Delete"), color = RED) }
                TextButton(onClick = onDismiss) { Text(tr("Batal", "Cancel")) }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TimePicker(state = st)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DayOfWeek.entries.forEach { d ->
                        val bit = 1 shl (d.value - 1)
                        val on = (days and bit) != 0
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                                .clickable { days = days xor bit },
                            contentAlignment = Alignment.Center
                        ) { Text(d.getDisplayName(TextStyle.SHORT, appLocale()).take(1), fontSize = 13.sp, color = if (on) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Muted(if (days == 0) tr("Tanpa hari dipilih = berbunyi sekali", "No day selected = rings once") else daysText(days), 12)
                OutlinedTextField(label, { label = it }, singleLine = true, label = { Text(tr("Label (mis. Lari pagi)", "Label (e.g. Morning run)")) }, modifier = Modifier.fillMaxWidth())
            }
        }
    )
}

@Composable
fun ProfileCard() {
    var uname by remember { mutableStateOf(Prefs.name) }
    ArcCard {
        Text(tr("Profil", "Profile"), fontWeight = FontWeight.Bold)
        Muted(tr("Nama ini tampil di hasil olahraga yang dibagikan.", "This name appears on shared workout results."), 12)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(uname, { uname = it; if (it.isNotBlank()) Prefs.name = it.trim() }, singleLine = true,
            label = { Text(tr("Nama", "Name")) }, modifier = Modifier.fillMaxWidth())
    }
}
