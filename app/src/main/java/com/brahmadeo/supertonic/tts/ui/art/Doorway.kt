package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The heavy door between an episode and what it gave: a wall of stone with two torches, two leaves that swing away from us,
 * the light behind them. [door] 0…1 — how far it is open; [pass] 0…1 — how far we have gone through it: the wall leaves the
 * screen past the eyes. (The pictures: tools/art/door.py; the doorway's place in them is told by the numbers below.)
 */
@Composable
internal fun Doorway(glow: Color, door: () -> Float, pass: () -> Float, modifier: Modifier = Modifier) {
    val wall by rememberPic("door_wall"); val leaf by rememberPic("door_leaf"); val sheet by rememberPic("fire"); val live = rememberLive(); val t by rememberClock(live)
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer { val p = pass(); val s = 1f + 2.4f * p * p; scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0.5f, 0.47f); alpha = ((0.80f - p) / 0.25f).coerceIn(0f, 1f) }) {
        // the wall covers the screen whatever its shape is
        val k = maxOf(maxWidth / 1080f, maxHeight / 2340f); val w = k * 1080f; val h = k * 2340f; val x0 = (maxWidth - w) / 2; val y0 = (maxHeight - h) / 2; val d = LocalDensity.current
        val left = x0 + w * L; val top = y0 + h * T; val lw = w * (R - L) / 2; val lh = h * (B - T)
        // what is behind the door: first a thread of light between the leaves, then all of it
        Canvas(Modifier.fillMaxSize()) { val o = with(d) { Offset((x0 + w * 0.5f).toPx(), (y0 + h * 0.47f).toPx()) }; val q = door(); val r = with(d) { w.toPx() } * 0.42f
            drawRect(Color(0xFF0B0808)); drawRect(Brush.radialGradient(0f to Color(0xFFFFF3CF).copy(alpha = 0.95f), 0.25f to lerp(Color(0xFFFFD98A), glow.copy(alpha = 1f), 0.25f).copy(alpha = 0.85f), 0.7f to lerp(Color(0xFFB8641E), glow.copy(alpha = 1f), 0.4f).copy(alpha = 0.5f), 1f to Color.Transparent, center = o, radius = r), alpha = (0.45f + 0.55f * q).coerceIn(0f, 1f))
            // (the thread itself: as bright as it gets, over the whole height of the door)
            val sw = with(d) { w.toPx() } * (0.05f + 0.20f * q); drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFD58A).copy(alpha = 0.75f), Color(0xFFFFF6DE), Color(0xFFFFD58A).copy(alpha = 0.75f), Color.Transparent), o.x - sw, o.x + sw), alpha = (1f - q).coerceIn(0f, 1f)) }
        leaf?.let { img ->
            for (side in 0..1) Box(Modifier.absoluteOffset(if (side == 0) left else left + lw, top).size(lw, lh).graphicsLayer { transformOrigin = TransformOrigin(if (side == 0) 0f else 1f, 0.5f); rotationY = (if (side == 0) -1 else 1) * -104f * door(); cameraDistance = 9f * density }) {
                Image(img, null, Modifier.fillMaxSize().graphicsLayer { if (side == 1) scaleX = -1f }, contentScale = ContentScale.FillBounds)
                // the leaf goes into the shade as it turns away
                Canvas(Modifier.fillMaxSize()) { drawRect(Color.Black, alpha = 0.55f * door(), blendMode = BlendMode.SrcAtop) } } }
        wall?.let { img -> Canvas(Modifier.fillMaxSize()) { with(d) { val at = IntOffset(x0.roundToPx(), y0.roundToPx()); val to = IntSize(w.roundToPx(), h.roundToPx())
            drawImage(img, dstOffset = at, dstSize = to, filterQuality = FilterQuality.Medium)
            // (the same wall goes on upward: it is seen when the door comes up from the end of a text)
            scale(1f, -1f, Offset(0f, at.y.toFloat())) { drawImage(img, dstOffset = at, dstSize = to, filterQuality = FilterQuality.Medium) }
            with(Fire) { for (sx in listOf(0.0865f, 0.9135f)) { val root = Offset(x0.toPx() + w.toPx() * sx, y0.toPx() + h.toPx() * 0.4265f); val tall = h.toPx() * 0.062f; halo(root - Offset(0f, tall * 0.4f), tall * 3.4f, 0.8f * light(t, sx * 3)); flame(sheet, root, tall, t, sx * 9f); if (live) sparks(root, tall, t, 5) } }
            // light falls out through the opening onto the steps and into the eyes
            val q = door(); if (q > 0.01f) { val o = Offset(x0.toPx() + w.toPx() * 0.5f, y0.toPx() + h.toPx() * 0.50f); val r = w.toPx() * (0.45f + 0.55f * q); drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE2A6).copy(alpha = 0.55f * q), lerp(Fire.FLAME, glow.copy(alpha = 1f), 0.4f).copy(alpha = 0.22f * q), Color.Transparent), o, r), r, o, blendMode = BlendMode.Plus)
                // (soft at its edges: one trapezium in another)
                val y = y0.toPx() + h.toPx() * B; val end = y0.toPx() + h.toPx() * 0.838f
                for (i in 0 until 6) { val k = i / 5f; val inn = 0.10f * k; val out = 0.20f - 0.16f * k; drawPath(Path().apply { moveTo(x0.toPx() + w.toPx() * (L + inn), y); lineTo(x0.toPx() + w.toPx() * (R - inn), y); lineTo(x0.toPx() + w.toPx() * (R + out), end); lineTo(x0.toPx() + w.toPx() * (L - out), end); close() }, Brush.verticalGradient(0f to Color(0xFFFFD890).copy(alpha = 0.105f * q), 0.7f to Color(0xFFFFC870).copy(alpha = 0.035f * q), 1f to Color.Transparent, startY = y, endY = end), blendMode = BlendMode.Plus) } }
        } } }
    }
}

/** The light one walks into: it fills the eyes, then they get used to it — white, gold, embers, and the room is there. */
@Composable
internal fun Flood(glow: Color, pass: () -> Float, modifier: Modifier = Modifier) = Canvas(modifier.fillMaxSize()) {
    val p = pass(); val up = smooth(0.12f, 0.62f, p); val down = 1f - smooth(0.60f, 1f, p); val f = up * down; if (f <= 0.004f) return@Canvas
    val age = smooth(0.55f, 1f, p); val core = lerp(Color(0xFFFFF4D6), Color(0xFFB4501A), age); val rim = lerp(lerp(Color(0xFFFFC66E), glow.copy(alpha = 1f), 0.25f), Color(0xFF5A1E08), age); val o = Offset(size.width / 2, size.height * 0.47f); val r = size.height * (0.30f + 0.75f * p)
    drawRect(Brush.radialGradient(0f to core.copy(alpha = f), 0.45f to lerp(core, rim, 0.5f).copy(alpha = 0.82f * f), 1f to rim.copy(alpha = 0.45f * f), center = o, radius = r), blendMode = BlendMode.Plus)
}
private fun smooth(a: Float, b: Float, x: Float): Float { val k = ((x - a) / (b - a)).coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

private const val L = 0.2297f; private const val R = 0.7703f; private const val T = 0.2630f; private const val B = 0.6684f

/** Rays that turn slowly behind a find, in the colour of its rarity, and motes that fly out of it. */
@Composable
internal fun Glory(color: Color, power: () -> Float, modifier: Modifier = Modifier) { val live = rememberLive(); val t by rememberClock(live)
    Canvas(modifier) { val o = Offset(size.width / 2, size.height / 2); val r = size.minDimension / 2; val p = power().coerceIn(0f, 1.2f); if (p <= 0.01f) return@Canvas
        val core = lerp(color, Color.White, 0.35f); drawCircle(Brush.radialGradient(0f to core.copy(alpha = 0.50f * p), 0.25f to color.copy(alpha = 0.34f * p), 0.5f to color.copy(alpha = 0.15f * p), 0.75f to color.copy(alpha = 0.04f * p), 1f to color.copy(alpha = 0f), center = o, radius = r), r, o, blendMode = BlendMode.Plus)
        for (layer in 0..1) { val n = if (layer == 0) 9 else 14; val turn = (if (layer == 0) 0.10f else -0.07f) * t; for (i in 0 until n) { val a = turn + i * 2f * PI.toFloat() / n + 0.35f * sin(i * 5.1f); val w = 0.055f + 0.045f * sin(i * 3.7f + t * 0.5f); val len = r * (0.72f + 0.26f * sin(i * 2.3f + t * 0.4f))
            drawPath(Path().apply { moveTo(o.x, o.y); lineTo(o.x + len * cos(a - w), o.y + len * sin(a - w)); lineTo(o.x + len * cos(a + w), o.y + len * sin(a + w)); close() }, Brush.radialGradient(listOf(lerp(color, Color(0xFFFFF0C8), 0.55f).copy(alpha = 0.30f * p), Color.Transparent), o, len), blendMode = BlendMode.Plus) } }
        if (live) for (i in 0 until 22) { val life = 2.2f + 1.8f * Fire.hash(i, 91); val k = (t / life + Fire.hash(i, 92)) % 1f; val a = Fire.hash(i + (t / life + Fire.hash(i, 92)).toInt(), 93) * 6.2832f; val q = o + Offset(cos(a), sin(a) - 0.25f * k) * (r * (0.22f + 0.72f * k)); val f = (if (k < 0.15f) k / 0.15f else (1f - k) / 0.85f) * p; val s = r * (0.006f + 0.008f * Fire.hash(i, 94))
            drawCircle(Brush.radialGradient(listOf(lerp(color, Color.White, 0.5f).copy(alpha = 0.6f * f), Color.Transparent), q, s * 4), s * 4, q, blendMode = BlendMode.Plus); drawCircle(Color(0xFFFFF6DC).copy(alpha = 0.9f * f), s, q) }
    } }

/** A chest that opens: ten frames; [open] 0…1. */
@Composable
internal fun Chest(open: () -> Float, width: Dp, modifier: Modifier = Modifier) { val sheet by rememberPic("chest")
    Canvas(modifier.size(width, width * 480f / 540f)) { val s = sheet ?: return@Canvas; val fw = s.width / 5; val fh = s.height / 2; val f = open().coerceIn(0f, 1f) * 9f; val i = f.toInt().coerceIn(0, 9); val to = IntSize(size.width.toInt(), size.height.toInt())
        drawImage(s, IntOffset(i % 5 * fw, i / 5 * fh), IntSize(fw, fh), dstSize = to, filterQuality = FilterQuality.Medium); val j = (i + 1).coerceAtMost(9); if (f > i && j > i) drawImage(s, IntOffset(j % 5 * fw, j / 5 * fh), IntSize(fw, fh), dstSize = to, alpha = f - i, filterQuality = FilterQuality.Medium) } }
