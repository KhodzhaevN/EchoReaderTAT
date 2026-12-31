package com.brahmadeo.supertonic.tts.catalog

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.bi.Interpreter
import com.brahmadeo.supertonic.tts.read.Fit
import com.brahmadeo.supertonic.tts.read.ReadStore
import com.brahmadeo.supertonic.tts.read.fitColor
import com.brahmadeo.supertonic.tts.read.form
import com.brahmadeo.supertonic.tts.read.serif
import com.brahmadeo.supertonic.tts.read.thousands
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** How long a book is, as it is said. */
internal fun hours(minutes: Int): String = if (minutes < 55) form(minutes, "минута", "минуты", "минут") else { val h = Math.round(minutes / 60f); form(h, "час", "часа", "часов") }
/** After «около»: «часа», «11 часов», «45 минут». */
internal fun near(minutes: Int): String { if (minutes < 55) return "${maxOf(5, Math.round(minutes / 5f) * 5)} минут"; val h = Math.round(minutes / 60f); return if (h == 1) "часа" else if (h % 10 == 1 && h % 100 != 11) "$h часа" else "$h часов" }
/** «Каждое 14-е слово»: easier to imagine than per cents. */
internal fun strange(share: Float): String { val n = Math.round(1 / (1 - share).coerceAtLeast(0.004f)); return "незнакомо примерно каждое $n-е слово" }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatalogScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onTest: () -> Unit) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val scope = rememberCoroutineScope(); val focus = LocalFocusManager.current
    // (the year may change while the list is open: at midnight the new books come by themselves)
    val now by produceState(java.time.LocalDateTime.now()) { while (true) { kotlinx.coroutines.delay(60_500L - java.time.LocalTime.now().second * 1000L); value = java.time.LocalDateTime.now() } }
    val all by produceState<List<CatBook>?>(null, now.year) { value = try { Catalog.books(c, now.year) } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() } }
    val opening by produceState<List<CatBook>>(emptyList(), now.year, now.monthValue) { val y = openingYear(now.toLocalDate()); value = if (y == 0) emptyList() else try { Catalog.opening(c, y) } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() } }
    var known by remember { mutableIntStateOf(ReadStore.known(c)) }; var tested by remember { mutableStateOf(ReadStore.tested(c)) }
    // (back from the test: the choice is made anew)
    val front = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused; LaunchedEffect(front) { known = ReadStore.known(c); tested = ReadStore.tested(c) }
    // the marks are kept as one line each: «Детективы|Рассказы», «A2|B1»
    var ask by rememberSaveable { mutableStateOf("") }; var order by rememberSaveable { mutableStateOf(Catalog.Order.YOURS) }; var kindLine by rememberSaveable { mutableStateOf("") }; var levelLine by rememberSaveable { mutableStateOf("") }
    val kinds = remember(kindLine) { kindLine.split('|').filter { it.isNotEmpty() }.toSet() }; val levels = remember(levelLine) { levelLine.split('|').filter { it.isNotEmpty() }.toSet() }; val marked = kinds.isNotEmpty() || levels.isNotEmpty()
    fun turn(x: String, of: Set<String>) = (if (x in of) of - x else of + x).joinToString("|")
    val mine = remember(known, tested) { if (tested) com.brahmadeo.supertonic.tts.read.Stock.level(known) else "" }
    var open by remember { mutableStateOf<CatBook?>(null) }; var openGut by remember { mutableStateOf<GutBook?>(null) }; var tick by remember { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    val found by produceState<Catalog.Found?>(null, all, ask, order, kindLine, levelLine, known) { val a = all ?: return@produceState; value = withContext(Dispatchers.Default) { Catalog.look(a, ask, kinds, levels, order, known) } }
    // the stories inside the app are of these levels too, and for the first two there is hardly anything else
    val stories by produceState<List<com.brahmadeo.supertonic.tts.read.Story>>(emptyList(), levelLine) { value = if (levels.isEmpty()) emptyList() else try { ReadStore.stories(c).filter { it.level in levels } } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() } }
    LaunchedEffect(order, kindLine, levelLine, ask) { list.scrollToItem(0) }
    // what is outside of the list: Project Gutenberg, asked only by a touch
    var far by remember(ask) { mutableStateOf<List<GutBook>?>(null) }; var farBusy by remember(ask) { mutableStateOf(false) }; var farBad by remember(ask) { mutableStateOf<String?>(null) }
    fun lookFar() { if (farBusy || ask.isBlank()) return; focus.clearFocus(); farBusy = true; farBad = null; val q = ask
        scope.launch { try { val r = Fetch.search(q); if (q == ask) far = r } catch (e: CancellationException) { throw e } catch (e: Exception) { farBad = Fetch.said(e) } finally { farBusy = false } } }

    Scaffold(topBar = { TopAppBar(title = { Text("Каталог книг") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") } }) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {
            OutlinedTextField(ask, { ask = it }, placeholder = { Text("Название или автор", maxLines = 1) }, singleLine = true, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = { if (ask.isNotEmpty()) IconButton(onClick = { ask = "" }) { Icon(Icons.Default.Clear, contentDescription = "Стереть") } }, shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                for (l in Catalog.LEVELS) { val n = found?.byLevel?.get(l); val on = l in levels
                    // (for the first two there are the app's own stories, whatever the list says)
                    FilterChip(selected = on, enabled = on || n != 0 || l < "B1" && kinds.isEmpty(), onClick = { levelLine = turn(l, levels) }, label = { Text(if (l == mine) "$l, ваш" else l) }) }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box { var menu by remember { mutableStateOf(false) }
                    FilterChip(selected = true, onClick = { menu = true }, label = { Text(order.label) }, trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = "Выбрать порядок", Modifier.size(18.dp)) })
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { for (o in Catalog.Order.entries) DropdownMenuItem(text = { Text(o.label) }, onClick = { menu = false; order = o }) } }
                for (k in Catalog.KINDS) { val n = found?.byKind?.get(k.name); val on = k.name in kinds
                    FilterChip(selected = on, enabled = on || n != 0, onClick = { kindLine = turn(k.name, kinds) }, label = { Text(if (marked && !on && n != null && n > 0) "${k.name} $n" else k.name) }) }
            }
            val books = found?.books
            if (books == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 32.dp)) {
                if (marked && !(books.isEmpty() && kinds.isEmpty() && stories.isNotEmpty())) item(key = "marked") { Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (books.isEmpty()) "Таких книг нет" else "Нашлось: ${form(books.size, "книга", "книги", "книг")}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)); TextButton(onClick = { kindLine = ""; levelLine = "" }) { Text("Сбросить") } } }
                if (stories.isNotEmpty() && kinds.isEmpty() && ask.isBlank()) item(key = "stories") { StoryShelf(stories, levels, known) { c.startActivity(com.brahmadeo.supertonic.tts.read.ReadActivity.story(c, it.id)) } }
                if (ask.isBlank() && levels == setOf("A2") && books.isNotEmpty() && kinds.isEmpty()) item(key = "few") { Text("Настоящих книг на A2 почти нет: истории выше сделаны как раз для этого уровня. Хочется настоящую, добавьте B1 и включите перевод под абзацем.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
                if (marked && books.isEmpty() && ask.isBlank()) item(key = "none") { Text(if (kinds.isEmpty() && levels.all { it < "B1" }) "Настоящих книг на этом уровне нет: и в самой простой незнакомо каждое десятое слово. Начните с историй выше, а потом добавьте B1." else if (levels == setOf("A1")) "На A1 таких книг нет. Уберите категорию: на этом уровне есть истории с подсказками." else "Уберите одну из категорий или добавьте соседний уровень.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                if (ask.isBlank() && !marked) item {
                    if (!tested) Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.secondaryContainer).padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 6.dp)) {
                        Text("Сколько слов вы знаете?", style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer)
                        Text("Пока книги подобраны для уровня A2. Проверка займёт полторы минуты, и проценты станут вашими.", style = MaterialTheme.typography.bodyMedium, color = cs.onSecondaryContainer, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
                        TextButton(onClick = onTest, modifier = Modifier.align(Alignment.End)) { Text("Проверить") } }
                    else Text("Подобрано для вашего запаса: около ${thousands(known)} слов. Проценты посчитаны по тексту каждой книги.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                }
                if (ask.isBlank() && !marked && opening.isNotEmpty()) item(key = "opening") { OpeningShelf(opening, now) { focus.clearFocus(); open = it } }
                items(books, key = { it.path }) { b -> CatRow(b, known, remember(b, tick) { Fetch.file(c, b).isFile }) { focus.clearFocus(); open = b } }
                if (ask.isNotBlank()) item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
                        if (books.isEmpty()) Text("Здесь такой книги нет.", style = MaterialTheme.typography.titleMedium)
                        if (far == null) { Text("В Project Gutenberg больше 75 000 книг. Ищите там по-английски.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 10.dp))
                            FilledTonalButton(onClick = { lookFar() }, enabled = !farBusy) { Text(if (farBusy) "Ищу" else "Искать «${ask.trim().take(30)}» там") }
                            if (farBusy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp)) }
                        farBad?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.error, modifier = Modifier.padding(top = 10.dp)) }
                        if (far?.isEmpty() == true) Text("И в Project Gutenberg ничего не нашлось.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        else if (far != null) Text("Project Gutenberg", style = MaterialTheme.typography.titleMedium)
                    }
                }
                far?.let { g -> items(g, key = { "g${it.id}" }) { b -> Row(Modifier.fillMaxWidth().clickable { openGut = b }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PaperCover(b.title, b.author, 48.dp); Column(Modifier.weight(1f).padding(start = 16.dp)) { Text(b.title, style = serif(17, 23, cs.onSurface), maxLines = 2, overflow = TextOverflow.Ellipsis); Text(b.author, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    if (remember(b, tick) { Fetch.file(c, b).isFile }) Icon(Icons.Default.CheckCircle, contentDescription = "Уже в библиотеке", tint = cs.primary) } } }
            }
        }
    }
    open?.let { b -> ModalBottomSheet(onDismissRequest = { open = null; tick++ }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { BookSheet(b, known, onOpen) } }
    openGut?.let { b -> ModalBottomSheet(onDismissRequest = { openGut = null; tick++ }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { GutSheet(b, onOpen) } }
}

/** The app's own stories of the levels asked for: in episodes, with the words explained. */
@Composable
private fun StoryShelf(all: List<com.brahmadeo.supertonic.tts.read.Story>, levels: Set<String>, known: Int, onStory: (com.brahmadeo.supertonic.tts.read.Story) -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp)) {
    val cs = MaterialTheme.colorScheme
    Text("Сериями, с подсказками", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
    Text("Истории внутри приложения, по три минуты.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp))
    androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(all, key = { it.id }) { s ->
        Column(Modifier.width(104.dp).clickable { onStory(s) }) { com.brahmadeo.supertonic.tts.read.StoryCover(s, Modifier.fillMaxWidth())
            Text(s.ru, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
            Text((if (levels.size > 1) "${s.level}, " else "") + form(s.size, "серия", "серии", "серий"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant) } } }
}

/** Which year's opening is shown on [day]: the next one from the 25th of December, this one through January; 0 — none. */
internal fun openingYear(day: LocalDate): Int = if (day.monthValue == 12 && day.dayOfMonth >= 25) day.year + 1 else if (day.monthValue == 1) day.year else 0

/** How the shelf of the first of January is called: what is to come, or what has come. */
internal fun openingLine(now: java.time.LocalDateTime, n: Int): Pair<String, String> { val books = form(n, "книга", "книги", "книг"); val open = if (n % 10 == 1 && n % 100 != 11) "откроется" else "откроются"
    if (now.monthValue == 1) return (if (now.dayOfMonth <= 7) "С Новым годом! Новых книг: $n" else "Свободны с 1 января ${now.year}") to "Права на них в России истекли: с года смерти автора прошло 70 лет."
    val left = java.time.Duration.between(now, now.toLocalDate().withDayOfMonth(31).plusDays(1).atStartOfDay()).toMinutes().toInt()
    return (if (now.dayOfMonth == 31) "В полночь $open $books" else "1 января $open $books") to (if (now.dayOfMonth == 31) "Права на них истекают. Осталось " + (if (left >= 60) "${left / 60}\u00A0ч" + (if (left % 60 > 0) " ${left % 60}\u00A0мин" else "") else "${maxOf(1, left)}\u00A0мин") + "." else "В России истекают права на них.") }

/** The books that wait for the first of January, or have just come out: a row of covers over the list. */
@Composable
internal fun OpeningShelf(books: List<CatBook>, now: java.time.LocalDateTime, onBook: (CatBook) -> Unit) {
    val cs = MaterialTheme.colorScheme; val (title, line) = openingLine(now, books.size)
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp))
        Text(line, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp))
        androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(books, key = { it.path }) { b ->
            Column(Modifier.width(92.dp).clickable { onBook(b) }) { PaperCover(b.title, b.author, 92.dp)
                Text(b.titleRu.ifEmpty { b.title }, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                Text(b.authorsRu.firstOrNull() ?: b.author, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) } } }
        HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), color = cs.outlineVariant)
    }
}

/** A book of the list: what it is, how it suits, how long it is. */
@Composable
internal fun CatRow(b: CatBook, known: Int, here: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val share = b.share(known); val fit = Fit.of(share)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
        PaperCover(b.title, b.author, 60.dp)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Row(verticalAlignment = Alignment.Top) { Text(b.title, style = serif(18, 24, cs.onSurface), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)); if (here) Icon(Icons.Default.CheckCircle, contentDescription = "Уже в библиотеке", tint = cs.primary, modifier = Modifier.padding(start = 8.dp, top = 2.dp).size(20.dp)) }
            if (b.titleRu.isNotEmpty()) Text(b.titleRu, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(b.authorRu.ifEmpty { b.author }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) { Text(b.level, style = MaterialTheme.typography.labelLarge, color = cs.onSurface); Text("${Math.round(share * 100)} % слов знакомо", style = MaterialTheme.typography.labelLarge, color = fitColor(fit)); Text(hours(b.minutes), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant) }
        }
    }
}

/** A cover made of the name alone: quiet cloth, a thin frame. */
@Composable
internal fun PaperCover(title: String, author: String, width: Dp, modifier: Modifier = Modifier) {
    val k = width.value / 60f; val tone = remember(title) { Color(Cover.colour(title)) }
    Box(modifier.size(width, width * 1.5f).clip(RoundedCornerShape(3.dp)).background(tone).padding((3 * k).dp).border(0.7.dp, Color.White.copy(alpha = 0.32f)).padding((4 * k).dp)) {
        Text(title, style = serif(1, 1, Color.White).let { it.copy(fontSize = it.fontSize * (if (title.length < 14) 9.5f else if (title.length < 34) 8f else 6.6f) * k, lineHeight = it.lineHeight * (if (title.length < 14) 11.5f else if (title.length < 34) 9.8f else 8.2f) * k) }, textAlign = TextAlign.Center, maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(top = (3 * k).dp))
        Text(author.substringAfterLast(' '), style = MaterialTheme.typography.labelSmall.let { it.copy(fontSize = it.fontSize * 0.55f * k, lineHeight = it.lineHeight * 0.55f * k, letterSpacing = it.letterSpacing * 0) }, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false, modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter))
    }
}

/** What is told of a book before it is taken: how hard it is, how long, how it is written, what it is about. */
@Composable
internal fun BookSheet(b: CatBook, known: Int, onOpen: (String) -> Unit) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val share = b.share(known); val fit = Fit.of(share)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
        Row(verticalAlignment = Alignment.Top) { PaperCover(b.title, b.author, 92.dp)
            Column(Modifier.weight(1f).padding(start = 18.dp)) {
                Text(b.title, style = serif(23, 29, cs.onSurface)); if (b.titleRu.isNotEmpty()) Text(b.titleRu, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                Text(b.author, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)); if (b.authorRu.isNotEmpty()) Text(b.authorRu, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                if (b.translators.isNotEmpty()) Text("Перевод на английский: " + b.translators.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) } }
        Column(Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerHighest).padding(16.dp)) {
            Text("${Math.round(share * 100)} % слов вам знакомы", style = MaterialTheme.typography.titleLarge, color = if (fit == Fit.EARLY) cs.onSurface else fitColor(fit))
            Text(when (fit) { Fit.EASY -> "Легко: "; Fit.RIGHT -> "В самый раз: "; Fit.HARD -> "С усилием: "; Fit.EARLY -> "Пока трудно: " } + strange(share) + "." + (if (fit >= Fit.HARD) " Включите перевод под абзацем." else ""), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = cs.outlineVariant)
            Text(listOfNotNull("Уровень книги ${b.level}.", "Около ${near(b.minutes)} чтения, ${thousands(b.words)} слов.", when { b.sentence <= 12 -> "Фразы короткие."; b.sentence >= 22 -> "Фразы длинные, в среднем ${b.sentence} слов."; else -> null },
                if (b.said >= 55) "Много разговоров." else if (b.said <= 15) "Разговоров мало." else null, if (b.old >= 3f) "Много старинных слов." else null).joinToString(" "), style = MaterialTheme.typography.bodyMedium)
        }
        if (b.about.isNotEmpty()) About(b.about, b.aboutRu)
        val free = b.free(LocalDate.now().year)
        if (free) Take(remember(b) { Fetch.file(c, b) }, onOpen) { say -> Fetch.bring(c, b, say) }
        else Text("Книга откроется 1 января ${b.opens} года, сразу после полуночи.", style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cs.secondaryContainer).padding(16.dp))
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) { Text(if (free) "Текст подготовили в Standard Ebooks. Права на книгу в России истекли, она бесплатна." else "Текст подготовили в Standard Ebooks. В России права на книгу действуют до конца года.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = { try { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://standardebooks.org/ebooks/" + b.path)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { } }) { Text("На сайте") } }
    }
}

@Composable
private fun GutSheet(b: GutBook, onOpen: (String) -> Unit) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; var info by remember(b) { mutableStateOf<GutInfo?>(null) }; var bad by remember(b) { mutableStateOf<String?>(null) }; var again by remember(b) { mutableIntStateOf(0) }
    LaunchedEffect(b, again) { bad = null; try { info = Fetch.info(b) } catch (e: CancellationException) { throw e } catch (e: Exception) { bad = Fetch.said(e) } }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
        Row(verticalAlignment = Alignment.Top) { PaperCover(b.title, b.author, 92.dp); Column(Modifier.weight(1f).padding(start = 18.dp)) { Text(b.title, style = serif(23, 29, cs.onSurface)); Text(b.author, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) } }
        val i = info; val year = LocalDate.now().year
        when {
            bad != null -> { Text(bad!!, style = MaterialTheme.typography.bodyMedium, color = cs.error, modifier = Modifier.padding(top = 18.dp)); TextButton(onClick = { again++ }) { Text("Попробовать ещё раз") } }
            i == null -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 28.dp))
            !i.text -> Text("Это запись или ноты, читать здесь нечего.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 18.dp))
            !i.free(year) && i.died > 0 -> Text("В России книга ещё под защитой: автор или переводчик умер в ${i.died} году. Скачать её здесь можно будет с ${i.died + 71} года.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 18.dp))
            !i.free(year) -> Text("Сайт не сообщает годы жизни автора или переводчика. Книга может быть ещё под защитой, поэтому скачать её здесь нельзя.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 18.dp))
            else -> { if (i.summary.isNotEmpty()) About(i.summary)
                Text("Сколько слов вам знакомо, посчитаю после скачивания.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                Take(remember(b) { Fetch.file(c, b) }, onOpen) { say -> Fetch.bring(c, b, say) } }
        }
        Text("Книга из Project Gutenberg.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp))
    }
}

/** What the book is about, in English and in Russian: [ru] — written for it, else translated on the spot. */
@Composable
private fun About(text: String, ru: String = "") {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme
    if (ru.isNotEmpty()) { Text(ru, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface, modifier = Modifier.padding(top = 18.dp)); Text(text, style = serif(16, 24, cs.onSurfaceVariant), modifier = Modifier.padding(top = 6.dp)); return }
    val tr by produceState<String?>(null, text) { value = try { val s = com.brahmadeo.supertonic.tts.bi.Sentences.of(text).map { text.substring(it) }; Interpreter.translate(c, s).let { if (it.whole) it.lines.joinToString(" ") else null } } catch (e: CancellationException) { throw e } catch (_: Exception) { null } }
    Text(text, style = serif(17, 25, cs.onSurface), modifier = Modifier.padding(top = 18.dp)); tr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)) }
}

/** The button: bring it, wait, read it. */
@Composable
private fun Take(file: java.io.File, onOpen: (String) -> Unit, bring: suspend ((String) -> Unit) -> java.io.File) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val scope = rememberCoroutineScope()
    var busy by remember(file) { mutableStateOf(false) }; var stage by remember(file) { mutableStateOf("") }; var bad by remember(file) { mutableStateOf<String?>(null) }; val here = remember(file) { file.isFile }
    Button(enabled = !busy, onClick = { busy = true; bad = null; stage = if (here) "" else "Соединение"
        scope.launch { try { onOpen(bring { s -> scope.launch { stage = s } }.absolutePath) } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Catalog", "take: $e"); bad = Fetch.said(e) } finally { busy = false } } },
        // (what is being done is said on the button itself: it is to be read, not only seen as shut)
        colors = ButtonDefaults.buttonColors(disabledContainerColor = cs.surfaceContainerHighest, disabledContentColor = cs.onSurface),
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp).heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp)) { Text(if (busy) stage else if (here) "Читать" else "Скачать и читать", style = MaterialTheme.typography.titleMedium) }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
    bad?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.error, modifier = Modifier.padding(top = 10.dp)) }
}
