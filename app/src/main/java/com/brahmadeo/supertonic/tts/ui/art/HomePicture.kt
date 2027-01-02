package com.brahmadeo.supertonic.tts.ui.art

import android.content.Context
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.brahmadeo.supertonic.tts.ui.theme.BookFace
import com.brahmadeo.supertonic.tts.ui.theme.HandFace

/**
 * The widget of the home screen as one picture: the book that waits stands in its niche, the line the reading stopped at is
 * beside it. The light tells how the day goes: read today — all the candles burn; not yet — one of them; the torch is
 * out — the moon alone. (A widget takes no fonts of ours and draws nothing itself, so it is given a finished picture.)
 */
internal object HomePicture {
    enum class Light { MOON, CANDLE, FULL }
    /** What is told: the book's name, its line, how the days go. */
    class Told(val book: String, val line: String, val note: String)
    private val STONE = Color(0xFF15110E)

    fun make(c: Context, tm: TextMeasurer, w: Int, h: Int, d: Density, b: Binding, title: String, told: Told, light: Light): ImageBitmap {
        val out = ImageBitmap(w, h); val night = Pics.soft(c, NICHE.pic + "_night"); val fire = if (light == Light.MOON) null else Pics.soft(c, NICHE.pic + "_fire_a"); val sheet = if (light == Light.MOON) null else Pics.soft(c, "fire")
        val wide = w >= h * 1.75f; val scene = if (wide) h.toFloat() else h * (if (h < 210 * d.density) 0.58f else 0.66f); val bw = (scene * 0.50f).toInt().coerceIn(24, 480); val front = (bw / 1.035f).toInt()
        val key = "$title|${b.key}|$front|true"; val cover = Bindery.now(key) ?: Bindery.make(c, key, b, front, (front * 1.5f).toInt(), Bindery.set(tm, title, front, b.plan, d), null, d.density)
        CanvasDrawScope().draw(d, LayoutDirection.Ltr, Canvas(out), Size(w.toFloat(), h.toFloat())) {
            val r = CornerRadius(24f * density); clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }) {
                drawRect(STONE); val x = if (wide) scene * 0.46f else size.width / 2
                niche(night, fire, sheet, scene, x, light)
                translate(x - bw / 2f, scene * 0.890f - bw * 1.5f) {
                    drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.60f), Color.Transparent), Offset(bw / 2f, bw * 1.49f), bw * 0.72f), Offset(-bw * 0.22f, bw * 1.40f), Size(bw * 1.44f, bw * 0.18f))
                    inSize(Size(bw.toFloat(), bw * 1.5f)) { bound(b, cover) }
                    // the same light lies on the book
                    val s = Size(bw * 1.01f, bw * 1.5f); when (light) {
                        Light.MOON -> drawRect(Color(0xFF0B1228), size = s, alpha = 0.56f)
                        Light.CANDLE -> drawRect(Brush.horizontalGradient(0f to Color(0x99080504), 1f to Color(0x26080504), endX = s.width), size = s)
                        Light.FULL -> drawRect(Brush.horizontalGradient(0f to Color(0x24FFB45A), 0.3f to Color.Transparent, 0.7f to Color.Transparent, 1f to Color(0x30FFB45A), endX = s.width), size = s, blendMode = BlendMode.Screen) }
                }
                // the wall goes into the dark, and there the words are
                if (wide) { drawRect(Brush.horizontalGradient(0f to STONE.copy(alpha = 0f), 0.55f to STONE.copy(alpha = 0.80f), 1f to STONE, startX = scene * 0.90f, endX = scene * 1.14f), Offset(scene * 0.90f, 0f), Size(size.width - scene * 0.90f, size.height))
                    if (light != Light.MOON) drawRect(Brush.radialGradient(listOf(Color(0xFF7A4312).copy(alpha = if (light == Light.FULL) 0.34f else 0.20f), Color.Transparent), Offset(scene * 1.02f, scene * 0.52f), scene * 1.10f), blendMode = BlendMode.Screen)
                    words(tm, told, Rect(scene * 1.10f, 12f * density, size.width - 16f * density, size.height - 12f * density), light) }
                else { drawRect(Brush.verticalGradient(0f to STONE.copy(alpha = 0f), 0.6f to STONE.copy(alpha = 0.92f), 1f to STONE, startY = scene * 0.84f, endY = scene * 1.08f), Offset(0f, scene * 0.84f), Size(size.width, size.height - scene * 0.84f)); words(tm, told, Rect(16f * density, scene * 0.985f, size.width - 16f * density, size.height - 10f * density), light) }
            }
            // a thin edge of brass: the widget does not drown in a dark wallpaper
            val e = 0.5f * density; drawRoundRect(Brush.verticalGradient(listOf(Color(0x66E2B04C), Color(0x22E2B04C))), Offset(e, e), Size(size.width - 2 * e, size.height - 2 * e), r, style = Stroke(density))
        }
        return out
    }

    /** The niche, [s] pixels of it from the top of the picture, its middle at [x]. */
    private fun DrawScope.niche(night: ImageBitmap?, fire: ImageBitmap?, sheet: ImageBitmap?, s: Float, x: Float, light: Light) {
        if (night == null) return
        val ph = maxOf(s * 1.5f, (size.width - x) / 0.5f / NICHE.ratio * (if (size.width >= size.height * 1.75f) 0f else 1f)); val pw = ph * NICHE.ratio; val all = IntSize(pw.toInt() + 1, ph.toInt() + 1)
        translate(x - pw / 2, s * 0.890f - ph * STAND.y) {
            drawImage(night, dstSize = all, filterQuality = FilterQuality.Medium)
            if (fire != null) { drawImage(fire, dstSize = all, alpha = if (light == Light.FULL) 0.92f else 0.46f, blendMode = BlendMode.Screen, filterQuality = FilterQuality.Medium)
                // one candle only: what is far from it stays in the dark
                if (light == Light.CANDLE) drawRect(Brush.radialGradient(0f to Color.Transparent, 0.35f to Color(0x33050303), 1f to Color(0xD9050303), center = Offset(NICHE.flames[1].x * pw, NICHE.flames[1].y * ph), radius = pw * 0.70f), size = Size(pw, ph))
                with(Fire) { for ((i, f) in NICHE.flames.withIndex()) if (light == Light.FULL || i == 1) { val root = Offset(f.x * pw, f.y * ph); halo(root - Offset(0f, f.tall * ph * 0.4f), ph * 0.17f, if (light == Light.FULL) 0.42f else 0.62f); flame(sheet, root, f.tall * ph, 0.62f, f.seed) } } }
        }
    }

    /** The name of the book if there is room, the line as large as it fits, the days; all of it in the middle of [r]. */
    private fun DrawScope.words(tm: TextMeasurer, t: Told, r: Rect, light: Light) {
        val w = r.width.toInt().coerceAtLeast(1); val gap = 5f * density
        fun set(s: String, face: FontFamily, px: Float, line: Float, weight: FontWeight, lines: Int): TextLayoutResult = tm.measure(s, TextStyle(fontFamily = face, fontSize = px.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = "lnum"), TextOverflow.Ellipsis, constraints = Constraints(maxWidth = w), maxLines = lines)
        val note = set(t.note, HandFace, 13.5f, 17f, FontWeight.Medium, 1); var name: TextLayoutResult? = set(t.book, HandFace, 13f, 16f, FontWeight.Medium, 1).takeIf { t.book.isNotBlank() && t.line.isNotBlank() && r.height > 104f * density }
        val text = t.line.ifBlank { t.book }; val room = r.height - note.size.height - gap - (name?.let { it.size.height + gap } ?: 0f)
        var px = 20f; var line: TextLayoutResult; do { line = set(text, BookFace, px, px * 1.26f, FontWeight.Normal, 12); px -= 1f } while (px >= 14f && (line.size.height > room || line.lineCount > 5))
        if (line.size.height > room) { val n = (room / (line.size.height / line.lineCount.toFloat())).toInt().coerceAtLeast(1); line = set(text, BookFace, px + 1f, (px + 1f) * 1.26f, FontWeight.Normal, n); if (line.size.height > room) name = null }
        var y = r.top + ((r.height - (name?.let { it.size.height + gap } ?: 0f) - line.size.height - gap - note.size.height) / 2).coerceAtLeast(0f)
        name?.let { drawText(it, Color(0xFFBCA88C), Offset(r.left, y)); y += it.size.height + gap }
        drawText(line, Color(0xFFF6ECDC), Offset(r.left, y)); y += line.size.height + gap
        drawText(note, if (light == Light.MOON) Color(0xFF9FB2DA) else Color(0xFFF3B65E), Offset(r.left, y))
    }
}
