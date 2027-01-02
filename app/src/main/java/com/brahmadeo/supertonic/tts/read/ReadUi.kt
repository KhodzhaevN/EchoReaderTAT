package com.brahmadeo.supertonic.tts.read

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** EchoReaderTAT, «Читать»: the dungeon is dark in any theme, and its only light is the torch. */
internal object Night {
    val stone = Color(0xFF131012); val wall = Color(0xFF231E1E); val edge = Color(0xFF3A3230)
    val text = Color(0xFFF4EADA); val muted = Color(0xFFB9AD9F); val dim = Color(0xFF80756B)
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

/** What is said by the books themselves is set in the book face. (Its letters are smaller in their size than others: a little is added.) */
internal fun serif(size: Int, line: Int, color: Color = Color.Unspecified) = TextStyle(fontFamily = com.brahmadeo.supertonic.tts.ui.theme.BookFace, fontSize = (size * 1.09f).sp, lineHeight = (line * 1.03f).sp, color = color, fontFeatureSettings = "lnum")

/** A picture of the medals' set, one colour. */
@Composable
internal fun Glyph(name: String, size: Dp, color: Color, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val path = remember(name) { com.brahmadeo.supertonic.tts.ui.art.Glyphs.path(c, name) }
    Canvas(modifier.size(size)) { scale(this.size.width / 512f, this.size.width / 512f, Offset.Zero) { drawPath(path, color) } }
}

/** The torch by itself: see [com.brahmadeo.supertonic.tts.ui.art.Torch]. */
@Composable
internal fun Torch(size: Dp, lit: Boolean, modifier: Modifier = Modifier) = com.brahmadeo.supertonic.tts.ui.art.Torch(size, lit, modifier)

/** The floor as it is seen from the side: ten arches, the ones passed are lit; a chest in the fifth, the guard behind the tenth. */
@Composable
internal fun FloorMap(q: Quest, modifier: Modifier = Modifier) {
    val inFloor = if (q.guardWaits) Quest.FLOOR else q.rooms % Quest.FLOOR
    val floor = LootCatalog.floor(if (q.guardWaits) q.floor - 1 else q.floor); val c = LocalContext.current
    val chest = remember { com.brahmadeo.supertonic.tts.ui.art.Glyphs.path(c, "locked-chest") }; val guard = remember(floor.icon) { com.brahmadeo.supertonic.tts.ui.art.Glyphs.path(c, floor.icon) }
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

/** A story's cover: cloth of its colour, its sign and name in metal. A [small] one has the sign alone: the name stands beside it. */
@Composable
internal fun StoryCover(s: Story, modifier: Modifier = Modifier, share: Float = 0f, small: Boolean = false) =
    com.brahmadeo.supertonic.tts.ui.art.ClothCover(s.title, "", modifier, remember(s.id) { com.brahmadeo.supertonic.tts.ui.art.Binding.story(s.id, (0xFF000000 or (s.color.toLong() and 0xFFFFFF)).toInt(), s.icon) }, words = !small, live = !small, share = share)

/** The main button: an ingot of fire, lit from above; a slow gleam goes over it, and under a finger it sinks and glows. */
@Composable
internal fun FireButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme; val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }; val down by src.collectIsPressedAsState()
    val k by androidx.compose.animation.core.animateFloatAsState(if (down) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 600f), label = "press"); val live = com.brahmadeo.supertonic.tts.ui.art.rememberLive(); val t by com.brahmadeo.supertonic.tts.ui.art.rememberClock(live && enabled, 24)
    val dark = cs.surface.luminance() < 0.5f
    androidx.compose.foundation.layout.Row(modifier.graphicsLayer { scaleX = 1f - 0.025f * k; scaleY = 1f - 0.035f * k }
        .drawBehind {
            val r = androidx.compose.ui.geometry.CornerRadius(15.dp.toPx())
            if (!enabled) { drawRoundRect(cs.surfaceContainerHighest, cornerRadius = r); return@drawBehind }
            // its light on what is under it: one soft oval
            val gy = (size.height * 1.9f) / (size.width * 1.12f); scale(1f, gy, Offset(size.width / 2, size.height * 0.60f)) { val gr = size.width * 0.56f; val o = Offset(size.width / 2, size.height * 0.60f)
                drawCircle(Brush.radialGradient(0f to Night.ember.copy(alpha = (if (dark) 0.50f else 0.34f) * (1f + 0.5f * k)), 0.72f to Night.ember.copy(alpha = (if (dark) 0.22f else 0.13f) * (1f + 0.5f * k)), 1f to Color.Transparent, center = o, radius = gr), gr, o) }
            drawRoundRect(Brush.verticalGradient(0f to Color(0xFFFFC76A), 0.45f to Color(0xFFF4A63A), 1f to Color(0xFFD97C20)), cornerRadius = r)
            // the gleam, once in seven seconds
            val x = ((t % 7f) / 1.6f - 0.3f) * size.width; if (x < size.width * 1.4f) drawRoundRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.34f), Color.Transparent), Offset(x - size.width * 0.16f, 0f), Offset(x + size.width * 0.16f, size.height)), cornerRadius = r)
            if (k > 0.01f) drawRoundRect(Brush.radialGradient(listOf(Color(0xFFFFF0C8).copy(alpha = 0.55f * k), Color.Transparent), Offset(size.width / 2, size.height / 2), size.width * 0.6f), cornerRadius = r)
            drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.55f), 0.12f to Color.White.copy(alpha = 0.10f), 0.5f to Color.Transparent), Offset(1.dp.toPx(), 1.dp.toPx()), Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(14.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }.clickable(src, null, enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides if (enabled) Night.ink else cs.onSurfaceVariant) { content() }
    }
}

@Composable
internal fun Heading(text: String, modifier: Modifier = Modifier) = Text(text, style = MaterialTheme.typography.titleLarge, modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp))

/** The colour of how a text fits. */
@Composable
internal fun fitColor(f: Fit): Color { val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; return when (f) { Fit.EASY, Fit.RIGHT -> if (dark) cs.tertiary else cs.primary; Fit.HARD -> if (dark) cs.primary else cs.tertiary; Fit.EARLY -> cs.onSurfaceVariant } }
/** An adapted story explains its hard words itself, so it is never «too early»: only slower. */
internal fun fitWord(s: Story?, share: Float) = if (s != null && !s.whole && Fit.of(share) >= Fit.HARD) "с\u00A0подсказками" else Fit.of(share).label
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
