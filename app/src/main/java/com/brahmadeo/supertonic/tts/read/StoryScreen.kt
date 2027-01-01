package com.brahmadeo.supertonic.tts.read

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.BurntLine
import com.brahmadeo.supertonic.tts.ui.Plaque
import com.brahmadeo.supertonic.tts.ui.art.Fire
import com.brahmadeo.supertonic.tts.ui.art.LivingHall
import com.brahmadeo.supertonic.tts.ui.art.LocalOpener
import com.brahmadeo.supertonic.tts.ui.art.NICHE
import com.brahmadeo.supertonic.tts.ui.art.Opening
import com.brahmadeo.supertonic.tts.ui.art.Place
import com.brahmadeo.supertonic.tts.ui.art.STAND
import com.brahmadeo.supertonic.tts.ui.art.Shade
import com.brahmadeo.supertonic.tts.ui.art.Turning
import com.brahmadeo.supertonic.tts.ui.art.loose
import com.brahmadeo.supertonic.tts.ui.art.place
import com.brahmadeo.supertonic.tts.ui.art.rememberClock
import com.brahmadeo.supertonic.tts.ui.art.rememberLive
import com.brahmadeo.supertonic.tts.ui.art.rememberPic
import com.brahmadeo.supertonic.tts.ui.art.rememberTilt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The niche where one thing stands between candles: a book chosen, a find taken out. [thing] is given the width it may have;
 * [scroll] — pixels the page has gone up. The place of the shelf is worked out as [LivingHall] works out its picture.
 */
@Composable
internal fun Stage(modifier: Modifier = Modifier, part: Float = 0.377f, scroll: () -> Float = { 0f }, thing: @Composable (Dp) -> Unit) {
    val cs = MaterialTheme.colorScheme; val conf = LocalConfiguration.current; val live = rememberLive(); val tilt by rememberTilt(live); val d = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val mw = maxWidth; val h = minOf(mw * 1.05f / NICHE.ratio / 1.02f, (conf.screenHeightDp * 0.53f).dp.coerceAtLeast(260.dp)); val pw = maxOf(mw * 1.05f, h * 1.02f * NICHE.ratio); val ph = pw / NICHE.ratio; val foot = (h - ph * (1.01f - STAND.y)).coerceAtLeast(90.dp); val w = minOf(pw * part, (foot - 30.dp) * 0.62f).coerceAtLeast(36.dp)
        Box(Modifier.fillMaxWidth().height(h)) {
            LivingHall(true, cs.background, Modifier.fillMaxSize(), room = NICHE, fade = 0.845f, crop = 1f, scroll = scroll)
            // (it sways a little more than the wall behind it: it is nearer)
            Box(Modifier.absoluteOffset(x = (mw - w) / 2).height(foot).width(w).graphicsLayer { translationX = tilt.x * size.width * 0.07f; translationY = scroll() * 0.42f - tilt.y * with(d) { mw.toPx() } * 0.012f }, contentAlignment = Alignment.BottomCenter) {
                Shade(w * 1.5f, Modifier.loose(w * 1.5f, w * 0.24f)); thing(w) }
        }
    }
}
/** A story's page: the book itself in its niche, what it is, its episodes (a whole book — its chapters); the ones read can be opened again. */
@Composable
internal fun StoryScreen(id: String, nav: Nav, tick: Int) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val d = LocalDensity.current; val live = rememberLive(); val opener = LocalOpener.current; val spot = remember { Place() }
    var x by remember { mutableStateOf(ReadStore.storiesNow()?.firstOrNull { it.id == id }) }; var share by remember { mutableFloatStateOf(-1f) }; var parts by remember { mutableStateOf<List<Episode>>(emptyList()) }
    // (the text is read from its file here: not on the screen's thread)
    LaunchedEffect(id) { val s = ReadStore.stories(c).firstOrNull { it.id == id }; if (s != null) { x = s; parts = withContext(Dispatchers.IO) { s.episodes }; share = ReadStore.mix(c, s).share(ReadStore.known(c)) } }
    val s = x; val read = remember(tick, s) { s?.let { ReadStore.read(c, it.id) } ?: 0 }
    // the episode that is next: its first page is what one sees under the cover
    val next by produceState<Piece?>(null, id, tick) { value = ReadStore.piece(c, "s:$id") }
    val list = rememberLazyListState(); val gone by remember { derivedStateOf { if (list.firstVisibleItemIndex > 0) 99999f else list.firstVisibleItemScrollOffset.toFloat() } }
    fun start() { val b = s ?: return; ReadStore.choose(c, "s:${b.id}", b.title, parts.getOrNull(read - 1)?.hook?.takeIf { read < b.size } ?: b.about); val go = { nav.go("read:s:${b.id}") }; val n = next
        if (!live || opener == null || n == null) go() else opener.now = Opening(if (gone < 400f) spot.at else androidx.compose.ui.geometry.Rect.Zero, n.name, n.paragraphs.take(8), ReadStore.size(c), { m -> StoryCover(b, m) }, then = go) }
    Surface(Modifier.fillMaxSize(), color = cs.background) { Box(Modifier.fillMaxSize()) {
        if (s != null) LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 40.dp + with(d) { androidx.compose.foundation.layout.WindowInsets.navigationBars.getBottom(d).toDp() })) {
            item(key = "stage") { Stage(scroll = { gone.coerceAtMost(3000f) }) { w -> Turning { StoryCover(s, Modifier.width(w).place(spot).flies("cover:${s.id}").graphicsLayer { alpha = if (opener?.now != null) 0f else 1f }) } } }
            item(key = "head") { Column(Modifier.padding(horizontal = 22.dp)) {
                Text(s.ru, style = MaterialTheme.typography.displaySmall, color = cs.onBackground, modifier = Modifier.semantics { heading() })
                Text("${s.kind.replaceFirstChar { it.uppercase() }}, уровень ${s.level}", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                Text("${form(s.size, "серия", "серии", "серий")}, всего ${if (s.minutes < 90) "${s.minutes} мин" else "${Math.round(s.minutes / 60f)} ч"}", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
                Text(if (share < 0f) "Считаю знакомые слова" else fitLine(share, s), style = MaterialTheme.typography.titleSmall, color = if (share < 0f) cs.onSurfaceVariant else fitColor(Fit.of(share)), modifier = Modifier.padding(top = 6.dp))
                if (read in 1 until s.size) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) { BurntLine(read / s.size.toFloat(), Modifier.weight(1f)); Text("$read из ${s.size}", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp)) }
            } }
            item(key = "go") { Column(Modifier.padding(horizontal = 20.dp).padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FireButton({ start() }, Modifier.fillMaxWidth()) { Text(when { read == 0 -> "Открыть книгу"; read >= s.size -> "Читать заново"; else -> "Читать серию ${read + 1}" }, style = MaterialTheme.typography.titleMedium) }
                nav.listen?.let { l -> Plaque("headphones", "Слушать в плеере по ролям", Modifier.fillMaxWidth()) { l(s) } }
            } }
            item(key = "about") { Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) { Text(s.about, style = serif(19, 27, cs.onBackground)); if (s.by.isNotEmpty()) Text(s.by, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)) } }
            if (!s.whole) { item { Heading("Серии") }
                itemsIndexed(parts) { i, e -> val done = i < read; val here = i == read
                    Step(i + 1, if (done || here) e.title else "Закрыто", if (done) "прочитана" else "${e.minutes} мин", done, here, i == 0, i == parts.lastIndex) { if (here) start() else nav.go("again:${s.id}:$i") } }
            } else { item { Heading("Главы") }
                val heads = parts.indices.filter { i -> i == 0 || !PART.containsMatchIn(parts[i].title) }
                itemsIndexed(heads) { k, a -> val b = heads.getOrElse(k + 1) { s.size }; val done = b <= read; val here = read in a until b
                    Step(k + 1, parts[a].title, if (done) "прочитана" else if (here) "серия ${read - a + 1} из ${b - a}" else form(b - a, "серия", "серии", "серий"), done, here, k == 0, k == heads.lastIndex) { if (here) start() else nav.go("again:${s.id}:$a") } }
            }
        }
        // what stays above: the way back, and the name when the book has gone up
        val far by remember { derivedStateOf { (((if (list.firstVisibleItemIndex > 0) 99999f else list.firstVisibleItemScrollOffset.toFloat()) - with(d) { 300.dp.toPx() }) / with(d) { 90.dp.toPx() }).coerceIn(0f, 1f) } }
        Row(Modifier.fillMaxWidth().background(cs.background.copy(alpha = 0.94f * far)).statusBarsPadding().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassTool(Icons.AutoMirrored.Filled.ArrowBack, "Назад", nav.back)
            Text(s?.ru.orEmpty(), style = MaterialTheme.typography.titleLarge, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp).graphicsLayer { alpha = far }.let { m -> if (far < 0.5f) m.semantics { } else m })
        }
    } }
}
private val PART = Regex(" \\(\\d+\\)$")

/** One step of the thread that burns through the story: what is read has burnt down to an ember, the next one is alight. */
@Composable
private fun Step(n: Int, title: String, note: String, done: Boolean, here: Boolean, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val live = rememberLive(); val t by rememberClock(live && here); val sheet by rememberPic("fire")
    Row(Modifier.fillMaxWidth().clickable(enabled = done || here, onClick = onClick).padding(horizontal = 20.dp).height(IntrinsicSize.Min).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(34.dp).fillMaxHeight()) { val x = 13.dp.toPx(); val y = size.height / 2; val w = 2.dp.toPx(); val cold = if (dark) Color(0xFF4A3F38) else cs.outlineVariant; val burnt = Brush.verticalGradient(listOf(Fire.EMBER.copy(alpha = 0.75f), Fire.FLAME.copy(alpha = 0.85f)))
            if (!first) { if (done || here) drawRect(burnt, Offset(x - w / 2, 0f), Size(w, y)) else drawRect(cold, Offset(x - w / 2, 0f), Size(w, y)) }
            if (!last) { if (done) drawRect(burnt, Offset(x - w / 2, y), Size(w, size.height - y)) else drawRect(cold, Offset(x - w / 2, y), Size(w, size.height - y)) }
            val r = 5.dp.toPx(); val o = Offset(x, y)
            if (here) with(Fire) { halo(o, 24.dp.toPx(), (if (dark) 0.75f else 0.45f) * light(t, n.toFloat())); drawCircle(EMBER, r * 0.9f, o); flame(sheet, o + Offset(0f, r * 0.5f), 23.dp.toPx(), t, n * 1.7f) }
            else if (done) { drawCircle(Brush.radialGradient(listOf(Fire.FLAME.copy(alpha = 0.55f), Color.Transparent), o, r * 2.6f), r * 2.6f, o); drawCircle(Fire.EMBER, r, o); drawCircle(Fire.HEART, r * 0.45f, o) }
            else { drawCircle(cs.background, r, o); drawCircle(cold, r, o, style = Stroke(1.5.dp.toPx())) } }
        Column(Modifier.weight(1f).padding(start = 8.dp, top = 9.dp, bottom = 9.dp)) {
            Text("$n. $title", style = serif(18, 23, if (done || here) cs.onSurface else cs.onSurfaceVariant)) }
        Text(note, style = MaterialTheme.typography.labelLarge, color = if (here) cs.primary else cs.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
    }
}
