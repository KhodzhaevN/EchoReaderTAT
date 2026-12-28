package com.brahmadeo.supertonic.tts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.brahmadeo.supertonic.tts.ui.theme.Motion
import com.brahmadeo.supertonic.tts.utils.AchCatalog
import com.brahmadeo.supertonic.tts.utils.Achievements
import com.brahmadeo.supertonic.tts.utils.BookAch
import com.brahmadeo.supertonic.tts.utils.BookProgress
import com.brahmadeo.supertonic.tts.utils.EbookManager
import com.brahmadeo.supertonic.tts.utils.Medal
import com.brahmadeo.supertonic.tts.utils.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * EchoReaderTAT: «Коллекция» — the reader's medals by series and the books' own sets.
 * On top: the rank, three medals on show, what is nearly reached and the next date of «Календарь». A book is a card with
 * its cover in a frame that grows with the set: bronze, silver, gold (finished), platinum (all of it).
 */

/** A medal in its place: what it is, how far, when it came. */
private class Item(val medal: Medal, val key: String, val look: MedalArt.Look, val from: String, val at: Long?,
                   val facts: Map<String, Float>, val isNew: Boolean) {
    val earned get() = at != null
    val hidden get() = medal.secret && !earned
}

private class Everything(val points: Int, val count: Int, val series: List<Triple<String, String, List<Item>>>,
                         val books: List<BookAch.Shelf>, val show: List<Item>, val near: List<Item>, val date: Pair<Medal, Int>?)

private fun itemsOf(s: BookAch.Shelf, unseen: Set<String>) = s.medals.map { m ->
    val at = s.got[m.id]
    Item(m, "${s.book}|${m.id}", s.look(m, at == null), s.title, at, s.facts, "${s.book}|${m.id}" in unseen)
}

private fun gather(c: android.content.Context): Everything {
    Achievements.prepare(c)
    Achievements.check(c)
    val f = Achievements.facts(c)
    val got = Achievements.got(c); val fresh = Achievements.unseen(c)
    val series = AchCatalog.GLOBAL.map { s ->
        Triple(s.title, s.line, s.medals.map { m -> Item(m, m.id, Achievements.look(m, s, m.id !in got), s.title, got[m.id], f, m.id in fresh) })
    }
    val bu = BookAch.unseen(c)
    val books = EbookManager.getRecentBooks(c).mapNotNull { b -> try { BookAch.refresh(c, b.path, false) } catch (_: Exception) { null } }
        .sortedWith(compareByDescending<BookAch.Shelf> { it.count > 0 }.thenByDescending { it.got.values.maxOrNull() ?: 0L })
    val all = series.flatMap { it.third } + books.flatMap { itemsOf(it, bu) }
    val chosen = Achievements.showcase(c).mapNotNull { k -> all.firstOrNull { it.key == k && it.earned } }
    val show = chosen.ifEmpty { all.filter { it.earned }.sortedWith(compareByDescending<Item> { it.medal.tier }.thenByDescending { it.at ?: 0L }).take(3) }
    // nearly there: of the reader's own and of the book being read
    val now = books.firstOrNull { it.path == com.brahmadeo.supertonic.tts.utils.BookSession.currentPath(c) }
    val near = (series.flatMap { it.third } + (now?.let { itemsOf(it, bu) } ?: emptyList()))
        .filter { !it.earned && !it.medal.secret && it.medal.counted(it.facts).isNotEmpty() && it.medal.progress(it.facts) >= 0.35f }
        .sortedByDescending { it.medal.progress(it.facts) }.distinctBy { it.medal.metric + it.from }.take(3)
    val (pts, n) = Achievements.points(c)
    return Everything(pts, n, series, books, show, near, AchCatalog.nextDate(LocalDate.now(), got.keys))
}

@Composable
fun CollectionPane(coverage: @Composable (String) -> Unit, loading: @Composable () -> Unit) {
    val c = LocalContext.current
    var data by remember { mutableStateOf<Everything?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    var book by remember { mutableStateOf<BookAch.Shelf?>(null) }
    var open by remember { mutableStateOf<Item?>(null) }
    LaunchedEffect(tick) {
        data = withContext(Dispatchers.IO) { gather(c) }
        delay(2500)
        withContext(Dispatchers.IO) { Achievements.markSeen(c) }
    }
    val d = data
    val inBook = book
    val list = rememberLazyListState()
    if (d == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { loading() }
    else if (inBook != null) {
        BackHandler { book = null }
        BookSet(inBook, coverage, onBack = { book = null }, onOpen = { open = it })
    } else BoxWithConstraints(Modifier.fillMaxSize()) {
        val cols = if (maxWidth >= 560.dp) 6 else if (maxWidth >= 340.dp) 4 else 3
        val shelfCols = if (maxWidth >= 560.dp) 4 else if (maxWidth >= 340.dp) 3 else 2
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item(key = "head") { Head(d, onOpen = { open = it }) }
            if (d.near.isNotEmpty() || d.date != null) item(key = "near") { Near(d, onOpen = { open = it }) }
            item(key = "tabs") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Мои медали") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Книги · ${d.books.size}") })
                }
            }
            if (tab == 0) {
                for ((title, line, items) in d.series) item(key = "s:$title") { Group(title, line, items, cols, onOpen = { open = it }) }
                item(key = "sound") { SoundRow() }
            } else if (d.books.isEmpty()) item(key = "none") {
                Text("Откройте книгу — у каждой будет свой набор: по её главам, именам и словам.",
                    style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
            } else books(d.books, shelfCols) { book = it }
        }
    }
    open?.let { i -> MedalDialog(i, onClose = { open = null }, onShelf = { tick++ }) }
}

// ------------------------------------------------------------------ the top

@Composable
private fun Head(d: Everything, onOpen: (Item) -> Unit) {
    val r = AchCatalog.rank(d.points)
    val share = r.next?.let { (d.points - r.from).toFloat() / (it - r.from) } ?: 1f
    val fill = remember { Animatable(0f) }
    LaunchedEffect(share) { fill.animateTo(share, tween(900, easing = Motion.EaseOut)) }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
        .background(Brush.linearGradient(listOf(Color(0xFF1C2A2D), Color(0xFF23303F), Color(0xFF2C2338)))).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        if (d.show.isNotEmpty()) {
            // one light goes over the medals on show, one after another
            val t = rememberInfiniteTransition(label = "show")
            val k by t.animateFloat(0f, 4f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "showK")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                val order = if (d.show.size == 3) listOf(d.show[1], d.show[0], d.show[2]) else d.show
                order.forEachIndexed { i, it ->
                    val big = d.show.size != 3 || i == 1
                    MedalView(it.look, if (big) 104.dp else 80.dp, it.medal.title, Modifier.clip(MaterialTheme.shapes.large).clickable { onOpen(it) }) { k - i }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Text(r.title, style = MaterialTheme.typography.titleLarge, color = Color.White, textAlign = TextAlign.Center)
        Text("${d.points} ${points(d.points)} · ${d.count} ${medals(d.count)}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFC3CCD0))
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(6.dp).background(Color(0x33FFFFFF), RoundedCornerShape(3.dp))) {
            Box(Modifier.fillMaxSize().graphicsLayer { scaleX = fill.value; transformOrigin = TransformOrigin(0f, 0.5f) }
                .background(Brush.horizontalGradient(listOf(Color(0xFFE2AE3A), Color(0xFFFBD978))), RoundedCornerShape(3.dp)))
        }
        if (r.next != null) Text("До звания «${r.nextTitle}» — ${r.next - d.points}", style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFC3CCD0), modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Near(d: Everything, onOpen: (Item) -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp)) {
            if (d.near.isNotEmpty()) Text("Почти ваши", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            for (i in d.near) Row(Modifier.fillMaxWidth().clickable { onOpen(i) }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                MedalView(i.look, 48.dp, null)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(i.medal.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(i.medal.how, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Bar(i.medal.progress(i.facts), Modifier.padding(top = 6.dp))
                }
                Text(i.medal.counted(i.facts).substringBefore(" из"), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 12.dp))
            }
            d.date?.let { (m, days) ->
                Text((when (days) { 0 -> "Сегодня"; 1 -> "Завтра"; else -> "Через $days ${dayWord(days)}" }) + ": «${m.title}». ${m.how}.",
                    style = MaterialTheme.typography.bodyMedium, color = if (days <= 7) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }
        }
    }
}

@Composable
private fun Bar(share: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(4.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(2.dp))) {
        Box(Modifier.fillMaxSize().graphicsLayer { scaleX = share; transformOrigin = TransformOrigin(0f, 0.5f) }
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
    }
}

// ------------------------------------------------------------------ a series

@Composable
private fun Group(title: String, line: String, items: List<Item>, cols: Int, onOpen: (Item) -> Unit) {
    val got = items.count { it.earned }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 14.dp)) {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (got == items.size) "собрано" else "$got из ${items.size}", style = MaterialTheme.typography.labelLarge,
                    color = if (got == items.size) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            for (row in items.chunked(cols)) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                for (i in row) Cell(i, Modifier.weight(1f)) { onOpen(i) }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Cell(i: Item, modifier: Modifier, onClick: () -> Unit) {
    // a new one jumps in and the light goes over it
    val k = remember(i.key) { Animatable(if (i.isNew && i.earned) 0.3f else 1f) }
    val light = remember(i.key) { Animatable(0f) }
    LaunchedEffect(i.key) {
        if (i.isNew && i.earned) { launch { k.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 220f)) }; delay(250); light.animateTo(1f, tween(1200, easing = Motion.EaseOut)) }
    }
    Column(modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(horizontal = 2.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        MedalView(i.look, 64.dp, null, Modifier.graphicsLayer { scaleX = k.value; scaleY = k.value }) { if (light.value <= 0f || light.value >= 1f) -1f else light.value }
        Text(if (i.hidden) "Тайна" else i.medal.title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = if (i.earned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        val share = i.medal.progress(i.facts)
        if (!i.earned && !i.hidden && share > 0f && i.medal.goal > 0f && i.medal.metric != "all" && i.medal.counted(i.facts).isNotEmpty())
            Bar(share, Modifier.padding(top = 5.dp, start = 12.dp, end = 12.dp))
    }
}

@Composable
private fun SoundRow() {
    val c = LocalContext.current
    var on by remember { mutableStateOf(Achievements.sound(c)) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Звук новой медали", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = { on = it; Achievements.setSound(c, it); if (it) AchSound.play(Tier.EPIC) })
    }
}

// ------------------------------------------------------------------ the books

private fun LazyListScope.books(all: List<BookAch.Shelf>, cols: Int, onOpen: (BookAch.Shelf) -> Unit) {
    val rows = all.chunked(cols)
    items(rows.size, key = { "b:" + rows[it].first().book }) { r ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (s in rows[r]) Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable { onOpen(s) }.padding(4.dp)) {
                FramedCover(s, Modifier.fillMaxWidth())
                Text(s.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                Text("${s.count} из ${s.medals.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            repeat(cols - rows[r].size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private val FRAMES = listOf(
    listOf(Color(0xFF7B8284), Color(0xFF565C5E)),
    listOf(Color(0xFFF3C79C), Color(0xFFB4713C), Color(0xFF7A4520), Color(0xFFD59A66)),
    listOf(Color(0xFFFFFFFF), Color(0xFFAEB9C3), Color(0xFF6C7883), Color(0xFFDCE4EA)),
    listOf(Color(0xFFFFF3C2), Color(0xFFE2AE3A), Color(0xFF9A6A12), Color(0xFFFBD978)),
    listOf(Color(0xFFFFFFFF), Color(0xFFB9E6EC), Color(0xFF8A79C0), Color(0xFFFFC4E1), Color(0xFFEAF6FF)))
private val FRAME_NAMES = listOf("Без рамки", "Бронзовая рамка", "Серебряная рамка", "Золотая рамка", "Платиновая рамка")

/** The cover in the frame it has earned; without a cover — its title on the book's colour. */
@Composable
private fun FramedCover(s: BookAch.Shelf, modifier: Modifier) {
    val c = LocalContext.current
    var img by remember(s.path) { mutableStateOf(BookProgress.cachedCover(s.path)) }
    LaunchedEffect(s.path) { if (img == null) img = try { BookProgress.cover(c, s.path) } catch (_: Exception) { null } }
    val w = if (s.frame == 0) 1.dp else 6.dp
    Box(modifier.aspectRatio(0.68f).background(Brush.linearGradient(FRAMES[s.frame]), RoundedCornerShape(10.dp)).padding(w)) {
        val b = img
        if (b != null) Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)))
        else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(Color(s.color)), contentAlignment = Alignment.Center) {
            Text(s.title, style = MaterialTheme.typography.titleSmall, color = Color.White, textAlign = TextAlign.Center, maxLines = 5, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
private fun BookSet(first: BookAch.Shelf, coverage: @Composable (String) -> Unit, onBack: () -> Unit, onOpen: (Item) -> Unit) {
    val c = LocalContext.current
    var s by remember(first.book) { mutableStateOf(first) }
    var looking by remember(first.book) { mutableStateOf(!first.ready) }
    val fresh = remember(first.book) { BookAch.unseen(c) }
    LaunchedEffect(first.book) {
        // the book looked through now, if it was not yet: its chapters, names and words come into the set
        s = withContext(Dispatchers.IO) { BookAch.refresh(c, first.path, true) }
        looking = false
        delay(2500)
        withContext(Dispatchers.IO) { BookAch.markSeen(c) }
    }
    val items = itemsOf(s, fresh)
    fun pick(vararg id: String) = items.filter { it.medal.id in id }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cols = if (maxWidth >= 560.dp) 6 else 3
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("‹ Все книги") } }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FramedCover(s, Modifier.width(112.dp))
                    Column(Modifier.padding(start = 16.dp).weight(1f)) {
                        Text(s.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(s.genre.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${s.count} из ${s.medals.size} медалей", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                        Bar(s.count.toFloat() / s.medals.size.coerceAtLeast(1), Modifier.padding(vertical = 6.dp))
                        Text(FRAME_NAMES[s.frame] + (when (s.frame) { 0 -> " — бронза за четверть набора"; 1 -> " — серебро за половину"; 2 -> " — золото за дочитанную книгу"; 3 -> " — платина за весь набор"; else -> "" }),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (looking) item { Text("Листаю книгу: ищу главы, имена и её особые слова…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
            item { coverage(s.path) }
            item { Group("Сюжет", "Чем дальше, тем интереснее", pick("act1", "act2", "half", "act4", "almost", "done"), cols, onOpen) }
            item { Group("Только в этой книге", "", pick("g1", "g2", "cast", "own"), cols, onOpen) }
            item { Group("Находки", "Слова, фразы и мысли", pick("word1", "word10", "word50", "learn5", "quote5", "note"), cols, onOpen) }
            item { Group("Привычки", "Когда и сколько", pick("first", "owl", "lark", "binge", "binge3", "loyal", "hours3", "back"), cols, onOpen) }
            item { Group("Вершина", "Всё остальное — ради неё", pick("plat"), cols, onOpen) }
        }
    }
}

// ------------------------------------------------------------------ one medal, close

@Composable
private fun MedalDialog(i: Item, onClose: () -> Unit, onShelf: () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val turnX = remember { Animatable(0f) }
    val turnY = remember { Animatable(if (i.earned) -70f else 0f) }
    val t = rememberInfiniteTransition(label = "close")
    val light by t.animateFloat(-0.6f, 1.6f, infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart), label = "closeK")
    LaunchedEffect(Unit) { turnY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 120f)) }
    var onShow by remember { mutableStateOf(i.key in Achievements.showcase(c)) }
    val tier = Color(MedalArt.tierColor(i.medal.tier))
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // the medal turns after the finger and swings back
                MedalView(i.look, 200.dp, null, Modifier
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { scope.launch { turnY.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 90f)) }; scope.launch { turnX.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 90f)) } }
                        ) { ch, by -> ch.consume(); scope.launch { turnY.snapTo((turnY.value + by.x * 0.25f).coerceIn(-65f, 65f)); turnX.snapTo((turnX.value - by.y * 0.25f).coerceIn(-65f, 65f)) } }
                    }
                    .graphicsLayer { rotationY = turnY.value; rotationX = turnX.value; cameraDistance = 14f * density }) { light }
                Text(if (i.hidden) "Тайна" else i.medal.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).graphicsLayer { rotationZ = 45f }.background(tier))
                    Text("  ${i.medal.tier.title} · ${i.medal.tier.points}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (i.earned) Text(i.medal.flavor, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
                Text(if (i.hidden) "Условие откроется вместе с медалью. Просто читайте — иногда в странное время." else i.medal.how,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                if (!i.earned && !i.hidden) {
                    val n = if (i.medal.metric == "all") "${((i.facts["all"] ?: 0f) * 100).toInt()} % набора" else i.medal.counted(i.facts)
                    if (n.isNotEmpty()) { Bar(i.medal.progress(i.facts), Modifier.padding(top = 14.dp)); Text(n, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp)) }
                }
                Text(i.from + (i.at?.takeIf { it > 0L }?.let { " · " + DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru")).format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) } ?: ""),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                Spacer(Modifier.height(16.dp))
                if (i.earned) {
                    Button(onClick = { AchShare.send(c, i.look, i.medal.title, i.medal.flavor, i.medal.how, i.from, i.medal.tier) }, modifier = Modifier.fillMaxWidth()) { Text("Показать друзьям") }
                    TextButton(onClick = { onShow = Achievements.toShowcase(c, i.key); onShelf() }) { Text(if (onShow) "Убрать с витрины" else "Поставить на витрину") }
                }
                TextButton(onClick = onClose) { Text("Закрыть") }
            }
        }
    }
}

// ------------------------------------------------------------------ words

private fun form(n: Int, one: String, few: String, many: String): String {
    val a = n % 10; val b = n % 100
    return when { a == 1 && b != 11 -> one; a in 2..4 && b !in 12..14 -> few; else -> many }
}
private fun points(n: Int) = form(n, "очко", "очка", "очков")
private fun medals(n: Int) = form(n, "медаль", "медали", "медалей")
private fun dayWord(n: Int) = form(n, "день", "дня", "дней")
