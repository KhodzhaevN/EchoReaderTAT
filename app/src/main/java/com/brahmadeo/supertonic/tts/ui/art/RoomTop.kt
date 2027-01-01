package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.GlassTool
import com.brahmadeo.supertonic.tts.read.ReadStore

/**
 * A screen that is a room of the library: its living picture above, which folds into a plain bar as the page is scrolled;
 * [below] — what stays under it (a search, the tabs).
 */
@Composable
internal fun RoomPage(room: Room, title: String, line: String?, onBack: (() -> Unit)?, modifier: Modifier = Modifier, tall: Dp = 232.dp, crop: Float = 0.55f, tools: (@Composable RowScope.() -> Unit)? = null, below: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme; val d = LocalDensity.current; val c = LocalContext.current; val bar = with(d) { WindowInsets.statusBars.getTop(d).toDp() }
    val max = minOf(tall + bar, (LocalConfiguration.current.screenHeightDp * 0.38f).dp.coerceAtLeast(150.dp)); val min = bar + 58.dp; val room0 = with(d) { (max - min).toPx() }.coerceAtLeast(1f)
    var up by rememberSaveable { mutableFloatStateOf(0f) }; val k = (up / room0).coerceIn(0f, 1f)
    val link = remember(room0) { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset { if (available.y >= 0) return Offset.Zero; val was = up; up = (up - available.y).coerceIn(0f, room0); return Offset(0f, was - up) }
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset { if (available.y <= 0) return Offset.Zero; val was = up; up = (up - available.y).coerceIn(0f, room0); return Offset(0f, was - up) } } }
    val lit = remember { ReadStore.quest(c).torchOn(ReadStore.today()) > 0 }
    Surface(modifier.fillMaxSize(), color = cs.background) { Column(Modifier.nestedScroll(link)) {
        Box(Modifier.fillMaxWidth().height(max - with(d) { up.coerceIn(0f, room0).toDp() }).clipToBounds()) {
            // (folded, it is not seen and not drawn)
            if (k < 0.995f) LivingHall(lit, cs.background, Modifier.fillMaxWidth().requiredHeight(max).align(Alignment.TopCenter).graphicsLayer { translationY = -(room0 * k) * 0.35f; alpha = 1f - (k - 0.45f).coerceAtLeast(0f) / 0.55f }, room = room, fade = 0.52f, crop = crop)
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) GlassTool(Icons.AutoMirrored.Filled.ArrowBack, "Назад", onBack)
                Box(Modifier.weight(1f)); tools?.invoke(this) }
            val side = if (onBack != null) 62.dp else 20.dp
            Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 20.dp, bottom = 10.dp).graphicsLayer { val s = 1f - 0.34f * k; scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, 1f); translationX = (side - 20.dp).toPx() * k; translationY = -3.dp.toPx() * k }) {
                val long = title.length * d.fontScale; Text(title, style = if (long <= 18f) MaterialTheme.typography.displaySmall else if (long <= 24f) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                if (line != null) Text(line, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.graphicsLayer { alpha = 1f - k * 2.5f }.let { m -> if (k > 0.55f) m.height(0.dp) else m })
            }
        }
        // (a room among the four stands over the bar with the doors; any other goes down to the system's own)
        below?.invoke(); Box(Modifier.weight(1f).fillMaxWidth().then(if (onBack != null) Modifier.navigationBarsPadding() else Modifier)) { content() }
    } }
}

/** Tabs over a thread of fire: it runs to the one that is chosen and glows there. */
@Composable
internal fun FireTabs(names: List<String>, at: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val live = rememberLive(); val t by rememberClock(live, 24)
    val x by animateFloatAsState(at.toFloat(), spring(dampingRatio = 0.72f, stiffness = 260f), label = "tab")
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) { for ((i, n) in names.withIndex()) { val on = i == at
            Box(Modifier.weight(n.length.coerceAtLeast(6).toFloat()).height(46.dp).selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { onPick(i) }, contentAlignment = Alignment.Center) {
                Text(n, style = MaterialTheme.typography.titleSmall, color = if (on) (if (dark) cs.primary else cs.onSurface) else cs.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible, textAlign = TextAlign.Center) } } }
        Canvas(Modifier.fillMaxWidth().height(3.dp)) {
            val w = names.map { it.length.coerceAtLeast(6).toFloat() }; val sum = w.sum()
            fun left(i: Int) = w.take(i).sum() / sum * size.width
            fun wide(i: Int) = w[i] / sum * size.width
            drawRect(cs.outlineVariant.copy(alpha = 0.7f), Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
            val i = x.toInt().coerceIn(0, names.lastIndex); val j = (i + 1).coerceAtMost(names.lastIndex); val f = (x - i).coerceIn(-0.2f, 1f); val a = left(i) + (left(j) - left(i)) * f; val b = wide(i) + (wide(j) - wide(i)) * f; val pad = b * 0.16f
            drawRoundRect(Brush.horizontalGradient(0f to Fire.EMBER, 0.5f to lerp(Fire.FLAME, Fire.HEART, 0.5f + 0.5f * kotlin.math.sin(t * 3f)), 1f to Fire.EMBER, startX = a + pad, endX = a + b - pad), Offset(a + pad, 0f), Size(b - pad * 2, size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            drawOval(Brush.radialGradient(listOf(Fire.FLAME.copy(alpha = if (dark) 0.35f else 0.25f), Color.Transparent), Offset(a + b / 2, 0f), b * 0.5f), Offset(a, -10.dp.toPx()), Size(b, 24.dp.toPx()))
        }
    }
}
