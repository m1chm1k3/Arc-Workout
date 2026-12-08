package com.michael.arcworkout

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onDone: () -> Unit) {
    val draw = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        draw.animateTo(1f, tween(1250, easing = FastOutSlowInEasing))
        title.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        delay(650)
        onDone()
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            WolfLogo(Modifier.size(150.dp), progress = draw.value)
            Spacer(Modifier.height(26.dp))
            // "Arc Fit" where the "i" is a lightning bolt icon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = title.value; translationY = (1f - title.value) * 24f }
            ) {
                Text("ARC ", fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("F", fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = ORANGE)
                ArcIcon(Ic.BOLT, tint = ORANGE, size = 34.dp, stroke = 2.6f)
                Text("t", fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = ORANGE)
            }
        }
    }
}
