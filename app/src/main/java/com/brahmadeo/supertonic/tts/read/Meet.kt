package com.brahmadeo.supertonic.tts.read

/**
 * EchoReaderTAT: the reader's own words in the books of the app. A word saved in a game or in another book is met here again,
 * and a card shows how else it is said. Words are taken by their dictionary form: «suspected» is «suspect» too.
 */
class Meet(private val words: Words) {
    /** The forms a text may have the kept words in: the key of a text's word → the word of the card. Phrases of two and more words stand apart. */
    class Mine(val single: Map<String, String>, val phrases: List<Pair<List<String>, String>>) { val size get() = single.size + phrases.size; val isEmpty get() = size == 0 }

    fun key(w: String): String { val x = w.lowercase().replace('’', '\'').removeSuffix("'s"); val b = words.baseOf(x); if (b != x || words.rank(x) != Words.UNKNOWN) return b
        // a rare word the list does not have: its forms are made by the rules
        return WordBook.forms(x).firstOrNull { words.rank(it) != Words.UNKNOWN }?.let { words.baseOf(it) } ?: x }

    fun mine(cards: Collection<String>): Mine {
        val one = HashMap<String, String>(); val many = ArrayList<Pair<List<String>, String>>()
        for (c in cards) { val p = Words.WORD.findAll(c).map { key(it.value) }.toList()
            if (p.isEmpty() || p.size > 4) continue
            // the commonest words are everywhere: there is nothing to meet in them
            if (p.size == 1) { if (words.rank(p[0]) > 300) one.putIfAbsent(p[0], c) } else many += p to c }
        return Mine(one, many)
    }

    /** Where the kept words stand in [text]: the place, the card's word. */
    fun find(text: String, m: Mine): List<Pair<IntRange, String>> {
        if (m.isEmpty) return emptyList()
        val t = Words.WORD.findAll(text).toList(); val out = ArrayList<Pair<IntRange, String>>(); val keys = arrayOfNulls<String>(t.size); fun k(i: Int) = keys[i] ?: key(t[i].value).also { keys[i] = it }
        for (i in t.indices) { m.single[k(i)]?.let { out += t[i].range to it } }
        for ((p, c) in m.phrases) for (i in 0..t.size - p.size) if (p.indices.all { k(i + it) == p[it] } && (i until i + p.size - 1).all { t[it + 1].range.first - t[it].range.last == 2 }) out += t[i].range.first..t[i + p.size - 1].range.last to c
        return out
    }

    /** How else [word] is said: a short sentence of [paragraphs] with it, most of whose words the reader knows. Null — it is not met there. */
    fun example(word: String, paragraphs: Sequence<String>, known: Int, not: String = ""): Pair<String, Float>? {
        val m = mine(listOf(word)).takeIf { !it.isEmpty } ?: return null; val head = Words.WORD.find(word)!!.value.lowercase().take(3)
        var best: String? = null; var score = Float.NEGATIVE_INFINITY; var seen = 0
        for (p in paragraphs) {
            // (cheap first: most paragraphs do not have even its beginning)
            if (!p.contains(head, true) && key(word).take(2).let { !p.contains(it, true) }) continue
            for ((r, _) in find(p, m)) { val s = p.substring(ReadText.sentenceAt(p, r.first)).trim(' ', '"', '“', '”'); if (s.length !in 18..150 || s == not || not.isNotEmpty() && not in s) continue
                val w = Words.WORD.findAll(s).toList(); if (w.size !in 5..22) continue
                val know = w.count { words.rank(it.value) <= maxOf(known, 1500) || it.value[0].isUpperCase() } / w.size.toFloat()
                val x = know * 3 - Math.abs(w.size - 10) * 0.05f - (if (s.last() !in ".!?\"”") 1f else 0f); if (x > score) { score = x; best = s }
                if (++seen > 60) return best?.let { it to score } }
        }
        return best?.let { it to score }
    }
}

/** EchoReaderTAT: a line said aloud against the line that was to be said. */
object Say {
    /** [ok] — by the word of the line: it was heard. */
    class Heard(val ok: List<Boolean>) { val right get() = ok.count { it }; val all get() = ok.size; val share get() = if (ok.isEmpty()) 0f else right / ok.size.toFloat() }

    private val SMALL = mapOf("1" to "one", "2" to "two", "3" to "three", "4" to "four", "5" to "five", "6" to "six", "7" to "seven", "8" to "eight", "9" to "nine", "10" to "ten", "11" to "eleven", "12" to "twelve", "13" to "thirteen", "20" to "twenty", "ok" to "okay", "mister" to "mr", "doctor" to "dr", "i'm" to "i am", "it's" to "it is", "he's" to "he is", "she's" to "she is", "that's" to "that is", "don't" to "do not", "didn't" to "did not", "doesn't" to "does not", "can't" to "cannot", "won't" to "will not", "i've" to "i have", "you're" to "you are", "they're" to "they are", "we're" to "we are", "i'll" to "i will", "isn't" to "is not", "wasn't" to "was not", "there's" to "there is", "what's" to "what is", "let's" to "let us")
    private val TOKEN = Regex("[A-Za-z0-9]+(?:['’][A-Za-z]+)*")
    private fun norm(w: String): List<String> { val x = w.lowercase().replace('’', '\''); return (SMALL[x] ?: x).split(' ').flatMap { if (it == "cannot") listOf("can", "not") else listOf(it) } }
    fun places(line: String): List<IntRange> = TOKEN.findAll(line).map { it.range }.toList()

    /** The longest run of the line's words that was heard in their order. */
    fun check(line: String, heard: String): Heard {
        val t = TOKEN.findAll(line).map { norm(it.value) }.toList(); val a = t.flatMapIndexed { i, x -> x.map { it to i } }; val b = TOKEN.findAll(heard).flatMap { norm(it.value) }.toList()
        val d = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed()) d[i][j] = if (same(a[i].first, b[j])) d[i + 1][j + 1] + 1 else maxOf(d[i + 1][j], d[i][j + 1])
        val got = IntArray(t.size); var i = 0; var j = 0
        while (i < a.size && j < b.size) if (same(a[i].first, b[j]) && d[i][j] == d[i + 1][j + 1] + 1) { got[a[i].second]++; i++; j++ } else if (d[i + 1][j] >= d[i][j + 1]) i++ else j++
        return Heard(t.indices.map { got[it] == t[it].size })
    }
    private fun same(a: String, b: String) = a == b || SOUND[a]?.let { it == SOUND[b] } == true
    /** Written differently, said alike: the ear cannot tell them. */
    private val SOUND = HashMap<String, Int>().also { m -> listOf("to too two", "there their", "your you're", "its it's", "right write", "know no", "here hear", "see sea", "for four", "one won", "by buy bye", "our hour", "new knew", "son sun", "eight ate", "blue blew", "red read", "whole hole", "night knight", "threw through", "road rode", "week weak", "meet meat", "wait weight", "piece peace", "grey gray", "ok okay", "color colour").forEachIndexed { i, l -> l.split(' ').forEach { m[it] = i } } }

    /** Five words to lean on when an episode is told in one's own words: said in it more than once, neither the commonest nor names; in the order they come. */
    fun keys(words: Words, paragraphs: List<String>, known: Int, hints: Set<String>): List<String> {
        class K(val word: String, val at: Int) { var n = 0 }
        val all = LinkedHashMap<String, K>(); var i = 0; val names = HashSet<String>()
        for (p in paragraphs) for (m in Words.WORD.findAll(p)) { i++; val w = m.value; if (w[0].isUpperCase()) { if (m.range.first > 1 && p[m.range.first - 2] !in ".!?…\"“”") names += w.lowercase(); continue }
            if (w.length < 4 || '\'' in w || '’' in w) continue; val r = words.rank(w); if (r < 350 || r > maxOf(known * 2, 6000)) continue
            val b = words.baseOf(w); all.getOrPut(b) { K(b, i) }.n++ }
        val part = maxOf(1, i / 5)
        // one from each fifth of the text: together they lead through all of it
        return all.values.filter { it.word !in names }.groupBy { minOf(4, it.at / part) }.toSortedMap().values.map { g -> g.maxBy { it.n * 1.0 + (if (it.word in hints) 0.8 else 0.0) + Math.log(words.rank(it.word).toDouble()) * 0.25 } }.map { it.word }
    }
    /** Which of the [keys] were said, in whatever form. */
    fun used(words: Words, keys: List<String>, told: String): Set<String> { val t = Words.WORD.findAll(told).map { words.baseOf(it.value) }.toSet(); return keys.filter { it in t }.toSet() }

    /** The line to be said after an episode: short, with a word looked up if there is one; talk is better than telling. */
    fun line(paragraphs: List<String>, looked: Collection<String>): String? {
        var best: String? = null; var score = -100f
        for ((n, p) in paragraphs.withIndex()) { var at = 0
            while (at < p.length) { val r = ReadText.sentenceAt(p, at); if (r.last < at) { at++; continue }
                val raw = p.substring(r); val s = raw.trim(' ', '"', '“', '”'); at = r.last + 1; while (at < p.length && p[at].isWhitespace()) at++
                val w = Words.WORD.findAll(s).map { it.value }.toList(); if (w.size !in 5..13 || s.any { it.isDigit() } || s.count { it == '"' || it == '“' } > 0 || w.any { it.length > 1 && it.all(Char::isUpperCase) }) continue
                val names = w.drop(1).count { it[0].isUpperCase() && it != "I" && !it.startsWith("I'") }
                val x = (if (looked.any { l -> s.contains(l, true) }) 4f else 0f) + (if (raw.startsWith("\"") || raw.startsWith("“")) 1.2f else 0f) - Math.abs(w.size - 8) * 0.25f - names * 1.5f + n.toFloat() / paragraphs.size
                if (x > score) { score = x; best = s } }
        }
        return best
    }
}
