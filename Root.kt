package com.michael.arcworkout

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import java.time.LocalDate

@Composable
fun ArcWorkoutApp() {
    var splash by rememberSaveable { mutableStateOf(true) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var mode by remember { mutableStateOf<String?>(null) }
    var selDate by remember { mutableStateOf(LocalDate.now()) }
    val data = rememberPlanData()
    val tracking by Tracker.state.collectAsState()
    val last by Tracker.lastSaved.collectAsState()

    LaunchedEffect(tracking.active) {
        if (tracking.active) { tab = 1; if (mode == null) mode = tracking.type }
    }

    ArcTheme {
        last?.let { SummaryDialog(it) { Tracker.lastSaved.value = null } }
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = splash,
                transitionSpec = { fadeIn(tween(600)) togetherWith fadeOut(tween(500)) },
                label = "splash"
            ) { showSplash ->
                if (showSplash) SplashScreen { splash = false }
                else Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = { ArcBottomBar(tab) { tab = it } }
                ) { pad ->
                    Box(Modifier.padding(pad).fillMaxSize().imePadding()) {
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { dir * it / 5 } + fadeIn(tween(320))) togetherWith
                                    (slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -dir * it / 5 } + fadeOut(tween(200)))
                            }, label = "tabs"
                        ) { t ->
                            when (t) {
                                0 -> HomeScreen(data, onStart = { mode = it; tab = 1 }, onOpenDay = { selDate = it; tab = 2 }, onOpenBody = { Nav.progressSeg = 2; tab = 3 })
                                1 -> TrainScreen(data, mode) { mode = it }
                                2 -> CalendarScreen(data, selDate, { Nav.manualDate = it; mode = "MANUAL"; tab = 1 }) { selDate = it }
                                3 -> ProgressScreen(data)
                                else -> SettingsScreen()
                            }
                        }
                    }
                }
            }
        }
    }
}
