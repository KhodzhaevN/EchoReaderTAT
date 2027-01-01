package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.Night

/** The line of a book as a fuse: what has been heard is burnt, and while the voice reads ([burning]) a flame sits where it is now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FuseSlider(value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier, onValueChangeFinished: (() -> Unit)? = null, enabled: Boolean = true, burning: Boolean = false) {
    val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val live = rememberLive(); val t by rememberClock(live && burning, 18); val sheet by rememberPic("fire"); val lit by animateFloatAsState(if (burning) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 120f), label = "lit")
    Slider(value, onValueChange, modifier, enabled, onValueChangeFinished = onValueChangeFinished,
        thumb = { Canvas(Modifier.size(22.dp)) { val o = Offset(size.width / 2, size.height / 2); val r = 7.dp.toPx(); val k = lit.coerceIn(0f, 1.2f)
            if (k > 0.02f) with(Fire) { halo(o - Offset(0f, 8.dp.toPx()), 26.dp.toPx(), (if (dark) 0.75f else 0.45f) * light(t) * k) }
            drawCircle(Color.Black.copy(alpha = 0.22f), r + 0.5.dp.toPx(), o + Offset(0f, 1.2.dp.toPx())); drawCircle(Brush.radialGradient(if (enabled) listOf(Color(0xFFFFE3A8), Color(0xFFF0A03A), Color(0xFFB8641E)) else listOf(cs.outlineVariant, cs.outline), o - Offset(r * 0.35f, r * 0.4f), r * 1.7f), r, o)
            if (k > 0.02f) with(Fire) { flame(sheet, o - Offset(0f, r * 0.35f), 27.dp.toPx(), t, 4f, grow = k) } } },
        track = { st -> Canvas(Modifier.fillMaxWidth().height(22.dp)) { val h = 4.dp.toPx(); val y = (size.height - h) / 2; val span = st.valueRange.endInclusive - st.valueRange.start; val x = size.width * (if (span <= 0f) 0f else ((st.value - st.valueRange.start) / span).coerceIn(0f, 1f))
            drawRoundRect(if (dark) Color(0xFF3A3330) else cs.surfaceContainerHighest, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2)); if (!dark) drawRoundRect(cs.outlineVariant, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2), style = Stroke(0.7f.dp.toPx()))
            if (x > 1f) drawRoundRect(Brush.horizontalGradient(listOf(Fire.EMBER.copy(alpha = if (enabled) 0.6f else 0.25f), Fire.FLAME.copy(alpha = if (enabled) 1f else 0.4f)), 0f, x), Offset(0f, y), Size(x, h), CornerRadius(h / 2)) } })
}

/** The round button that starts the voice: a live coal; while the voice reads, it breathes. */
@Composable
internal fun Coal(onClick: () -> Unit, what: String, modifier: Modifier = Modifier, size: Dp = 58.dp, burning: Boolean = false, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }; val down by src.collectIsPressedAsState(); val k by animateFloatAsState(if (down) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 560f), label = "coal"); val live = rememberLive(); val t by rememberClock(live && burning, 15); val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Box(modifier.size(size).graphicsLayer { val s = 1f - 0.07f * k; scaleX = s; scaleY = s }.drawBehind {
        val r = this.size.minDimension / 2; val o = Offset(r, r); val g = r * (1.55f + (if (burning) 0.12f * kotlin.math.sin(t * 2.2f) else 0f) + 0.2f * k)
        drawCircle(Brush.radialGradient(0f to Night.ember.copy(alpha = if (dark) 0.62f else 0.42f), 0.62f to Night.ember.copy(alpha = if (dark) 0.34f else 0.22f), 1f to Color.Transparent, center = o, radius = g), g, o)
        drawCircle(Brush.verticalGradient(0f to Color(0xFFFFC76A), 0.45f to Color(0xFFF4A63A), 1f to Color(0xFFD97C20), startY = 0f, endY = r * 2), r, o); if (burning) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0C8).copy(alpha = 0.35f + 0.20f * kotlin.math.sin(t * 2.2f)), Color.Transparent), o, r), r, o)
        drawCircle(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.6f), 0.35f to Color.White.copy(alpha = 0.05f), 1f to Color.Transparent, startY = 0f, endY = r * 2), r - 1.dp.toPx(), o, style = Stroke(1.2f.dp.toPx()))
    }.clickable(src, null, role = Role.Button, onClickLabel = what, onClick = onClick), contentAlignment = Alignment.Center) { CompositionLocalProvider(LocalContentColor provides Night.ink) { content() } }
}
