package com.brahmadeo.supertonic.tts.ui.art

import android.content.Context
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.brahmadeo.supertonic.tts.ui.MedalArt
import com.brahmadeo.supertonic.tts.utils.MedalShape
import com.brahmadeo.supertonic.tts.utils.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * EchoReaderTAT, 5.0: the medals. The rims are cast in the workshop (tools/art/medal.py: bronze, silver, gold, rose gold,
 * platinum; eight shapes), the enamel is of any colour, the figure lies on it in the same metal. One drawing for the
 * collection, the notification and the picture to send.
 */
internal object Medals {
    private class Metal(val deep: Color, val body: Color, val gleam: Color)
    private fun metal(t: Tier) = when (t) {
        Tier.COMMON -> Metal(Color(0xFF8A4A22), Color(0xFFCB8650), Color(0xFFFFDDB6)); Tier.RARE -> Metal(Color(0xFF7F8C98), Color(0xFFCBD5DD), Color(0xFFFFFFFF)); Tier.EPIC -> Metal(Color(0xFFA8741F), Color(0xFFE9B94F), Color(0xFFFFF1C4))
        Tier.LEGEND -> Metal(Color(0xFFB0533A), Color(0xFFF3A278), Color(0xFFFFE8D8)); Tier.PLATINUM -> Metal(Color(0xFF7F92C6), Color(0xFFD5EAF3), Color(0xFFFFFFFF)) }

    private val mem = object : LruCache<String, ImageBitmap>(14 * 1024 * 1024) { override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 }
    fun key(px: Int, l: MedalArt.Look) = l.key + "|" + px
    fun now(px: Int, l: MedalArt.Look): ImageBitmap? = mem.get(key(px, l))
    /** (for the notification and the picture to send: one that an ordinary canvas can take) */
    fun bitmap(c: Context, px: Int, l: MedalArt.Look): android.graphics.Bitmap = make(c, px, l).asAndroidBitmap()

    fun make(c: Context, size: Int, l: MedalArt.Look): ImageBitmap {
        val px = size.coerceIn(16, 1024); now(px, l)?.let { return it }
        val kind = if (l.locked) "locked" else l.tier.name.lowercase(); val shape = l.shape.name.lowercase(); val high = !l.locked && l.tier >= Tier.LEGEND
        val rim = Pics.soft(c, "medal/${kind}_$shape"); val face = Pics.soft(c, "medal/face_$shape"); val wreath = if (high) Pics.soft(c, "medal/${kind}_laurel") else null; val figure = Glyphs.path(c, l.icon)
        val out = ImageBitmap(px, px); CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(out), Size(px.toFloat(), px.toFloat())) { medal(l, rim, face, wreath, figure, high) }
        mem.put(key(px, l), out); return out
    }

    private fun DrawScope.medal(l: MedalArt.Look, rim: ImageBitmap?, face: ImageBitmap?, wreath: ImageBitmap?, figure: Path, high: Boolean) {
        val all = IntSize(size.width.toInt(), size.height.toInt()); val u = size.width / 100f
        wreath?.let { drawImage(it, dstSize = all, filterQuality = FilterQuality.High) }
        scale(if (high) 0.82f else 1f, if (high) 0.82f else 1f, Offset(50 * u, 48 * u)) {
            // the shadow under it
            for (i in 1..3) translate(0f, i * 0.9f * u) { drawImage(rim ?: return@translate, dstSize = all, colorFilter = ColorFilter.tint(Color.Black), alpha = 0.14f) }
            val field = Path().apply { addPath(outline(l.shape, 0.868f, u)) }; val base = if (l.locked) Color(0xFF4A4D50) else Color(l.color)
            if (face != null) drawImage(face, dstSize = all, colorFilter = ColorFilter.tint(shade(base, 1.14f), BlendMode.Modulate), filterQuality = FilterQuality.High) else drawPath(field, base)
            clipPath(field) {
                drawRect(Brush.radialGradient(0f to Color.White.copy(alpha = if (l.locked) 0.10f else 0.30f), 0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.34f), center = Offset(37 * u, 27 * u), radius = 72 * u))
                // rays engraved under the enamel
                val rays = Path(); for (i in 0 until 20) { val a = 2 * PI * i / 20; val b = a + PI / 20; rays.moveTo(50 * u, 50 * u); rays.lineTo((50 + 70 * cos(a)).toFloat() * u, (50 + 70 * sin(a)).toFloat() * u); rays.lineTo((50 + 70 * cos(b)).toFloat() * u, (50 + 70 * sin(b)).toFloat() * u); rays.close() }
                drawPath(rays, Color.White.copy(alpha = if (l.locked) 0.03f else 0.075f))
            }
            // the figure in relief: its shadow, its lit edge, itself
            val k = 45f / 512f * u; val x = 27.5f * u; val y = (if (l.shape == MedalShape.GEM) 21.5f else 27f) * u
            fun fig(dx: Float, dy: Float, brush: Brush, a: Float) = translate(x + dx * u, y + dy * u) { scale(k, k, Offset.Zero) { drawPath(figure, brush, alpha = a) } }
            fun flat(c: Color) = Brush.linearGradient(listOf(c, c))
            if (l.locked) { fig(0.5f, 0.7f, flat(Color.White), 0.10f); fig(0f, 0f, flat(Color(0xFF2E3032)), 0.85f) }
            else { val m = metal(l.tier); for (i in 1..3) fig(0.5f * i, 0.8f * i, flat(Color.Black), 0.20f); fig(-0.45f, -0.55f, flat(m.gleam), 0.95f); fig(0f, 0f, Brush.linearGradient(0f to m.gleam, 0.42f to m.body, 0.75f to m.deep, 1f to m.body, start = Offset(60f, 20f), end = Offset(420f, 500f)), 1f) }
            // the gloss of the enamel
            clipPath(field) { drawOval(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (l.locked) 0.07f else 0.26f), Color.Transparent), 6 * u, 47 * u), Offset(-8 * u, -28 * u), Size(116 * u, 74 * u)) }
            rim?.let { drawImage(it, dstSize = all, filterQuality = FilterQuality.High) }
        }
        // the rarity in stones on the lower edge
        if (!l.locked) { val n = l.tier.ordinal + 1; val gem = Color(MedalArt.tierColor(l.tier)); val m = metal(l.tier); val cy = (if (high) 90.5f else if (l.shape == MedalShape.GEM) 93.5f else 92f) * u
            for (i in 0 until n) { val cx = (50f + (i - (n - 1) / 2f) * 8.6f) * u; fun stone(r: Float) = Path().apply { moveTo(cx, cy - r * u); lineTo(cx + r * u, cy); lineTo(cx, cy + r * u); lineTo(cx - r * u, cy); close() }
                translate(0f, 0.7f * u) { drawPath(stone(4.9f), Color.Black.copy(alpha = 0.35f)) }; drawPath(stone(4.7f), Brush.linearGradient(listOf(m.gleam, m.deep), Offset(cx - 4 * u, cy - 4 * u), Offset(cx + 4 * u, cy + 4 * u)))
                // four facets, each lit its own way
                val r = 3.3f * u; for ((q, v) in listOf(Triple(0f, -r, -r) to 1.75f, Triple(0f, -r, r) to 1.15f, Triple(0f, r, -r) to 0.85f, Triple(0f, r, r) to 0.55f)) drawPath(Path().apply { moveTo(cx, cy); lineTo(cx, cy + q.second); lineTo(cx + q.third, cy); close() }, shade(gem, v)) } }
    }

    // ------------------------------------------------------------------ outlines (in a field of 100), the same as in the workshop

    /** The outline drawn smaller about the middle, in units of [u]. */
    fun outline(s: MedalShape, k: Float, u: Float): Path { fun x(v: Float) = (50 + (v - 50) * k) * u
        fun poly(pts: List<Pair<Float, Float>>, r: Float) = Path().apply { for (i in pts.indices) { val a = pts[(i + pts.size - 1) % pts.size]; val b = pts[i]; val c = pts[(i + 1) % pts.size]
            fun toward(q: Pair<Float, Float>): Pair<Float, Float> { val dx = q.first - b.first; val dy = q.second - b.second; val t = minOf(r / kotlin.math.hypot(dx, dy), 0.5f); return b.first + dx * t to b.second + dy * t }
            val p = toward(a); val e = toward(c); if (i == 0) moveTo(x(p.first), x(p.second)) else lineTo(x(p.first), x(p.second)); quadraticTo(x(b.first), x(b.second), x(e.first), x(e.second)) }; close() }
        fun ring(n: Int, rad: (Int) -> Float) = (0 until n).map { i -> val a = -PI / 2 + 2 * PI * i / n; (50 + rad(i) * cos(a)).toFloat() to (50 + rad(i) * sin(a)).toFloat() }
        fun curve(f: (Path, (Float) -> Float) -> Unit) = Path().apply { f(this, ::x); close() }
        return when (s) {
            MedalShape.HEX -> poly(ring(6) { 42f }, 9f); MedalShape.ROUND -> Path().apply { addOval(Rect(x(11f), x(11f), x(89f), x(89f))) }; MedalShape.STAR -> poly(ring(24) { if (it % 2 == 0) 43f else 37f }, 4f)
            MedalShape.GEM -> poly(listOf(30f to 11f, 70f to 11f, 89f to 38f, 50f to 90f, 11f to 38f), 5f); MedalShape.BOOK -> poly(listOf(17f to 10f, 83f to 10f, 83f to 90f, 17f to 90f), 9f)
            MedalShape.SHIELD -> curve { p, q -> p.moveTo(q(50f), q(8f)); p.cubicTo(q(60f), q(15f), q(73f), q(18f), q(86f), q(17f)); p.cubicTo(q(89f), q(48f), q(80f), q(77f), q(50f), q(92f)); p.cubicTo(q(20f), q(77f), q(11f), q(48f), q(14f), q(17f)); p.cubicTo(q(27f), q(18f), q(40f), q(15f), q(50f), q(8f)) }
            MedalShape.CREST -> curve { p, q -> p.moveTo(q(27f), q(11f)); p.lineTo(q(73f), q(11f)); p.quadraticTo(q(75f), q(25f), q(89f), q(27f)); p.lineTo(q(89f), q(73f)); p.quadraticTo(q(75f), q(75f), q(73f), q(89f)); p.lineTo(q(27f), q(89f)); p.quadraticTo(q(25f), q(75f), q(11f), q(73f)); p.lineTo(q(11f), q(27f)); p.quadraticTo(q(25f), q(25f), q(27f), q(11f)) }
            MedalShape.FLAME -> curve { p, q -> p.moveTo(q(52f), q(5f)); p.cubicTo(q(56f), q(21f), q(72f), q(23f), q(79f), q(38f)); p.cubicTo(q(91f), q(65f), q(76f), q(93f), q(50f), q(93f)); p.cubicTo(q(24f), q(93f), q(9f), q(65f), q(21f), q(38f)); p.cubicTo(q(25f), q(29f), q(33f), q(27f), q(35f), q(19f)); p.cubicTo(q(43f), q(20f), q(50f), q(14f), q(52f), q(5f)) }
        } }
}

/** A medal at [size]. [shine] 0…1 — a band of light crossing it (below 0 — none); the rarest shine with a rainbow. */
@Composable
internal fun Medal(look: MedalArt.Look, size: Dp, description: String?, modifier: Modifier = Modifier, shine: () -> Float = { -1f }) {
    val c = LocalContext.current; val px = with(LocalDensity.current) { size.roundToPx() }.coerceIn(16, 1024)
    val img by produceState(Medals.now(px, look), look.key, px) { value = Medals.now(px, look) ?: withContext(Dispatchers.Default) { Medals.make(c, px, look) } }
    val come by animateFloatAsState(if (img != null) 1f else 0f, tween(if (Medals.now(px, look) != null) 0 else 200), label = "medal")
    Canvas(modifier.size(size).let { m -> if (description != null) m.semantics { contentDescription = description } else m }) {
        val i = img ?: return@Canvas; drawImage(i, dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()), alpha = come)
        val k = shine(); if (look.locked || k !in 0f..1f) return@Canvas
        val w = this.size.width; val x = (-0.7f + 2.1f * k) * w; val rare = look.tier >= Tier.LEGEND
        drawIntoCanvas { cv -> cv.saveLayer(Rect(0f, 0f, w, w), Paint()); drawRect(if (rare) Brush.linearGradient(listOf(Color.Transparent, Color(0x66FF6FA8), Color(0x88FFE27A), Color(0xAA7DF5D0), Color(0x8879B8FF), Color(0x66C58BFF), Color.Transparent), Offset(x, 0f), Offset(x + w * 0.60f, w * 0.26f)) else Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.62f), Color.Transparent), Offset(x, 0f), Offset(x + w * 0.36f, w * 0.16f)))
            drawImage(i, dstSize = IntSize(w.toInt(), w.toInt()), blendMode = BlendMode.DstIn); cv.restore() }
    }
}
