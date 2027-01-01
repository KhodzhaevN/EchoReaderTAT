package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.Grammar
import com.brahmadeo.supertonic.tts.read.Look
import com.brahmadeo.supertonic.tts.read.LookCard
import com.brahmadeo.supertonic.tts.read.Meet
import com.brahmadeo.supertonic.tts.read.Phrasal
import com.brahmadeo.supertonic.tts.read.ReadStore
import com.brahmadeo.supertonic.tts.read.Words
import com.brahmadeo.supertonic.tts.utils.DictStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** EchoReaderTAT: what the reader page asks of the screen it is on: the voice waits while a word is looked at, a word is said, kept, looked for in the book. */
class WordActions(
    /** The voice waits; goes on; goes elsewhere (then it does not go on by itself). */
    val pause: () -> Unit = {}, val resume: () -> Unit = {}, val cancel: () -> Unit = {}, val say: (String) -> Unit = {},
    /** True — it is among the cards now. */
    val save: (word: String, tr: String, phrase: String) -> Boolean = { _, _, _ -> false }, val forget: (word: String) -> Unit = {}, val saved: (word: String) -> Boolean = { false },
    val find: ((String) -> Unit)? = null,
    /** Who the name belongs to, by what was read so far of the chapter [text]. */
    val who: (suspend (name: String, text: String, upTo: Int) -> Who?)? = null)

/** The word touched: in paragraph [p], at [at] of it. */
class Picked(val p: Int, val at: IntRange, val paragraph: String, val hint: Hint? = null) {
    /** The word's hint is covered: before its card the reader is asked what it means here. [answer] — what he said. */
    var options by mutableStateOf<List<String>>(emptyList()); var answer by mutableStateOf<String?>(null)
    val asks get() = hint != null && hint.closed && answer == null && options.isNotEmpty()
    val said = paragraph.substring(at)
    val sentence: IntRange = Sentences.at(Sentences.of(paragraph), at.first) ?: paragraph.indices
    val phrase get() = paragraph.substring(sentence).trim()
    var look by mutableStateOf<Look?>(null); var failed by mutableStateOf(false); var notes by mutableStateOf<List<Grammar.Note>>(emptyList())
    var saved by mutableStateOf(false); var sure by mutableStateOf(false)
    /** A name: who that is. [asked] — looked for already. */
    var name by mutableStateOf(false); var who by mutableStateOf<Who?>(null); var asked by mutableStateOf(false)
    /** The sentence translated: shown when asked for. */
    var whole by mutableStateOf(false); var told by mutableStateOf<String?>(null); var untold by mutableStateOf<String?>(null)
    /** What is lit in the text: the word, or the phrase it turned out to belong to (its words, if they stand apart). */
    val lit: List<IntRange> get() = look?.parts?.takeIf { p -> p.all { it.first >= 0 && it.last < paragraph.length } } ?: listOf(at)
    /** By what the reader says that he knows it: a phrase by its name, a word by its dictionary form. */
    fun base(m: Marks): String = look?.phrase?.name ?: m.baseOf(said)
    /** As the dictionary has it: so it goes to the cards. */
    val word: String get() = look?.word ?: said

    suspend fun load(c: Context, english: Boolean) {
        try {
            if (hint != null && hint.closed) { val book = ReadStore.wordBook(c); val pos = hint.entry.senses.getOrNull(hint.sense)?.pos ?: hint.entry.senses.firstOrNull()?.pos ?: 'n'
                val wrong = withContext(Dispatchers.Default) { book.others(ReadStore.words(c), hint.entry, hint.tr[0], pos, kotlin.random.Random(hint.base.hashCode() + p)) }; if (wrong.size == 2) options = (wrong + hint.tr[0]).shuffled() }
            if (english) { look = Look.at(c, paragraph, at); failed = look == null; notes = Grammar.of(ReadStore.words(c), paragraph, at.first)
            } else { val t = Interpreter.one(c, said, "auto", phrase).lines[0]; if (t.isNullOrBlank()) failed = true else look = Look(at, said, said, "", t, emptyList()) }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { failed = true }
    }
}

/** The words of a page worth a mark: the ones most likely unknown and the ones from the reader's cards. */
class Marks {
    private var phrasal: Phrasal? = null
    private var words: Words? = null; private var meet: Meet? = null; private var mine: Meet.Mine? = null; private var known = 0
    val seq = mutableIntStateOf(0)
    suspend fun load(c: Context) { try { words = ReadStore.words(c); known = ReadStore.known(c); meet = ReadStore.meet(c); mine = ReadStore.mine(c); phrasal = ReadStore.phrasal(c); seq.intValue++ } catch (e: CancellationException) { throw e } catch (_: Exception) { } }
    fun hard(c: Context, t: String): List<IntRange> { val w = words ?: return emptyList(); val own = mine(t).map { it.first }.toSet()
        return w.hard(t, known, emptySet()).filter { it.first !in own && !Bi.isSure(c, w.baseOf(t.substring(it))) } }
    fun mine(t: String): List<IntRange> { val m = mine ?: return emptyList(); return if (m.isEmpty) emptyList() else meet!!.find(t, m).map { it.first } }
    /** The phrasal verbs and the expressions of a paragraph that are to be marked. */
    fun phrases(c: Context, t: String): List<Phrasal.Found> = if (Phrases.mode.intValue == Phrases.OFF) emptyList() else phrasal?.find(t).orEmpty().filter { Phrases.shown(c, it) }
    fun baseOf(word: String): String = words?.baseOf(word) ?: word.lowercase()
}

/**
 * The translation under a paragraph: smaller and quieter than the book, with a thin line at its side. Not there yet, or covered:
 * bars of its length, so nothing on the page moves when it comes.
 */
@Composable
internal fun TwinLine(x: Parallel, p: Int, heard: IntRange?, style: TextStyle, light: Color) {
    val cs = MaterialTheme.colorScheme; val parts = x.ready[p]; val covered = Bi.mode.value == Bi.COVERED && x.open[p] != true
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    if (parts == null && x.lost[p] == true) { Text("Не переведено. Попробовать ещё раз", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.clickable { x.again() }.padding(vertical = 6.dp)); return }
    if (parts != null && parts.all { it.tr.isEmpty() }) return
    val shown = parts != null && !covered
    val text = remember(parts, shown, heard, light) { buildAnnotatedString {
        if (parts == null) append(x.paragraph(p)) else for (q in parts) { if (length > 0 && q.tr.isNotEmpty()) append(' '); val a = length; append(q.tr)
            if (shown && heard != null && q.at.first <= heard.last && q.at.last >= heard.first) addStyle(SpanStyle(background = light), a, length) }
        if (!shown) addStyle(SpanStyle(color = Color.Transparent), 0, length)
    } }
    val rule = cs.primary.copy(alpha = 0.35f); val bar = cs.onSurface.copy(alpha = if (parts == null) 0.05f else 0.09f)
    val touch = remember { MutableInteractionSource() }
    Text(text, style = style, color = cs.onSurfaceVariant, onTextLayout = { layout = it },
        modifier = Modifier.fillMaxWidth().drawBehind { drawRoundRect(rule, Offset(0f, 3.dp.toPx()), Size(2.dp.toPx(), size.height - 6.dp.toPx()), CornerRadius(1.dp.toPx())) }
            .then(if (Bi.mode.value == Bi.COVERED && parts != null) Modifier.clickable(touch, null) { x.open[p] = covered } else Modifier)
            .then(if (shown) Modifier else Modifier.clearAndSetSemantics { contentDescription = if (parts == null) "Переводится" else "Перевод закрыт"; if (parts != null) onClick("Показать перевод") { x.open[p] = true; true } })
            .padding(start = 12.dp, top = 1.dp, bottom = 1.dp)
            .drawBehind { if (!shown) layout?.let { l -> for (n in 0 until l.lineCount) { val h = l.getLineBottom(n) - l.getLineTop(n)
                drawRoundRect(bar, Offset(l.getLineLeft(n), l.getLineTop(n) + h * 0.27f), Size(l.getLineRight(n) - l.getLineLeft(n), h * 0.46f), CornerRadius(h * 0.23f)) } } })
}

/** The word's card: not a window over the book but a card at its edge; another word can be touched without closing it. */
@Composable
internal fun WordCard(x: Picked, english: Boolean, marks: Marks, acts: WordActions, onMeaning: (String) -> Unit, onAsk: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier, onRecall: (right: Boolean) -> Unit = {}, read: () -> Pair<String, Int> = { x.paragraph to x.paragraph.length }) {
    val c = LocalContext.current; val dictionaries = remember { DictStore.any(c) }; val cs = MaterialTheme.colorScheme; var menu by remember(x) { mutableStateOf(false) }
    LaunchedEffect(x) {
        x.load(c, english); if (x.hint == null && english) Hints.asked(c, x.look?.phrase?.name ?: Hinting.baseOf(ReadStore.words(c), ReadStore.wordBook(c), x.said)); x.saved = withContext(Dispatchers.IO) { acts.saved(x.word) || acts.saved(x.said) }; x.sure = Bi.isSure(c, x.base(marks))
        if (english && acts.who != null) { val (t, upTo) = read(); x.name = withContext(Dispatchers.Default) { WhoIs.isName(ReadStore.words(c), x.paragraph, x.at, t) }; if (x.name && !x.asked) { x.who = try { acts.who.invoke(x.said.removeSuffix("'s").removeSuffix("’s"), t, upTo) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }; x.asked = true } }
        if (Bi.keep.value && !x.name && !x.saved && !x.sure) x.look?.let { l -> x.saved = acts.save(l.word, l.main, x.phrase) } }
    LaunchedEffect(x, x.whole) { if (x.whole && x.told == null) { x.untold = null; val a = Interpreter.one(c, x.phrase, if (english) "en" else "auto", x.paragraph); x.told = a.lines[0]; if (x.told == null) x.untold = a.trouble ?: "Перевести не получилось." } }
    Surface(modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = cs.surfaceVariant, contentColor = cs.onSurface, shadowElevation = 8.dp) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(top = 8.dp).heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    if (x.asks) { Text(x.said, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                        Text("Вы уже встречали это слово. Что оно значит здесь?", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)); return@Column }
                    x.answer?.let { a -> val right = a == x.hint!!.tr[0]; Text(if (right) "Верно. Подсказка больше не понадобится" else "Здесь это «${x.hint.tr[0]}». Подсказка вернётся", style = MaterialTheme.typography.titleSmall, color = if (right) cs.primary else cs.error, modifier = Modifier.padding(bottom = 6.dp)) }
                    // (a name needs no dictionary: what the book says of it is below)
                    if (x.name && x.look == null && x.failed) Text(x.said, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                    else LookCard(x.look?.said ?: x.said, x.look, x.failed, if (x.name) emptyList() else x.notes)
                    x.who?.let { WhoCard(it) }
                    if (x.whole) { val t = x.told
                        if (t != null) Text(t, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface, modifier = Modifier.padding(top = 10.dp))
                        else if (x.untold != null) Text(x.untold!!, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                        else LinearProgressIndicator(Modifier.padding(top = 14.dp, bottom = 6.dp, end = 12.dp).fillMaxWidth()) }
                }
                IconButton(onClick = { acts.say(x.look?.said ?: x.said) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Послушать слово", tint = cs.primary) }
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Закрыть карточку") }
            }
            if (x.asks) Recall(x) { said -> x.answer = said; onRecall(said == x.hint!!.tr[0]) }
            else Row(Modifier.fillMaxWidth().padding(start = 0.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                CardButton(if (x.saved) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline, if (x.saved) "В словарике" else "В словарик", strong = !x.saved, enabled = x.look != null || x.failed) {
                    if (x.saved) { acts.forget(x.word); acts.forget(x.said); x.saved = false } else x.saved = acts.save(x.word, x.look?.main.orEmpty(), x.phrase) }
                if (!x.whole) CardButton(Icons.Default.Translate, "Вся фраза", strong = false, enabled = true) { x.whole = true }
                Box { CardButton(Icons.Default.MoreHoriz, "Ещё", strong = false) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (english) { val ph = x.look?.phrase; DropdownMenuItem(text = { Text(if (x.sure) "Снова отмечать" else if (ph != null) "Знаю это выражение" else "Знаю это слово") }, onClick = { menu = false; x.sure = !x.sure; Bi.setSure(c, x.base(marks), x.sure) })
                            if (ph != null && ph.verb) DropdownMenuItem(text = { Text("Все фразовые глаголы") }, onClick = { menu = false; c.startActivity(com.brahmadeo.supertonic.tts.ui.PhrasalActivity.intent(c)) }) }
                        acts.find?.let { f -> DropdownMenuItem(text = { Text("Где ещё в книге") }, onClick = { menu = false; f(x.look?.takeIf { it.phrase != null && it.parts.size == 1 }?.said ?: x.said) }) }
                        if (dictionaries) DropdownMenuItem(text = { Text("В моих словарях") }, onClick = { menu = false; onMeaning(x.said) })
                        DropdownMenuItem(text = { Text("Спросить ИИ") }, onClick = { menu = false; onAsk() })
                    } }
            }
        }
    }
}

/** Who the name belongs to: how the book itself brought him in, and what it has said of him so far. A sentence touched is translated. */
@Composable
private fun WhoCard(w: Who) {
    val cs = MaterialTheme.colorScheme; val c = LocalContext.current
    Text(if (w.times == 1) "Кто это: появляется впервые" else "Кто это: до этого места ${w.times} ${times(w.times)}", style = MaterialTheme.typography.titleSmall, color = cs.onSurface, modifier = Modifier.padding(top = 12.dp))
    @Composable fun line(head: String, s: Said) { var on by remember(s) { mutableStateOf(false) }; var ru by remember(s) { mutableStateOf<String?>(null) }
        LaunchedEffect(on) { if (on && ru == null) ru = try { Interpreter.one(c, s.text.trim('…'), "en", s.text).lines[0] ?: "Перевести не получилось" } catch (e: CancellationException) { throw e } catch (_: Exception) { "Перевести не получилось" } }
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Перевести") { on = !on }.padding(vertical = 5.dp)) {
            Text(listOf(head, s.chapter).filter { it.isNotEmpty() }.joinToString(": "), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            Text(s.text, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
            if (on) Text(ru ?: "Переводится…", style = MaterialTheme.typography.bodyMedium, color = cs.primary, modifier = Modifier.padding(top = 2.dp)) } }
    if (w.times > 1) { w.first?.let { line("Впервые", it) }; for (s in w.about) line("О герое", s); w.last?.let { line("В последний раз", it) }
        // (only what stands above is given to it: it may know the book, and must not tell what comes)
        if (Ai.ready(c)) { var said by remember(w) { mutableStateOf<String?>(null) }; var busy by remember(w) { mutableStateOf(false) }; val scope = androidx.compose.runtime.rememberCoroutineScope()
            if (said != null) Text(said!!, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface, modifier = Modifier.padding(top = 6.dp))
            else TextButton(enabled = !busy, onClick = { busy = true; scope.launch { said = try { Ai.ask(c, null, w.name, (listOfNotNull(w.first) + w.about + listOfNotNull(w.last)).joinToString(" ") { it.text }, "Кто такой «${w.name}»? Ответь одной-двумя короткими фразами и только по этим предложениям. Не говори ничего о том, что будет в книге дальше.") } catch (e: CancellationException) { throw e } catch (e: Exception) { "ИИ не ответил. Попробуйте ещё раз." } finally { busy = false } } }) { Text(if (busy) "ИИ думает…" else "Кратко от ИИ") } } }
}
private fun times(n: Int) = if (n % 10 == 1 && n % 100 != 11) "раз" else if (n % 10 in 2..4 && n % 100 !in 12..14) "раза" else "раз"

/** The covered hint: what does the word mean here? One of three; whoever does not remember says so. */
@Composable
private fun Recall(x: Picked, onAnswer: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    for (o in x.options) Surface(onClick = { onAnswer(o) }, shape = RoundedCornerShape(14.dp), color = cs.surface, contentColor = cs.onSurface, modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 3.dp, end = 12.dp)) {
        Text(o, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) }
    TextButton(onClick = { onAnswer("") }) { Text("Не помню") }
}

@Composable
private fun CardButton(icon: ImageVector, label: String, strong: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)); Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(start = 6.dp)) }
}

/** The translator chosen is silent, the phone does its work, and worse: why it is so, and the way to another one. */
@Composable
internal fun RoughCard(why: String, onChange: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = cs.surfaceVariant, contentColor = cs.onSurface, shadowElevation = 8.dp) {
        Column(Modifier.padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 4.dp)) {
            Text("Пока переводит сам телефон, это грубее", style = MaterialTheme.typography.titleSmall)
            Text(why.removeSuffix(" Пока переводит телефон."), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = onChange) { Text("Выбрать другой") }; TextButton(onClick = onClose) { Text("Понятно") } }
        }
    }
}

/** How one reads here: shown once, over the first English page. */
@Composable
internal fun CoachCard(onTwin: () -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = cs.surfaceVariant, contentColor = cs.onSurface, shadowElevation = 8.dp) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp)) {
            Text("Как здесь читать", style = MaterialTheme.typography.titleMedium)
            for ((a, b) in listOf("Коснитесь слова" to "и увидите, что оно значит именно в этой фразе.", "Удерживайте фразу" to "чтобы перевести её целиком, повторить или читать с этого места.", "Коснитесь поля или пустого места" to "чтобы показать или убрать кнопки."))
                Row(Modifier.padding(top = 12.dp, end = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.padding(top = 7.dp).size(7.dp).background(cs.primary, CircleShape))
                    Column { Text(a, style = MaterialTheme.typography.titleSmall); Text(b, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) } }
            // what leaves the phone is said before it leaves
            if (Interpreter.engine(LocalContext.current) == Interpreter.AUTO) Text("Переводит Google. Чтобы текст не уходил из телефона, удерживайте значок перевода и выберите «Только телефон».", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, end = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onTwin) { Text("Показать перевод") }
                Button(onClick = onDone, modifier = Modifier.padding(start = 6.dp)) { Text("Понятно", maxLines = 1) }
            }
        }
    }
}
