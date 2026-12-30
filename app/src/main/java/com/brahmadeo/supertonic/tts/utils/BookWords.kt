package com.brahmadeo.supertonic.tts.utils

import android.content.Context
import com.brahmadeo.supertonic.tts.Cards
import com.brahmadeo.supertonic.tts.read.each
import java.io.File
import java.util.Locale

/**
 * EchoReaderTAT: «Ты понимаешь X % слов этой книги». The words of a book are counted once (kept in a small
 * file); the words not understood are the ones you looked up (double tap → «Мои слова») and have not learnt
 * yet in the cards. Every word learnt raises the share — and the most frequent unknown words are named:
 * learning them gives the most.
 */
object BookWords {
    private val WORD = Regex("""[A-Za-z]+(?:['’][A-Za-z]+)?""")

    class Freq(val total: Int, val counts: Map<String, Int>)
    class Coverage(val share: Float, val unknown: Int, val top: List<Pair<String, Int>>, val shareIfTop: Float)

    private fun dir(c: Context) = File(c.filesDir, "wordfreq").apply { mkdirs() }
    private fun cacheFile(c: Context, path: String) = File(dir(c), Integer.toHexString(path.hashCode()) + ".tsv")

    fun count(text: String, into: HashMap<String, Int>): Int {
        var n = 0
        WORD.each(text) { m ->
            val w = m.group().lowercase(Locale.ROOT).replace('’', '\'')
            into[w] = (into[w] ?: 0) + 1
            n++
        }
        return n
    }

    /** The book's words and how often (counted once, then read from the file); null — no text (a PDF not open). */
    suspend fun freq(c: Context, path: String): Freq? {
        val f = cacheFile(c, path)
        if (f.isFile) try {
            val lines = f.readLines()
            val total = lines.firstOrNull()?.substringAfter('\t')?.toIntOrNull() ?: 0
            val map = HashMap<String, Int>(lines.size)
            for (l in lines.drop(1)) { val t = l.indexOf('\t'); if (t > 0) map[l.substring(0, t)] = l.substring(t + 1).toIntOrNull() ?: 0 }
            if (total > 0) return Freq(total, map)
        } catch (_: Exception) {}
        val map = HashMap<String, Int>()
        var total = 0
        val chapters = try { BookSession.chaptersWithTitles(c, path) } catch (_: Exception) { emptyList() }
        if (chapters.isNotEmpty()) {
            for (ch in chapters) total += count(ch.text, map)
        } else {
            // a PDF (read page by page): what is open in the player, not kept (it is only a part)
            if (BookSession.currentPath(c) != path) return null
            val open = c.getSharedPreferences("SupertonicPrefs", Context.MODE_PRIVATE).getString("last_text", "") ?: ""
            total = count(open, map)
            return if (total > 0) Freq(total, map) else null
        }
        if (total == 0) return null
        try {
            f.bufferedWriter().use { w ->
                w.write("#total\t$total\n")
                for ((k, v) in map) { w.write(k); w.write("\t"); w.write(v.toString()); w.write("\n") }
            }
        } catch (_: Exception) {}
        return Freq(total, map)
    }

    /** The words looked up and not learnt yet (one word each, lower case). */
    fun unknownWords(c: Context): Set<String> {
        val learnt = Cards.all(c).filter { it.box >= Cards.LEARNT_BOX }.map { it.key }.toHashSet()
        return Quotes.archive(c).asSequence()
            .filter { it.isWord }
            .map { it.text.trim().lowercase(Locale.ROOT).replace('’', '\'') }
            .filter { it.isNotEmpty() && ' ' !in it && it !in learnt }
            .toHashSet()
    }

    fun coverage(f: Freq, unknown: Set<String>): Coverage {
        val hits = unknown.mapNotNull { w -> f.counts[w]?.let { w to it } }.sortedByDescending { it.second }
        val miss = hits.sumOf { it.second }
        val top = hits.take(5)
        val total = f.total.coerceAtLeast(1)
        return Coverage(1f - miss.toFloat() / total, hits.size, top, 1f - (miss - top.sumOf { it.second }).toFloat() / total)
    }
}
