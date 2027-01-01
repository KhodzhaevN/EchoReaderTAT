package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.sin

/** The fire of the torches: forty drawn frames that close into a loop (assets/art/fire.webp, made by tools/art/fire.py). */
internal object Fire {
    const val FRAMES = 40; private const val COLS = 8; private const val FPS = 22f
    private const val W = 176; private const val H = 264
    /** Where the root of the flame is in a frame, and how tall a usual flame is, in shares of the frame's height. */
    private const val ROOT = 0.93f; private const val TALL = 0.80f
    /** How bright each frame is, per cent: the walls are lit by the same fire. */
    private val LIGHT = intArrayOf(98, 99, 100, 100, 99, 97, 95, 94, 92, 90, 89, 88, 86, 85, 84, 82, 80, 79, 78, 78, 79, 80, 82, 84, 86, 87, 87, 85, 83, 80, 79, 79, 80, 81, 83, 85, 88, 90, 93, 95)
    val EMBER = Color(0xFFD9662B); val FLAME = Color(0xFFF4A63A); val HEART = Color(0xFFFFE3A3)

    /** The light at [t] seconds, about 0.75…1: the frame's own and two slow breaths that never meet. */
    fun light(t: Float, seed: Float = 0f): Float { val k = (t * FPS + seed * 13f) % FRAMES; val i = k.toInt().coerceIn(0, FRAMES - 1); val a = LIGHT[i]; val b = LIGHT[(i + 1) % FRAMES]
        return (a + (b - a) * (k - i)) / 100f * (0.965f + 0.035f * sin(t * 7.3f + seed)) * (0.975f + 0.025f * sin(t * 2.9f + seed * 2)) }

    /** The flame standing on [root], [tall] pixels high; [grow] 0…1 — as it is being lit. */
    fun DrawScope.flame(sheet: ImageBitmap?, root: Offset, tall: Float, t: Float, seed: Float = 0f, grow: Float = 1f, alpha: Float = 1f) {
        if (sheet == null || grow <= 0.01f) return
        val kx = sheet.width / (COLS * W).toFloat(); val i = ((t * FPS + seed * 13f).toInt() % FRAMES + FRAMES) % FRAMES
        val h = tall / TALL * grow; val w = tall / TALL * W / H * (0.55f + 0.45f * grow)
        drawImage(sheet, IntOffset(((i % COLS) * W * kx).toInt(), ((i / COLS) * H * kx).toInt()), IntSize((W * kx).toInt(), (H * kx).toInt()),
            IntOffset((root.x - w / 2).toInt(), (root.y - h * ROOT).toInt()), IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)), alpha = alpha.coerceIn(0f, 1f), filterQuality = FilterQuality.Medium)
    }

    /** The light around it. */
    fun DrawScope.halo(at: Offset, r: Float, power: Float, color: Color = FLAME) {
        if (power <= 0.01f) return
        drawCircle(Brush.radialGradient(0f to color.copy(alpha = 0.55f * power), 0.22f to color.copy(alpha = 0.26f * power), 0.55f to EMBER.copy(alpha = 0.08f * power), 1f to Color.Transparent, center = at, radius = r), r, at, blendMode = BlendMode.Plus)
    }

    /** Sparks that fly up from [root]; each lives its own two or three seconds and needs no memory. */
    fun DrawScope.sparks(root: Offset, tall: Float, t: Float, n: Int = 9, power: Float = 1f) {
        for (i in 0 until n) {
            val life = 1.7f + hash(i, 1) * 1.6f; val a = t / life + hash(i, 2); val k = a % 1f; val turn = a.toInt(); val side = hash(i * 7 + turn, 3) - 0.5f
            val x = root.x + tall * (side * 0.35f + side * k * 0.9f + 0.10f * sin(k * 6f + i)); val y = root.y - tall * (0.45f + k * (1.2f + hash(i + turn, 4) * 0.9f))
            val f = (if (k < 0.12f) k / 0.12f else (1f - k) / 0.88f) * power; val r = tall * (0.010f + 0.010f * hash(i, 5))
            val o = Offset(x, y); drawCircle(Brush.radialGradient(listOf(FLAME.copy(alpha = 0.5f * f), Color.Transparent), o, r * 4.5f), r * 4.5f, o, blendMode = BlendMode.Plus); drawCircle(HEART.copy(alpha = 0.9f * f), r * 0.85f, o)
        }
    }
    fun hash(a: Int, b: Int): Float { var h = a * 374761393 + b * 668265263; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 0x7fffff) / 8388607f }
}

/** The torch by itself: a living flame on its stick; out — an ember under the ash and a thread of smoke. */
@Composable
internal fun Torch(size: Dp, lit: Boolean, modifier: Modifier = Modifier) {
    val sheet by rememberPic("fire"); val t by rememberClock(rememberLive())
    Canvas(modifier.size(size).semantics { contentDescription = if (lit) "Факел горит" else "Факел не горит" }) {
        val w = this.size.width; val h = this.size.height; val x = w * 0.5f
        drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF4A3018), Color(0xFF8A6238), Color(0xFF3A2512)), w * 0.43f, w * 0.57f), Offset(w * 0.44f, h * 0.64f), Size(w * 0.12f, h * 0.35f), androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
        drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF26201B), Color(0xFF5C534A), Color(0xFF1C1713)), w * 0.35f, w * 0.65f), Offset(w * 0.37f, h * 0.60f), Size(w * 0.26f, h * 0.10f), androidx.compose.ui.geometry.CornerRadius(w * 0.03f))
        if (!lit) {
            val a = 0.5f + 0.5f * sin(t * 2.1f); val b = 0.5f + 0.5f * sin(t * 1.3f + 1f)
            drawOval(Color(0xFF3A3029), Offset(w * 0.38f, h * 0.42f), Size(w * 0.24f, h * 0.20f))
            drawCircle(Fire.EMBER.copy(alpha = 0.45f + 0.4f * a), w * 0.045f, Offset(w * 0.46f, h * 0.53f)); drawCircle(Fire.EMBER.copy(alpha = 0.75f - 0.4f * a), w * 0.03f, Offset(w * 0.55f, h * 0.48f))
            drawPath(Path().apply { moveTo(x, h * 0.42f); cubicTo(w * (0.38f + 0.04f * b), h * 0.31f, w * (0.62f - 0.04f * b), h * 0.19f, w * (0.48f + 0.05f * a), h * 0.05f) }, Color(0xFFB6A999).copy(alpha = 0.32f), style = Stroke(w * 0.03f, cap = StrokeCap.Round))
            return@Canvas
        }
        with(Fire) { halo(Offset(x, h * 0.40f), w * 0.62f, 0.75f * light(t)); flame(sheet, Offset(x, h * 0.625f), h * 0.56f, t) }
    }
}

/** One turn of a wave, for the drawings. */
internal fun wave(t: Float, period: Float, shift: Float = 0f) = sin((t / period + shift) * 2f * PI.toFloat())
