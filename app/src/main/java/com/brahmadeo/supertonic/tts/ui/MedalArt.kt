package com.brahmadeo.supertonic.tts.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.brahmadeo.supertonic.tts.utils.MedalShape
import com.brahmadeo.supertonic.tts.utils.Tier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * EchoReaderTAT: the medals, drawn: a metal rim by rarity (bronze, silver, gold, rose gold with laurels, platinum),
 * enamel in the series' (or the book cover's) colour, a relief figure, a gloss. One drawing for the
 * collection, the notification and the picture to share. The figures: game-icons.net (CC BY 3.0, see THIRD_PARTY.md).
 */
object MedalArt {
    class Look(val shape: MedalShape, val color: Int, val tier: Tier, val icon: String, val locked: Boolean = false) {
        val key get() = "$shape|$color|$tier|$icon|$locked"
    }

    private val icons = HashMap<String, String>()
    private val paths = HashMap<String, Path>()

    /** The figures' outlines («name TAB path» by lines), read once. */
    @Synchronized fun load(lines: Sequence<String>) {
        if (icons.isEmpty()) for (l in lines) { val t = l.indexOf('\t'); if (t > 0) icons[l.substring(0, t)] = l.substring(t + 1) }
    }
    val loaded get() = icons.isNotEmpty()

    @Synchronized internal fun icon(name: String): Path = paths.getOrPut(name) { parse(icons[name] ?: icons["uncertainty"] ?: "") }

    /** The asset's own simple form: M, L, Q, C with absolute whole numbers, Z. */
    fun parse(d: String): Path {
        val p = Path()
        val n = FloatArray(6)
        var i = 0
        while (i < d.length) {
            val cmd = d[i++]
            var k = 0
            while (i < d.length && !d[i].isLetter()) {
                if (d[i] == ' ') { i++; continue }
                val neg = d[i] == '-'; if (neg) i++
                var v = 0
                while (i < d.length && d[i].isDigit()) v = v * 10 + (d[i++] - '0')
                if (k < 6) n[k++] = (if (neg) -v else v).toFloat()
            }
            when (cmd) {
                'M' -> p.moveTo(n[0], n[1]); 'L' -> p.lineTo(n[0], n[1]); 'Q' -> p.quadTo(n[0], n[1], n[2], n[3])
                'C' -> p.cubicTo(n[0], n[1], n[2], n[3], n[4], n[5]); 'Z' -> p.close()
            }
        }
        return p
    }

    // ------------------------------------------------------------------ outlines (in a 100 × 100 field)

    private fun poly(pts: List<Pair<Float, Float>>, r: Float): Path {
        val p = Path()
        for (i in pts.indices) {
            val a = pts[(i + pts.size - 1) % pts.size]; val b = pts[i]; val c = pts[(i + 1) % pts.size]
            fun toward(q: Pair<Float, Float>): Pair<Float, Float> {
                val dx = q.first - b.first; val dy = q.second - b.second
                val len = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                val k = minOf(r / len, 0.5f)
                return b.first + dx * k to b.second + dy * k
            }
            val s = toward(a); val e = toward(c)
            if (i == 0) p.moveTo(s.first, s.second) else p.lineTo(s.first, s.second)
            p.quadTo(b.first, b.second, e.first, e.second)
        }
        p.close()
        return p
    }
    private fun ring(n: Int, start: Double, radius: (Int) -> Float) = (0 until n).map { i ->
        val a = start + 2 * PI * i / n; (50 + radius(i) * cos(a)).toFloat() to (50 + radius(i) * sin(a)).toFloat() }

    fun outline(s: MedalShape): Path = when (s) {
        MedalShape.HEX -> poly(ring(6, -PI / 2) { 42f }, 9f)
        MedalShape.ROUND -> Path().apply { addCircle(50f, 50f, 39f, Path.Direction.CW) }
        MedalShape.STAR -> poly(ring(24, -PI / 2) { if (it % 2 == 0) 43f else 37f }, 4f)
        MedalShape.GEM -> poly(listOf(30f to 11f, 70f to 11f, 89f to 38f, 50f to 90f, 11f to 38f), 5f)
        MedalShape.BOOK -> Path().apply { addRoundRect(RectF(17f, 10f, 83f, 90f), 9f, 9f, Path.Direction.CW) }
        MedalShape.SHIELD -> Path().apply {
            moveTo(50f, 8f); cubicTo(60f, 15f, 73f, 18f, 86f, 17f); cubicTo(89f, 48f, 80f, 77f, 50f, 92f)
            cubicTo(20f, 77f, 11f, 48f, 14f, 17f); cubicTo(27f, 18f, 40f, 15f, 50f, 8f); close() }
        MedalShape.CREST -> Path().apply {
            moveTo(27f, 11f); lineTo(73f, 11f); quadTo(75f, 25f, 89f, 27f); lineTo(89f, 73f); quadTo(75f, 75f, 73f, 89f)
            lineTo(27f, 89f); quadTo(25f, 75f, 11f, 73f); lineTo(11f, 27f); quadTo(25f, 25f, 27f, 11f); close() }
        MedalShape.FLAME -> Path().apply {
            moveTo(52f, 5f); cubicTo(56f, 21f, 72f, 23f, 79f, 38f); cubicTo(91f, 65f, 76f, 93f, 50f, 93f)
            cubicTo(24f, 93f, 9f, 65f, 21f, 38f); cubicTo(25f, 29f, 33f, 27f, 35f, 19f); cubicTo(43f, 20f, 50f, 14f, 52f, 5f); close() }
    }

    // ------------------------------------------------------------------ metals

    private fun metal(t: Tier): IntArray = when (t) {
        Tier.COMMON -> intArrayOf(0xFFF3C79C.toInt(), 0xFFB4713C.toInt(), 0xFF7A4520.toInt(), 0xFFD59A66.toInt(), 0xFF6B3A19.toInt())
        Tier.RARE -> intArrayOf(0xFFFFFFFF.toInt(), 0xFFAEB9C3.toInt(), 0xFF6C7883.toInt(), 0xFFDCE4EA.toInt(), 0xFF5D6872.toInt())
        Tier.EPIC -> intArrayOf(0xFFFFF3C2.toInt(), 0xFFE2AE3A.toInt(), 0xFF9A6A12.toInt(), 0xFFFBD978.toInt(), 0xFF87590B.toInt())
        Tier.LEGEND -> intArrayOf(0xFFFFE9D6.toInt(), 0xFFF0925E.toInt(), 0xFFA33A3A.toInt(), 0xFFFFC78A.toInt(), 0xFF8A2B45.toInt())
        Tier.PLATINUM -> intArrayOf(0xFFFFFFFF.toInt(), 0xFFB9E6EC.toInt(), 0xFF7C8FC4.toInt(), 0xFFEAF6FF.toInt(), 0xFF8A79C0.toInt())
    }
    private val LOCKED = intArrayOf(0xFF9BA1A3.toInt(), 0xFF6D7375.toInt(), 0xFF4B5052.toInt(), 0xFF868C8E.toInt(), 0xFF45494B.toInt())
    private val STOPS = floatArrayOf(0f, 0.3f, 0.52f, 0.72f, 1f)

    /** The colour that stands for a rarity in the interface. */
    fun tierColor(t: Tier): Int = when (t) {
        Tier.COMMON -> 0xFFB4713C; Tier.RARE -> 0xFF7F8C98; Tier.EPIC -> 0xFFC8921C; Tier.LEGEND -> 0xFFD0563F; Tier.PLATINUM -> 0xFF6D7FC0
    }.toInt()

    private fun mix(a: Int, b: Int, k: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt())
    private fun alpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))

    private fun scaled(p: Path, k: Float): Path { val m = Matrix(); m.setScale(k, k, 50f, 50f); return Path().apply { p.transform(m, this) } }

    // ------------------------------------------------------------------ the medal

    /** The medal in a square of [size] pixels at the canvas' origin. */
    fun draw(cv: Canvas, size: Float, l: Look) {
        cv.save()
        cv.scale(size / 100f, size / 100f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val high = !l.locked && l.tier >= Tier.LEGEND
        if (high) { cv.save(); cv.scale(0.84f, 0.84f, 50f, 47f) }
        val m = if (l.locked) LOCKED else metal(l.tier)
        val shape = outline(l.shape)
        if (high) laurels(cv, p, m)
        // the shadow under it
        for (i in 1..4) { cv.save(); cv.translate(0f, i * 0.8f); p.shader = null; p.color = Color.argb(26, 0, 0, 0); cv.drawPath(shape, p); cv.restore() }
        // the rim: metal lit from the upper left; its inner edge lit from the other side — a bevel
        p.shader = LinearGradient(15f, 8f, 85f, 92f, m, STOPS, Shader.TileMode.CLAMP)
        cv.drawPath(shape, p)
        p.shader = LinearGradient(85f, 92f, 15f, 8f, m, STOPS, Shader.TileMode.CLAMP)
        cv.drawPath(scaled(shape, 0.905f), p)
        val face = scaled(shape, 0.855f)
        val base = if (l.locked) 0xFF565C5E.toInt() else l.color
        p.shader = RadialGradient(38f, 28f, 72f, intArrayOf(mix(base, -1, 0.30f), base, mix(base, 0xFF000000.toInt(), 0.50f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        cv.drawPath(face, p)
        // rays engraved under the enamel
        cv.save(); cv.clipPath(face)
        p.shader = null
        p.color = Color.argb(if (l.locked) 10 else 26, 255, 255, 255)
        val rays = Path(); val n = 18
        for (i in 0 until n) {
            val a = 2 * PI * i / n; val b = a + PI / n
            rays.moveTo(50f, 50f); rays.lineTo((50 + 70 * cos(a)).toFloat(), (50 + 70 * sin(a)).toFloat())
            rays.lineTo((50 + 70 * cos(b)).toFloat(), (50 + 70 * sin(b)).toFloat()); rays.close()
        }
        cv.drawPath(rays, p)
        cv.restore()
        // the figure in relief: its shadow, its lit edge, itself
        val k = 44f / 512f
        val fig = Path().apply { val mt = Matrix(); mt.setScale(k, k); mt.postTranslate(28f, if (l.shape == MedalShape.GEM) 22f else 27f); icon(l.icon).transform(mt, this) }
        cv.save(); cv.translate(0.9f, 1.4f); p.color = Color.argb(if (l.locked) 60 else 120, 0, 0, 0); cv.drawPath(fig, p); cv.restore()
        if (l.locked) { p.color = 0xFF8D9395.toInt(); cv.drawPath(fig, p) }
        else {
            cv.save(); cv.translate(-0.5f, -0.6f); p.color = Color.argb(200, 255, 255, 255); cv.drawPath(fig, p); cv.restore()
            p.shader = LinearGradient(50f, 26f, 50f, 72f, intArrayOf(0xFFFFFDF6.toInt(), mix(m[0], m[3], 0.6f)), floatArrayOf(0.25f, 1f), Shader.TileMode.CLAMP)
            cv.drawPath(fig, p); p.shader = null
        }
        // the gloss of the enamel
        cv.save(); cv.clipPath(face)
        p.shader = LinearGradient(50f, 8f, 50f, 48f, intArrayOf(alpha(-1, if (l.locked) 26 else 78), alpha(-1, 0)), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        cv.drawOval(RectF(-6f, -26f, 106f, 45f), p)
        cv.restore(); p.shader = null
        if (high) cv.restore()
        // the rarity in stones on the lower edge
        if (!l.locked) {
            val c = l.tier.ordinal + 1
            for (i in 0 until c) {
                val x = 50f + (i - (c - 1) / 2f) * 8.4f; val y = if (high) 93f else if (l.shape == MedalShape.GEM) 94.5f else 92.5f
                fun stone(r: Float) = Path().apply { moveTo(x, y - r); lineTo(x + r, y); lineTo(x, y + r); lineTo(x - r, y); close() }
                p.color = m[4]; cv.drawPath(stone(4.4f), p); p.color = m[0]; cv.drawPath(stone(3.1f), p)
                p.color = tierColor(l.tier); cv.drawPath(stone(2f), p)
            }
        }
        cv.restore()
    }

    /** Laurel branches around the rarest. */
    private fun laurels(cv: Canvas, p: Paint, m: IntArray) {
        for (side in 0..1) {
            cv.save(); if (side == 1) cv.scale(-1f, 1f, 50f, 50f)
            for (i in 0 until 9) {
                val deg = 100f + i * 19f
                for (out in 0..1) {
                    cv.save(); cv.rotate(deg, 50f, 50f); cv.translate(50f + 49f, 50f); cv.rotate(if (out == 1) 62f else 122f)
                    val len = 11.5f - i * 0.35f
                    val leaf = Path().apply { moveTo(0f, 0f); quadTo(len * 0.5f, -len * 0.36f, len, 0f); quadTo(len * 0.5f, len * 0.36f, 0f, 0f); close() }
                    p.shader = LinearGradient(0f, -4f, 0f, 4f, intArrayOf(m[0], m[1], m[2]), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
                    cv.drawPath(leaf, p); cv.restore()
                }
            }
            cv.restore()
        }
        p.shader = null
    }

    /** A band of light going across ([phase] 0..1); the rarest shine with a rainbow. */
    fun shine(cv: Canvas, size: Float, l: Look, phase: Float) {
        cv.save(); cv.scale(size / 100f, size / 100f)
        if (l.tier >= Tier.LEGEND) cv.scale(0.84f, 0.84f, 50f, 47f)
        cv.clipPath(outline(l.shape))
        val x = -70f + 210f * phase
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = alpha(-1, 0)
        p.shader = if (l.tier >= Tier.LEGEND) LinearGradient(x, 0f, x + 60f, 26f,
            intArrayOf(0x00FF6FA8, 0x55FF6FA8, 0x66FFE27A, 0x887DF5D0.toInt(), 0x6679B8FF, 0x55C58BFF, 0x00C58BFF), floatArrayOf(0f, 0.2f, 0.36f, 0.5f, 0.64f, 0.8f, 1f), Shader.TileMode.CLAMP)
        else LinearGradient(x, 0f, x + 36f, 16f, intArrayOf(w, alpha(-1, 120), w), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, 100f, 100f, p)
        cv.restore()
    }

    private val mem = object : android.util.LruCache<String, Bitmap>(12 * 1024 * 1024) { override fun sizeOf(key: String, value: Bitmap) = value.byteCount }

    fun bitmap(px: Int, l: Look): Bitmap {
        val s = px.coerceIn(16, 1024)
        val key = l.key + "|" + s
        mem.get(key)?.let { return it }
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        draw(Canvas(b), s.toFloat(), l)
        mem.put(key, b)
        return b
    }
}
