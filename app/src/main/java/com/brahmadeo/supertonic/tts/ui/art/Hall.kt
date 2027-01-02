package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * A room of the library: one picture in three lights (by the moon, by day, by the fire in two places, so that the shadows
 * sway), made in tools/art. Where the things are in it is told in shares of its width and height.
 */
internal class Room(val pic: String, val ratio: Float, val window: Rect?, val flames: List<Flame>, val halos: List<Halo>, val eye: Offset, val air: Rect, val cup: Offset? = null, val beam: Boolean = false, val warm: Color = Fire.FLAME)
/** A living flame: where its root is, how tall. */
internal class Flame(val x: Float, val y: Float, val tall: Float, val seed: Float = 0f, val sparks: Int = 0)
/** A light that only glows. */
internal class Halo(val x: Float, val y: Float, val r: Float, val power: Float)

internal val HALL = Room("hall", 1080f / 1340f, Rect(0.38f, 0.27f, 0.62f, 0.565f), listOf(Flame(0.8415f, 0.4135f, 0.118f, 0f, 7)), listOf(Halo(0.3261f, 0.346f, 0.148f, 0.26f), Halo(0.6273f, 0.3912f, 0.148f, 0.26f)), Offset(0.485f, 0.668f), Rect(0.22f, 0.30f, 0.82f, 0.80f))
/** «Учёба»: a desk by the window under a green lamp. */
internal val DESK = Room("desk", 1080f / 760f, Rect(0.19f, 0f, 0.83f, 0.43f), emptyList(), listOf(Halo(0.2644f, 0.44f, 0.30f, 0.20f), Halo(0.2644f, 0.52f, 0.52f, 0.13f)), Offset(0.505f, 0.78f), Rect(0.1f, 0.35f, 0.9f, 0.9f), cup = Offset(0.1986f, 0.785f), warm = Color(0xFF6FD49B))
/** «Каталог»: a round tower of books, the moon falls in through its eye. */
internal val TOWER = Room("tower", 1080f / 760f, null, emptyList(), listOf(0.99f to 0.593f to 1.21f, 0.80f to 0.616f to 0.81f, 0.642f to 0.625f to 0.64f, 0.50f to 0.627f to 0.6f, 0.358f to 0.625f to 0.64f, 0.20f to 0.616f to 0.81f, 0.01f to 0.593f to 1.21f, 0.94f to 0.209f to 1.08f, 0.779f to 0.3485f to 0.75f, 0.634f to 0.408f to 0.61f, 0.50f to 0.425f to 0.57f, 0.366f to 0.408f to 0.61f, 0.221f to 0.3485f to 0.75f, 0.06f to 0.209f to 1.08f,
    0.7605f to 0.117f to 0.7f, 0.627f to 0.2145f to 0.57f, 0.50f to 0.2425f to 0.54f, 0.373f to 0.2145f to 0.57f, 0.2395f to 0.117f to 0.7f).map { (p, k) -> Halo(p.first, p.second, 0.085f * k, 0.30f) }, Offset(0.5f, 0.69f), Rect(0.3f, 0.1f, 0.7f, 0.9f), beam = true)
/** «Книги»: a fireplace, an armchair, a shelf of one's own. */
internal val HEARTH = Room("hearth", 1080f / 760f, Rect(0.68f, 0.13f, 0.90f, 0.55f), listOf(Flame(0.405f, 0.765f, 0.150f, 2f), Flame(0.470f, 0.768f, 0.135f, 5f), Flame(0.437f, 0.775f, 0.205f, 0f, 5), Flame(0.3408f, 0.3785f, 0.034f, 7f), Flame(0.3135f, 0.3925f, 0.034f, 9f), Flame(0.5212f, 0.3863f, 0.034f, 11f)), listOf(Halo(0.437f, 0.70f, 0.42f, 0.34f), Halo(0.327f, 0.36f, 0.10f, 0.22f), Halo(0.521f, 0.36f, 0.09f, 0.20f)), Offset(0.437f, 0.70f), Rect(0.15f, 0.2f, 0.9f, 0.85f), cup = Offset(0.621f, 0.755f))

/** The page of one book: a niche in the wall, candles, ivy; [STAND] — where the thing shown stands in it, by its middle and its foot. */
internal val NICHE = Room("niche", 1080f / 1120f, null, listOf(Flame(0.2152f, 0.5990f, 0.066f, 3f), Flame(0.7690f, 0.6230f, 0.068f, 6f), Flame(0.8335f, 0.7305f, 0.060f, 10f)), listOf(Halo(0.2152f, 0.57f, 0.17f, 0.26f), Halo(0.769f, 0.59f, 0.17f, 0.26f), Halo(0.8335f, 0.70f, 0.13f, 0.22f)), Offset(0.5f, 0.6f), Rect(0.16f, 0.15f, 0.84f, 0.8f))
internal val STAND = Offset(0.5f, 0.852f)
/** Where there is nothing to do yet: the library's cat looks out of the window. */
internal val CAT = Room("cat", 1080f / 760f, Rect(0.56f, 0f, 1f, 0.13f), emptyList(), emptyList(), Offset(0.5f, 0.6f), Rect(0.15f, 0.1f, 0.95f, 0.9f))

/** What is behind the window: the hour, the moon as it is tonight, and a weather of its own for every day. */
internal class Sky(val now: LocalDateTime) {
    enum class Weather { CLEAR, SNOW, RAIN, CLOUDS }
    val hour = now.hour + now.minute / 60f
    /** 0 — new, 0.5 — full. */
    val moon = run { val d = now.toLocalDate().toEpochDay() + hour / 24.0 - 10962.76; ((d / 29.530588853) % 1.0).let { if (it < 0) it + 1 else it }.toFloat() }
    val weather = run { val dice = Fire.hash(now.toLocalDate().toEpochDay().toInt(), 17)
        when (now.monthValue) { 12, 1, 2 -> if (dice < 0.62f) Weather.SNOW else if (dice < 0.8f) Weather.CLOUDS else Weather.CLEAR
            3, 4, 5, 9, 10, 11 -> if (dice < 0.34f) Weather.RAIN else if (dice < 0.6f) Weather.CLOUDS else Weather.CLEAR
            else -> if (dice < 0.18f) Weather.RAIN else if (dice < 0.45f) Weather.CLOUDS else Weather.CLEAR } }
}

private fun DrawScope.sky(s: Sky, t: Float, dark: Boolean) {
    val w = size.width; val h = size.height
    // the colours of the hour: deep night, the blue before dawn, the gold of the morning and of the evening, the day
    val dusk = (1f - minOf(abs(s.hour - 7.5f), abs(s.hour - 18.5f)) / 2.2f).coerceIn(0f, 1f)
    val (top, low) = if (dark) lerp(Color(0xFF0A1230), Color(0xFF25265A), dusk) to lerp(Color(0xFF1F3561), Color(0xFF7C4A6B), dusk * 0.8f)
        else lerp(Color(0xFF6FA9DC), Color(0xFF8C9CCB), dusk) to lerp(Color(0xFFD5E8F3), Color(0xFFF7CFA4), dusk)
    val grey = when (s.weather) { Sky.Weather.CLEAR -> 0f; Sky.Weather.CLOUDS -> 0.35f; else -> 0.5f }; val fog = if (dark) Color(0xFF27324C) else Color(0xFFC9D3DB)
    drawRect(Brush.verticalGradient(listOf(lerp(top, fog, grey), lerp(low, fog, grey * 0.6f))))
    if (dark) {
        if (grey < 0.4f) for (i in 0 until 34) { val x = Fire.hash(i, 21) * w; val y = Fire.hash(i, 22) * h * 0.8f; val a = (0.45f + 0.5f * sin(t * (0.6f + Fire.hash(i, 23)) + i * 2f)).coerceIn(0.1f, 1f)
            drawCircle(Color.White.copy(alpha = a * (1f - grey * 1.6f)), w * (0.004f + 0.006f * Fire.hash(i, 24)), Offset(x, y)) }
        // the moon goes from left to right through the night
        val night = ((s.hour - 17f + 24f) % 24f / 15f).coerceIn(0f, 1f); val o = Offset(w * (0.24f + 0.52f * night), h * (0.44f - 0.20f * sin(night * 3.14f))); val r = w * 0.115f
        drawCircle(Brush.radialGradient(listOf(Color(0xFFCFE0FF).copy(alpha = 0.42f), Color.Transparent), o, r * 3.4f), r * 3.4f, o)
        drawCircle(Color(0xFF3A4870), r, o)
        val lit = Path().apply { val k = cos(s.moon * 2 * Math.PI).toFloat()         // the edge of the shadow: an ellipse from -r to r
            val disc = Path().apply { addOval(Rect(o, r)) }; val half = Path().apply { addRect(if (s.moon < 0.5f) Rect(o.x, o.y - r, o.x + r, o.y + r) else Rect(o.x - r, o.y - r, o.x, o.y + r)) }
            val side = Path().apply { op(disc, half, PathOperation.Intersect) }; val oval = Path().apply { addOval(Rect(o.x - r * abs(k), o.y - r, o.x + r * abs(k), o.y + r)) }
            op(side, oval, if (k > 0) PathOperation.Difference else PathOperation.Union) }
        drawPath(lit, Brush.radialGradient(listOf(Color(0xFFFDFBF0), Color(0xFFDCE4F4)), o - Offset(r * 0.3f, r * 0.3f), r * 1.8f))
        for ((dx, dy, q) in listOf(Triple(-0.3f, -0.2f, 0.2f), Triple(0.25f, 0.3f, 0.26f), Triple(0.1f, -0.42f, 0.14f))) drawPath(Path().apply { op(lit, Path().apply { addOval(Rect(o + Offset(r * dx, r * dy), r * q)) }, PathOperation.Intersect) }, Color(0xFFB9C4DC).copy(alpha = 0.55f))
    }
    if (s.weather != Sky.Weather.CLEAR || !dark) for (i in 0 until if (s.weather == Sky.Weather.CLEAR) 3 else 7) {
        val v = 0.006f + 0.006f * Fire.hash(i, 31); val x = ((Fire.hash(i, 32) + t * v) % 1f) * w * 1.8f - w * 0.4f; val y = h * (0.12f + 0.55f * Fire.hash(i, 33)); val rx = w * (0.22f + 0.2f * Fire.hash(i, 34)); val c = if (dark) Color(0xFF4A5878) else Color.White
        for (j in 0..3) { val o = Offset(x + rx * (j - 1.5f) * 0.45f, y + rx * 0.08f * (j % 2)); val r = rx * (0.34f + 0.1f * ((j + i) % 3)); drawCircle(Brush.radialGradient(listOf(c.copy(alpha = if (dark) 0.20f else 0.55f), Color.Transparent), o, r), r, o) }
    }
    if (s.weather == Sky.Weather.SNOW) for (i in 0 until 90) { val deep = Fire.hash(i, 41); val v = 0.05f + 0.07f * deep; val k = (Fire.hash(i, 42) + t * v) % 1f
        val x = ((Fire.hash(i, 43) + 0.05f * sin(t * (0.5f + deep) + i) + 1f) % 1f) * w; drawCircle(Color.White.copy(alpha = 0.35f + 0.6f * deep), w * (0.006f + 0.010f * deep), Offset(x, k * h * 1.05f)) }
    if (s.weather == Sky.Weather.RAIN) for (i in 0 until 60) { val v = 0.9f + 0.7f * Fire.hash(i, 51); val k = (Fire.hash(i, 52) + t * v) % 1f; val x = Fire.hash(i, 53) * w * 1.1f - k * w * 0.06f; val l = h * 0.05f
        drawLine(Color(0xFFBFD3F2).copy(alpha = if (dark) 0.35f else 0.5f), Offset(x, k * h), Offset(x - w * 0.006f, k * h + l), w * 0.004f) }
}

/**
 * A room, alive: the sky behind its window, its fire that lights the walls, sparks and dust in the light.
 * [lit] — the torch burns (the day counts); [floor] — the colour of the page the picture melts into: a dark one gives the
 * night room, a light one — the day's. [dive] 0…1 — the eye goes in, toward the open book. [scroll] — pixels the page has gone
 * up. [crop] — which part of the picture is kept when there is no room for all of it: 0 — its top, 1 — its bottom.
 */
@Composable
internal fun LivingHall(lit: Boolean, floor: Color, modifier: Modifier = Modifier, room: Room = HALL, fade: Float = 0.70f, crop: Float = 0.68f, rise: Float = 0f, dive: () -> Float = { 0f }, scroll: () -> Float = { 0f }) {
    val dark = floor.luminance() < 0.5f; val live = rememberLive(); val t by rememberClock(live); val tilt by rememberTilt(live)
    val base by rememberPic(room.pic + if (dark) "_night" else "_day"); val fireA by rememberPic(room.pic + "_fire_a"); val fireB by rememberPic(room.pic + "_fire_b"); val sheet by rememberPic("fire")
    val sky = remember { Sky(LocalDateTime.now()) }
    // the fire is lit before one's eyes: first the moon alone, then the flame takes hold
    val glow = remember { Animatable(if (lit && (!live || Lit.seen)) 1f else 0f) }; val ready = base != null && fireA != null
    LaunchedEffect(lit, ready) { if (!ready) return@LaunchedEffect
        if (!lit) { Lit.seen = false; glow.animateTo(0f, tween(900)) } else { if (glow.value < 1f) { if (live) { delay(260); glow.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 46f)) } else glow.snapTo(1f) }; Lit.seen = true } }
    val come by animateFloatAsState(if (base != null) 1f else 0f, tween(if (Pics.now(room.pic + if (dark) "_night" else "_day") != null) 160 else 420), label = "hall")
    Canvas(modifier.semantics { contentDescription = if (lit) "Факел горит" else "Факел не горит" }) {
        drawRect(floor); val b = base ?: return@Canvas; val w = size.width; val h = size.height
        // a little larger than the screen: there is room to sway by the tilt
        val pw = maxOf(w * 1.05f, h * 1.02f * room.ratio); val ph = pw / room.ratio; val d = dive()
        val left = (w - pw) / 2 + tilt.x * w * 0.020f; val top = -(ph - h).coerceAtLeast(0f) * crop - ph * 0.010f - tilt.y * w * 0.012f + scroll() * 0.42f
        val all = IntSize(pw.toInt() + 1, ph.toInt() + 1); val g = glow.value.coerceIn(0f, 1.25f)
        // (it ends a little above the edge, where it has melted already: at the very end of a gradient the emulator leaves one row
        // unpainted, and the picture showed through it as a hair line)
        clipRect(bottom = h - 2.dp.toPx()) { scale(1f + d * d * 5.2f, 1f + d * d * 5.2f, Offset(left + room.eye.x * pw, top + room.eye.y * ph)) { translate(left, top) {
            room.window?.let { q -> val r = Rect(q.left * pw, q.top * ph, q.right * pw, q.bottom * ph)
                clipRect(r.left, r.top, r.right, r.bottom) { translate(r.left - tilt.x * w * 0.014f, r.top) { inSize(Size(r.width, r.height)) { sky(sky, t, dark) } } } }
            drawImage(b, dstSize = all, alpha = come, filterQuality = FilterQuality.Medium)
            // the fire's light: two pictures of it, one flows into the other, and the shadows sway
            val p = (if (live) 0.16f + 0.84f * Fire.light(t) else 0.97f) * g * (if (dark) 1f else 0.50f); val m = if (live) 0.5f + 0.34f * sin(t * 2.3f) + 0.16f * sin(t * 5.1f + 1f) else 0.4f
            fireA?.let { drawImage(it, dstSize = all, alpha = (p * (1f - m * 0.55f)).coerceIn(0f, 1f), blendMode = BlendMode.Screen, filterQuality = FilterQuality.Medium) }
            fireB?.let { drawImage(it, dstSize = all, alpha = (p * m * 0.60f).coerceIn(0f, 1f), blendMode = BlendMode.Screen, filterQuality = FilterQuality.Medium) }
            // the moon, or the sun, comes down in a shaft
            if (room.beam) { val c = if (dark) Color(0xFF9DB9EA) else Color(0xFFFFF3D6); val k = (if (dark) 0.30f else 0.34f) * (0.94f + 0.06f * sin(t * 0.7f))
                for ((u, f) in listOf(1f to 0.5f, 0.72f to 0.6f, 0.45f to 0.6f)) drawPath(Path().apply { moveTo(pw * (0.5f - 0.115f * u), 0f); lineTo(pw * (0.5f + 0.115f * u), 0f); lineTo(pw * (0.5f + 0.150f * u), ph * 0.90f); lineTo(pw * (0.5f - 0.150f * u), ph * 0.90f); close() },
                    Brush.verticalGradient(0f to c.copy(alpha = k * f), 0.6f to c.copy(alpha = k * f * 0.45f), 1f to Color.Transparent, startY = 0f, endY = ph * 0.90f), blendMode = BlendMode.Screen) }
            // dust in the light of the window and of the fire
            if (live) for (i in 0 until 26) { val v = 0.010f + 0.014f * Fire.hash(i, 61); val x = (Fire.hash(i, 62) + t * v * (if (i % 2 == 0) 1 else -1) + 2f) % 1f; val y = (Fire.hash(i, 63) - t * v * 0.6f + 20f) % 1f
                val a = (0.5f + 0.5f * sin(t * (0.5f + Fire.hash(i, 64)) + i)) * sin(x * 3.14f) * sin(y * 3.14f); val o = Offset((room.air.left + room.air.width * x) * pw, (room.air.top + room.air.height * y) * ph)
                drawCircle((if (i % 3 == 0 && g > 0.5f) Color(0xFFFFC98A) else if (dark) Color(0xFFBFD0FF) else Color.White).copy(alpha = 0.34f * a), w * (0.0016f + 0.0022f * Fire.hash(i, 65)), o, blendMode = BlendMode.Plus) }
            // steam over the cup
            room.cup?.let { q -> for (i in 0..2) { val k = (t * 0.22f + i / 3f) % 1f; val x = q.x * pw + w * (0.008f * sin(t * 1.1f + i * 2f + k * 5f)); val y = q.y * ph - k * w * 0.13f; val r = w * (0.010f + 0.026f * k); val a = (if (k < 0.2f) k / 0.2f else (1f - k) / 0.8f) * (if (dark) 0.13f else 0.34f); drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color.Transparent), Offset(x, y), r), r, Offset(x, y)) } }
            // the flames themselves, and the lamps that only glow
            if (g > 0.01f) with(Fire) {
                for ((i, l) in room.halos.withIndex()) halo(Offset(l.x * pw, l.y * ph), l.r * ph, l.power * (if (dark) 1f else 0.6f) * light(t, 1f + i) * g, room.warm)
                for (f in room.flames) { val root = Offset(f.x * pw, f.y * ph); val tall = f.tall * ph; if (f.sparks > 0 && room.halos.size < 3) halo(root - Offset(0f, tall * 0.42f), tall * 3.3f, (if (dark) 0.95f else 0.5f) * light(t) * g)
                    flame(sheet, root, tall, t, f.seed, grow = g); if (live && f.sparks > 0) sparks(root, tall, t, f.sparks, g) }
            }
        } } }
        // it melts into the page (with [rise] — at its top too)
        if (rise > 0f) drawRect(Brush.verticalGradient(0f to floor, rise * 0.35f to floor.copy(alpha = 0.86f), rise to floor.copy(alpha = 0f)))
        drawRect(Brush.verticalGradient(0f to (if (dark) Color(0x59000000) else Color(0x73FFFFFF)), 0.13f to (if (dark) Color.Transparent else Color(0x00FFFFFF)), fade to floor.copy(alpha = 0f), fade + (1f - fade) * 0.55f to floor.copy(alpha = if (dark) 0.80f else 0.86f), 1f to floor))
    }
}
/** Whether the fire has been lit before the eyes already: it is lit once, not on every screen anew. */
internal object Lit { @Volatile var seen = false }

/** Draws as if the canvas were of [s]. */
internal inline fun DrawScope.inSize(s: Size, block: DrawScope.() -> Unit) { val old = drawContext.size; drawContext.size = s; try { block() } finally { drawContext.size = old } }
