package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.ReadStore
import com.brahmadeo.supertonic.tts.read.WordBook
import com.brahmadeo.supertonic.tts.read.Words
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

/**
 * EchoReaderTAT: the translation written over a word the reader most likely does not know: the eye does not leave the line. A hint
 * is not for ever. Met [OPEN] times, it closes: there is something over the word, and the reader is to remember it. Met [ALL] times
 * and not asked about, it is gone: the word is known. A word forgotten gets its hint back.
 */
object Hints {
    const val OPEN = 3; const val ALL = 5
    /** Two meetings closer than so many minutes are one: a word that fills a page is not learnt on it. */
    private const val APART = 10
    private fun p(c: Context) = c.getSharedPreferences("Bilingual", Context.MODE_PRIVATE)
    val level = mutableIntStateOf(Hinting.OFF)
    /** Grows when a word was given its hint back or freed of it by hand: the page is made anew. */
    val seq = mutableIntStateOf(0)
    private var loaded = false

    fun load(c: Context) { if (loaded) return; loaded = true; level.intValue = p(c).getInt("hints", Hinting.OFF).coerceIn(Hinting.OFF, Hinting.MANY) }
    fun again(c: Context) { synchronized(this) { met.clear(); read = false }; loaded = false; load(c); seq.intValue++ }
    fun setLevel(c: Context, v: Int) { level.intValue = v; p(c).edit().putInt("hints", v).putBoolean("hints_told", true).apply() }
    /** They were offered once; whoever chose for himself is not asked. */
    fun told(c: Context) = p(c).getBoolean("hints_told", false)
    fun setTold(c: Context) = p(c).edit().putBoolean("hints_told", true).apply()

    /** All the room of a line is over its letters, that of the first line too: there the hints stand. */
    fun airy(s: TextStyle) = s.copy(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None))

    // ---- how many times each word was met ----
    class Met(@JvmField val n: Int, @JvmField val at: Int)
    private val met = HashMap<String, Met>(); private var read = false; private var dirty = false
    @Synchronized private fun all(c: Context): HashMap<String, Met> { if (!read) { read = true; met.putAll(parse(p(c).getString("met", "").orEmpty())) }; return met }
    internal fun parse(s: String): Map<String, Met> = s.split('\n').mapNotNull { l -> val f = l.split('\t'); if (f.size == 3) Met(f[1].toIntOrNull() ?: return@mapNotNull null, f[2].toIntOrNull() ?: return@mapNotNull null).let { f[0] to it } else null }.toMap()
    internal fun lines(m: Map<String, Met>) = m.entries.sortedBy { it.key }.joinToString("\n") { (w, x) -> "$w\t${x.n}\t${x.at}" }
    /** Of two phones: whatever happened later. */
    fun merged(a: String, b: String): String { val m = HashMap(parse(a)); for ((w, x) in parse(b)) { val have = m[w]; if (have == null || x.at > have.at) m[w] = x }; return lines(m) }

    private fun now() = (System.currentTimeMillis() / 60_000).toInt()
    /** 0 — the hint is open, 1 — closed, 2 — not needed any more. */
    fun stage(n: Int) = if (n >= ALL) 2 else if (n >= OPEN) 1 else 0
    @Synchronized fun count(c: Context, base: String) = all(c)[base]?.n ?: 0
    fun gone(c: Context, base: String) = stage(count(c, base)) == 2
    /** The words whose hints are gone: learnt by reading alone. */
    @Synchronized fun learnt(c: Context): Int = all(c).values.count { it.n >= ALL }
    /** Read by with a hint over them. */
    @Synchronized fun meet(c: Context, bases: Collection<String>, now: Int = now()) { val m = all(c)
        for (b in bases) { val x = m[b]; if (x == null) m[b] = Met(1, now) else if (now - x.at >= APART && x.n < ALL) m[b] = Met(x.n + 1, now) else continue; dirty = true } }
    /** The reader was asked what a covered word means. */
    @Synchronized fun answered(c: Context, base: String, right: Boolean) { all(c)[base] = Met(if (right) ALL else 1, now()); dirty = true; save(c) }
    /** Looked up though its hint was closed or gone: it is needed after all. */
    @Synchronized fun asked(c: Context, base: String) { val x = all(c)[base] ?: return; if (x.n >= OPEN) { all(c)[base] = Met(OPEN - 1, now()); dirty = true } }
    /** An episode read to its end: every word over which something stood was met once more. */
    fun episode(c: Context, words: Words, book: WordBook, ph: com.brahmadeo.supertonic.tts.read.Phrasal, paragraphs: List<String>, known: Int, gloss: Map<String, String>) { if (level.intValue == Hinting.OFF) return
        meet(c, paragraphs.flatMap { t -> Hinting.story(words, book, t, words.hard(t, known, gloss.keys), gloss, ph) { count(c, it) } }.map { it.base }.toSet()); save(c) }
    @Synchronized fun save(c: Context) { if (!dirty) return; dirty = false; p(c).edit().putString("met", lines(met)).apply() }
}

/** The hints of the chapter [x], made for the paragraphs on the screen and a few after them, as the reading goes. */
class HintLayer(private val x: Parallel, private val total: Int) {
    val ready = mutableStateMapOf<Int, List<Hint>>()
    /** Made with the translation at hand: not made again. */
    private val done = HashSet<Int>(); private val finds = HashMap<Int, List<Hinting.Find>>(); private val counted = HashSet<Int>()
    /** What the translator said of a word in quotes: «He put the “chest” down» → «сундук». */
    private val quoted = HashMap<String, String?>(); private val asked = HashSet<Int>()
    /** Everything above is touched in this lane only. */
    private val lane = Dispatchers.Default.limitedParallelism(1)

    suspend fun run(c: Context, seen: Flow<IntRange>, translated: Boolean) = coroutineScope {
        // (who is paid by the letter is not asked again for the sake of a hint)
        val free = translated && !Interpreter.dear(c)
        val words = ReadStore.words(c); val book = ReadStore.wordBook(c); val ph = ReadStore.phrasal(c); val known = ReadStore.known(c); val level = Hints.level.intValue
        var now: IntRange = IntRange.EMPTY; val more = Channel<Unit>(Channel.CONFLATED)
        // what the sentence's own translation does not tell: the words are shown to the translator in quotes, all those in sight in one
        // request. Apart from the rest: a page turned must not break off a question on its way
        if (free) launch(lane) { for (u in more) { delay(300); val part = now.filter { it in done && it !in asked }; if (part.isNotEmpty()) { asked += part; ask(c, book, part) } } }
        combine(seen, snapshotFlow { x.ready.size }) { r, _ -> r }.collectLatest { r ->
            if (r.isEmpty() || level == Hinting.OFF) return@collectLatest
            withContext(lane) {
                now = maxOf(0, r.first)..minOf(total - 1, r.last + 4)
                for (p in now) { if (p in done) continue
                    val f = finds.getOrPut(p) { Hinting.pick(words, book, x.paragraph(p), known, level, ph) { Hints.gone(c, it) || Bi.isSure(c, it) } }
                    if (f.isEmpty()) { ready[p] = emptyList(); done += p; asked += p; continue }
                    val ru = told(c, p, translated); ready[p] = make(c, book, p, f, ru); if (ru != null) done += p
                    yield() }
                more.trySend(Unit)
            }
        }
    }

    /** The translation of each sentence of a paragraph, if there is one. */
    private fun told(c: Context, p: Int, translated: Boolean): List<Pair<IntRange, String>>? {
        x.ready[p]?.let { return it.map { q -> q.at to q.tr } }; if (translated) return null
        // (a translator paid by the letter is not asked for hints: only what it said already)
        val t = x.paragraph(p); val s = x.sentences(p); val k = Interpreter.known(c, s.map { t.substring(it) }); return if (k.any { it != null }) s.indices.filter { k[it] != null }.map { s[it] to k[it]!! } else null
    }

    private fun make(c: Context, book: WordBook, p: Int, f: List<Hinting.Find>, ru: List<Pair<IntRange, String>>?): List<Hint> = f.mapNotNull { x ->
        val at = x.hit.range.first; val s = ru?.firstOrNull { at in it.first }; val n = Hints.count(c, x.base)
        val h = Hinting.hint(book, x, s?.second, Hints.stage(n) == 1, if (s == null) -1f else (at - s.first.first) / (s.first.last - s.first.first + 1f))
        // (a word of many meanings with none of them heard: silence is better than a wrong hint)
        when { h == null -> null; h.told -> h; else -> quoted[key(p, x)]?.let { q -> Hinting.said(x, q, s?.second, h.closed) } } }
    private fun key(p: Int, f: Hinting.Find) = "$p:${f.hit.range.first}"

    private suspend fun ask(c: Context, book: WordBook, part: List<Int>) {
        val left = part.flatMap { p -> val have = ready[p].orEmpty().map { it.range.first }.toSet(); finds[p].orEmpty().filter { it.hit.range.first !in have && !it.phrase }.map { p to it } }
        if (left.isEmpty()) return
        val lines = left.map { (p, q) -> val t = x.paragraph(p); val r = x.sentences(p).firstOrNull { q.hit.range.first in it } ?: t.indices; Hinting.quote(t.substring(r), q.hit.range.first - r.first, q.hit.range.last - r.first) }
        val a = try { Interpreter.translate(c, lines, "en").lines } catch (e: CancellationException) { throw e } catch (e: Exception) { return }
        left.forEachIndexed { i, (p, q) -> a.getOrNull(i)?.let { quoted[key(p, q)] = Hinting.unquote(it) } }
        for (p in left.map { it.first }.distinct()) ready[p] = make(c, book, p, finds.getValue(p), told(c, p, true))
        android.util.Log.i("Hints", "asked in quotes: ${left.size}, told: ${left.count { (p, q) -> quoted[key(p, q)] != null }}")
    }

    /** The paragraphs [r] have been read: each hint in them was met once more. */
    fun read(c: Context, r: IntRange) { for (p in r) { val h = ready[p]; if (!h.isNullOrEmpty() && counted.add(p)) Hints.meet(c, h.map { it.base }) } }
    fun at(p: Int, at: IntRange): Hint? = ready[p]?.firstOrNull { it.range.first <= at.last && it.range.last >= at.first }
    /** The word's hint is settled: open again or gone. */
    fun settle(p: Int, h: Hint, right: Boolean) { ready[p] = ready[p].orEmpty().mapNotNull { if (it.range != h.range) it else if (right) null else Hint(it.range, it.base, it.tr, it.entry, it.sense, it.told, false) } }
}

/** Where a hint is drawn; no text — it is covered. */
internal class Gloss(val at: Offset, val text: TextLayoutResult?, val size: Size)

/**
 * The hints put over their words: each in the middle of its word, none over another. A translation too long for its place gives
 * way to a shorter one of the same meaning, and only then is cut. [px] — the size of the book's letters.
 */
internal fun glosses(l: TextLayoutResult, hints: List<Hint>, m: TextMeasurer, style: TextStyle, px: Float): List<Gloss> {
    val n = l.layoutInput.text.length; val out = ArrayList<Gloss>(); val gap = px * 0.28f; val right = l.size.width.toFloat()
    for ((line, list) in hints.filter { it.range.last < n }.groupBy { l.getLineForOffset(it.range.first) }) {
        var from = 0f; val s = list.sortedBy { it.range.first }; val end = l.getLineEnd(line, true)
        for ((i, h) in s.withIndex()) {
            val a = l.getBoundingBox(h.range.first).left; val z = l.getBoundingBox(minOf(h.range.last, end - 1).coerceAtLeast(h.range.first)).right; val mid = (a + z) / 2
            // up to the middle between this word and the next one with a hint
            val to = s.getOrNull(i + 1)?.let { (z + l.getBoundingBox(it.range.first).left) / 2 } ?: right
            val room = (minOf(to, right) - from).coerceAtLeast(z - a); if (room < px) continue
            // (each is measured only when the one before it has no room: pages are turned fast)
            val t = h.tr.asSequence().map { m.measure(it, style, maxLines = 1, softWrap = false) }.firstOrNull { it.size.width <= room } ?: m.measure(h.tr.minBy { it.length }, style, overflow = TextOverflow.Ellipsis, maxLines = 1, softWrap = false, constraints = Constraints(maxWidth = room.toInt()))
            val w = t.size.width.toFloat(); val x = (mid - w / 2).coerceIn(from, maxOf(from, right - w)); val base = l.getLineBaseline(line) - px * 0.88f
            out += if (h.closed) { val high = px * 0.26f; Gloss(Offset(x, base - px * 0.32f), null, Size(w.coerceAtLeast(px * 1.4f), high)) } else Gloss(Offset(x, base - t.firstBaseline), t, Size(w, t.size.height.toFloat()))
            from = x + w + gap
        }
    }
    return out
}
internal fun Modifier.overWords(g: List<Gloss>, color: Color): Modifier = if (g.isEmpty()) this else drawBehind { for (x in g) if (x.text != null) drawText(x.text, color, x.at) else drawRoundRect(color.copy(alpha = 0.30f), x.at, x.size, CornerRadius(x.size.height / 2)) }

/** Offered once over an English page: whoever does not want them will not see them again. */
@Composable
internal fun HintsOffer(onYes: () -> Unit, onNo: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = cs.surfaceVariant, contentColor = cs.onSurface, shadowElevation = 8.dp) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp)) {
            Text("Подсказки над трудными словами", style = MaterialTheme.typography.titleMedium)
            Text("Над словом, которое вы вряд ли знаете, появится его перевод. После нескольких встреч подсказка закроется и предложит вспомнить самому, а потом исчезнет.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, end = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = onNo) { Text("Не нужно") }; TextButton(onClick = onYes) { Text("Включить") } }
        }
    }
}
