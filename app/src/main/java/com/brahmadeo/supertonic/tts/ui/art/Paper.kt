package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brahmadeo.supertonic.tts.ui.theme.BookFace

/** Paper of the library: its grain is made once and laid over any sheet. */
internal object Paper {
    val INK = Color(0xFF2A2018); val FADED = Color(0xFF75644C)
    private val grain by lazy { val n = 160; val im = ImageBitmap(n, n); CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(im), Size(n.toFloat(), n.toFloat())) {
        for (i in 0 until 900) { val x = Fire.hash(i, 301) * n; val y = Fire.hash(i, 302) * n; drawCircle((if (i % 2 == 0) Color(0xFF7A6442) else Color.White).copy(alpha = 0.05f + 0.10f * Fire.hash(i, 303)), 0.5f + 1.1f * Fire.hash(i, 304), Offset(x, y)) }
        for (i in 0 until 90) { val x = Fire.hash(i, 311) * n; val y = Fire.hash(i, 312) * n; val a = Fire.hash(i, 313) * 6.28f; drawLine(Color(0xFF6A5535).copy(alpha = 0.10f), Offset(x, y), Offset(x + 7f * kotlin.math.cos(a), y + 7f * kotlin.math.sin(a)), 0.7f) } }; im }
    fun grain() = ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated))
}

/**
 * A card of the library's catalogue: thick paper, lit from above, with ruled lines and the hole for the rod. [deep] — how far it
 * lies under others: it is darker there.
 */
@Composable
internal fun PaperCard(modifier: Modifier = Modifier, dark: Boolean, deep: Float = 0f, ruled: Boolean = true, hole: Color? = null, content: @Composable BoxScope.() -> Unit = {}) = Box(modifier.drawWithCache {
    val r = CornerRadius(9.dp.toPx()); val top = if (dark) Color(0xFFEFE2C5) else Color(0xFFFFFCF3); val low = if (dark) Color(0xFFD3C19B) else Color(0xFFF1E8D3); val grain = Paper.grain(); val line = 31.dp.toPx(); val sh = (if (dark) 0.55f else 0.20f)
    onDrawBehind {
        for (i in 0 until 5) { val g = i * 2.2f.dp.toPx(); drawRoundRect(Color.Black.copy(alpha = sh * 0.16f), Offset(-g * 0.6f, 1.dp.toPx() + g * 0.9f), Size(size.width + g * 1.2f, size.height + g * 0.5f), CornerRadius(r.x + g)) }
        drawRoundRect(Brush.verticalGradient(listOf(top, low)), cornerRadius = r); drawRoundRect(grain, cornerRadius = r)
        if (ruled) { var y = 84.dp.toPx(); while (y < size.height - 30.dp.toPx()) { drawLine(Color(0xFF7D93A8).copy(alpha = 0.20f), Offset(14.dp.toPx(), y), Offset(size.width - 14.dp.toPx(), y), 0.8.dp.toPx()); y += line }; drawLine(Color(0xFFC05A48).copy(alpha = 0.34f), Offset(14.dp.toPx(), 62.dp.toPx()), Offset(size.width - 14.dp.toPx(), 62.dp.toPx()), 1.dp.toPx()) }
        if (hole != null) { val o = Offset(size.width / 2, size.height - 20.dp.toPx()); val q = 7.5f.dp.toPx(); drawCircle(Color(0xFF8C7A58).copy(alpha = 0.5f), q + 1.dp.toPx(), o + Offset(0f, 0.8.dp.toPx())); drawCircle(hole, q, o); drawCircle(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), o.y - q, o.y + q), q, o) }
        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color(0xFF8C7A58).copy(alpha = 0.35f))), Offset(0.5f.dp.toPx(), 0.5f.dp.toPx()), Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()), r, style = Stroke(1.dp.toPx()))
        if (deep > 0f) drawRoundRect(Color.Black.copy(alpha = deep), cornerRadius = r)
    }
}, content = content)

/** A rubber stamp: struck on the paper with [force] 0…1, a little askew, its ink uneven. */
@Composable
internal fun Stamp(text: String, color: Color, turn: Float, modifier: Modifier = Modifier, force: () -> Float) = Box(modifier.clearAndSetSemantics { }.graphicsLayer { val k = force().coerceIn(0f, 1f); alpha = (k * 1.4f).coerceIn(0f, 1f) * 0.86f; val s = 1.5f - 0.5f * k; scaleX = s; scaleY = s; rotationZ = turn; compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithCache {
    val grain = Paper.grain(); val r = CornerRadius(7.dp.toPx()); onDrawWithContent { drawRoundRect(color, cornerRadius = r, style = Stroke(3.dp.toPx())); drawRoundRect(color, Offset(5.dp.toPx(), 5.dp.toPx()), Size(size.width - 10.dp.toPx(), size.height - 10.dp.toPx()), CornerRadius(4.dp.toPx()), style = Stroke(1.dp.toPx())); drawContent(); drawRect(grain, blendMode = BlendMode.DstOut, alpha = 1f)
        for (i in 0 until 26) drawCircle(Color.Black, size.height * (0.012f + 0.03f * Fire.hash(i, 321)), Offset(Fire.hash(i, 322) * size.width, Fire.hash(i, 323) * size.height), blendMode = BlendMode.DstOut, alpha = 0.55f) } }, contentAlignment = Alignment.Center) {
    Text(text, style = TextStyle(fontFamily = BookFace, fontWeight = FontWeight.ExtraBold, fontSize = 27.sp, color = color), modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp)) }

/** A number that runs up to its value when it is first seen. */
@Composable
internal fun rolling(to: Int): Int { val live = rememberLive(); val k = remember(to) { Animatable(if (live) 0f else 1f) }; LaunchedEffect(to) { k.animateTo(1f, spring(dampingRatio = 1f, stiffness = 24f)) }; return Math.round(to * k.value.coerceIn(0f, 1f)) }
