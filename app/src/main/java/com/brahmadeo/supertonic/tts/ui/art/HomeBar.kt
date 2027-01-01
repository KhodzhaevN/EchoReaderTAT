package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * The four doors of the app along the bottom. The chosen one has a small flame over it; when another is chosen the spark
 * flies there in an arc and lights it.
 */
@Composable
internal fun HomeBar(items: List<Pair<String, String>>, at: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val live = rememberLive(); val t by rememberClock(live); val sheet by rememberPic("fire")
    val fly = remember { Animatable(1f) }; var from by remember { mutableFloatStateOf(at.toFloat()) }; var to by remember { mutableFloatStateOf(at.toFloat()) }
    LaunchedEffect(at) { if (at.toFloat() != to) { from = to; to = at.toFloat(); if (live) { fly.snapTo(0f); fly.animateTo(1f, tween(460, easing = FastOutSlowInEasing)) } } }
    Box(modifier.fillMaxWidth().background(cs.surfaceContainerLow)) {
        // where the flame stands: over the middle of the chosen door
        Canvas(Modifier.matchParentSize()) {
            val step = size.width / items.size; val y = 15.dp.toPx(); val k = fly.value; val x = (from + (to - from) * k + 0.5f) * step; val lift = sin(k * 3.14159f) * 22.dp.toPx(); val o = Offset(x, y - lift); val still = k >= 0.999f
            drawLine(cs.outlineVariant.copy(alpha = 0.7f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
            if (still) { drawCircle(Brush.radialGradient(listOf(Fire.FLAME.copy(alpha = (if (dark) 0.30f else 0.22f) * Fire.light(t)), Color.Transparent), o, 34.dp.toPx()), 34.dp.toPx(), o)
                with(Fire) { flame(sheet, o, 17.dp.toPx(), t, 3f) } }
            else { for (i in 0..7) { val q = (k - i * 0.035f).coerceIn(0f, 1f); val p = Offset((from + (to - from) * q + 0.5f) * step, y - sin(q * 3.14159f) * 22.dp.toPx()); drawCircle(Fire.FLAME.copy(alpha = 0.75f - i * 0.09f), (3.2f - i * 0.32f).dp.toPx(), p) }
                drawCircle(Brush.radialGradient(listOf(Fire.FLAME.copy(alpha = 0.55f), Color.Transparent), o, 16.dp.toPx()), 16.dp.toPx(), o, blendMode = if (dark) BlendMode.Plus else BlendMode.SrcOver); drawCircle(Fire.HEART, 2.6.dp.toPx(), o) }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 14.dp, bottom = 6.dp)) {
            for ((i, it) in items.withIndex()) { val on = i == at; val c = LocalContext.current; val path = remember(it.first) { Glyphs.path(c, it.first) }
                val a by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 320f), label = "door"); val ink = lerp(cs.onSurfaceVariant, if (dark) cs.primary else cs.onSurface, a)
                Column(Modifier.weight(1f).height(54.dp).selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { onPick(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.padding(top = 5.dp).size(25.dp).graphicsLayer { val s = 1f + 0.10f * a; scaleX = s; scaleY = s }) { scale(size.width / 512f, size.width / 512f, Offset.Zero) { drawPath(path, ink) } }
                    Text(it.second, style = MaterialTheme.typography.labelMedium, color = ink, modifier = Modifier.padding(top = 3.dp), maxLines = 1)
                } }
        }
    }
}
