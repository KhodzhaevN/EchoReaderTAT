package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The heavy door between an episode and what it gave: a wall of stone with two torches, two leaves that swing away from us,
 * the light behind them. [door] 0…1 — how far it is open; [pass] 0…1 — how far we have gone through it: the wall leaves the
 * screen past the eyes; [above] — it comes up from the end of a text, and the wall is seen higher than its picture goes.
 * (The pictures: tools/art/door.py; the doorway's place in them is told by the numbers below.)
 *
 * It is one plain drawing, without layers turned in space inside it: it stands at the end of every episode, and the emulator's
 * screen went dead just as the turned ones came into view there.
 */
@Composable
internal fun Doorway(glow: Color, door: () -> Float, pass: () -> Float, modifier: Modifier = Modifier, above: Boolean = false) {
    val wall by rememberPic("door_wall"); val leaves by rememberPic("door_leaves"); val sheet by rememberPic("fire"); val live = rememberLive(); val t by rememberClock(live)
    Canvas(modifier.fillMaxSize().graphicsLayer { val p = pass(); val s = 1f + 2.4f * p * p; scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0.5f, 0.47f); alpha = ((0.80f - p) / 0.25f).coerceIn(0f, 1f) }) {
        // the wall covers the screen whatever its shape is
        val k = maxOf(size.width / 1080f, size.height / 2340f); val w = k * 1080f; val h = k * 2340f; val x0 = (size.width - w) / 2; val y0 = (size.height - h) / 2; val q = door()
        // what is behind the door: first a thread of light between the leaves, then all of it
        val o = Offset(x0 + w * 0.5f, y0 + h * 0.47f); val hole = Offset(x0 + w * (L - 0.02f), y0 + h * (T - 0.01f)); val room = Size(w * (R - L + 0.04f), h * (B - T + 0.02f))
        drawRect(Color(0xFF0B0808), hole, room); drawRect(Brush.radialGradient(0f to Color(0xFFFFF3CF).copy(alpha = 0.95f), 0.25f to lerp(Color(0xFFFFD98A), glow.copy(alpha = 1f), 0.25f).copy(alpha = 0.85f), 0.7f to lerp(Color(0xFFB8641E), glow.copy(alpha = 1f), 0.4f).copy(alpha = 0.5f), 1f to Color.Transparent, center = o, radius = w * 0.42f), hole, room, alpha = (0.45f + 0.55f * q).coerceIn(0f, 1f))
        // (the thread itself: as bright as it gets, over the whole height of the door)
        val sw = w * (0.05f + 0.20f * q); if (q < 0.999f) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFD58A).copy(alpha = 0.75f), Color(0xFFFFF6DE), Color(0xFFFFD58A).copy(alpha = 0.75f), Color.Transparent), o.x - sw, o.x + sw), Offset(o.x - sw, hole.y), Size(sw * 2, room.height), alpha = (1f - q).coerceIn(0f, 1f))
        leaves?.let { leaves(it, x0 + w * L, y0 + h * T, w * (R - L) / 2, h * (B - T), q) }
        wall?.let { val at = IntOffset(x0.roundToInt(), y0.roundToInt()); val to = IntSize(w.roundToInt(), h.roundToInt()); drawImage(it, dstOffset = at, dstSize = to, filterQuality = FilterQuality.Medium)
            if (above) scale(1f, -1f, Offset(0f, at.y.toFloat())) { drawImage(it, dstOffset = at, dstSize = to, filterQuality = FilterQuality.Medium) }
            with(Fire) { for (sx in listOf(0.0865f, 0.9135f)) { val root = Offset(x0 + w * sx, y0 + h * 0.4265f); val tall = h * 0.062f; halo(root - Offset(0f, tall * 0.4f), tall * 3.4f, 0.8f * light(t, sx * 3)); flame(sheet, root, tall, t, sx * 9f); if (live) sparks(root, tall, t, 5) } }
            // light falls out through the opening onto the steps and into the eyes (through a chink — none yet)
            val f = ((q - 0.06f) / 0.94f).coerceIn(0f, 1f); if (f > 0.01f) { val c = Offset(x0 + w * 0.5f, y0 + h * 0.50f); val r = w * (0.45f + 0.55f * f); drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE2A6).copy(alpha = 0.55f * f), lerp(Fire.FLAME, glow.copy(alpha = 1f), 0.4f).copy(alpha = 0.22f * f), Color.Transparent), c, r), r, c, blendMode = BlendMode.Plus)
                // (soft at its edges: one trapezium in another)
                val y = y0 + h * B; val end = y0 + h * 0.838f
                for (i in 0 until 6) { val n = i / 5f; val inn = 0.10f * n; val out = 0.20f - 0.16f * n; drawPath(Path().apply { moveTo(x0 + w * (L + inn), y); lineTo(x0 + w * (R - inn), y); lineTo(x0 + w * (R + out), end); lineTo(x0 + w * (L - out), end); close() }, Brush.verticalGradient(0f to Color(0xFFFFD890).copy(alpha = 0.105f * f), 0.7f to Color(0xFFFFC870).copy(alpha = 0.035f * f), 1f to Color.Transparent, startY = y, endY = end), blendMode = BlendMode.Plus) } }
        }
    }
}

/**
 * Both leaves, each turned on its hinge by [q] of 104° away from the eyes. The turn is drawn by upright strips: each is as
 * narrow and as low as its distance makes it. [left], [top] — the corner of the doorway, [lw]×[lh] — one leaf.
 */
private fun DrawScope.leaves(pic: ImageBitmap, left: Float, top: Float, lw: Float, lh: Float, q: Float) {
    val a = q * 104f * PI.toFloat() / 180f; val c = cos(a); val s = sin(a); if (c <= 0.01f) return        // (edge-on, then behind the wall)
    val half = pic.width / 2; val right = left + lw * 2; val far = 648.dp.toPx()
    if (q < 0.004f) return drawImage(pic, dstOffset = IntOffset(left.roundToInt(), top.roundToInt()), dstSize = IntSize((lw * 2).roundToInt(), lh.roundToInt()), filterQuality = FilterQuality.Medium)
    // (the leaf goes into the shade as it turns away)
    val shade = (1f - 0.55f * q).let { ColorFilter.tint(Color(it, it, it), BlendMode.Modulate) }; val n = 14 + (58 * s).toInt()
    for (i in 0 until n) {
        val u = i / n.toFloat(); val v = (i + 1) / n.toFloat(); val x = lw * u * c * far / (far + lw * u * s); val z = lw * v * c * far / (far + lw * v * s); val tall = lh * far / (far + lw * (u + v) / 2 * s)
        val y = (top + (lh - tall) / 2).roundToInt(); val b = (top + (lh + tall) / 2).roundToInt(); val su = (half * u).roundToInt(); val sv = (half * v).roundToInt(); if (sv <= su) continue
        for (side in 0..1) { val x1 = (if (side == 0) left + x else right - z).roundToInt(); val x2 = (if (side == 0) left + z else right - x).roundToInt(); if (x2 <= x1) continue
            drawImage(pic, IntOffset(if (side == 0) su else pic.width - sv, 0), IntSize(sv - su, pic.height), IntOffset(x1, y), IntSize(x2 - x1, b - y), colorFilter = shade, filterQuality = FilterQuality.Medium) }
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
