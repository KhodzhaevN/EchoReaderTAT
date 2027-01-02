package com.brahmadeo.supertonic.tts.read

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.art.Candles
import com.brahmadeo.supertonic.tts.ui.art.LivingHall
import com.brahmadeo.supertonic.tts.ui.art.rememberLive
import com.brahmadeo.supertonic.tts.utils.EbookManager
import com.brahmadeo.supertonic.tts.utils.GoalCoach
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Where the screens lead. */
internal class Nav(val go: (String) -> Unit, val back: () -> Unit, val listen: ((Story) -> Unit)?, val pickFile: (() -> Unit)?)

/** A page of «Читать»: one of the rooms of the library above, its own text under it. */
@Composable
internal fun Page(title: String, nav: Nav, room: com.brahmadeo.supertonic.tts.ui.art.Room, line: String? = null, crop: Float = 0.55f, content: @Composable () -> Unit) = com.brahmadeo.supertonic.tts.ui.art.RoomPage(room, title, line, nav.back, tall = 208.dp, crop = crop) { content() }

/**
 * The hall: the library itself, lit by the reader's own fire; the room one is at, what to read by the reader's level, the doors
 * further on. [tools] — what stands over the picture on the right when the hall is the app's first screen.
 */
@Composable
internal fun HallScreen(nav: Nav, tick: Int, home: Boolean = false, bottom: androidx.compose.ui.unit.Dp = 0.dp, dive: Animatable<Float, androidx.compose.animation.core.AnimationVector1D> = remember { Animatable(0f) }, tools: (@Composable RowScope.() -> Unit)? = null) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme
    class Data(val q: Quest, val known: Int, val tested: Boolean, val you: List<Pair<Story, Float>>, val all: List<Story>, val own: Int)
    var d by remember { mutableStateOf<Data?>(null) }; var piece by remember { mutableStateOf<Piece?>(null) }; var gone by remember { mutableStateOf<String?>(null) }; var mine by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    // the torch and the line one stopped at are known at once, the shelves a moment later, what needs the texts themselves — last
    val q = remember(tick) { ReadStore.quest(c) }; val on = remember(tick) { ReadStore.current(c) }?.takeIf { it != gone }          // (the book's file may have been removed since)
    LaunchedEffect(tick) {
        val st = ReadStore
        d = Data(st.quest(c), st.known(c), st.tested(c), st.forYou(c), st.stories(c), withContext(Dispatchers.IO) { EbookManager.getRecentBooks(c).count { !it.path.endsWith(".pdf", true) && File(it.path).isFile } })
        val now = st.current(c); piece = now?.let { st.piece(c, it) }; gone = if (piece == null) now else null
        try { mine = st.mineIn(c); st.wordBook(c) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Read", "own words: ${e.message}") }
    }
    var asked by remember { mutableStateOf(ReadStore.whenAsked(c)) }; val list = rememberLazyListState(); val x = d
    // into the book: the eye goes down to the open page, and the reading begins from it
    var into by remember { mutableStateOf<String?>(null) }; val live = rememberLive()
    LaunchedEffect(into) { val r = into ?: return@LaunchedEffect; if (live) dive.animateTo(1f, tween(760, easing = FastOutSlowInEasing)); nav.go(r); kotlinx.coroutines.delay(300); into = null; dive.snapTo(0f) }
    LaunchedEffect(tick) { dive.snapTo(0f); into = null }
    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = cs.background) { Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 36.dp + bottom)) {
            item(key = "hall") { HallTop(q, on, piece?.takeIf { it.key == on }, x?.you?.firstOrNull()?.first, nav, home, tools, tick, { dive.value }, { if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 0f }) { if (list.firstVisibleItemIndex == 0) into = it else nav.go(it) } }
            if (x == null) return@LazyColumn
            if (x.q.rooms > 0 && !asked) item { WhenCard { asked = true } }
            if (x.you.isNotEmpty()) { item { Heading(if (x.you.first().second >= 0.9f) "Подходит вам" else "Начните с этого") }
                item { LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) { items(x.you.take(8), key = { it.first.id }) { (s, share) ->
                    Column(Modifier.width(138.dp).clickable { nav.go("story:${s.id}") }) {
                        StoryCover(s, Modifier.fillMaxWidth().flies("cover:${s.id}"), ReadStore.read(c, s.id) / s.size.toFloat())
                        Text(s.ru, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${s.level}, ${fitWord(s, share)}", style = MaterialTheme.typography.labelMedium, color = fitColor(Fit.of(share)), maxLines = 2)
                        Text((if (s.whole) "книга, " else "") + form(s.size, "серия", "серии", "серий"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        mine[s.id]?.takeIf { it > 0 }?.let { Text("ваших слов: $it", style = MaterialTheme.typography.labelMedium, color = cs.primary) }
                    } } } } }
            item { Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 26.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(if (x.tested) "Ваш словарь: около ${thousands(x.known)} слов" else "Какой у вас уровень?", style = MaterialTheme.typography.titleMedium)
                    Text(if (x.tested) "Уровень ${remember(x) { Stock.levelLine(Belief.of(x.known, ReadStore.reader(c).sd)) }}. Уточняется, пока вы читаете." else "Полторы минуты на проверку, и книги подберутся под вас.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                if (x.tested) TextButton({ nav.go("test") }) { Text("Проверить") } else FilledTonalButton({ nav.go("test") }) { Text("Проверить") }
            } }
            item { Heading("Двери зала") }
            val (whole, short) = x.all.partition { it.whole }; val read = short.count { it.id in x.q.relics }; val fresh = short.count { it.fresh && ReadStore.read(c, it.id) == 0 }
            item { Doors(listOfNotNull(
                Way("bookshelf", "Истории по уровням", form(short.size, "история", "истории", "историй") + " от A1 до B2" + (if (fresh > 0) ", новых $fresh" else "") + if (read > 0) ", прочитано $read" else "") { nav.go("shelf") },
                if (whole.isEmpty()) null else Way("spell-book", "Книги целиком", "Оз, Холмс, Призрак Оперы и ещё ${whole.size - 3}") { nav.go("whole") },
                Way("quill-ink", "История под вас", "ИИ сочинит рассказ с вашими словами") { nav.go("tale") },
                Way("open-book", "Мои книги сериями", if (x.own == 0) "Ваша книга частями по три минуты" else form(x.own, "книга", "книги", "книг") + ", частями по три минуты") { nav.go("own") },
                Way("compass", "Что читать дальше", "Настоящие книги под ваш словарь") { nav.go("advice") },
                Way("locked-chest", "Находки", "${x.q.bag.size} из ${LootCatalog.ALL.size}" + if (x.q.relics.isNotEmpty()) ", реликвий ${x.q.relics.size}" else "") { nav.go("bag") })) }
        }
        // the clock stays readable when the picture has gone up
        val up by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 600 } }; val veil by animateFloatAsState(if (up) 1f else 0f, tween(220), label = "veil")
        Box(Modifier.fillMaxWidth().graphicsLayer { alpha = veil }.background(cs.background.copy(alpha = 0.94f)).statusBarsPadding())
        if (dive.value > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = ((dive.value - 0.58f) / 0.40f).coerceIn(0f, 1f) }.background(cs.surface))
    } }
}

/** What the picture of the hall carries: the days of the fire, the candles of the floor, the line that calls on, one button. */
@Composable
private fun HallTop(q: Quest, on: String?, x: Piece?, first: Story?, nav: Nav, home: Boolean, tools: (@Composable RowScope.() -> Unit)?, tick: Int, dive: () -> Float, scroll: () -> Float, read: (String) -> Unit) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val now = ReadStore.today(); val t = q.torchOn(now); val today = q.todayOn(now); val at = if (q.guardWaits) q.floor - 1 else q.floor; val floor = LootCatalog.floor(at)
    val conf = androidx.compose.ui.platform.LocalConfiguration.current; val high = minOf(conf.screenWidthDp / 0.84f, maxOf(300f, conf.screenHeightDp * 0.525f)).dp
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(high)) {
            LivingHall(t > 0, cs.background, Modifier.fillMaxSize(), dive = dive, scroll = scroll)
            if (remember(tick) { ReadStore.holidays(java.time.LocalDate.now()) }) com.brahmadeo.supertonic.tts.ui.Garland(tick, Modifier.statusBarsPadding().padding(top = 50.dp).graphicsLayer { alpha = 1f - dive() * 2f; translationY = scroll() * 0.42f }) { c.startActivity(com.brahmadeo.supertonic.tts.ui.YearActivity.intent(c)) }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!home) GlassTool(Icons.AutoMirrored.Filled.ArrowBack, "Назад", nav.back)
                Box(Modifier.weight(1f)); tools?.invoke(this)
            }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 22.dp).graphicsLayer { alpha = 1f - dive() * 2f }) {
                Text(when { t > 0 -> "Факел горит $t\u00A0${GoalCoach.days(t)}"; q.rooms > 0 -> "Факел погас"; else -> "Подземелье библиотеки" }, style = MaterialTheme.typography.displaySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold, fontFeatureSettings = "onum"), color = cs.onBackground)
                Text(when {
                    q.rooms == 0 -> "Прочитали серию, прошли комнату"
                    t == 0 -> "Одна серия, и он снова загорится"
                    today > 0 -> "Сегодня уже ${form(today, "комната", "комнаты", "комнат")}"
                    q.day < now - 1 -> "Держится на масле, загляните сегодня"
                    else -> "Сегодня вы ещё не спускались"
                }, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
            }
        }
        Column(Modifier.graphicsLayer { alpha = 1f - dive() * 2f }) {
            Candles(if (q.guardWaits) Quest.FLOOR else q.rooms % Quest.FLOOR, floor.icon, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 6.dp)) {
                Text("Этаж ${at + 1}. ${LootCatalog.floorName(at)}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Text(if (q.guardWaits) "у стража" else if (q.toChest == 1) "здесь сундук" else "до сундука ${q.toChest}", style = MaterialTheme.typography.labelLarge, color = cs.primary)
            }
            Column(Modifier.padding(horizontal = 20.dp)) {
                if (q.guardWaits) OutlinedButton({ nav.go("guard") }, Modifier.fillMaxWidth().padding(top = 16.dp).height(52.dp), shape = RoundedCornerShape(15.dp), border = androidx.compose.foundation.BorderStroke(1.5.dp, cs.primary)) {
                    Glyph(floor.icon, 22.dp, cs.primary); Text("Выйти к стражу", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 10.dp)) }
                // the line itself is the invitation; at the very start of a book — what it is about
                val kept = remember(tick, x) { ReadStore.hook(c) }; val line = if (on != null) kept?.second?.ifEmpty { null } ?: x?.story?.about ?: x?.paragraphs?.firstOrNull()?.let { Episodes.opening(it, 0) }.orEmpty() else first?.about.orEmpty()
                val name = if (on != null) x?.book ?: kept?.first.orEmpty() else first?.ru.orEmpty(); val s = if (on != null) x?.story else first
                if (name.isNotEmpty() || line.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.Top) {
                    if (s != null) StoryCover(s, Modifier.width(66.dp).clickable { nav.go("story:${s.id}") }, small = true)
                    Column(Modifier.weight(1f).padding(start = if (s != null) 16.dp else 0.dp)) {
                        Text(name, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        Text(line, style = serif(20, 26, cs.onBackground), maxLines = 5, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                    }
                }
                if (on != null) FireButton({ read("read:$on") }, Modifier.fillMaxWidth().padding(top = 20.dp)) { Text(if (x == null) "Читать" else "Читать, ${form(x.minutes, "минута", "минуты", "минут")}", style = MaterialTheme.typography.titleMedium) }
                else if (first != null) FireButton({ nav.go("story:${first.id}") }, Modifier.fillMaxWidth().padding(top = 20.dp)) { Text(if (q.rooms == 0) "Начать с этой истории" else "Взять эту историю", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

/** A round button of dark glass over a picture. */
@Composable
internal fun GlassTool(icon: androidx.compose.ui.graphics.vector.ImageVector, what: String, onClick: () -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Box(Modifier.padding(4.dp).size(42.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (dark) androidx.compose.ui.graphics.Color(0x73140F0D) else androidx.compose.ui.graphics.Color(0x8CFFFFFF)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = what, tint = if (dark) Night.text else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(23.dp)) }
}

/** The ways on from the hall: doorways with light in them, two in a row. */
internal class Way(val icon: String, val title: String, val line: String, val go: () -> Unit)
@Composable
internal fun Doors(ways: List<Way>) = Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    for (pair in ways.chunked(2)) Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) { for (w in pair) Door(w, Modifier.weight(1f).fillMaxHeight()); if (pair.size == 1) Box(Modifier.weight(1f)) }
}

@Composable
private fun Door(w: Way, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val src = remember { MutableInteractionSource() }; val down by src.collectIsPressedAsState()
    // under a finger the light behind the door grows
    val k by animateFloatAsState(if (down) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 420f), label = "door")
    Column(modifier.graphicsLayer { scaleX = 1f - 0.02f * k; scaleY = 1f - 0.02f * k }.drawWithCache {
        val r = size.width / 2; val bend = size.width * 0.30f
        val arch = Path().apply { moveTo(0f, size.height - 14.dp.toPx()); lineTo(0f, bend); cubicTo(size.width * 0.02f, bend * 0.42f, size.width * 0.24f, 0f, r, 0f); cubicTo(size.width * 0.76f, 0f, size.width * 0.98f, bend * 0.42f, size.width, bend); lineTo(size.width, size.height - 14.dp.toPx())
            quadraticTo(size.width, size.height, size.width - 14.dp.toPx(), size.height); lineTo(14.dp.toPx(), size.height); quadraticTo(0f, size.height, 0f, size.height - 14.dp.toPx()); close() }
        val wall = Brush.verticalGradient(if (dark) listOf(androidx.compose.ui.graphics.Color(0xFF2B2422), androidx.compose.ui.graphics.Color(0xFF1B1717)) else listOf(androidx.compose.ui.graphics.Color(0xFFFFFFFF), androidx.compose.ui.graphics.Color(0xFFF6F4EE)))
        val o = androidx.compose.ui.geometry.Offset(r, bend * 1.05f)
        onDrawBehind {
            drawPath(arch, wall)
            clipPath(arch) { drawRect(Brush.radialGradient(listOf(Night.flame.copy(alpha = (if (dark) 0.30f else 0.20f) + 0.35f * k), androidx.compose.ui.graphics.Color.Transparent), o, size.width * (0.62f + 0.25f * k))) }
            drawPath(arch, if (dark) androidx.compose.ui.graphics.Color(0xFF4A3F38) else cs.outlineVariant, style = Stroke(1.2.dp.toPx()))
        }
    }.clickable(src, null, role = androidx.compose.ui.semantics.Role.Button, onClick = w.go).padding(start = 14.dp, end = 14.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Glyph(w.icon, 46.dp, if (dark) Night.flame else cs.primary, Modifier.padding(top = 26.dp).graphicsLayer { translationY = -3.dp.toPx() * k })
        Text(w.title, style = MaterialTheme.typography.titleMedium.copy(lineHeight = MaterialTheme.typography.titleSmall.lineHeight), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
        Text(w.line, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
    }
}

/** A habit is held by one and the same moment of the day: asked once, after the first room. The reminder comes then — if the day does not count yet. */
@Composable
private fun WhenCard(onDone: () -> Unit) {
    val c = LocalContext.current; var said by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(18.dp)) {
        val ink = MaterialTheme.colorScheme.onSecondaryContainer
        if (said != null) Text(said!!, style = MaterialTheme.typography.bodyLarge, color = ink)
        else {
            Text("Когда вам удобно читать?", style = MaterialTheme.typography.titleMedium, color = ink)
            Text("Привычка держится на одном и том же моменте дня. В это время придёт строчка из вашей истории.", style = MaterialTheme.typography.bodyMedium, color = ink, modifier = Modifier.padding(top = 4.dp))
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((name, hour) in listOf("За завтраком, в 8" to 8, "В обед, в 13" to 13, "По дороге домой, в 18" to 18, "Перед сном, в 22" to 22, "Без напоминаний" to -1))
                    OutlinedButton({ GoalCoach.setRemind(c, hour >= 0, if (hour >= 0) hour else GoalCoach.remindHour(c)); ReadStore.setWhenAsked(c)
                        said = if (hour >= 0) "Договорились. Напомню в $hour:00, если день ещё не засчитан." else "Хорошо, без напоминаний. Включить их можно в «Учёбе»." }) { Text(name) }
            }
        }
    }
    if (said != null) LaunchedEffect(Unit) { kotlinx.coroutines.delay(5000); onDone() }
}

/** «Мои книги сериями»: the library's own books, with how they suit the reader. */
@Composable
internal fun OwnScreen(nav: Nav, tick: Int) {
    val c = LocalContext.current; var list by remember { mutableStateOf<List<ReadStore.Own>?>(null) }
    LaunchedEffect(tick) {
        val b = EbookManager.getRecentBooks(c).filter { !it.path.endsWith(".pdf", true) && File(it.path).isFile }.map { ReadStore.Own(it.path, EbookManager.displayTitle(c, it) ?: "Без названия", ReadStore.ownMix(c, it.path)) }
        list = b
        for (x in b) if (x.mix == null) { val m = ReadStore.countOwn(c, x.path) ?: Words.Mix(IntArray(141), 0); list = list?.map { if (it.path == x.path) ReadStore.Own(it.path, it.title, m) else it } }
    }
    val known = ReadStore.known(c)
    Page("Мои книги сериями", nav, com.brahmadeo.supertonic.tts.ui.art.HEARTH, "Части минуты по три, место общее с плеером") { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item { Text("Каждая часть обрывается там, где интереснее. Можно читать глазами, а продолжить на слух.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) }
        val l = list
        if (l != null && l.isEmpty()) item { Column(Modifier.padding(22.dp)) { Text("В библиотеке пока нет книг. Подойдут EPUB, FB2 и TXT.", style = MaterialTheme.typography.bodyLarge)
            nav.pickFile?.let { p -> com.brahmadeo.supertonic.tts.ui.Plaque("papers", "Добавить книгу", Modifier.fillMaxWidth().padding(top = 16.dp), p) } } }
        items(l.orEmpty(), key = { it.path }) { x -> val m = x.mix; val foreign = m != null && m.total == 0; val f = m?.takeIf { !foreign }?.share(known)
            Row(Modifier.fillMaxWidth().clickable(enabled = !foreign) { ReadStore.choose(c, "b:${x.path}", x.title, ""); nav.go("read:b:${x.path}") }.graphicsLayer { alpha = if (foreign) 0.5f else 1f }.padding(horizontal = 20.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                com.brahmadeo.supertonic.tts.ui.LibraryCover(x.path, x.title, 64.dp)
                Column(Modifier.weight(1f).padding(start = 18.dp)) {
                    Text(x.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(if (m == null) "Считаю знакомые слова…" else if (foreign) "Не на английском" else fitLine(f!!), style = MaterialTheme.typography.bodyMedium, color = if (f != null) fitColor(Fit.of(f)) else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    } }
}

/** «Что читать дальше»: real books, the ones within reach first. */
@Composable
internal fun AdviceScreen(nav: Nav) {
    val c = LocalContext.current; val known = ReadStore.known(c); var d by remember { mutableStateOf<List<ReadStore.Advice>>(emptyList()) }
    LaunchedEffect(Unit) { d = ReadStore.advice(c) }
    Page("Что читать дальше", nav, com.brahmadeo.supertonic.tts.ui.art.TOWER, "Вам знакомо около ${thousands(known)} слов") { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item { Text("Это обычные издания: купите или возьмите в библиотеке, потом добавьте файл сюда. Сколько слов нужно, оценено примерно.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) }
        val parts = listOf("По силам сейчас" to d.filter { it.need <= known * 1.15f }.sortedByDescending { it.need }.take(8), "Следующий шаг" to d.filter { it.need > known * 1.15f && it.need <= known * 1.8f }, "На вырост" to d.filter { it.need > known * 1.8f })
        for ((name, list) in parts) if (list.isNotEmpty()) {
            item(key = name) { Heading(name) }
            items(list, key = { it.title + it.by }) { b -> Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                com.brahmadeo.supertonic.tts.ui.art.ClothCover(b.title, b.by.substringAfterLast(' '), Modifier.width(84.dp))
                Column(Modifier.weight(1f).padding(start = 18.dp)) {
                    Text(b.title, style = MaterialTheme.typography.titleLarge)
                    Text("${b.by}. ${b.kind}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(b.why, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
                    Text("около ${thousands(b.need)} слов", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp)) }
            } }
        }
        nav.pickFile?.let { p -> item { com.brahmadeo.supertonic.tts.ui.Plaque("papers", "Добавить книгу из файла", Modifier.fillMaxWidth().padding(20.dp), p) } }
    } }
}
