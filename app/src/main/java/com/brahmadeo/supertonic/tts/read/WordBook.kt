package com.brahmadeo.supertonic.tts.read

import kotlin.random.Random

/**
 * EchoReaderTAT: the English–Russian dictionary that comes with the app (made of Wiktionary by tools/make_dict.py,
 * CC BY-SA): assets/read/dict.txt, an entry a line, sorted; kept as bytes and searched in place, so it takes little memory.
 */
class WordBook(private val data: ByteArray) {
    /** One meaning; its translations are near one another. [pos] — n v a d p r t c i m x, h — a set expression. */
    class Sense(val pos: Char, val tr: List<String>) { val line get() = tr.joinToString(", ") }
    /** [clear] — one plain meaning: such words are good for a question. */
    class Entry(val word: String, val ipa: String, val senses: List<Sense>, val clear: Boolean = false)

    private val starts: IntArray = run { var n = 0; for (b in data) if (b == NL) n++
        val s = IntArray(n); var k = 0; var from = 0; for (i in data.indices) if (data[i] == NL) { s[k++] = from; from = i + 1 }; s }
    val size get() = starts.size

    fun find(word: String): Entry? { val i = place(word); return if (i >= 0) entry(i) else null }

    private fun place(word: String): Int {
        var a = 0; var z = starts.size - 1
        while (a <= z) { val m = (a + z) ushr 1; val d = compare(m, word); if (d == 0) return m; if (d < 0) a = m + 1 else z = m - 1 }
        return -1
    }
    /** The line's word against [w], letter by letter. */
    private fun compare(line: Int, w: String): Int {
        var i = starts[line]
        for (ch in w) { val b = data[i].toInt(); if (b == TAB) return -1; if (b != ch.code) return b - ch.code; i++ }
        return if (data[i].toInt() == TAB) 0 else 1
    }
    private fun entry(line: Int): Entry {
        var e = starts[line]; while (data[e] != NL) e++
        val f = String(data, starts[line], e - starts[line], Charsets.UTF_8).split('\t')
        return Entry(f[0], f.getOrElse(1) { "" }, f.getOrElse(2) { "" }.split('|').filter { it.length > 2 }.flatMap { p -> p.substring(2).split(';').map { s -> Sense(p[0], s.split(", ")) } }, f.size > 3)
    }

    // ------------------------------------------------------------------ what is under the finger

    /** The word or the phrase it belongs to: its place in the text, how it is said there, what the dictionary has of it. */
    class Hit(val range: IntRange, val said: String, val entry: Entry?)

    /** The word's own entry: as it stands, or its dictionary form («went» → go, «reluctantly» → reluctant). */
    fun of(words: Words, word: String): Entry? {
        val w = word.lowercase().replace('’', '\'').removeSuffix("'s").trim('\'')
        val own = find(w); val base = words.baseOf(w)
        // «left», «found», «saw» have entries of their own, but in a book they are nearly always the forms of the verbs
        if (base != w) { val e = find(base); if (e != null) return if (own == null) e else Entry(e.word, e.ipa, e.senses + own.senses.filter { s -> e.senses.none { it.line == s.line } }) }
        if (own != null) return own
        // «isn't», «they'd»: the word before the apostrophe
        if ('\'' in w) return of(words, if (w.endsWith("n't")) w.dropLast(3) else w.substringBefore('\''))
        for (f in forms(w)) find(f)?.let { return it }
        return null
    }

    /** The phrase the word at [at] is a part of («gave up», «put it down»), if there is one, then the word alone. */
    fun hits(words: Words, text: String, at: IntRange): List<Hit> {
        val t = Words.WORD.findAll(text).toList(); val k = t.indexOfFirst { it.range.first == at.first }
        return if (k < 0) listOf(Hit(at, text.substring(at), of(words, text.substring(at)))) else hits(words, text, t, k)
    }
    /** The same, the text being cut into words already: [t], the word is the [k]th. */
    fun hits(words: Words, text: String, t: List<MatchResult>, k: Int): List<Hit> {
        val at = t[k].range; val alone = Hit(at, text.substring(at), of(words, text.substring(at)))
        fun low(i: Int) = t[i].value.lowercase().replace('’', '\'')
        fun near(i: Int) = text.substring(t[i].range.last + 1, t[i + 1].range.first).let { it == " " || it == "-" }
        for (n in 4 downTo 2) for (a in k downTo maxOf(0, k - n + 1)) {
            if (a + n > t.size || (a until a + n - 1).any { !near(it) }) continue
            val said = (a until a + n).map { low(it) }
            val e = find(said.joinToString(" ")) ?: find((listOf(words.baseOf(said[0])) + said.drop(1)).joinToString(" ")) ?: continue
            // «in a», «of the»: nothing to explain
            if (said.all { it in PLAIN }) continue
            return listOf(Hit(t[a].range.first..t[a + n - 1].range.last, text.substring(t[a].range.first, t[a + n - 1].range.last + 1), e), alone)
        }
        // the verb and its particle apart: «turned the light off»
        for ((v, p) in pairs(t, k, text)) {
            val e = find(words.baseOf(low(v)) + " " + low(p)) ?: continue
            if (e.senses.any { it.pos == 'v' }) return listOf(Hit(t[v].range.first..t[p].range.last, text.substring(t[v].range.first, t[p].range.last + 1), e), alone)
        }
        return listOf(alone)
    }
    private fun pairs(t: List<MatchResult>, k: Int, text: String): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        fun fits(v: Int, p: Int): Boolean {
            if (p - v !in 2..4 || t[p].value.lowercase() !in PARTICLES) return false
            if (text.substring(t[v].range.last + 1, t[p].range.first).any { it in ".,;:!?…—()\"“”\n" }) return false
            val first = t[v + 1].value.lowercase()
            return if (p - v == 2) first in OBJECTS else first in LEADS
        }
        if (t[k].value.lowercase() in PARTICLES) { for (v in k - 2 downTo maxOf(0, k - 4)) if (fits(v, k)) out += v to k }
        else for (p in k + 2..minOf(t.size - 1, k + 4)) if (fits(k, p)) out += k to p
        return out
    }

    // ------------------------------------------------------------------ which of the meanings

    /** The meaning the translated sentence [ru] speaks of: one of its words is heard there. −1 — none is. */
    fun sense(e: Entry, ru: String, where: Float = -1f): Int = heard(e, ru, where)?.first ?: -1
    /**
     * The same with the number of the very word heard: of «банк; берег» it is «берег» that stands in the translation. [where] — how far
     * from the beginning of its sentence the word is, 0…1: the translation goes in the same order, more or less, so in «I am glad that he
     * is happy» «рад» is told from «счастлив».
     */
    fun heard(e: Entry, ru: String, where: Float = -1f): Pair<Int, Int>? {
        val low = ru.lowercase(); val heard = HashMap<String, ArrayList<Float>>()
        for (m in CYR.findAll(low)) { val s = Stem.of(m.value); if (s.length > 1) heard.getOrPut(s) { ArrayList(2) } += m.range.first / low.length.toFloat() }
        if (heard.isEmpty()) return null
        var best: Pair<Int, Int>? = null; var score = 0f
        for ((i, s) in e.senses.withIndex()) for ((j, tr) in s.tr.withIndex()) {
            val need = CYR.findAll(tr.lowercase()).map { it.value }.filter { it !in SMALL }.map { Stem.of(it) }.toList()
            if (need.isEmpty()) continue
            val at = need.map { met(heard, it, s.pos == 'v') ?: return@map null }; if (at.any { it == null }) continue
            // the longer the word heard, the less likely by chance; the first meanings are met more often
            val far = if (where < 0) 0f else at[0]!!.minOf { Math.abs(it - where) }
            val x = need.sumOf { it.length }.coerceAtMost(9) - i * 0.35f - j * 0.1f - far * 9f
            if (best == null || x > score) { score = x; best = i to j }
        }
        return best
    }

    /** Where a word of the dictionary stands in the translation. A short verb has other letters there: «сдаться» and «сдался», «взять» and «взял». */
    private fun met(heard: Map<String, List<Float>>, stem: String, verb: Boolean): List<Float>? = heard[stem] ?: if (!verb || stem.length < 4 || stem.last() != 'т') null
        else stem.dropLast(1).let { b -> heard.entries.firstOrNull { it.key.length in b.length..b.length + 2 && it.key.startsWith(b) }?.value }

    /** What part of speech the [k]th word most likely is, by its neighbours: «the cut» and «to cut». Null — there is no telling. */
    fun part(words: Words, t: List<MatchResult>, k: Int): Char? {
        val w = t[k].value.lowercase(); val b = t.getOrNull(k - 1)?.value?.lowercase()?.replace('’', '\''); val changed = words.baseOf(w) != w
        if (changed && (w.endsWith("ed") || w.endsWith("ing"))) return 'v'
        if (b == null) return null
        // «a light rain»: another word follows close, and it is not a small one
        if (b in LEADS || b in OWNERS) { val n = t.getOrNull(k + 1); return if (n != null && n.range.first - t[k].range.last == 2 && words.rank(n.value) > 160 && !changed) 'a' else 'n' }
        if (b in BEFORE_VERB) return 'v'
        return null
    }

    /** Two wrong answers to «what does it mean?»: of the same part of speech, about as long, met about as often. */
    fun others(words: Words, e: Entry, right: String, pos: Char, rnd: Random): List<String> {
        val out = LinkedHashSet<String>(); val rank = words.rank(e.word).let { if (it == Words.UNKNOWN) 9000 else it }; val own = e.senses.flatMap { it.tr }.map { Stem.of(it) }.toSet()
        for (wide in listOf(6, 14)) repeat(500) { if (out.size == 2) return out.toList()
            val o = words.at(rank + rnd.nextInt(-2000, 2000))?.let { find(it) }?.takeIf { it.word != e.word } ?: return@repeat
            val w = o.senses.firstOrNull { it.pos == pos }?.tr?.first() ?: return@repeat
            if (Math.abs(w.length - right.length) <= wide && w.length <= 22 && w.take(3) != right.take(3) && Stem.of(w) !in own && out.none { it.take(3) == w.take(3) }) out += w }
        return out.toList()
    }

    // ------------------------------------------------------------------ the keeper's question

    /** A question for a text that has none of its own: what a word of it means. Words with one plain meaning are asked, near the edge of what the reader knows. */
    fun question(words: Words, paragraphs: List<String>, known: Int, rnd: Random): Question? {
        val met = LinkedHashMap<String, String>()
        for (t in paragraphs) for (m in Words.WORD.findAll(t)) if (m.value[0].isLowerCase() && m.value.length > 3) { val r = words.rank(m.value); if (r in known / 2..known * 5) met.putIfAbsent(words.baseOf(m.value), m.value) }
        val plain = met.entries.mapNotNull { (b, _) -> find(b)?.takeIf { it.clear } }
        for (e in plain.sortedBy { Math.abs(Math.log(words.rank(it.word) / (known * 1.3))) + rnd.nextDouble() * 0.5 }) {
            val s = e.senses[0]; val right = s.tr[0]; val wrong = LinkedHashSet<String>(); val rank = words.rank(e.word)
            repeat(400) { if (wrong.size == 2) return@repeat
                val o = words.at(rank + rnd.nextInt(-1500, 1500))?.let { find(it) }?.takeIf { it.clear && it.senses[0].pos == s.pos && it.word !in met } ?: return@repeat
                val w = o.senses[0].tr[0]; if (Math.abs(w.length - right.length) <= 5 && w.take(3) != right.take(3) && Stem.of(w) != Stem.of(right)) wrong += w }
            if (wrong.size == 2) return Question("Что значит «${e.word}»?", right, wrong.toList())
        }
        return null
    }

    companion object {
        private const val NL = '\n'.code.toByte(); private const val TAB = '\t'.code
        private val CYR = Regex("[а-яё]+")
        /** Words too small to tell one meaning from another. */
        private val SMALL = setOf("в", "на", "с", "со", "по", "к", "у", "о", "об", "от", "до", "за", "из", "и", "не", "под", "над", "для", "при", "через", "быть", "что", "что-либо", "кого-либо", "либо", "себя", "себе", "то", "как")
        private val PLAIN = setOf("a", "an", "the", "of", "in", "on", "at", "to", "for", "and", "it", "is", "was", "by", "or", "his", "her", "my", "that", "this", "with", "be", "he", "she", "i", "you", "we", "they", "from")
        private val PARTICLES = setOf("up", "down", "off", "on", "out", "away", "back", "over", "in", "through", "around", "round", "together", "apart", "aside")
        private val OBJECTS = setOf("it", "him", "her", "them", "me", "you", "us", "this", "that", "himself", "herself", "itself", "myself", "yourself", "themselves", "one", "everything", "something", "nothing")
        private val OWNERS = setOf("no", "any", "every", "another", "one", "two", "three", "such", "of")
        private val BEFORE_VERB = setOf("to", "i", "you", "he", "she", "we", "they", "who", "will", "would", "can", "could", "must", "should", "may", "might", "shall", "do", "does", "did", "don't", "doesn't", "didn't", "can't", "couldn't", "won't", "wouldn't", "i'll", "you'll", "he'll", "she'll", "we'll", "they'll", "i'd", "he'd", "she'd", "we'd", "they'd", "let", "let's", "never", "please")
        private val LEADS = setOf("the", "a", "an", "his", "her", "my", "your", "their", "our", "its", "this", "that", "all", "some", "each", "every")

        /** What a word not in the list may be a form of. */
        fun forms(w: String): List<String> {
            val out = ArrayList<String>()
            fun cut(end: String, vararg put: String) { if (w.endsWith(end) && w.length > end.length + 2) for (p in put) out += w.dropLast(end.length) + p }
            fun twice(end: String) { val b = w.removeSuffix(end); if (w.endsWith(end) && b.length > 2 && b[b.length - 1] == b[b.length - 2]) out += b.dropLast(1) }
            cut("ies", "y", "ie"); cut("ied", "y"); cut("ves", "f", "fe"); cut("es", "", "e"); cut("s", "")
            twice("ed"); cut("ed", "", "e"); twice("ing"); cut("ing", "", "e"); cut("ily", "y"); cut("ly", "", "le"); cut("iest", "y"); cut("ier", "y"); twice("er"); twice("est"); cut("est", "", "e"); cut("er", "", "e"); cut("iness", "y"); cut("ness", "")
            return out
        }
    }
}

/** The stem of a Russian word: the forms of one word have one stem, most of the time (after M. Porter's Snowball). */
object Stem {
    private val GERUND = Regex("(ивши|ившись|ывши|ывшись|ив|ыв|(?<=[ая])(в|вши|вшись))$")
    private val SELF = Regex("(ся|сь)$")
    private val ADJ = Regex("(ее|ие|ые|ое|ими|ыми|ей|ий|ый|ой|ем|им|ым|ом|его|ого|ему|ому|их|ых|ую|юю|ая|яя|ою|ею)$")
    private val PART = Regex("(ивш|ывш|ующ|(?<=[ая])(ем|нн|вш|ющ|щ))$")
    private val VERB = Regex("(ила|ыла|ена|ейте|уйте|ите|или|ыли|ей|уй|ил|ыл|им|ым|ен|ило|ыло|ено|ят|ует|уют|ит|ыт|ены|ить|ыть|ишь|ую|ю|(?<=[ая])(ла|на|ете|йте|ли|й|л|ем|н|ло|но|ет|ют|ны|ть|ешь|нно))$")
    private val NOUN = Regex("(иями|ями|ами|иях|иям|ием|ией|ев|ов|ие|ье|еи|ии|ей|ой|ий|ям|ем|ам|ом|ах|ях|ию|ью|ия|ья|а|е|и|й|о|у|ы|ь|ю|я)$")
    fun of(word: String): String {
        val w = word.lowercase().replace('ё', 'е'); val v = w.indexOfFirst { it in "аеиоуыэюя" }; if (v < 0) return w
        // «злой», «злым», «злая»: too short for the rules below
        if (w.length <= 5) ADJ.find(w)?.let { if (it.range.first >= 2 && it.range.first <= v) return w.substring(0, it.range.first) }
        val head = w.substring(0, v + 1); var r = w.substring(v + 1)
        fun drop(x: Regex): Boolean { val m = x.find(r) ?: return false; r = r.substring(0, m.range.first); return true }
        if (!drop(GERUND)) { drop(SELF); if (drop(ADJ)) drop(PART) else if (!drop(VERB)) drop(NOUN) }
        if (r.endsWith("и")) r = r.dropLast(1)
        if (Regex("[^аеиоуыэюя][аеиоуыэюя]+[^аеиоуыэюя]+[аеиоуыэюя].*ость?$").containsMatchIn(head + r)) r = r.replace(Regex("ость?$"), "")
        r = r.replace(Regex("(ейше|ейш)$"), "").removeSuffix("ь"); if (r.endsWith("нн")) r = r.dropLast(1)
        return head + r
    }
}
