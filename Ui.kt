package com.michael.arcworkout

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import java.util.Locale

val ORANGE = Color(0xFFFF6A13)
val RED = Color(0xFFE5484D)

@Composable
fun ArcTheme(content: @Composable () -> Unit) {
    val dark = Prefs.dark
    val scheme = if (dark) darkColorScheme(
        primary = ORANGE, onPrimary = Color.White, secondary = ORANGE,
        background = Color(0xFF0A0A0B), onBackground = Color(0xFFF5F5F7),
        surface = Color(0xFF141416), onSurface = Color(0xFFF5F5F7),
        surfaceVariant = Color(0xFF1C1C1F), onSurfaceVariant = Color(0xFF9A9AA3),
        outline = Color(0xFF2B2B30), secondaryContainer = ORANGE.copy(alpha = .2f), onSecondaryContainer = ORANGE
    ) else lightColorScheme(
        primary = ORANGE, onPrimary = Color.White, secondary = ORANGE,
        background = Color(0xFFFAFAFA), onBackground = Color(0xFF111114),
        surface = Color.White, onSurface = Color(0xFF111114),
        surfaceVariant = Color.White, onSurfaceVariant = Color(0xFF62626B),
        outline = Color(0xFFE4E4E9), secondaryContainer = ORANGE.copy(alpha = .14f), onSecondaryContainer = ORANGE
    )
    val view = LocalView.current
    SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        val c = WindowCompat.getInsetsController(w, view)
        c.isAppearanceLightStatusBars = !dark
        c.isAppearanceLightNavigationBars = !dark
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun ArcCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    val m = modifier.fillMaxWidth()
    if (onClick != null) Card(onClick = onClick, modifier = m, shape = shape, colors = colors, border = border) {
        Column(Modifier.padding(16.dp), content = content)
    } else Card(modifier = m, shape = shape, colors = colors, border = border) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun StatTile(modifier: Modifier, label: String, value: String, unit: String = "") {
    ArcCard(modifier) {
        Text(label.uppercase(), fontSize = 11.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            if (unit.isNotEmpty()) Text(" $unit", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
fun ScreenTitle(text: String, onBack: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) } else Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Muted(text: String, size: Int = 13, modifier: Modifier = Modifier) =
    Text(text, fontSize = size.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

fun fmtTime(s: Long): String {
    val h = s / 3600; val m = (s % 3600) / 60; val ss = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, ss) else String.format(Locale.US, "%02d:%02d", m, ss)
}
fun fmtKm(m: Double): String = String.format(Locale.US, "%.2f", m / 1000.0)
fun fmtPaceSec(secPerKm: Long): String = String.format(Locale.US, "%d:%02d", secPerKm / 60, secPerKm % 60)
fun fmtPace(distM: Double, sec: Long): String = if (distM < 50) "--:--" else fmtPaceSec((sec / (distM / 1000.0)).toLong())
fun fmtKg(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
