package com.brahmadeo.supertonic.tts.read

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.theme.Motion
import com.brahmadeo.supertonic.tts.utils.PhraseTranslator
import com.brahmadeo.supertonic.tts.utils.ReadingTools
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.random.Random

/** A word touched: the paragraph, its place there, what it is looked up as. */
private class Pick(val line: Int, val range: IntRange, val word: String)

/**
 * EchoReaderTAT, «Читать»: one episode. Words the reader most likely does not know are coloured and explained at
 * once; any other is translated on a touch; a long press gives the whole paragraph. The time read counts as listening does.
 */
@Composable
internal fun EpisodeScreen(x: Piece, words: Words, onClose: () -> Unit, onDone: ((key: Boolean, looked: List<ReadStore.Looked>) -> Unit)?) {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val scroll = rememberScrollState()
    var size by remember { mutableIntStateOf(ReadStore.size(c)) }
    val known = remember(x) { ReadStore.known(c) }
    var pick by remember(x) { mutableStateOf<Pick?>(null) }
    var tr by remember(x) { mutableStateOf<String?>(null) }
    val looked = remember(x) { LinkedHashMap<String, ReadStore.Looked>() }
    val lines = remember(x) { mutableStateMapOf<Int, String>() }            // paragraphs translated
    val tops = remember(x) { IntArray(x.paragraphs.size) }
    var answer by remember(x) { mutableStateOf<String?>(null) }
    var leaving by remember(x) { mutableStateOf(false) }
    LaunchedEffect(x) { scroll.scrollTo(0) }
    val voice = rememberVoice(x, scroll, tops)
    ReadingClock(x, scroll, voice.at >= 0, pick)

    fun touch(line: Int, at: Int) {
        val t = x.paragraphs[line]
        val m = Words.WORD.findAll(t).firstOrNull { at in it.range || at == it.range.last + 1 }
        if (m == null) { pick = null; return }
        // «turns around» is explained as one
        val phrase = x.gloss.keys.filter { ' ' in it }.firstNotNullOfOrNull { k -> Regex("\\b" + Regex.escape(k) + "\\b", RegexOption.IGNORE_CASE).findAll(t).firstOrNull { m.range.first in it.range } }
        val r = phrase?.range ?: m.range; val w = t.substring(r); pick = Pick(line, r, w)
        val sentence = ReadStore.sentence(t, r.first)
        fun found(v: String) { tr = v; looked[w.lowercase()] = ReadStore.Looked(if (w[0].isUpperCase() && words.rank(w) < 15000) w.lowercase() else w, v, sentence) }
        val g = x.gloss[w.lowercase().replace('’', '\'')]
        if (g != null) { found(g); return }
        tr = null
        val mine = pick
        scope.launch { try { val v = PhraseTranslator.translate(w, sentence); if (pick === mine) found(v) } catch (e: CancellationException) { throw e } catch (_: Exception) { if (pick === mine) tr = "Перевод не загрузился. Нужен интернет, один раз." } }
    }
    fun whole(line: Int) {
        if (line in lines) { lines.remove(line); return }
        lines[line] = "…"; scope.launch { lines[line] = try { PhraseTranslator.translate(x.paragraphs[line]) } catch (e: CancellationException) { throw e } catch (_: Exception) { "Перевод не загрузился. Нужен интернет, один раз." } }
    }

    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(cs.surface)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Закрыть") }
                Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(x.book, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(if (x.story != null) "Серия ${x.number} из ${x.total}" else "Часть ${x.number} из ${x.total} в этой главе", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
                TextButton(onClick = { size = (size - 1).coerceAtLeast(15); ReadStore.setSize(c, size) }, modifier = Modifier.semantics { contentDescription = "Мельче" }) { Text("A−") }
                TextButton(onClick = { size = (size + 1).coerceAtMost(28); ReadStore.setSize(c, size) }, modifier = Modifier.semantics { contentDescription = "Крупнее" }) { Text("A+") }
                IconButton(onClick = { voice.toggle() }) { Icon(if (voice.at >= 0) Icons.Default.Pause else Icons.Default.VolumeUp, contentDescription = if (voice.at >= 0) "Остановить голос" else "Прочитать вслух") }
            }
            // how far: a thin line that only stretches
            Box(Modifier.fillMaxWidth().height(3.dp).background(cs.surfaceContainerHighest)) {
                Box(Modifier.fillMaxSize().graphicsLayer { scaleX = if (scroll.maxValue == 0) 1f else scroll.value / scroll.maxValue.toFloat(); transformOrigin = TransformOrigin(0f, 0.5f) }.background(Night.flame))
            }
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 22.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max = 620.dp).fillMaxWidth()) {
                    if (x.name.isNotEmpty()) Text(x.name, style = serif(size + 9, (size + 9) * 5 / 4), modifier = Modifier.padding(top = 26.dp, bottom = 14.dp))
                    else Box(Modifier.height(20.dp))
                    x.paragraphs.forEachIndexed { i, t ->
                        Line(t, size, x.gloss, words, known, pick?.takeIf { it.line == i }?.range, voice.at == i, onTap = { at -> touch(i, at) }, onLong = { whole(i) },
                            modifier = Modifier.onGloballyPositioned { tops[i] = it.positionInParent().y.toInt() })
                        lines[i]?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 14.dp).clickable { lines.remove(i) }) }
                    }
                    if (onDone != null) {
                        x.question?.let { q -> Ask(q, x.number, answer) { answer = it } }
                        val key = x.question != null && answer == x.question.right
                        FireButton(onClick = { if (!leaving) { leaving = true; voice.stop(); onDone(key, looked.values.toList()) } }, enabled = !leaving, modifier = Modifier.fillMaxWidth().padding(top = 26.dp)) {
                            Text(if (x.question != null && answer == null) "Открыть дверь без ответа" else "Открыть дверь", style = MaterialTheme.typography.titleMedium) }
                        if (x.question != null && answer == null) Text("С верным ответом находка будет лучше.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                    } else TextButton(onClick = onClose, modifier = Modifier.padding(top = 20.dp)) { Text("Вернуться") }
                    Box(Modifier.height(150.dp))
                }
            }
        }
        // the word's card: low on the screen, over the text already read or not reached yet
        AnimatedVisibility(pick != null, Modifier.align(Alignment.BottomCenter), enter = fadeIn(tween(Motion.SHORT)) + slideInVertically(tween(Motion.MEDIUM, easing = Motion.EaseOut)) { it / 3 },
            exit = fadeOut(tween(Motion.SHORT)) + slideOutVertically(tween(Motion.SHORT)) { it / 3 }) {
            var shown by remember { mutableStateOf(pick) }; pick?.let { shown = it }
            Surface(Modifier.navigationBarsPadding().padding(12.dp).widthIn(max = 560.dp).fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerHighest, shadowElevation = 6.dp) {
                Row(Modifier.padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(shown?.word.orEmpty(), style = serif(21, 27, cs.onSurface))
                        Text(tr ?: "Перевожу…", style = MaterialTheme.typography.titleMedium, color = if (tr == null) cs.onSurfaceVariant else cs.primary)
                    }
                    IconButton(onClick = { shown?.word?.let { voice.say(it) } }) { Icon(Icons.Default.VolumeUp, contentDescription = "Послушать слово") }
                    IconButton(onClick = { pick = null }) { Icon(Icons.Default.Close, contentDescription = "Убрать") }
                }
            }
        }
    }
}

/** A paragraph: the hard words coloured, the one touched — on a light ground. */
@Composable
private fun Line(t: String, size: Int, gloss: Map<String, String>, words: Words, known: Int, chosen: IntRange?, heard: Boolean, onTap: (Int) -> Unit, onLong: () -> Unit, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme; var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val tap by rememberUpdatedState(onTap); val long by rememberUpdatedState(onLong)
    val hard = remember(t, known) { Words.WORD.findAll(t).filter { m -> val r = words.rank(m.value); r > known && (r != Words.UNKNOWN || m.value.lowercase() in gloss) && m.value.lowercase().let { w -> w in gloss || r < 15000 && m.value[0].isLowerCase() } }.map { it.range }.toList() }
    val text = remember(t, hard, chosen, cs) { buildAnnotatedString {
        append(t)
        for (r in hard) addStyle(SpanStyle(color = cs.primary), r.first, r.last + 1)
        if (chosen != null) addStyle(SpanStyle(background = cs.primaryContainer, color = cs.onPrimaryContainer), chosen.first, chosen.last + 1)
    } }
    Text(text, style = serif(size, size * 8 / 5, cs.onSurface), onTextLayout = { layout = it },
        modifier = modifier.fillMaxWidth().padding(bottom = (size * 0.75f).dp).background(if (heard) cs.tertiaryContainer.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(8.dp))
            .pointerInput(Unit) { detectTapGestures(onTap = { p -> layout?.let { l -> val n = l.getLineForVerticalPosition(p.y); tap(if (p.x > l.getLineRight(n) + 24) -9 else l.getOffsetForPosition(p)) } }, onLongPress = { long() }) })
}

/** The keeper's question: the right answer is a key to the better finds; a wrong one costs nothing. */
@Composable
private fun Ask(q: Question, seed: Int, answer: String?, onAnswer: (String) -> Unit) {
    val options = remember(q) { (q.wrong + q.right).shuffled(Random(q.text.hashCode() + seed)) }; val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 18.dp).clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainer).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Смотритель спрашивает", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        Text(q.text, style = serif(19, 26, cs.onSurface), modifier = Modifier.padding(bottom = 4.dp))
        for (o in options) {
            val right = answer != null && o == q.right; val wrong = answer == o && o != q.right
            Text(o, style = MaterialTheme.typography.bodyLarge, color = if (right) cs.onPrimaryContainer else if (wrong) cs.error else cs.onSurface,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (right) cs.primaryContainer else cs.surfaceContainerHighest)
                    .clickable(enabled = answer == null) { onAnswer(o) }.padding(horizontal = 16.dp, vertical = 14.dp))
        }
        if (answer != null) Text(if (answer == q.right) "Верно. Вот вам ключ." else "Не совсем. Дверь всё равно откроется.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
    }
}

/** The minutes read: while the window is in front and something moves on it at least once in a minute and a half. */
@Composable
private fun ReadingClock(x: Piece, scroll: ScrollState, voice: Boolean, pick: Any?) {
    val c = LocalContext.current.applicationContext; val front by rememberUpdatedState(LocalWindowInfo.current.isWindowFocused); val speaking by rememberUpdatedState(voice)
    var touched by remember(x) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(x, scroll.value / 40, pick) { touched = System.currentTimeMillis() }
    val path = x.key.takeIf { it.startsWith("b:") }?.substring(2)
    DisposableEffect(x) {
        val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Default + kotlinx.coroutines.SupervisorJob()); var ms = 0L
        fun flush() { val n = ms; ms = 0; if (n > 0) try { ReadingTools.eyes(c, n, path) } catch (_: Exception) {} }
        job.launch { while (true) { delay(1000); if (front && (speaking || System.currentTimeMillis() - touched < 90_000)) ms += 1000; if (ms >= 15_000) flush() } }
        onDispose { job.coroutineContext[kotlinx.coroutines.Job]?.cancel(); Thread { flush() }.start() }
    }
}

/** The phone's own English voice: the episode paragraph by paragraph, or one word. */
private class Voice(val at: Int, val toggle: () -> Unit, val stop: () -> Unit, val say: (String) -> Unit)

@Composable
private fun rememberVoice(x: Piece, scroll: ScrollState, tops: IntArray): Voice {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    var at by remember(x) { mutableIntStateOf(-1) }; var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var t: TextToSpeech? = null
        t = TextToSpeech(c.applicationContext) { if (it == TextToSpeech.SUCCESS) { try { t?.language = Locale.US } catch (_: Exception) {}; tts = t } }
        onDispose { try { t?.shutdown() } catch (_: Exception) {} }
    }
    fun speak(i: Int) { val e = tts ?: return; if (i !in x.paragraphs.indices) { at = -1; return }; at = i; e.speak(x.paragraphs[i], TextToSpeech.QUEUE_FLUSH, null, "p$i") }
    val step by rememberUpdatedState { i: Int -> if (at == i) speak(i + 1) }
    LaunchedEffect(tts) {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { id?.removePrefix("p")?.toIntOrNull()?.let { i -> scope.launch { step(i) } } }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { scope.launch { at = -1 } }
        })
    }
    LaunchedEffect(at) { if (at >= 0) scroll.animateScrollTo((tops.getOrElse(at) { 0 } - 200).coerceAtLeast(0), tween(500, easing = Motion.EaseOut)) }
    fun stop() { at = -1; try { tts?.stop() } catch (_: Exception) {} }
    return Voice(at, toggle = { if (at >= 0) stop() else speak(tops.indexOfFirst { it >= scroll.value }.coerceAtLeast(0)) }, stop = ::stop, say = { w -> at = -1; tts?.speak(w, TextToSpeech.QUEUE_FLUSH, null, "w") })
}
