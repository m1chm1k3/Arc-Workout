package com.michael.arcworkout

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import java.time.LocalDate

@Composable
fun ArcWorkoutApp() {
    var tab by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf<String?>(null) }
    var selDate by remember { mutableStateOf(LocalDate.now()) }
    val data = rememberPlanData()
    val tracking by Tracker.state.collectAsState()

    LaunchedEffect(tracking.active) {
        if (tracking.active) { tab = 1; if (mode == null) mode = tracking.type }
    }

    ArcTheme {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    val items = listOf("🏠" to tr("Home", "Home"), "⚡" to tr("Latihan", "Train"), "📅" to tr("Kalender", "Calendar"),
                        "📊" to tr("Riwayat", "History"), "⚙️" to tr("Atur", "Settings"))
                    items.forEachIndexed { i, (icon, label) ->
                        NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text(icon) }, label = { Text(label, maxLines = 1) })
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize().imePadding()) {
                when (tab) {
                    0 -> HomeScreen(data, onStart = { mode = it; tab = 1 }, onOpenDay = { selDate = it; tab = 2 })
                    1 -> TrainScreen(data, mode) { mode = it }
                    2 -> CalendarScreen(data, selDate) { selDate = it }
                    3 -> HistoryScreen(data)
                    else -> SettingsScreen()
                }
            }
        }
    }
}
