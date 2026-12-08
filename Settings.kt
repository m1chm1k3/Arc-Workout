package com.michael.arcworkout

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var remOn by remember { mutableStateOf(Prefs.reminderOn) }
    var h by remember { mutableIntStateOf(Prefs.reminderHour) }
    var m by remember { mutableIntStateOf(Prefs.reminderMin) }
    var showTime by remember { mutableStateOf(false) }
    var weight by remember { mutableStateOf(fmtKg(Prefs.weightKg.toDouble())) }
    var rest by remember { mutableStateOf(Prefs.restSec.toString()) }
    var bells by remember { mutableStateOf(Prefs.dumbbells) }
    var pw by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    val plan = remember { mutableStateMapOf<Int, List<String>>().apply { DayOfWeek.entries.forEach { put(it.value, Prefs.weekly(it)) } } }

    val exp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) scope.launch {
            status = Backup.export(ctx, uri, pw).fold({ tr("Backup tersimpan", "Backup saved") }, { tr("Gagal: ", "Failed: ") + (it.message ?: "") })
        }
    }
    val imp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            status = Backup.import(ctx, uri, pw).fold({
                Reminder.schedule(ctx); Snapshot.launch(ctx); tr("Data dipulihkan", "Data restored")
            }, { tr("Gagal (cek kata sandi/file): ", "Failed (check password/file): ") + (it.message ?: "") })
        }
    }

    if (showTime) {
        val st = rememberTimePickerState(h, m, true)
        AlertDialog(onDismissRequest = { showTime = false },
            confirmButton = { TextButton(onClick = {
                h = st.hour; m = st.minute; Prefs.reminderHour = h; Prefs.reminderMin = m; Reminder.schedule(ctx); showTime = false
            }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text(tr("Batal", "Cancel")) } },
            text = { TimePicker(state = st) })
    }

    Column {
        ScreenTitle(tr("Pengaturan", "Settings"), icon = Ic.SLIDERS)
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { AlarmsCard() }
            item { ProfileCard() }
            item {
                ArcCard {
                    Text(tr("Tampilan & bahasa", "Look & language"), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(Prefs.lang == "id", { Prefs.changeLang("id") }, label = { Text("Indonesia") })
                        FilterChip(Prefs.lang == "en", { Prefs.changeLang("en") }, label = { Text("English") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(Prefs.dark, { Prefs.changeDark(true) }, label = { Text(tr("Hitam", "Black")) })
                        FilterChip(!Prefs.dark, { Prefs.changeDark(false) }, label = { Text(tr("Putih", "White")) })
                    }
                }
            }
            item {
                ArcCard {
                    Text(tr("Pengingat harian", "Daily reminder"), fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Muted(tr("Notifikasi dari app ini, bukan Google Calendar", "Notification from this app, not Google Calendar"), 12, Modifier.weight(1f))
                        Switch(remOn, { remOn = it; Prefs.reminderOn = it; Reminder.schedule(ctx) })
                    }
                    OutlinedButton(onClick = { showTime = true }, shape = RoundedCornerShape(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { ArcIcon(Ic.BELL, size = 18.dp); Spacer(Modifier.width(8.dp)); Text(String.format("%02d:%02d", h, m)) }
                    }
                }
            }
            item {
                ArcCard {
                    Text(tr("Program mingguan", "Weekly program"), fontWeight = FontWeight.Bold)
                    Muted(tr("Default: Sabtu lari, hari lain arm day + skipping.", "Default: Saturday run, other days arm day + skipping."), 12)
                    Spacer(Modifier.height(6.dp))
                    DayOfWeek.entries.forEach { d ->
                        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                            Text(d.getDisplayName(TextStyle.SHORT, appLocale()), modifier = Modifier.width(44.dp))
                            allTypes().forEach { t ->
                                val cur = plan[d.value] ?: emptyList()
                                FilterChip(cur.contains(t), {
                                    val new = allTypes().filter { x -> if (x == t) !cur.contains(t) else cur.contains(x) }
                                    plan[d.value] = new; Prefs.setWeekly(d, new)
                                }, label = { TypeMark(t, 20.dp) }, modifier = Modifier.padding(end = 4.dp))
                            }
                        }
                    }
                }
            }
            item {
                ArcCard {
                    Text(tr("Latihan", "Training"), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(weight, { weight = it.filter { c -> c.isDigit() || c == '.' }; weight.toFloatOrNull()?.let { v -> if (v in 20f..250f) Prefs.weightKg = v } },
                        label = { Text(tr("Berat badan (kg), untuk estimasi kalori", "Body weight (kg), for calorie estimates")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(rest, { rest = it.filter(Char::isDigit); rest.toIntOrNull()?.let { v -> if (v > 0) Prefs.restSec = v } },
                        label = { Text(tr("Timer istirahat (detik)", "Rest timer (seconds)")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(bells, { bells = it; Prefs.dumbbells = it },
                        label = { Text(tr("Beban dumbbell kg (pisah koma)", "Dumbbell kg (comma separated)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
            item { CalibrationCard() }
            item {
                ArcCard {
                    Row(verticalAlignment = Alignment.CenterVertically) { ArcIcon(Ic.DOWNLOAD, tint = MaterialTheme.colorScheme.primary, size = 20.dp); Spacer(Modifier.width(8.dp)); Text("Backup", fontWeight = FontWeight.Bold) }
                    Muted(tr("Data tersimpan di HP. Untuk pindah HP: simpan file backup (pilih Google Drive di jendela penyimpanan), lalu pulihkan di HP baru dengan kata sandi yang sama.",
                        "Data is stored on this phone. To switch phones: save the backup file (pick Google Drive in the save dialog), then restore it on the new phone with the same password."), 12)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(pw, { pw = it }, label = { Text(tr("Kata sandi", "Password")) }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArcButton(onClick = { if (pw.length >= 4) exp.launch("arc-workout.arcbak") else status = tr("Kata sandi minimal 4 karakter", "Password needs 4+ characters") },
                            shape = RoundedCornerShape(12.dp)) { Text(tr("Simpan", "Save")) }
                        OutlinedButton(onClick = { if (pw.length >= 4) imp.launch(arrayOf("*/*")) else status = tr("Isi kata sandi dulu", "Enter the password first") },
                            shape = RoundedCornerShape(12.dp)) { Text(tr("Pulihkan", "Restore")) }
                    }
                    if (status.isNotEmpty()) Text(status, modifier = Modifier.padding(top = 8.dp), fontSize = 13.sp)
                }
            }
            item {
                ArcCard {
                    Text("Xiaomi / Redmi", fontWeight = FontWeight.Bold)
                    Muted(tr("Agar pengingat dan tracking tidak dimatikan sistem: aktifkan Autostart, set Penghemat baterai ke \"Tanpa pembatasan\", dan kunci app di Recent apps.",
                        "So reminders and tracking are not killed: enable Autostart, set Battery saver to \"No restrictions\", and lock the app in Recent apps."), 12)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            try {
                                ctx.startActivity(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Exception) {
                                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }, shape = RoundedCornerShape(12.dp)) { Text("Autostart") }
                        OutlinedButton(onClick = {
                            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }, shape = RoundedCornerShape(12.dp)) { Text(tr("Info app", "App info")) }
                    }
                }
            }
        }
    }
}
