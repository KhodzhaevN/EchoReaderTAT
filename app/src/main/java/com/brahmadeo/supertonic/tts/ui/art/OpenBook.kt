package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.serif
import kotlinx.coroutines.launch

/** A book about to be opened: where it stands now, what its front looks like, the page under it, and what comes after ([leaves] — another window, which takes its time to come). */
internal class Opening(val from: Rect, val name: String, val text: List<String>, val size: Int, val cover: @Composable (Modifier) -> Unit, val leaves: Boolean = false, val then: () -> Unit)
/** Opens books over everything else on the screen ([WithOpener] draws it). */
internal class Opener { var now by mutableStateOf<Opening?>(null) }
internal val LocalOpener = staticCompositionLocalOf<Opener?> { null }

/** The place a thing takes on the screen, kept for the moment it flies from there. */
internal class Place { @Volatile var at: Rect = Rect.Zero }
internal fun Modifier.place(p: Place) = onGloballyPositioned { p.at = it.boundsInWindow() }

@Composable
internal fun WithOpener(content: @Composable () -> Unit) { val o = remember { Opener() }
    CompositionLocalProvider(LocalOpener provides o) { Box(Modifier.fillMaxSize()) { content(); o.now?.let { Opened(o, it) } } } }

/**
 * The book comes up to the eyes, its cover goes round its back, and the first page grows until it is the whole screen; the next
 * screen takes the same page over, so there is no seam between the book and the reading.
 */
@Composable
private fun Opened(o: Opener, x: Opening) {
    val k = remember(x) { Animatable(0f) }; val away = remember(x) { Animatable(1f) }; val surface = MaterialTheme.colorScheme.surface; val ink = MaterialTheme.colorScheme.onSurface; val dark = surface.luminance() < 0.5f
    LaunchedEffect(x) { k.animateTo(1f, tween(1350, easing = LinearEasing)); x.then()
        // (another window comes over this one: by the time it goes, the book must be shut again; no frames are drawn here meanwhile)
        if (x.leaves) kotlinx.coroutines.delay(1500) else { pause(260); away.animateTo(0f, tween(320)) }; o.now = null }
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = away.value }.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }) {
        val d = LocalDensity.current; val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat(); val bw = minOf(w * 0.60f, h * 0.34f); val fw = bw / 1.035f; val fh = fw * 1.5f; val s1 = maxOf(w / fw, h / fh) * 1.03f
        val s0 = if (x.from.width > 1f) x.from.width / bw else 0.5f; val a0 = if (x.from.width > 1f) Offset(x.from.left + x.from.width / 1.035f / 2, x.from.top + x.from.width / 1.035f * 0.75f) else Offset(w / 2, h * 1.2f)
        // everything else goes dark and out of focus
        Canvas(Modifier.fillMaxSize()) { drawRect(surface, alpha = 0.90f * step(0f, 0.32f, k.value)) }
        val paper = if (dark) Color(0xFFD9CCAC) else Color(0xFFFBF6E9); val wide = with(d) { bw.toDp() }
        Box(Modifier.size(wide, wide / 0.667f).graphicsLayer {
            val p = k.value; val up = step(0f, 0.36f, p); val zoom = step(0.50f, 1f, p); val s = (s0 + (1f - s0) * up) * (1f + (s1 - 1f) * zoom * zoom)
            val at = Offset(a0.x + (w / 2 - a0.x) * up, a0.y + (h * 0.46f - a0.y) * up); val c = Offset(at.x, at.y + (h / 2 - h * 0.46f) * zoom)
            transformOrigin = TransformOrigin(fw / 2 / size.width, fh / 2 / size.height); scaleX = s; scaleY = s; translationX = c.x - fw / 2; translationY = c.y - fh / 2
            rotationY = -10f * kotlin.math.sin(up * 3.1416f) * (1f - zoom); cameraDistance = 14f * density
        }) {
            // the back board, the pages, the page on the right
            Canvas(Modifier.fillMaxSize()) { val u = fw / 100f; val p = k.value; val z = step(0.55f, 0.97f, p); val page = lerp(paper, surface, z)
                drawRect(Color(0xFF2A2018), Offset(1.5f * u, 2.6f * u), Size(fw + 2.0f * u, fh - 0.4f * u)); drawRect(Brush.horizontalGradient(listOf(Color(0xFFB9AA88), Color(0xFFEFE5CB), Color(0xFFC9BB99)), fw - u, fw + 2.6f * u), Offset(fw - 2f * u, 2.2f * u), Size(4.3f * u, fh - 2f * u))
                drawRect(page, Offset(u, 1.2f * u), Size(fw - u, fh - 2f * u)); drawRect(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.34f * (1f - z)), 0.10f to Color.Black.copy(alpha = 0.10f * (1f - z)), 0.30f to Color.Transparent, startX = 0f, endX = fw), Offset(u, 1.2f * u), Size(fw - u, fh - 2f * u)) }
            // (the page is the very screen that comes next, only small)
            val c = Color(0xFF2A2018); Box(Modifier.size(with(d) { fw.toDp() }, with(d) { fh.toDp() }).graphicsLayer { clip = true }, contentAlignment = Alignment.Center) {
                Column(Modifier.requiredSize(with(d) { w.toDp() }, with(d) { h.toDp() }).graphicsLayer { scaleX = 1f / s1; scaleY = 1f / s1; alpha = step(0.20f, 0.34f, k.value) }.statusBarsPadding().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val tone by remember(x) { derivedStateOf { lerp(c, ink, step(0.55f, 0.97f, k.value)) } }
                    Column(Modifier.padding(top = 59.dp).widthIn(max = 620.dp).fillMaxWidth()) {
                        if (x.name.isNotEmpty()) Text(x.name, style = serif(x.size + 9, (x.size + 9) * 5 / 4), color = tone, modifier = Modifier.padding(top = 26.dp, bottom = 74.dp))
                        for (t in x.text) Text(t, style = serif(x.size, x.size * 8 / 5), color = tone, modifier = Modifier.padding(bottom = (x.size * 0.75f).dp)) } } }
            // the cover: it goes round its left edge, and then its inner side is seen
            Box(Modifier.fillMaxSize().graphicsLayer { transformOrigin = TransformOrigin(0f, 0.5f); rotationY = -176f * step(0.28f, 0.76f, k.value); cameraDistance = 22f * density; alpha = if (k.value > 0.93f) 0f else 1f }) {
                val inside by remember(x) { derivedStateOf { step(0.28f, 0.76f, k.value) * 176f > 90f } }
                if (!inside) x.cover(Modifier.fillMaxSize().drawWithContent { clipRect(right = fw, bottom = fh) { this@drawWithContent.drawContent() } })
                else Canvas(Modifier.fillMaxSize()) { val u = fw / 100f; drawRect(Color(0xFF4A3626), size = Size(fw, fh)); drawRect(Brush.horizontalGradient(listOf(Color(0xFF8F8164), Color(0xFFD9CCAC), Color(0xFFCDBF9C)), 0f, fw), Offset(1f * u, 2.6f * u), Size(fw - 4f * u, fh - 5.2f * u)) }
            }
        }
    }
}
private fun step(a: Float, b: Float, x: Float): Float { val k = ((x - a) / (b - a)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/** A thing that stands before the reader: it turns a little after the phone, and as far as one likes after a finger, then comes back. */
@Composable
internal fun Turning(modifier: Modifier = Modifier, most: Float = 34f, back: Boolean = true, content: @Composable () -> Unit) {
    val live = rememberLive(); val tilt by rememberTilt(live); val turn = remember { Animatable(0f) }; val scope = rememberCoroutineScope()
    Box(modifier.pointerInput(Unit) {
        val v = androidx.compose.ui.input.pointer.util.VelocityTracker()
        fun home() { scope.launch { val speed = v.calculateVelocity().x * 0.35f; if (back) turn.animateTo(0f, spring(dampingRatio = 0.38f, stiffness = 90f), speed) else { turn.animateDecay(speed, androidx.compose.animation.core.exponentialDecay(1.1f)); turn.animateTo(Math.round(turn.value / 360f) * 360f, spring(dampingRatio = 0.5f, stiffness = 60f)) } } }
        detectHorizontalDragGestures(onDragStart = { v.resetTracking() }, onDragEnd = { home() }, onDragCancel = { home() }) { ch, dx -> v.addPosition(ch.uptimeMillis, ch.position); ch.consume()
            scope.launch { turn.snapTo(if (back) (turn.value + dx * 0.16f).coerceIn(-most, most) else turn.value + dx * 0.45f) } }
    }.graphicsLayer { rotationY = turn.value + tilt.x * 15f; rotationX = -tilt.y * 10f; cameraDistance = 12f * density; transformOrigin = TransformOrigin(0.5f, 0.86f) }) { content() }
}

/** The shade of a thing of [width] on the shelf under it, and the light of the candles on its edges. */
@Composable
internal fun Shade(width: Dp, modifier: Modifier = Modifier) = Canvas(modifier.size(width, width * 0.16f)) {
    val o = Offset(size.width / 2, size.height / 2); val r = size.width / 2; scale(1f, 0.16f, o) { drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = 0.70f), 0.62f to Color.Black.copy(alpha = 0.38f), 1f to Color.Transparent, center = o, radius = r), r, o) } }
