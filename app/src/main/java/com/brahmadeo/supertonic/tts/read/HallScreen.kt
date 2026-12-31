package com.brahmadeo.supertonic.tts.read

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.utils.EbookManager
import com.brahmadeo.supertonic.tts.utils.GoalCoach
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Where the screens lead. */
internal class Nav(val go: (String) -> Unit, val back: () -> Unit, val listen: ((Story) -> Unit)?, val pickFile: (() -> Unit)?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Page(title: String, nav: Nav, content: @Composable (PaddingValues) -> Unit) = Scaffold(topBar = {
    TopAppBar(title = { Text(title) }, navigationIcon = { IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") } })
}) { content(it) }

/** The hall: how things stand in the dungeon, the next room, what to read by the reader's level, the folders. */
@Composable
internal fun HallScreen(nav: Nav, tick: Int) {
    val c = LocalContext.current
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
    var asked by remember { mutableStateOf(ReadStore.whenAsked(c)) }
    Page("Читать", nav) { pad ->
        val x = d
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Dungeon(q, on, piece?.takeIf { it.key == on }, x?.you?.firstOrNull()?.first, nav) }
            if (x == null) return@LazyColumn
            if (x.q.rooms > 0 && !asked) item { WhenCard { asked = true } }
            item { Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(if (x.tested) "Словарь: около ${thousands(x.known)} слов" else "Какой у вас уровень?", style = MaterialTheme.typography.titleMedium)
                    Text(if (x.tested) "Уровень ${remember(x) { Stock.levelLine(Belief.of(x.known, ReadStore.reader(c).sd)) }}. Уточняется, пока вы читаете." else "Полторы минуты на проверку, и книги подберутся под вас.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (x.tested) TextButton({ nav.go("test") }) { Text("Проверить") } else FilledTonalButton({ nav.go("test") }) { Text("Проверить") }
            } }
            if (x.you.isNotEmpty()) { item { Heading(if (x.you.first().second >= 0.9f) "Подходит вам" else "Начните с этого") }
                item { LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(x.you.take(8), key = { it.first.id }) { (s, share) ->
                    Column(Modifier.width(118.dp).clickable { nav.go("story:${s.id}") }) {
                        StoryCover(s, Modifier.fillMaxWidth(), ReadStore.read(c, s.id) / s.size.toFloat())
                        Text("${s.level}, ${fitWord(s, share)}", style = MaterialTheme.typography.labelLarge, color = fitColor(Fit.of(share)), modifier = Modifier.padding(top = 8.dp), maxLines = 2)
                        Text((if (s.whole) "книга, " else "") + form(s.size, "серия", "серии", "серий"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        mine[s.id]?.takeIf { it > 0 }?.let { Text("ваших слов: $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary) }
                    } } } } }
            item { Heading("Папки") }
            val (whole, short) = x.all.partition { it.whole }
            item { val read = short.count { it.id in x.q.relics }
                Way("bookshelf", "Адаптированная литература", form(short.size, "история", "истории", "историй") + " от A1 до B2" + if (read > 0) ", прочитано $read" else "", { nav.go("shelf") }) }
            item { Way("quill-ink", "История под вас", "ИИ сочинит рассказ с вашими словами", { nav.go("tale") }) }
            if (whole.isNotEmpty()) item { Way("spell-book", "Книги целиком", form(whole.size, "книга", "книги", "книг") + " внутри приложения: Оз, Холмс, Призрак Оперы", { nav.go("whole") }) }
            item { Way("open-book", "Мои книги сериями", if (x.own == 0) "Добавьте книгу, и она разделится на части по три минуты" else form(x.own, "книга", "книги", "книг") + " из библиотеки, частями по три минуты", { nav.go("own") }) }
            item { Way("compass", "Что читать дальше", "Настоящие книги под ваш словарь", { nav.go("advice") }) }
            item { Way("locked-chest", "Находки", "${x.q.bag.size} из ${LootCatalog.ALL.size}" + if (x.q.relics.isNotEmpty()) ", реликвий ${x.q.relics.size}" else "", { nav.go("bag") }) }
        }
    }
}

/** The dark panel at the top: the torch, the floor, the line that calls on, one button. */
@Composable
private fun Dungeon(q: Quest, on: String?, x: Piece?, first: Story?, nav: Nav) {
    val now = ReadStore.today(); val t = q.torchOn(now); val today = q.todayOn(now); val floor = LootCatalog.floor(if (q.guardWaits) q.floor - 1 else q.floor)
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(28.dp)).background(Night.stone).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Torch(58.dp, t > 0)
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(when { t > 0 -> "Факел горит $t ${GoalCoach.days(t)}"; q.rooms > 0 -> "Факел погас"; else -> "Подземелье библиотеки" }, style = MaterialTheme.typography.titleLarge, color = Night.text)
                Text(when {
                    q.rooms == 0 -> "Прочитали серию, прошли комнату"
                    t == 0 -> "Одна серия, и он снова загорится"
                    today > 0 -> "Сегодня уже ${form(today, "комната", "комнаты", "комнат")}"
                    q.day < now - 1 -> "Держится на масле, загляните сегодня"
                    else -> "Сегодня вы ещё не спускались"
                }, style = MaterialTheme.typography.bodyMedium, color = Night.muted)
            }
        }
        FloorMap(q, Modifier.padding(top = 16.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Text("Этаж ${(if (q.guardWaits) q.floor - 1 else q.floor) + 1}. ${LootCatalog.floorName(if (q.guardWaits) q.floor - 1 else q.floor)}", style = MaterialTheme.typography.bodyMedium, color = Night.muted, modifier = Modifier.weight(1f).padding(end = 12.dp))
            Text(if (q.guardWaits) "у стража" else if (q.toChest == 1) "здесь сундук" else "до сундука ${q.toChest}", style = MaterialTheme.typography.bodyMedium, color = Night.flame)
        }
        if (q.guardWaits) OutlinedButton({ nav.go("guard") }, Modifier.fillMaxWidth().padding(top = 14.dp).height(50.dp), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Night.flame)) {
            Glyph(floor.icon, 22.dp, Night.flame); Text("Выйти к стражу", color = Night.flame, modifier = Modifier.padding(start = 10.dp)) }
        if (on != null) {
            // the line itself is the invitation; at the very start of a book — what it is about
            val kept = ReadStore.hook(LocalContext.current)
            val line = kept?.second?.ifEmpty { null } ?: x?.story?.about ?: x?.paragraphs?.firstOrNull()?.let { Episodes.opening(it, 0) }.orEmpty()
            Text(x?.book ?: kept?.first.orEmpty(), style = MaterialTheme.typography.labelLarge, color = Night.muted, modifier = Modifier.padding(top = 20.dp))
            Text(line, style = serif(21, 29, Night.text), maxLines = 5, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            FireButton({ nav.go("read:$on") }, Modifier.fillMaxWidth().padding(top = 16.dp)) { Text(if (x == null) "Читать" else "Читать, ${form(x.minutes, "минута", "минуты", "минут")}", style = MaterialTheme.typography.titleMedium) }
        } else if (first != null) {
            Text(first.ru, style = MaterialTheme.typography.labelLarge, color = Night.muted, modifier = Modifier.padding(top = 20.dp))
            Text(first.about, style = serif(21, 29, Night.text), modifier = Modifier.padding(top = 4.dp))
            FireButton({ nav.go("story:${first.id}") }, Modifier.fillMaxWidth().padding(top = 16.dp)) { Text(if (q.rooms == 0) "Начать с этой истории" else "Взять эту историю", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** «Адаптированная литература» or, with [whole], «Книги целиком»: by levels, with how each suits the reader. */
@Composable
internal fun ShelfScreen(nav: Nav, tick: Int, whole: Boolean) {
    val c = LocalContext.current; var d by remember { mutableStateOf<List<Pair<Story, Float>>?>(null) }
    LaunchedEffect(tick) { val k = ReadStore.known(c); d = ReadStore.stories(c).filter { it.whole == whole }.map { it to ReadStore.mix(c, it).share(k) } }
    val mine = Stock.level(ReadStore.known(c))
    Page(if (whole) "Книги целиком" else "Адаптированная литература", nav) { pad -> LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
        if (whole) item { Text("Настоящие книги, порезанные на серии. Редкие слова заменены простыми, сюжет авторский. Любое слово объясняется нажатием, интернет не нужен.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
        for ((level, list) in d.orEmpty().groupBy { it.first.level }) {
            item(key = level) { Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(level, style = MaterialTheme.typography.headlineSmall); Text((if (whole) "" else LEVELS[level].orEmpty()) + if (level == mine) (if (whole) "Ваш уровень" else ". Ваш уровень") else "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp)) } }
            items(list, key = { it.first.id }) { (s, share) -> StoryRow(s, share, ReadStore.read(c, s.id)) { nav.go("story:${s.id}") } }
        }
    } }
}
private val LEVELS = mapOf("A1" to "самые простые слова", "A2" to "простые фразы, много диалогов", "B1" to "почти настоящий язык", "B2" to "близко к оригиналу")

@Composable
internal fun StoryRow(s: Story, share: Float, read: Int, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    StoryCover(s, Modifier.width(62.dp), read / s.size.toFloat(), small = true)
    Column(Modifier.padding(start = 16.dp).weight(1f)) {
        Text(s.ru, style = MaterialTheme.typography.titleMedium)
        Text("${s.kind}, ${form(s.size, "серия", "серии", "серий")}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (read >= s.size) "прочитана" else if (read > 0) "вы на серии ${read + 1}" else fitLine(share, s), style = MaterialTheme.typography.bodyMedium, color = if (read > 0) MaterialTheme.colorScheme.primary else fitColor(Fit.of(share)))
    }
}

/** A story's page: what it is, its episodes (a whole book — its chapters); the ones read can be opened again. */
@Composable
internal fun StoryScreen(id: String, nav: Nav, tick: Int) {
    val c = LocalContext.current; var s by remember { mutableStateOf<Story?>(null) }; var share by remember { mutableStateOf(0f) }
    // (a whole book is read from its file here: not on the screen's thread)
    LaunchedEffect(id) { val x = ReadStore.stories(c).firstOrNull { it.id == id }; if (x != null) { share = ReadStore.mix(c, x).share(ReadStore.known(c)); withContext(Dispatchers.IO) { x.episodes }; s = x } }
    val x = s; val read = remember(tick, x) { x?.let { ReadStore.read(c, it.id) } ?: 0 }
    Page("", nav) { pad -> if (x != null) LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { Row(Modifier.padding(horizontal = 20.dp)) {
            StoryCover(x, Modifier.width(132.dp))
            Column(Modifier.padding(start = 18.dp).weight(1f)) {
                Text(x.ru, style = MaterialTheme.typography.headlineSmall)
                Text("${x.level}, ${x.kind}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                Text(x.by, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fitLine(share, x), style = MaterialTheme.typography.titleSmall, color = fitColor(Fit.of(share)), modifier = Modifier.padding(top = 10.dp))
                Text("${form(x.size, "серия", "серии", "серий")}, всего ${if (x.minutes < 90) "${x.minutes} мин" else "${Math.round(x.minutes / 60f)} ч"}", style = MaterialTheme.typography.bodyMedium)
            }
        } }
        item { Text(x.about, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) }
        item { Column(Modifier.padding(horizontal = 20.dp)) {
            FireButton({ ReadStore.choose(c, "s:${x.id}", x.title, x.episodes.getOrNull(read - 1)?.hook?.takeIf { read < x.size } ?: x.about); nav.go("read:s:${x.id}") }, Modifier.fillMaxWidth()) { Text(when { read == 0 -> "Начать"; read >= x.size -> "Читать заново"; else -> "Читать серию ${read + 1}" }, style = MaterialTheme.typography.titleMedium) }
            nav.listen?.let { l -> OutlinedButton({ l(x) }, Modifier.fillMaxWidth().padding(top = 10.dp).height(50.dp), shape = RoundedCornerShape(16.dp)) { Text("Слушать в плеере по ролям") } }
        } }
        if (!x.whole) { item { Heading("Серии") }
            items(x.size) { i -> val done = i < read; val here = i == read
                Contents(i + 1, if (done || here) x.episodes[i].title else "Закрыто", if (done) "прочитана" else "${x.episodes[i].minutes} мин", done, here) { nav.go(if (done) "again:${x.id}:$i" else "read:s:${x.id}") } }
        } else { item { Heading("Главы") }
            val heads = x.episodes.indices.filter { i -> i == 0 || !PART.containsMatchIn(x.episodes[i].title) }
            items(heads.size) { k -> val a = heads[k]; val b = heads.getOrElse(k + 1) { x.size }; val done = b <= read; val here = read in a until b
                Contents(k + 1, x.episodes[a].title, if (done) "прочитана" else if (here) "серия ${read - a + 1} из ${b - a}" else form(b - a, "серия", "серии", "серий"), done, here) { nav.go(if (done) "again:${x.id}:$a" else "read:s:${x.id}") } }
        }
    } }
}
private val PART = Regex(" \\(\\d+\\)$")

@Composable
private fun Contents(n: Int, title: String, note: String, done: Boolean, here: Boolean, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clickable(enabled = done || here, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
    Text("$n", style = MaterialTheme.typography.titleMedium, color = if (here) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(36.dp))
    Text(title, style = serif(17, 23, if (done || here) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant), modifier = Modifier.weight(1f))
    Text(note, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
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
    Page("Мои книги сериями", nav) { pad -> LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { Text("Глава делится на части минуты по три, и каждая обрывается там, где интереснее. Место общее с плеером: можно читать глазами, а продолжить на слух.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
        val l = list
        if (l != null && l.isEmpty()) item { Column(Modifier.padding(20.dp)) { Text("В библиотеке пока нет книг. Подойдут EPUB, FB2 и TXT.", style = MaterialTheme.typography.bodyLarge)
            nav.pickFile?.let { p -> FilledTonalButton(p, Modifier.padding(top = 14.dp)) { Text("Добавить книгу") } } } }
        items(l.orEmpty(), key = { it.path }) { x -> val m = x.mix; val foreign = m != null && m.total == 0
            Row(Modifier.fillMaxWidth().clickable(enabled = !foreign) { ReadStore.choose(c, "b:${x.path}", x.title, ""); nav.go("read:b:${x.path}") }.padding(horizontal = 20.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(x.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val f = m?.takeIf { !foreign }?.share(known)
                    Text(if (m == null) "Считаю знакомые слова…" else if (foreign) "Не на английском" else fitLine(f!!), style = MaterialTheme.typography.bodyMedium, color = if (f != null) fitColor(Fit.of(f)) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!foreign) TextButton({ ReadStore.choose(c, "b:${x.path}", x.title, ""); nav.go("read:b:${x.path}") }) { Text("Читать") }
            }
        }
    } }
}

/** «Что читать дальше»: real books, the ones within reach first. */
@Composable
internal fun AdviceScreen(nav: Nav) {
    val c = LocalContext.current; val known = ReadStore.known(c); var d by remember { mutableStateOf<List<ReadStore.Advice>>(emptyList()) }
    LaunchedEffect(Unit) { d = ReadStore.advice(c) }
    Page("Что читать дальше", nav) { pad -> LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { Text("Это обычные издания: купите или возьмите в библиотеке, потом добавьте файл сюда. Сколько слов нужно, оценено примерно.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
        val parts = listOf("По силам сейчас" to d.filter { it.need <= known * 1.15f }.sortedByDescending { it.need }.take(8), "Следующий шаг" to d.filter { it.need > known * 1.15f && it.need <= known * 1.8f }, "На вырост" to d.filter { it.need > known * 1.8f })
        for ((name, list) in parts) if (list.isNotEmpty()) {
            item(key = name) { Heading(name) }
            items(list, key = { it.title + it.by }) { b -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text(b.title, style = serif(19, 25, MaterialTheme.colorScheme.onSurface))
                Text("${b.by}. ${b.kind}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(b.why, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
                Text("около ${thousands(b.need)} слов", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
            }; HorizontalDivider(Modifier.padding(horizontal = 20.dp)) }
        }
        nav.pickFile?.let { p -> item { FilledTonalButton(p, Modifier.padding(20.dp)) { Text("Добавить книгу из файла") } } }
    } }
}
