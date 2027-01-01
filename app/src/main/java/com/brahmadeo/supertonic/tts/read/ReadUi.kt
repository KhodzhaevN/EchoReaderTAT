package com.brahmadeo.supertonic.tts.read

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brahmadeo.supertonic.tts.R
import com.brahmadeo.supertonic.tts.ui.MedalArt
import com.brahmadeo.supertonic.tts.utils.Achievements

/** EchoReaderTAT, «Читать»: the dungeon is dark in any theme, and its only light is the torch. */
internal object Night {
    val stone = Color(0xFF1C1815); val wall = Color(0xFF2A2420); val edge = Color(0xFF3D342D)
    val text = Color(0xFFF3EBDD); val muted = Color(0xFFB6A999); val dim = Color(0xFF7D7267)
    val flame = Color(0xFFF0A63A); val ember = Color(0xFFD9662B); val ink = Color(0xFF2A1804)
}

/** Over the dark screens the clock and the battery are light, whatever the theme is. */
@Composable
internal fun LightBars() {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(Unit) {
        val ctl = (view.context as? android.app.Activity)?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val a = ctl?.isAppearanceLightStatusBars; val b = ctl?.isAppearanceLightNavigationBars
        ctl?.isAppearanceLightStatusBars = false; ctl?.isAppearanceLightNavigationBars = false
        onDispose { if (a != null) ctl.isAppearanceLightStatusBars = a; if (b != null) ctl.isAppearanceLightNavigationBars = b }
    }
    // (on a screen that is dark from its first moment the theme sets the bars after this, by its own colours: once more, then)
    androidx.compose.runtime.LaunchedEffect(Unit) { androidx.compose.runtime.withFrameNanos { }; val ctl = (view.context as? android.app.Activity)?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        ctl?.isAppearanceLightStatusBars = false; ctl?.isAppearanceLightNavigationBars = false }
}

/** The stories are set in a book face. */
internal val Serif = FontFamily(Font(R.font.pt_serif))
internal fun serif(size: Int, line: Int, color: Color = Color.Unspecified) = TextStyle(fontFamily = Serif, fontSize = size.sp, lineHeight = line.sp, color = color)

/** A picture of the medals' set, one colour. */
@Composable
internal fun Glyph(name: String, size: Dp, color: Color, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val path = remember(name) { Achievements.prepare(c); MedalArt.icon(name).asComposePath() }
    Canvas(modifier.size(size)) { scale(this.size.width / 512f, this.size.width / 512f, Offset.Zero) { drawPath(path, color) } }
}

/** The torch: three tongues of fire that breathe. [lit] false — an ember under the ash. */
@Composable
internal fun Torch(size: Dp, lit: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "torch")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Reverse), label = "torchA")
    val b by t.animateFloat(0f, 1f, infiniteRepeatable(tween(870, easing = LinearEasing), RepeatMode.Reverse), label = "torchB")
    Canvas(modifier.size(size).semantics { contentDescription = if (lit) "Факел горит" else "Факел не горит" }) {
        val w = this.size.width; val h = this.size.height
        // the handle
        drawRoundRect(Color(0xFF6B4A2C), Offset(w * 0.44f, h * 0.62f), Size(w * 0.12f, h * 0.36f), androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
        drawRoundRect(Color(0xFF8A6238), Offset(w * 0.36f, h * 0.58f), Size(w * 0.28f, h * 0.10f), androidx.compose.ui.geometry.CornerRadius(w * 0.03f))
        // out: the cloth is black, a thread of smoke goes up, an ember still breathes
        if (!lit) {
            drawOval(Color(0xFF3A3029), Offset(w * 0.37f, h * 0.36f), Size(w * 0.26f, h * 0.24f))
            drawCircle(Night.ember.copy(alpha = 0.45f + 0.4f * a), w * 0.045f, Offset(w * 0.46f, h * 0.50f)); drawCircle(Night.ember.copy(alpha = 0.75f - 0.4f * a), w * 0.03f, Offset(w * 0.55f, h * 0.45f))
            drawPath(Path().apply { moveTo(w * 0.5f, h * 0.36f); cubicTo(w * (0.38f + 0.04f * b), h * 0.27f, w * (0.62f - 0.04f * b), h * 0.17f, w * (0.48f + 0.05f * a), h * 0.04f) }, Color(0xFFB6A999).copy(alpha = 0.35f), style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.035f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            return@Canvas
        }
        drawCircle(Brush.radialGradient(listOf(Night.flame.copy(alpha = 0.30f + 0.10f * b), Color.Transparent), Offset(w * 0.5f, h * 0.36f), w * 0.5f), w * 0.5f, Offset(w * 0.5f, h * 0.36f))
        fun tongue(k: Float, lean: Float, tall: Float, color: Color) {
            val base = h * 0.60f; val top = base - h * 0.52f * tall; val r = w * 0.20f * k; val x = w * 0.5f
            drawPath(Path().apply {
                moveTo(x, base)
                cubicTo(x - r * 1.6f, base - h * 0.04f, x - r * 1.25f, base - h * 0.26f * tall, x + lean * w, top)
                cubicTo(x + r * 0.35f + lean * w * 0.4f, base - h * 0.30f * tall, x + r * 1.7f, base - h * 0.16f * tall, x, base); close()
            }, color)
        }
        tongue(1.15f, (a - 0.5f) * 0.10f, 0.94f + 0.10f * b, Night.ember)
        tongue(0.82f, (b - 0.5f) * 0.09f, 0.72f + 0.08f * a, Night.flame)
        tongue(0.45f, (a - b) * 0.05f, 0.42f + 0.07f * b, Color(0xFFFFE6A8))
    }
}

/** The floor as it is seen from the side: ten arches, the ones passed are lit; a chest in the fifth, the guard behind the tenth. */
@Composable
internal fun FloorMap(q: Quest, modifier: Modifier = Modifier) {
    val inFloor = if (q.guardWaits) Quest.FLOOR else q.rooms % Quest.FLOOR
    val floor = LootCatalog.floor(if (q.guardWaits) q.floor - 1 else q.floor); val c = LocalContext.current
    val chest = remember { Achievements.prepare(c); MedalArt.icon("locked-chest").asComposePath() }; val guard = remember(floor.icon) { MedalArt.icon(floor.icon).asComposePath() }
    Canvas(modifier.fillMaxWidth().aspectRatio(8.2f).semantics { contentDescription = "Пройдено комнат на этаже: $inFloor из 10" }) {
        val n = Quest.FLOOR; val gap = size.width * 0.012f; val w = (size.width - gap * (n - 1)) / n; val h = size.height
        for (i in 0 until n) {
            val x = i * (w + gap); val done = i < inFloor; val here = i == inFloor
            val arch = Path().apply { moveTo(x, h); lineTo(x, w * 0.5f); arcTo(androidx.compose.ui.geometry.Rect(x, 0f, x + w, w), 180f, 180f, false); lineTo(x + w, h); close() }
            if (done) drawPath(arch, Brush.verticalGradient(listOf(Night.flame, Night.ember.copy(alpha = 0.75f))))
            else { drawPath(arch, Night.edge.copy(alpha = 0.75f)); if (here) drawPath(arch, Night.flame, style = androidx.compose.ui.graphics.drawscope.Stroke(size.width * 0.005f)) }
            val icon = if (i == 4) chest else if (i == 9) guard else null
            if (icon != null) { val s = w * 0.62f; translate(x + (w - s) / 2, h - s * 1.12f) { scale(s / 512f, s / 512f, Offset.Zero) { drawPath(icon, if (done) Night.ink.copy(alpha = 0.7f) else if (here) Night.flame else Night.muted) } } }
        }
    }
}

/** A story's cover: its colour, its sign, its name. A [small] one has the sign alone: the name stands beside it. */
@Composable
internal fun StoryCover(s: Story, modifier: Modifier = Modifier, share: Float = 0f, small: Boolean = false) {
    val color = Color(s.color)
    Box(modifier.aspectRatio(0.68f).clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp))
        .background(Brush.verticalGradient(listOf(color, Color(color.red * 0.55f, color.green * 0.55f, color.blue * 0.55f))))) {
        Canvas(Modifier.fillMaxSize()) { drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.White.copy(alpha = 0.07f), Color.Transparent), 0f, size.width * 0.13f)) }
        if (small) Glyph(s.icon, 38.dp, Color.White.copy(alpha = 0.92f), Modifier.align(Alignment.Center))
        else Glyph(s.icon, 58.dp, Color.White.copy(alpha = 0.9f), Modifier.align(Alignment.TopCenter).graphicsLayer { translationY = size.height * 0.42f })
        if (!small) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(s.title, style = serif(13, 16, Color.White), textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (share > 0f) Canvas(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(0.dp).aspectRatio(30f)) { drawRect(Color.Black.copy(alpha = 0.35f)); drawRect(Night.flame, size = Size(size.width * share.coerceAtMost(1f), size.height)) }
    }
}

/** The main button of the dungeon: the colour of fire. */
@Composable
internal fun FireButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    Button(onClick, modifier.heightIn(min = 54.dp), enabled = enabled, shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Night.flame, contentColor = Night.ink, disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest, disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp), content = content)

/** A row that leads somewhere: a sign, a name, what is there. */
@Composable
internal fun Way(icon: String, title: String, line: String, onClick: () -> Unit, tint: Color = MaterialTheme.colorScheme.primary) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(icon, 30.dp, tint)
        Column(Modifier.padding(start = 18.dp).weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun Heading(text: String, modifier: Modifier = Modifier) = Text(text, style = MaterialTheme.typography.titleLarge, modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp))

/** The colour of how a text fits. */
@Composable
internal fun fitColor(f: Fit): Color = when (f) { Fit.EASY, Fit.RIGHT -> MaterialTheme.colorScheme.primary; Fit.HARD -> MaterialTheme.colorScheme.tertiary; Fit.EARLY -> MaterialTheme.colorScheme.onSurfaceVariant }
/** An adapted story explains its hard words itself, so it is never «too early»: only slower. */
internal fun fitWord(s: Story?, share: Float) = if (s != null && !s.whole && Fit.of(share) >= Fit.HARD) "с подсказками" else Fit.of(share).label
internal fun fitLine(share: Float, s: Story? = null) = "${fitWord(s, share)}, знакомо ${Math.round(share * 100)} %"

internal fun form(n: Int, one: String, few: String, many: String): String { val a = n % 10; val b = n % 100; return "$n " + if (a == 1 && b != 11) one else if (a in 2..4 && b !in 12..14) few else many }
/** «2 100»: a big number as it is read. */
internal fun thousands(n: Int): String { val s = (n / 10 * 10).toString(); return if (s.length > 3) s.dropLast(3) + "\u00A0" + s.takeLast(3) else s }

/** Under the first screens of the app, while a voice is chosen or on its way: one may read already. */
@Composable
internal fun ReadMeanwhile(onClick: () -> Unit) = androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().clickable(onClick = onClick).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph("open-book", 26.dp, MaterialTheme.colorScheme.onSecondaryContainer)
        Column(Modifier.padding(start = 16.dp).weight(1f)) {
            Text("Читать истории прямо сейчас", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text("Голос для этого не нужен", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}
