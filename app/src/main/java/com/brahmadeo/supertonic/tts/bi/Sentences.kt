package com.brahmadeo.supertonic.tts.bi

/**
 * EchoReaderTAT: an English paragraph cut into sentences, so that every one of them has its own translation: the one
 * being heard is lit in both languages, and one touched is translated alone.
 */
object Sentences {
    private const val CLOSE = "\"”’')]»"
    private const val OPEN = "\"“‘'([«—–-…*"
    /** A full stop after these does not end a sentence. */
    private val SHORT = setOf("mr", "mrs", "ms", "dr", "st", "prof", "capt", "col", "gen", "lt", "sgt", "maj", "jr", "sr", "vs", "rev", "hon", "esq", "messrs", "mme", "mlle", "mt", "ft", "no", "nos", "vol", "vols", "fig", "p", "pp", "ed", "cf", "viz", "e.g", "i.e", "a.m", "p.m", "approx", "dept", "inc", "ltd", "co", "bros")
    /** These do, when a new sentence plainly begins after them. */
    private val MAYBE = setOf("a.m", "p.m", "etc", "inc", "ltd", "co", "no", "bros", "esq", "jr", "sr")
    /** Words a sentence begins with, and a name never. */
    private val STARTS = setOf("the", "a", "an", "he", "she", "it", "they", "we", "you", "i", "but", "and", "then", "when", "there", "this", "that", "his", "her", "if", "in", "on", "at", "what", "why", "who", "so", "as", "after", "before", "my", "our", "their")

    /** The places of the sentences in [t]: together they hold every letter of it. One longer than [most] is cut where it takes a breath. */
    fun of(t: String, most: Int = 700): List<IntRange> = whole(t).flatMap { if (it.last - it.first < most) listOf(it) else breathe(t, it, most) }

    /** A sentence a page long (Dickens, Proust): halved at the «;», the dash or the comma nearest to its middle. */
    private fun breathe(t: String, r: IntRange, most: Int): List<IntRange> {
        if (r.last - r.first < most) return listOf(r)
        val mid = (r.first + r.last) / 2; var best = -1
        for (marks in listOf(";", ":—–", ",")) { for (i in r.first + 80..r.last - 80) if (t[i] in marks && t[i + 1].isWhitespace() && (best < 0 || Math.abs(i - mid) < Math.abs(best - mid))) best = i
            if (best >= 0 && Math.abs(best - mid) < (r.last - r.first) / 3) break; best = -1 }
        if (best < 0) return listOf(r)
        return breathe(t, r.first..best, most) + breathe(t, skip(t, best + 1)..r.last, most)
    }

    private fun whole(t: String): List<IntRange> {
        val out = ArrayList<IntRange>(); var from = skip(t, 0); var i = from
        while (i < t.length) {
            val ch = t[i]
            if (ch != '.' && ch != '!' && ch != '?' && ch != '…') { i++; continue }
            var e = i; while (e + 1 < t.length && t[e + 1] in ".!?…") e++                     // «?!», «...»
            var z = e; while (z + 1 < t.length && t[z + 1] in CLOSE) z++                       // the quotation mark goes with it
            if (z + 1 >= t.length) break
            if (t[z + 1].isWhitespace() && ends(t, i, e, z)) { out += from..z; from = skip(t, z + 1); i = from } else i = z + 1
        }
        if (from < t.length) { var z = t.length - 1; while (z > from && t[z].isWhitespace()) z--; if (!t[from].isWhitespace()) out += from..z }
        return out
    }

    private fun skip(t: String, at: Int): Int { var i = at; while (i < t.length && t[i].isWhitespace()) i++; return i }

    private fun ends(t: String, first: Int, last: Int, close: Int): Boolean {
        val n = skip(t, close + 1); if (n >= t.length) return true
        var k = n; while (k < t.length && t[k] in OPEN) k++
        val next = t.getOrNull(k) ?: return true
        // «"What?" he asked», «Wait... what»: it goes on
        if (next.isLetter() && next.isLowerCase()) return false
        if (t[first] != '.' || last > first) return true
        // the word before the full stop
        var a = first; while (a > 0 && (t[a - 1].isLetter() || t[a - 1] == '.' && a > 1 && t[a - 2].isLetter())) a--
        val w = t.substring(a, first).lowercase()
        val follows = t.substring(k).takeWhile { it.isLetter() || it == '’' || it == '\'' }.lowercase()
        if (w.length == 1 && w != "i" && t[a].isUpperCase()) return follows in STARTS && k > n            // an initial: «J. Smith»
        if (w in SHORT) return w in MAYBE && follows in STARTS
        return true
    }

    /** The sentence at [at]. */
    fun at(all: List<IntRange>, at: Int): IntRange? = all.firstOrNull { at <= it.last } ?: all.lastOrNull()
}
