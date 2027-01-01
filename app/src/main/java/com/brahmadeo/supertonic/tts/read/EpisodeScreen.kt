package com.brahmadeo.supertonic.tts.read

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.brahmadeo.supertonic.tts.bi.overWords
import com.brahmadeo.supertonic.tts.bi.Hints
import com.brahmadeo.supertonic.tts.bi.Hinting
import com.brahmadeo.supertonic.tts.bi.Phrases
import com.brahmadeo.supertonic.tts.bi.underPhrases
import com.brahmadeo.supertonic.tts.ui.art.bleed
import com.brahmadeo.supertonic.tts.ui.theme.Motion
import com.brahmadeo.supertonic.tts.utils.AssetManager
import com.brahmadeo.supertonic.tts.utils.ReadingTools
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.random.Random

/** A word touched: the paragraph, its place there. */
private class Pick(val line: Int, val range: IntRange, val word: String, val parts: List<IntRange> = listOf(range))

/**
 * EchoReaderTAT, «Читать»: one episode. Words the reader most likely does not know are coloured; any word is explained on a
 * touch — by the story's own hint or by the app's dictionary — and goes to the cards at once; a long press gives the whole
 * paragraph. The time read counts as listening does. The door opens when the episode had time to be read.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EpisodeScreen(x: Piece, words: Words, onClose: () -> Unit, onDone: ((key: Boolean, looked: List<ReadStore.Looked>) -> Unit)?) {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val scroll = rememberScrollState()
    var size by remember { mutableIntStateOf(ReadStore.size(c)) }
    val known = remember(x) { ReadStore.known(c) }
    val trace = remember(x) { ReadStore.trace(c, x) }
    var pick by remember(x) { mutableStateOf<Pick?>(null) }
    var look by remember(x) { mutableStateOf<Look?>(null) }; var failed by remember(x) { mutableStateOf(false) }
    var asking by remember { mutableStateOf<Job?>(null) }
    val lines = remember(x) { mutableStateMapOf<Int, String>() }            // paragraphs translated
    val tops = remember(x) { IntArray(x.paragraphs.size) }
    var answer by remember(x) { mutableStateOf(trace.answer) }
    var leaving by remember(x) { mutableStateOf(false) }
    val spent = remember(x) { mutableLongStateOf(trace.ms) }
    var notes by remember(x) { mutableStateOf<List<Grammar.Note>>(emptyList()) }
    // the reader's own words of this episode: from the cards, and through ContexTAT — from the games
    var mine by remember(x) { mutableStateOf<Map<Int, List<Pair<IntRange, String>>>>(emptyMap()) }
    LaunchedEffect(x) { val m = ReadStore.mine(c); if (!m.isEmpty) { val k = ReadStore.meet(c); mine = withContext(Dispatchers.Default) { x.paragraphs.indices.associateWith { k.find(x.paragraphs[it], m) }.filterValues { it.isNotEmpty() } } } }
    // «first by ear»: the text is covered, a paragraph opens at a touch
    var ears by remember(x) { mutableStateOf(false) }; val shown = remember(x) { mutableStateMapOf<Int, Boolean>() }
    // where it was left: the paragraph that stood at the top
    LaunchedEffect(x) {
        if (trace.line <= 0) { scroll.scrollTo(0); return@LaunchedEffect }
        repeat(90) { if (tops[trace.line.coerceAtMost(tops.lastIndex)] > 0 && scroll.maxValue > 0) return@repeat; delay(16) }
        scroll.scrollTo((tops[trace.line.coerceAtMost(tops.lastIndex)] - 60).coerceAtLeast(0))
    }
    DisposableEffect(x) { onDispose { if (!leaving && onDone != null) { trace.line = tops.indexOfLast { it in 1..scroll.value + 120 }.coerceAtLeast(0); ReadStore.keepTrace(c, trace) } } }
    val voice = rememberVoice(x, scroll, tops)
    com.brahmadeo.supertonic.tts.ui.TurnByKeys(voice.at < 0) { way -> pick = null; scope.launch { scroll.animateScrollBy(scroll.viewportSize * 0.86f * way) } }
    ReadingClock(x, scroll, voice.at >= 0, pick to shown.size) { trace.ms += 1000; spent.longValue = trace.ms }

    fun touch(line: Int, at: Int) {
        if (ears && line !in shown) { shown[line] = true; return }
        val t = x.paragraphs[line]
        val m = Words.WORD.findAll(t).firstOrNull { at in it.range || at == it.range.last + 1 }
        if (m == null) { pick = null; return }
        // «turns around» is explained by the story as one
        val phrase = x.gloss.keys.filter { ' ' in it }.firstNotNullOfOrNull { k -> Regex("\\b" + Regex.escape(k) + "\\b", RegexOption.IGNORE_CASE).findAll(t).firstOrNull { m.range.first in it.range } }
        val r = phrase?.range ?: m.range; val p = Pick(line, r, t.substring(r)); pick = p; look = null; failed = false; notes = emptyList()
        val told = x.gloss[p.word.lowercase().replace('’', '\'')]
        asking?.cancel(); asking = scope.launch {
            if (Hints.level.intValue != Hinting.OFF) Hints.asked(c, if (phrase != null) phrase.value.lowercase() else ReadStore.phrasal(c).of(t, m.range)?.item?.name ?: Hinting.baseOf(words, ReadStore.wordBook(c), m.value))
            launch { notes = try { withContext(Dispatchers.Default) { Grammar.of(words, t, m.range.first) } } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Read", "grammar: ${e.message}"); emptyList() } }
            val a = try { if (told != null) Look.told(c, t, r, told) else Look.at(c, t, r) } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Read", "look: ${e.message}"); null }
            if (a == null) { failed = true; return@launch }
            if (a.range != r) pick = Pick(line, a.range, a.said, a.parts)
            look = a
            // to the cards — in the form a dictionary has; the story's hint is for the form that stands in the text
            val w = if (told != null) a.said else a.word
            val l = ReadStore.Looked(if (w[0].isUpperCase() && words.rank(w) < 15000) w.lowercase() else w, a.main, ReadStore.sentence(t, a.range.first))
            if (trace.looked.putIfAbsent(l.word.lowercase(), l) == null) withContext(NonCancellable + Dispatchers.IO) { ReadStore.toCards(c, x.book, l) }
        }
    }
    fun whole(line: Int) {
        if (ears && line !in shown || russian(x.paragraphs[line])) return
        if (line in lines) { lines.remove(line); return }
        lines[line] = "…"; scope.launch { lines[line] = try { val p = x.paragraphs[line]; val a = com.brahmadeo.supertonic.tts.bi.Interpreter.translate(c, com.brahmadeo.supertonic.tts.bi.Sentences.of(p).map { p.substring(it) }, around = p)
            if (a.whole) a.lines.joinToString(" ") else a.trouble ?: "Перевести абзац не получилось." } catch (e: CancellationException) { throw e } catch (_: Exception) { "Перевести абзац не получилось." } }
    }

    val cs = MaterialTheme.colorScheme; val live = com.brahmadeo.supertonic.tts.ui.art.rememberLive(); val come = remember(x) { Animatable(if (live) 0f else 1f) }; LaunchedEffect(x) { come.animateTo(1f, tween(420, easing = Motion.EaseOut)) }
    Surface(Modifier.fillMaxSize(), color = cs.surface, contentColor = cs.onSurface) { Box(Modifier.fillMaxSize()) {
        // (the letters come up out of the page)
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = come.value }.statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Закрыть") }
                Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(x.book, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (x.story != null) "Серия ${x.number} из ${x.total}" else "Часть ${x.number} из ${x.total} в этой главе", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
                LookOfText(size, onSize = { size = it; ReadStore.setSize(c, it) }, voice)
                IconButton(onClick = { voice.toggle() }) {
                    if (voice.waits) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Icon(if (voice.at >= 0) Icons.Default.Pause else Icons.Default.VolumeUp, contentDescription = if (voice.at >= 0) "Остановить голос" else "Прочитать вслух") }
            }
            // how far: a thread that burns down as one reads
            Fuse({ if (scroll.maxValue == 0) 1f else scroll.value / scroll.maxValue.toFloat() }, Modifier.fillMaxWidth())
            // (the strip under the system's bar is not for the text: it ran under it)
            Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(scroll).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max = 620.dp).fillMaxWidth()) {
                    if (x.name.isNotEmpty()) Text(x.name, style = serif(size + 9, (size + 9) * 5 / 4), modifier = Modifier.padding(top = 26.dp, bottom = 14.dp))
                    else Box(Modifier.height(20.dp))
                    if (onDone != null) FlowRow(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick = { if (ears) { ears = false; shown.clear() } else { ears = true; pick = null; lines.clear(); if (voice.at < 0 && !voice.waits) voice.toggle() } }, contentPadding = PaddingValues(end = 12.dp)) {
                            Icon(if (ears) Icons.Default.Visibility else Icons.Default.Headphones, contentDescription = null, modifier = Modifier.size(20.dp)); Text(if (ears) "Показать весь текст" else "Сначала на слух", modifier = Modifier.padding(start = 8.dp)) }
                        if (!ears && Hints.level.intValue == Hinting.OFF) TextButton(onClick = { Hints.setLevel(c, Hinting.USUAL) }, contentPadding = PaddingValues(end = 12.dp)) { Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(20.dp)); Text("Перевод над словами", modifier = Modifier.padding(start = 8.dp)) } }
                    val met = mine.values.flatten().map { it.second }.distinct().size
                    val note = if (ears) "Текст закрыт. Слушайте, а непонятый абзац откройте нажатием." else if (met > 0) "Подчёркнуты ваши слова из карточек: $met." else ""
                    if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 16.dp))
                    voice.trouble?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.error, modifier = Modifier.padding(bottom = 16.dp)) }
                    x.paragraphs.forEachIndexed { i, t ->
                        Line(t, size, x.gloss, x.slanted[i].orEmpty(), words, known, pick?.takeIf { it.line == i }?.parts.orEmpty(), voice.at == i, mine[i].orEmpty(), hidden = ears && i !in shown, onTap = { at -> touch(i, at) }, onLong = { whole(i) },
                            modifier = Modifier.onGloballyPositioned { tops[i] = it.positionInParent().y.toInt() })
                        lines[i]?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 14.dp).clickable { lines.remove(i) }) }
                    }
                    if (onDone != null) {
                        x.question?.let { q -> Ask(q, x.number, answer) { answer = it; trace.answer = it } }
                        x.choice?.let { ch -> Choose(ch, answer) { answer = it; trace.answer = it } }
                        SayAloud(x, words, known, trace.looked.values.map { it.word }, onListen = { voice.say(it) }, onSpeak = { voice.stop() })
                        val near by remember(scroll) { androidx.compose.runtime.derivedStateOf { scroll.maxValue > 0 && scroll.value > scroll.maxValue - scroll.viewportSize * 3 / 2 } }
                        Door(x, spent, answer, leaving, near) { key -> leaving = true; voice.stop()
                            // (the words with hints were met once more; the screen is gone by the time it is counted)
                            c.applicationContext.let { app -> kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch { try { val ph = ReadStore.phrasal(app); Phrases.meet(app, x.paragraphs.flatMap { t -> ph.find(t).map { it.item.name } }.toSet()); Phrases.save(app); Hints.episode(app, words, ReadStore.wordBook(app), ph, x.paragraphs, known, x.gloss) } catch (e: Exception) { android.util.Log.w("Read", "hints: ${e.message}") } } }
                            if (x.choice != null && x.story != null) answer?.let { ReadStore.decide(c, x.story.id, x.number - 1, it) }
                            onDone(key, trace.looked.values.toList()) }
                    } else TextButton(onClick = onClose, modifier = Modifier.padding(top = 20.dp)) { Text("Вернуться") }
                    // (after the last line — room for the word's card; the door needs none)
                    Box(Modifier.height(if (onDone != null) 28.dp else 170.dp))
                }
            }
        }
        // the word's card: low on the screen, over the text already read or not reached yet
        AnimatedVisibility(pick != null, Modifier.align(Alignment.BottomCenter), enter = fadeIn(tween(Motion.SHORT)) + slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 420f)) { it / 2 },
            exit = fadeOut(tween(Motion.SHORT)) + slideOutVertically(tween(Motion.SHORT)) { it / 3 }) {
            var shown by remember { mutableStateOf(pick) }; pick?.let { shown = it }; val a = look
            Surface(Modifier.navigationBarsPadding().padding(12.dp).widthIn(max = 560.dp).fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerHigh, shadowElevation = 12.dp, border = com.brahmadeo.supertonic.tts.ui.brass(cs.surface.luminance() < 0.5f)) {
                Row(Modifier.padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 14.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(top = 6.dp)) {
                        LookCard(shown?.word.orEmpty(), a, failed, notes)
                    }
                    IconButton(onClick = { (a?.said ?: shown?.word)?.let { voice.say(it) } }) { Icon(Icons.Default.VolumeUp, contentDescription = "Послушать слово") }
                    IconButton(onClick = { pick = null }) { Icon(Icons.Default.Close, contentDescription = "Убрать") }
                }
            }
        }
    } }
}

/** A paragraph in Russian (somebody in the story speaks it): nothing to look up there, and another voice reads it. */
private fun russian(t: String) = t.count { it in 'а'..'я' || it in 'А'..'Я' } * 2 > t.count { it.isLetter() }

/** What is known of a word: its sound, its meaning here, its other meanings. The same card stands in the player. */
@Composable
internal fun LookCard(said: String, a: Look?, failed: Boolean, notes: List<Grammar.Note> = emptyList()) {
    val cs = MaterialTheme.colorScheme
    val ph = a?.phrase
    Text(if (ph != null) a.word else said, style = serif(21, 27, cs.onSurface))
    if (ph != null) Text((if (ph.verb) "Фразовый глагол" else "Выражение") + (if (a.parts.size > 1) ", здесь разорван: ${a.said}" else if (!a.word.equals(a.said, true)) ", здесь: ${a.said}" else "").let { if (ph.verb) it else it.replace("разорван", "разорвано") }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
    else if (a != null && (a.ipa.isNotEmpty() || !a.word.equals(said, true))) Text(listOfNotNull(a.word.takeIf { !it.equals(said, true) }?.let { "от $it" }, a.ipa.takeIf { it.isNotEmpty() }?.let { "/$it/" }).joinToString("  "),
        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
    Text(if (a != null) a.main else if (failed) "Нет в словаре, а переводчик ещё не загружен. Ему один раз нужен интернет." else "…", style = MaterialTheme.typography.titleMedium, color = if (a == null) cs.onSurfaceVariant else cs.primary, modifier = Modifier.padding(top = 4.dp))
    if (a != null && a.more.isNotEmpty()) Text("Ещё: " + a.more.joinToString("; "), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    if (a != null && a.apart.isNotEmpty()) Text("По отдельности: " + a.apart, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    GrammarNotes(notes)
}

/** Where the door stands on the screen as it is opened: it goes on from there when it takes the whole screen ([RewardScreen]). */
internal object Threshold { @Volatile var y = Float.NaN }

/**
 * The door at the end: the page melts into the wall, and there it stands between its torches — shut while the episode could not
 * have been read yet, so what is behind it is given for reading.
 */
@Composable
private fun Door(x: Piece, spent: MutableLongState, answer: String?, leaving: Boolean, near: Boolean, onOpen: (key: Boolean) -> Unit) {
    val left = ((x.least - spent.longValue + 999) / 1000).coerceAtLeast(0); val cs = MaterialTheme.colorScheme
    val decide = x.choice != null && answer == null; val can = !leaving && left == 0L && !decide
    fun open() { if (can) onOpen(x.choice != null || x.question != null && answer == x.question.right) }
    Box(Modifier.bleed(22.dp).padding(top = 10.dp).fillMaxWidth().height(470.dp).clipToBounds()) {
        // a little light is seen in the chink as soon as it may be opened
        val chink by androidx.compose.animation.core.animateFloatAsState(if (can) 0.055f else 0f, tween(900), label = "chink")
        // (far from the eyes it is not drawn: its torches would burn the battery through the whole text)
        if (near) com.brahmadeo.supertonic.tts.ui.art.Doorway(Night.flame, { chink }, { 0f }, Modifier.onGloballyPositioned { Threshold.y = it.boundsInWindow().top + it.size.height / 2f }.clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, enabled = can) { open() })
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to cs.surface, 0.16f to cs.surface.copy(alpha = 0f), 0.66f to cs.surface.copy(alpha = 0f), 0.90f to cs.surface.copy(alpha = 0.92f), 1f to cs.surface)))
        Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 22.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            FireButton(onClick = { open() }, enabled = can, modifier = Modifier.fillMaxWidth()) { Text(if (left > 0) "Дверь ещё закрыта" else if (x.question != null && answer == null) "Открыть дверь без ответа" else "Открыть дверь", style = MaterialTheme.typography.titleMedium) }
            Text(if (left > 0) "Так быстро серию не прочитать. Откроется через $left с." else if (decide) "Дверь откроется, когда вы решите." else if (x.question != null && answer == null) "С верным ответом находка будет лучше." else "",
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 10.dp)) }
    }
}

/** How much is read: what is behind has burnt, and a spark sits at the end of it. */
@Composable
private fun Fuse(share: () -> Float, modifier: Modifier = Modifier) { val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f
    // (it is drawn anew only when the page moves)
    androidx.compose.foundation.Canvas(modifier.height(7.dp)) { val h = 2.dp.toPx(); val y = size.height / 2; val x = size.width * share().coerceIn(0f, 1f); val art = com.brahmadeo.supertonic.tts.ui.art.Fire
        drawRect(if (dark) Color(0xFF2C2624) else cs.outlineVariant, Offset(0f, y - h / 2), Size(size.width, h))
        drawRect(Brush.horizontalGradient(listOf(art.EMBER.copy(alpha = 0.45f), art.FLAME), 0f, x.coerceAtLeast(1f)), Offset(0f, y - h / 2), Size(x, h))
        val g = 8.dp.toPx(); drawCircle(Brush.radialGradient(listOf(art.FLAME.copy(alpha = 0.8f), Color.Transparent), Offset(x, y), g), g, Offset(x, y)); drawCircle(art.HEART, h * 1.05f, Offset(x, y)) } }

/** The size of the letters and whose voice reads: behind one button. */
@Composable
private fun LookOfText(size: Int, onSize: (Int) -> Unit, voice: Voice) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = "Размер букв и голос" }) { Text("Aa", style = MaterialTheme.typography.titleMedium) }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Буквы", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false).padding(end = 12.dp))
                TextButton(onClick = { onSize((size - 1).coerceAtLeast(15)) }, enabled = size > 15, modifier = Modifier.semantics { contentDescription = "Мельче" }) { Text("A−") }
                TextButton(onClick = { onSize((size + 1).coerceAtMost(28)) }, enabled = size < 28, modifier = Modifier.semantics { contentDescription = "Крупнее" }) { Text("A+") }
            }
            val c = LocalContext.current; val tips = Hints.level.intValue != Hinting.OFF; val lines = Phrases.mode.intValue != Phrases.OFF
            DropdownMenuItem(text = { Text("Отмечать фразовые глаголы") }, leadingIcon = { Checkbox(lines, onCheckedChange = null) }, onClick = { Phrases.setMode(c, if (lines) Phrases.OFF else Phrases.MAIN) })
            DropdownMenuItem(text = { Text("Перевод над словами") }, leadingIcon = { Checkbox(tips, onCheckedChange = null) }, onClick = { Hints.setLevel(c, if (tips) Hinting.OFF else Hinting.USUAL) })
            DropdownMenuItem(text = { Text("Голос медленнее") }, leadingIcon = { Checkbox(voice.slow, onCheckedChange = null) }, onClick = { voice.pace(!voice.slow) })
            if (voice.choice) for ((own, name) in listOf(true to "Голос приложения", false to "Голос телефона"))
                DropdownMenuItem(text = { Text(name) }, leadingIcon = { RadioButton(voice.own == own, onClick = null) }, onClick = { voice.choose(own); open = false })
        }
    }
}

/** A paragraph: the hard words coloured, the reader's own ([mine]) underlined, the one touched — on a light ground. A [hidden] one shows only where its words stand. */
@Composable
private fun Line(t: String, size: Int, gloss: Map<String, String>, slanted: List<IntRange>, words: Words, known: Int, chosen: List<IntRange>, heard: Boolean, mine: List<Pair<IntRange, String>>, hidden: Boolean, onTap: (Int) -> Unit, onLong: () -> Unit, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme; var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val tap by rememberUpdatedState(onTap); val long by rememberUpdatedState(onLong)
    val hard = remember(t, known) { words.hard(t, known, gloss.keys) }
    // the translation over the word: from the story itself, or the dictionary's only one
    val c = LocalContext.current; val tips = Hints.level.intValue != Hinting.OFF
    val hints by androidx.compose.runtime.produceState(emptyList<com.brahmadeo.supertonic.tts.bi.Hint>(), t, hard, tips) { value = if (!tips) emptyList() else { val b = ReadStore.wordBook(c); val ph = ReadStore.phrasal(c); withContext(Dispatchers.Default) { Hinting.story(words, b, t, hard, gloss, ph) { Hints.count(c, it) } } } }
    val m = androidx.compose.ui.text.rememberTextMeasurer(cacheSize = 0); val px = with(androidx.compose.ui.platform.LocalDensity.current) { size.sp.toPx() }
    val small = MaterialTheme.typography.labelSmall.copy(fontSize = (size * 0.6f).sp, lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified, letterSpacing = 0.sp, fontWeight = FontWeight.Normal)
    val over = remember(layout, hints, small, hidden) { layout?.takeIf { !hidden }?.let { com.brahmadeo.supertonic.tts.bi.glosses(it, hints, m, small, px) } ?: emptyList() }
    // the phrasal verbs: a dotted line under both of their words
    val phrases by androidx.compose.runtime.produceState(emptyList<Phrasal.Found>(), t, Phrases.mode.intValue, com.brahmadeo.supertonic.tts.bi.Bi.sureSeq.value) { value = if (Phrases.mode.intValue == Phrases.OFF) emptyList() else { val ph = ReadStore.phrasal(c); withContext(Dispatchers.Default) { ph.find(t).filter { Phrases.shown(c, it) } } } }
    val dotted = remember(layout, phrases, px, hidden) { layout?.takeIf { !hidden }?.let { com.brahmadeo.supertonic.tts.bi.dots(it, phrases, px) } ?: emptyList() }
    val text = remember(t, hard, chosen, cs, mine, hidden) { buildAnnotatedString {
        append(t)
        for (r in slanted) addStyle(SpanStyle(fontStyle = FontStyle.Italic), r.first, r.last + 1)
        if (hidden) { addStyle(SpanStyle(color = Color.Transparent), 0, t.length); return@buildAnnotatedString }
        for (r in hard) addStyle(SpanStyle(color = cs.primary), r.first, r.last + 1)
        for ((r, _) in mine) addStyle(SpanStyle(color = cs.tertiary, textDecoration = TextDecoration.Underline), r.first, r.last + 1)
        for (r in chosen) if (r.last < t.length) addStyle(SpanStyle(background = cs.primaryContainer, color = cs.onPrimaryContainer), r.first, r.last + 1)
    } }
    Text(text, style = if (tips) Hints.airy(serif(size, size * 17 / 10, cs.onSurface)) else serif(size, size * 8 / 5, cs.onSurface), onTextLayout = { layout = it },
        modifier = modifier.fillMaxWidth().padding(bottom = (size * (if (tips) 0.5f else 0.75f)).dp).background(if (heard && !hidden) cs.tertiaryContainer.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(8.dp)).overWords(over, cs.primary).underPhrases(dotted, cs.primary)
            .then(if (!hidden) Modifier else Modifier.clearAndSetSemantics { contentDescription = "Закрытый абзац"; onClick("Прочитать") { tap(0); true } }.drawBehind { layout?.let { l -> val bar = if (heard) cs.tertiary.copy(alpha = 0.55f) else cs.surfaceContainerHighest
                for (n in 0 until l.lineCount) { val h = l.getLineBottom(n) - l.getLineTop(n); drawRoundRect(bar, Offset(l.getLineLeft(n), l.getLineTop(n) + h * 0.24f), Size(l.getLineRight(n) - l.getLineLeft(n), h * 0.52f), CornerRadius(h * 0.26f)) } } })
            .pointerInput(Unit) { detectTapGestures(onTap = { p -> layout?.let { l -> val n = l.getLineForVerticalPosition(p.y); tap(if (p.x > l.getLineRight(n) + 24) -9 else l.getOffsetForPosition(p)) } }, onLongPress = { long() }) })
}

/** The keeper's question: the right answer is a key to the better finds; a wrong one costs nothing. */
@Composable
private fun Ask(q: Question, seed: Int, answer: String?, onAnswer: (String) -> Unit) {
    val options = remember(q) { (q.wrong + q.right).shuffled(Random(q.text.hashCode() + seed)) }; val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 18.dp).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainer).border(com.brahmadeo.supertonic.tts.ui.brass(cs.surface.luminance() < 0.5f), RoundedCornerShape(18.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("Смотритель спрашивает", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        Text(q.text, style = serif(20, 27, cs.onSurface), modifier = Modifier.padding(bottom = 4.dp))
        for (o in options) Option(o, answer, q.right) { onAnswer(o) }
        if (answer != null) Row(verticalAlignment = Alignment.CenterVertically) { val won = answer == q.right
            // the key drops into the hand
            if (won) { val k = remember { Animatable(0f) }; LaunchedEffect(Unit) { k.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 140f)) }; Glyph("key", 34.dp, cs.primary, Modifier.padding(end = 10.dp).graphicsLayer { rotationZ = (1f - k.value) * -140f; translationY = (1f - k.value) * -40.dp.toPx(); alpha = (k.value * 2f).coerceIn(0f, 1f) }) }
            Text(if (won) "Верно. Вот вам ключ." else "Не совсем. Дверь всё равно откроется.", style = MaterialTheme.typography.bodyLarge, color = if (won) cs.onSurface else cs.onSurfaceVariant) }
    }
}

/** One of the answers: under a finger it sinks; the right one lights up, the wrong one shakes its head. */
@Composable
internal fun Option(text: String, answer: String?, right: String, modifier: Modifier = Modifier, onPick: () -> Unit) { val cs = MaterialTheme.colorScheme; val good = answer != null && text == right; val bad = answer == text && text != right; val shake = remember { Animatable(0f) }
    LaunchedEffect(bad) { if (bad) { shake.snapTo(1f); shake.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.16f, stiffness = 900f)) } }
    val fill by androidx.compose.animation.core.animateFloatAsState(if (good) 1f else 0f, tween(260), label = "good")
    Text(text, style = MaterialTheme.typography.bodyLarge, color = if (good) cs.onPrimary else if (bad) cs.error else cs.onSurface,
        modifier = modifier.fillMaxWidth().graphicsLayer { translationX = shake.value * 9.dp.toPx() }.clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainerHighest).drawBehind { if (fill > 0f) drawRect(cs.primary, size = Size(size.width * fill, size.height)) }.clickable(enabled = answer == null, onClick = onPick).padding(horizontal = 16.dp, vertical = 14.dp)) }

/** The minutes read: while the window is in front and something moves on it at least once in a minute and a half. [onSecond] — each second counted. */
@Composable
private fun ReadingClock(x: Piece, scroll: ScrollState, voice: Boolean, pick: Any?, onSecond: () -> Unit) {
    val c = LocalContext.current.applicationContext; val front by rememberUpdatedState(LocalWindowInfo.current.isWindowFocused); val speaking by rememberUpdatedState(voice)
    var touched by remember(x) { mutableLongStateOf(System.currentTimeMillis()) }; val tick by rememberUpdatedState(onSecond)
    LaunchedEffect(x, scroll.value / 40, pick) { touched = System.currentTimeMillis() }
    val path = x.key.takeIf { it.startsWith("b:") }?.substring(2)
    val ms = remember(x) { java.util.concurrent.atomic.AtomicLong(0) }
    fun flush() { val n = ms.getAndSet(0); if (n > 0) try { ReadingTools.eyes(c, n, path) } catch (e: Exception) { android.util.Log.w("Read", "clock: ${e.message}") } }
    LaunchedEffect(x) { while (true) { delay(1000); if (front && (speaking || System.currentTimeMillis() - touched < 90_000)) { tick(); if (ms.addAndGet(1000) >= 15_000) withContext(Dispatchers.IO) { flush() } } } }
    DisposableEffect(x) { onDispose { Thread { flush() }.start() } }
}

/** The voice that reads the episode paragraph by paragraph, or one word. [waits] — it is asked and not heard yet; [choice] — there are two to choose from; [trouble] — why it is silent. */
private class Voice(val at: Int, val waits: Boolean, val own: Boolean, val choice: Boolean, val slow: Boolean, val trouble: String?, val pace: (Boolean) -> Unit, val toggle: () -> Unit, val stop: () -> Unit, val say: (String) -> Unit, val choose: (Boolean) -> Unit)

/**
 * The app's own voice (it is a voice engine of the phone too, and is spoken to as one) or the one the phone has. The next
 * paragraph is asked for as soon as the one before it begins, so there is no gap between them.
 */
@Composable
private fun rememberVoice(x: Piece, scroll: ScrollState, tops: IntArray): Voice {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val ready = remember { AssetManager.isReady(c) }
    var own by remember { mutableStateOf(ready && ReadStore.ownVoice(c)) }
    var at by remember(x) { mutableIntStateOf(-1) }; var waits by remember(x) { mutableStateOf(false) }; var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var slow by remember { mutableStateOf(ReadStore.slowVoice(c)) }; var trouble by remember(x) { mutableStateOf<String?>(null) }; var wanted by remember(x) { mutableIntStateOf(-1) }
    val run = remember { intArrayOf(0) }                                    // what was asked before a stop is not listened to
    DisposableEffect(own) {
        val mine = own; var t: TextToSpeech? = null; val app = c.applicationContext
        val started = TextToSpeech.OnInitListener { r -> scope.launch {
            val e = t ?: return@launch
            if (r != TextToSpeech.SUCCESS) { if (mine) own = false else if (wanted >= 0) { waits = false; wanted = -1; trouble = SILENT }; return@launch }
            try { e.language = Locale.US; if (mine) englishVoice(c, e) } catch (_: Exception) {}
            tts = e
        } }
        t = if (mine) TextToSpeech(app, started, c.packageName) else TextToSpeech(app, started)
        onDispose { tts = null; run[0]++; at = -1; waits = false; try { t?.shutdown() } catch (_: Exception) {} }
    }
    /** A line in Russian is said by a Russian voice; the phone has none — it is passed over in silence. */
    fun ask(i: Int, first: Boolean) { val e = tts ?: return; val how = if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD; val id = "${run[0]}:$i"; val ru = russian(x.paragraphs[i])
        e.setSpeechRate(if (slow) 0.8f else 1f)
        if (!ru) e.speak(Episodes.aloud(x.paragraphs[i]), how, null, id)
        else { val can = try { e.setLanguage(Locale("ru", "RU")) >= TextToSpeech.LANG_AVAILABLE } catch (_: Exception) { false }
            if (can) e.speak(Episodes.aloud(x.paragraphs[i]), how, null, id) else e.playSilentUtterance(700, how, id)
            try { e.language = Locale.US; if (own) englishVoice(c, e) } catch (_: Exception) {} } }
    fun stop() { run[0]++; at = -1; waits = false; wanted = -1; try { tts?.stop() } catch (_: Exception) {} }
    fun start(i: Int) { trouble = null; waits = true; if (tts == null) { wanted = i; return }; run[0]++; ask(i.coerceIn(x.paragraphs.indices), true) }
    val heard by rememberUpdatedState { i: Int -> waits = false; at = i; if (i + 1 in x.paragraphs.indices) ask(i + 1, false) }
    val over by rememberUpdatedState { i: Int -> if (i == x.paragraphs.lastIndex) stop() }
    // the app's voice did not come: the phone's one goes on in its place
    val broken by rememberUpdatedState { val i = maxOf(at, 0); stop(); if (own) { own = false; waits = true; wanted = i } else trouble = SILENT }
    LaunchedEffect(tts) {
        fun now(id: String?): Int? = id?.split(':')?.takeIf { it.size == 2 && it[0] == run[0].toString() }?.get(1)?.toIntOrNull()
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { scope.launch { now(id)?.let { heard(it) } } }
            override fun onDone(id: String?) { scope.launch { now(id)?.let { over(it) } } }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { scope.launch { if (now(id) != null) broken() } }
        })
    }
    // asked before the voice was ready: it begins as soon as it is; and it is said if it never comes
    LaunchedEffect(tts, wanted) { if (wanted >= 0) { if (tts != null) { val i = wanted; wanted = -1; start(i) } else { delay(12_000); wanted = -1; waits = false; trouble = SILENT } } }
    LaunchedEffect(at) { if (at >= 0) scroll.animateScrollTo((tops.getOrElse(at) { 0 } - 200).coerceAtLeast(0), tween(500, easing = Motion.EaseOut)) }
    return Voice(at, waits, own, ready, slow, trouble, pace = { s -> val i = at; slow = s; ReadStore.setSlowVoice(c, s); if (i >= 0) { stop(); start(i) } }, toggle = { if (at >= 0 || waits) stop() else start(tops.indexOfFirst { it >= scroll.value }.coerceAtLeast(0)) }, stop = ::stop,
        say = { w -> stop(); tts?.setSpeechRate(if (slow) 0.8f else 1f); tts?.speak(w, TextToSpeech.QUEUE_FLUSH, null, "w") }, choose = { o -> if (o != own) { stop(); own = o; ReadStore.setOwnVoice(c, o) } })
}

private const val SILENT = "Голос не отвечает. Проверьте синтез речи в настройках телефона или скачайте голос приложения в «Озвучке»."

/** English is read by the voice chosen in the player, if it is an English one, or by the app's first English voice. */
private fun englishVoice(c: android.content.Context, e: TextToSpeech) {
    val chosen = c.getSharedPreferences("SupertonicPrefs", android.content.Context.MODE_PRIVATE).getString("selected_voice", "").orEmpty().substringBeforeLast('.')
    val all = e.voices.orEmpty().filter { it.name.startsWith("en-supertonic-") }
    for (n in listOf(chosen.takeIf { it.startsWith("eng_") || it.startsWith("st3_") }, "eng_f3", "st3_F1")) all.firstOrNull { n != null && it.name == "en-supertonic-$n" }?.let { e.voice = it; return }
}
