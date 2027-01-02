package com.brahmadeo.supertonic.tts.read

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.art.Fire
import com.brahmadeo.supertonic.tts.ui.art.HALL
import com.brahmadeo.supertonic.tts.ui.art.RoomPage
import com.brahmadeo.supertonic.tts.ui.art.rememberLive

/** «Истории по уровням» or, with [whole], «Книги целиком»: the books stand on planks, level by level. */
@Composable
internal fun ShelfScreen(nav: Nav, tick: Int, whole: Boolean) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val known = ReadStore.known(c)
    var all by remember { mutableStateOf(ReadStore.storiesNow()?.filter { it.whole == whole }.orEmpty().sortedBy { place(c, it) }) }; var fit by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    LaunchedEffect(tick) { all = ReadStore.stories(c).filter { it.whole == whole }.sortedBy { place(c, it) }; fit = all.associate { it.id to ReadStore.mix(c, it).share(known) } }
    val mine = Stock.level(known)
    RoomPage(HALL, if (whole) "Книги целиком" else "Истории", if (whole) "Настоящие книги, порезанные на серии" else "Ваш уровень $mine, знакомо около ${thousands(known)} слов", nav.back, crop = 0.28f) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            if (whole) item { Text("Редкие слова заменены простыми, сюжет авторский. Любое слово объясняется нажатием, интернет не нужен.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) }
            for ((level, list) in all.groupBy { it.level }.toSortedMap()) {
                item(key = level) { Row(Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 16.dp), verticalAlignment = Alignment.Bottom) {
                    Text(level, style = MaterialTheme.typography.headlineLarge, color = cs.onBackground, modifier = Modifier.semantics { heading() })
                    Text(listOfNotNull(LEVELS[level].takeIf { !whole }, "ваш уровень".takeIf { level == mine }).joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = if (level == mine) cs.primary else cs.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, bottom = 5.dp)) } }
                items(list.chunked(3), key = { it.first().id }) { row -> Plank(row, fit) { nav.go("story:${it.id}") } }
            }
        }
    }
}
/** On a shelf first stand the books begun, then the new ones, then the rest; the ones read — at the end. */
private fun place(c: android.content.Context, s: Story): Int { val n = ReadStore.read(c, s.id); return if (n >= s.size) 3 else if (n > 0) 0 else if (s.fresh) 1 else 2 }
private val LEVELS = mapOf("A1" to "самые простые слова", "A2" to "простые фразы, много диалогов", "B1" to "почти настоящий язык", "B2" to "близко к оригиналу")

/** Three books on a plank, and under it what each of them is. */
@Composable
private fun Plank(row: List<Story>, fit: Map<String, Float>, onPick: (Story) -> Unit) { val cs = MaterialTheme.colorScheme; val c = LocalContext.current; val dark = cs.surface.luminance() < 0.5f
    val wide = ((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 56) / 3).dp
    Column(Modifier.fillMaxWidth().padding(bottom = 22.dp)) {
        Row(Modifier.padding(horizontal = 26.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Bottom) {
            for (s in row) { val src = remember { MutableInteractionSource() }; val down by src.collectIsPressedAsState(); val k by androidx.compose.animation.core.animateFloatAsState(if (down) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 380f), label = "book")
                // under a finger the book is taken by its top and leans out of the row
                StoryCover(s, Modifier.weight(1f).graphicsLayer { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f); rotationX = 9f * k; translationY = -5.dp.toPx() * k; cameraDistance = 9f * density }.flies("cover:${s.id}").clickable(src, null) { onPick(s) }, ReadStore.read(c, s.id) / s.size.toFloat()) }
            repeat(3 - row.size) { Box(Modifier.weight(1f)) }
        }
        Board(dark)
        Row(Modifier.padding(horizontal = 20.dp).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in row) { val n = ReadStore.read(c, s.id); val f = fit[s.id]
                Column(Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, null) { onPick(s) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.ru.replace("-", "-\u200B"), style = unbroken(s.ru, MaterialTheme.typography.titleSmall, wide), color = cs.onSurface, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(form(s.size, "серия", "серии", "серий"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                    Text(if (n >= s.size) "прочитана" else if (n > 0) "вы на серии ${n + 1}" else listOfNotNull("новая".takeIf { s.fresh }, f?.let { fitWord(s, it) }).joinToString(", "), style = MaterialTheme.typography.labelMedium, color = if (n > 0 || s.fresh) cs.primary else if (f == null) cs.onSurfaceVariant else fitColor(Fit.of(f)), textAlign = TextAlign.Center)
                } }
            repeat(3 - row.size) { Box(Modifier.weight(1f)) }
        }
    }
}

/** The style in which the longest word of [text] goes into [wide]: a word is not broken in the middle. */
@Composable
internal fun unbroken(text: String, style: androidx.compose.ui.text.TextStyle, wide: androidx.compose.ui.unit.Dp): androidx.compose.ui.text.TextStyle { val tm = androidx.compose.ui.text.rememberTextMeasurer(0); val d = androidx.compose.ui.platform.LocalDensity.current
    return remember(text, style, wide, d) { val have = with(d) { wide.toPx() }; val need = text.split(' ', '-').maxOf { tm.measure(it, style, softWrap = false, maxLines = 1).size.width }; if (need <= have) style else style.copy(fontSize = style.fontSize * (have / need * 0.985f)) } }

/** A board of oak: its lit upper side, its edge with the grain, the shade under it. */
@Composable
internal fun Board(dark: Boolean, modifier: Modifier = Modifier) = Canvas(modifier.fillMaxWidth().padding(horizontal = 12.dp).height(24.dp)) {
    val top = 5.dp.toPx(); val face = 9.dp.toPx(); val w = size.width
    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = if (dark) 0.55f else 0.22f), Color.Transparent), top + face, size.height), Offset(6.dp.toPx(), top + face), Size(w - 12.dp.toPx(), size.height - top - face))
    drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF6B4528), Color(0xFF8A5B34)) else listOf(Color(0xFFC79C68), Color(0xFFDDB785)), 0f, top), Offset.Zero, Size(w, top))
    drawRoundRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF5A3820), Color(0xFF3A2312)) else listOf(Color(0xFFB98A55), Color(0xFF93693C)), top, top + face), Offset(0f, top), Size(w, face), CornerRadius(1.5.dp.toPx()))
    for (i in 0 until 26) { val x = Fire.hash(i, 201) * w; val len = w * (0.05f + 0.16f * Fire.hash(i, 202)); val y = top + face * (0.15f + 0.75f * Fire.hash(i, 203)); drawLine(Color.Black.copy(alpha = if (dark) 0.20f else 0.10f), Offset(x, y), Offset((x + len).coerceAtMost(w), y + face * 0.06f), 0.7.dp.toPx()) }
    drawLine(Color.White.copy(alpha = if (dark) 0.16f else 0.40f), Offset(0f, top), Offset(w, top), 1.dp.toPx())
}

/** A story in a plain list: its cover, its name, where the reader is in it. */
@Composable
internal fun StoryRow(s: Story, share: Float, read: Int, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    StoryCover(s, Modifier.width(64.dp).flies("cover:${s.id}"), read / s.size.toFloat(), small = true)
    Column(Modifier.padding(start = 18.dp).weight(1f)) {
        Text(s.ru, style = MaterialTheme.typography.titleMedium)
        Text("${s.kind}, ${form(s.size, "серия", "серии", "серий")}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (read >= s.size) "прочитана" else if (read > 0) "вы на серии ${read + 1}" else fitLine(share, s), style = MaterialTheme.typography.bodyMedium, color = if (read > 0) MaterialTheme.colorScheme.primary else fitColor(Fit.of(share)))
    }
}
