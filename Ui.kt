package com.michael.arcworkout

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import java.util.Locale

val ORANGE = Color(0xFFFF6A13)
val RED = Color(0xFFE5484D)

@Composable
fun ArcTheme(content: @Composable () -> Unit) {
    val dark = Prefs.dark
    val scheme = if (dark) darkColorScheme(
        primary = ORANGE, onPrimary = Color.White, secondary = ORANGE,
        background = Color(0xFF0A0A0B), onBackground = Color(0xFFF5F5F7),
        surface = Color(0xFF0F0F11), onSurface = Color(0xFFF5F5F7),
        surfaceVariant = Color(0xFF151518), onSurfaceVariant = Color(0xFF8E8E98),
        outline = Color(0xFF26262B), secondaryContainer = ORANGE.copy(alpha = .2f), onSecondaryContainer = ORANGE
    ) else lightColorScheme(
        primary = ORANGE, onPrimary = Color.White, secondary = ORANGE,
        background = Color(0xFFF7F7F8), onBackground = Color(0xFF111114),
        surface = Color.White, onSurface = Color(0xFF111114),
        surfaceVariant = Color.White, onSurfaceVariant = Color(0xFF6A6A73),
        outline = Color(0xFFE8E8EC), secondaryContainer = ORANGE.copy(alpha = .14f), onSecondaryContainer = ORANGE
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
    val shape = RoundedCornerShape(24.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    if (onClick != null) {
        val src = remember { MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        val sc by animateFloatAsState(if (pressed) 0.97f else 1f, spring(0.55f, 500f), label = "press")
        Card(onClick = onClick, modifier = modifier.fillMaxWidth().graphicsLayer { scaleX = sc; scaleY = sc },
            shape = shape, colors = colors, border = border, interactionSource = src) {
            Column(Modifier.padding(18.dp), content = content)
        }
    } else Card(modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, border = border) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun ArcButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(16.dp),
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.94f else 1f, spring(0.5f, 600f), label = "btn")
    Button(onClick = onClick, modifier = modifier.graphicsLayer { scaleX = sc; scaleY = sc }, enabled = enabled,
        shape = shape, colors = colors, contentPadding = contentPadding, interactionSource = src, content = content)
}

@Composable
fun Modifier.appear(index: Int = 0): Modifier {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(index * 70L); a.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
    return this.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 48f }
}

@Composable
fun IconBadge(ic: Ic, size: Dp = 44.dp, tint: Color = MaterialTheme.colorScheme.primary) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(tint.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
        ArcIcon(ic, tint = tint, size = size * 0.5f)
    }
}

@Composable
fun TypeBadge(t: String, size: Dp = 44.dp) {
    if (!t.startsWith("X")) { IconBadge(typeIc(t), size); return }
    val c = MaterialTheme.colorScheme.primary
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(c.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
        Text(typeLabel(t).take(1).uppercase(), color = c, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
    }
}

@Composable
fun TypeMark(t: String, size: Dp = 20.dp) {
    if (!t.startsWith("X")) ArcIcon(typeIc(t), size = size)
    else Text(typeLabel(t).take(1).uppercase(), fontWeight = FontWeight.Bold, fontSize = (size.value * 0.8f).sp)
}

@Composable
fun ArcProgress(target: Float, modifier: Modifier = Modifier) {
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { go = true }
    val p by animateFloatAsState(if (go) target.coerceIn(0f, 1f) else 0f, tween(900, easing = FastOutSlowInEasing), label = "prog")
    Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.outline)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(p).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.primary))
    }
}

@Composable
fun StatTile(modifier: Modifier, label: String, value: String, unit: String = "") {
    ArcCard(modifier) {
        Label(label)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            if (unit.isNotEmpty()) Text(" $unit", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
fun Label(text: String) = Text(text.uppercase(), fontSize = 11.sp, letterSpacing = 1.4.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun Muted(text: String, size: Int = 13, modifier: Modifier = Modifier) =
    Text(text, fontSize = size.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

@Composable
fun ScreenTitle(text: String, onBack: (() -> Unit)? = null, icon: Ic? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onClick = onBack) { ArcIcon(Ic.BACK) } else Spacer(Modifier.width(8.dp))
        if (icon != null) { ArcIcon(icon, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(10.dp)) }
        Text(text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ArcBottomBar(tab: Int, onTab: (Int) -> Unit) {
    val items = listOf(Ic.HOME to tr("Home", "Home"), Ic.BOLT to tr("Latihan", "Train"), Ic.CALENDAR to tr("Kalender", "Calendar"),
        Ic.CHART to tr("Progres", "Progress"), Ic.SLIDERS to tr("Atur", "Settings"))
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 8.dp)) {
                items.forEachIndexed { i, (ic, label) ->
                    val sel = tab == i
                    val tint by animateColorAsState(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, tween(250), label = "tint")
                    val pill by animateColorAsState(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = .16f) else Color.Transparent, tween(250), label = "pill")
                    val sc by animateFloatAsState(if (sel) 1.12f else 1f, spring(0.6f, 400f), label = "sc")
                    Column(
                        Modifier.weight(1f).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTab(i) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.width(56.dp).height(30.dp).clip(RoundedCornerShape(15.dp)).background(pill), contentAlignment = Alignment.Center) {
                            ArcIcon(ic, tint = tint, modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc })
                        }
                        Text(label, fontSize = 11.sp, color = tint, maxLines = 1, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

fun fmtTime(s: Long): String {
    val h = s / 3600; val m = (s % 3600) / 60; val ss = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, ss) else String.format(Locale.US, "%02d:%02d", m, ss)
}
fun fmtKm(m: Double): String = String.format(Locale.US, "%.2f", m / 1000.0)
fun fmtPaceSec(secPerKm: Long): String = String.format(Locale.US, "%d:%02d", secPerKm / 60, secPerKm % 60)
fun fmtPace(distM: Double, sec: Long): String = if (distM < 50) "--:--" else fmtPaceSec((sec / (distM / 1000.0)).toLong())
fun fmtKg(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
