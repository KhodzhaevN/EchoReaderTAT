package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * EchoReaderTAT: a chapter with its translation under every paragraph. What is on the screen is translated first, then a little
 * ahead of it, sentence by sentence: so the sentence the voice is at is lit in both languages.
 */
class Parallel(private val text: String, private val paragraphs: List<IntRange>, val from: String) {
    /** A sentence: its place in the paragraph and what it means. */
    class Part(val at: IntRange, val tr: String)

    /** The paragraphs translated: by their number. */
    val ready = mutableStateMapOf<Int, List<Part>>()
    /** Those that could not be. */
    val lost = mutableStateMapOf<Int, Boolean>()
    /** With the translation covered: the paragraphs the reader has uncovered. */
    val open = mutableStateMapOf<Int, Boolean>()
    /** Why nothing comes; null — it does. */
    val trouble = mutableStateOf<String?>(null)

    fun paragraph(p: Int): String = paragraphs[p].let { text.substring(it.first, it.last + 1) }
    private val cut = HashMap<Int, List<IntRange>>()
    fun sentences(p: Int): List<IntRange> = synchronized(cut) { cut.getOrPut(p) { Sentences.of(paragraph(p)) } }

    @Volatile private var want: IntRange = IntRange.EMPTY
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val tries = HashMap<Int, Int>()

    /** Works while it is shown. [seen] — the paragraphs on the screen now. */
    suspend fun run(c: Context, seen: Flow<IntRange>) = coroutineScope {
        launch { seen.collect { want = it; wake.trySend(Unit) } }
        launch { Interpreter.spare(c) }
        // (each letter is paid for: nothing beyond the screen)
        val ahead = if (Interpreter.dear(c)) 1 else 10
        while (true) {
            val part = next(ahead)
            if (part.isEmpty()) { wake.receive(); continue }
            // what is kept from the last time needs no net and no waiting
            val fresh = ArrayList<Int>()
            val old = withContext(Dispatchers.IO) { part.map { p -> val t = paragraph(p); Interpreter.known(c, sentences(p).map { t.substring(it) }, from) } }
            part.forEachIndexed { i, p -> if (old[i].all { it != null }) put(p, sentences(p), old[i]) else fresh += p }
            if (fresh.isEmpty()) continue
            val lines = ArrayList<String>(); for (p in fresh) { val t = paragraph(p); for (r in sentences(p)) lines += t.substring(r) }
            val a = Interpreter.translate(c, lines, from, if (fresh.size == 1) paragraph(fresh[0]) else ""); var i = 0; var bad = false
            for (p in fresh) { val s = sentences(p); val tr = a.lines.subList(i, i + s.size); i += s.size
                if (tr.all { it != null }) put(p, s, tr) else { bad = true; val n = (tries[p] ?: 0) + 1; tries[p] = n; if (n >= TRIES) lost[p] = true } }
            trouble.value = a.trouble
            if (bad) delay(2500)
        }
    }
    private fun put(p: Int, s: List<IntRange>, tr: List<String?>) { ready[p] = s.indices.map { Part(s[it], tr[it].orEmpty()) }; lost.remove(p); tries.remove(p) }

    /** Asks again for what was given up. */
    fun again() { tries.clear(); lost.clear(); trouble.value = null; wake.trySend(Unit) }

    /** The next piece of work: a few paragraphs, those on the screen before the others. */
    private fun next(ahead: Int): List<Int> {
        val w = want; if (w.isEmpty()) return emptyList()
        val out = ArrayList<Int>(); var n = 0
        for (p in w.first..minOf(paragraphs.lastIndex, w.last + ahead)) { if (p < 0 || p in ready || p in lost) continue
            val len = paragraphs[p].let { it.last - it.first }
            if (out.isNotEmpty() && (n + len > 1500 || out.size >= 12)) break
            out += p; n += len }
        return out
    }

    private companion object { const val TRIES = 2 }
}
