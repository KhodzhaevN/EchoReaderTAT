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
        val low = ru.lowercase(); val heard = HashMap<String, ArrayList<Float>>(); val own = HashSet<Float>()
        for (m in CYR.findAll(low)) { val at = m.range.first / low.length.toFloat(); if (m.value.endsWith("ся") || m.value.endsWith("сь")) own += at; for (s in Stem.keys(m.value)) if (s.length > 1) heard.getOrPut(s) { ArrayList(2) } += at }
        if (heard.isEmpty()) return null
        var best: Pair<Int, Int>? = null; var score = 0f
        for ((i, s) in e.senses.withIndex()) for ((j, tr) in s.tr.withIndex()) {
            val said = CYR.findAll(tr.lowercase()).map { it.value }.filter { it !in SMALL }.toList(); if (said.isEmpty()) continue
            // (of a phrase the first word is of its part of speech, the rest may be any)
            val at = said.mapIndexed { k, v -> met(heard, v, if (said.size == 1) s.pos else if (k == 0 && s.pos == 'v') 'v' else '?') }; if (at.any { it == null }) continue
            val need = said.map { Stem.of(it) }
            // the longer the word heard, the less likely by chance; the first meanings are met more often
            val far = if (where < 0) 0f else at[0]!!.minOf { Math.abs(it - where) }
            // «сломало» is «сломать», not «сломаться», if the dictionary has both
            val itself = said[0].endsWith("ся") || said[0].endsWith("сь"); val strange = s.pos == 'v' && at[0]!!.none { (it in own) == itself }
            val x = need.sumOf { it.length }.coerceAtMost(9) - i * 0.35f - j * 0.1f - far * 9f - (if (strange) 1.2f else 0f)
            if (best == null || x > score) { score = x; best = i to j }
        }
        return best
    }

    /** Where a word of the dictionary stands in the translation: in one of its forms, a verb also with a prefix («бормотать» and «пробормотал»). */
    private fun met(heard: Map<String, List<Float>>, word: String, of: Char): List<Float>? {
        // (an adjective may be given by a verb: «asleep» is «спать», «able» is «мочь»)
        val pos = if (of != 'n' && INFINITIVE.containsMatchIn(word)) 'v' else of
        for (x in Stem.forms(word, pos)) heard[x]?.let { return it }
        // (with a prefix that the dictionary's verb does not have)
        val b = Stem.of(word).removeSuffix("т"); if (pos != 'v' || b.length < 4) return null
        return heard.entries.firstOrNull { (k, _) -> k.length > b.length && k.endsWith(b) && k.substring(0, k.length - b.length).let { it == "по" || b.length > 4 && it in PREFIXES } }?.value
    }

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
        private val INFINITIVE = Regex("(ть|ться|ти|тись|чь|чься)$")
        private val PREFIXES = setOf("про", "за", "вы", "при", "у", "с", "со", "о", "об", "от", "на", "раз", "рас", "до", "пере", "под", "из", "ис", "вос", "вз")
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
    fun of(word: String): String = cut(word, false)

    /**
     * Under what names a word of a text is kept: its stem by the rules for all words; its stem as a noun, or «сигнал» would lose its «л» as
     * «сказал» does; with «~» as a verb of the present, «скажет» and «идут»; and with «=» the whole word, for the short and the irregular ones.
     */
    fun keys(word: String): List<String> {
        val w = word.lowercase().replace('ё', 'е'); val a = cut(w, false); val b = cut(w, true); val v = w.removeSuffix("ся").removeSuffix("сь")
        return listOfNotNull(a, b.takeIf { it != a }, PRESENT.find(v)?.let { v.substring(0, it.range.first) }?.takeIf { it.length > 1 }?.let { "~$it" }, "=$w")
    }

    /**
     * What a word of the dictionary may look like in a text, by its part of speech: «угол» is «угла» there, «войти» is «вошёл», «лечь» is
     * «лёг», «помолвленный» is «помолвлены». The plain stem is the first; the names are those of [keys].
     */
    fun forms(word: String, pos: Char): List<String> {
        val w = word.lowercase().replace('ё', 'е'); val s = cut(w, false); val out = LinkedHashSet<String>(); out += s; out += "=$w"; ODD[w]?.let { out += it }
        if (pos == 'n' || pos == '?' || pos == 'm' || pos == 'r') { val n = cut(w, true); out += n
            // the vowel that comes and goes: «кивок» and «кивком», «палец» and «пальца», «боец» and «бойца», «сумка» and «сумок»
            if (n.length > 2) { if (n.length > 3) FLEET.find(n)?.let { m -> val (a, o, z) = m.destructured; out += a + (if (o == "е" && a.last() == 'л') "ь" else "") + z }; val c = n[n.length - 2]
                if (n.length > 3 && (n.endsWith("ец") || n.endsWith("ек")) && n[n.length - 3] in VOWELS) out += n.dropLast(2) + "й" + n.last()
                if (w.last() in "аоя" && c !in VOWELS && n.last() in "клнцр") for (o in "ое") out += "=" + n.dropLast(if (c == 'ь' || c == 'й') 2 else 1) + o + n.last() } }
        // «готовый» is «готов», and «странный» «странен»
        if (pos == 'a') { out += cut(s, false); out += cut(s, true); if (s.length > 5 && s.endsWith("ен")) out += s.dropLast(2); if (s.length > 4 && s.endsWith("н") && s[s.length - 2] !in VOWELS) out += s.dropLast(1) }
        if (pos == 'v') { val v = w.removeSuffix("ся").removeSuffix("сь"); val now = ArrayList<String>()
            fun b(n: Int, x: String = "") = v.dropLast(n) + x
            when {
                v.endsWith("йти") || v == "идти" -> { val p = if (v == "идти") "" else b(3); out += listOf(p + "шел", p + "шл", p + "йд", p + "ид", p + "д") }
                v.endsWith("сть") -> { out += listOf(b(3), b(3, "л"), b(3, "д")); if (v.endsWith("сесть")) now += b(4, "яд") }
                v.endsWith("сти") || v.endsWith("зти") -> { out += listOf(b(2), b(2, "л"), b(3, "л"), b(3, "д")); if (v.endsWith("расти")) out += listOf(b(4, "ос"), b(4, "осл")) }
                v.endsWith("чь") -> { out += listOf("г", "гл", "ж", "к", "кл", "ч").map { b(2, it) }; if (v.endsWith("лечь")) now += listOf(b(3, "яг"), b(3, "яж")) }
                v.endsWith("ереть") -> { out += listOf(b(3), b(3, "л")); now += b(5, "р") }
                v.endsWith("нуть") -> { out += listOf(b(4), b(4, "л")); now += b(3) }
                // «сказать» and «скажет», «бормотать» and «бормочет», «просить» and «прошу», «любить» and «люблю»
                v.endsWith("зать") || v.endsWith("зить") || v.endsWith("дить") || v.endsWith("деть") -> out += b(4, "ж")
                v.endsWith("сать") || v.endsWith("сить") || v.endsWith("хать") && !v.endsWith("ехать") -> out += b(4, "ш")
                v.endsWith("стить") || v.endsWith("скать") -> out += b(5, "щ")
                v.endsWith("кать") || v.endsWith("тать") || v.endsWith("тить") || v.endsWith("теть") -> out += b(4, "ч")
                v.length > 5 && LIP.containsMatchIn(v) -> out += b(3, "л")
            }
            // the present is not seen in the infinitive: «держать» and «держит», «стоять» and «стоит», «поднять» and «поднимет», «открыть» and «откроет»
            if (v.endsWith("ть")) { now += b(3); for (x in PAST) out += "=" + b(2, x); if (TAKEN.any { v.endsWith(it) }) for (x in listOf("т", "та", "то", "ты", "тый", "тая", "тые", "того")) out += "=" + b(2, x); if (s == b(1)) out -= s }
            for ((end, put) in TURNS) if (v.endsWith(end)) for (p in put) now += b(end.length, p)
            if (v.endsWith("стать")) now += b(2, "н"); if (v.endsWith("ыть")) now += b(3, "о"); if (v.endsWith("оить")) out += listOf(b(3, "й"), b(3, "йт"))
            out += (out.filter { it[0] != '=' } + now).map { "~$it" }.filter { it.length > 2 } }
        return out.filter { it.length > 1 }
    }
    private val PAST = listOf("л", "ла", "ло", "ли", "лся", "лась", "лось", "лись", "в", "вшись", "вший"); private val TAKEN = listOf("нять", "взять", "чать", "жать", "ыть", "нуть", "бить", "пить", "лить", "шить", "деть", "греть")
    private val PRESENT = Regex("(ет|ют|ут|ит|ят|ат|ешь|ишь|ете|ите|ем|им)$"); private val LIP = Regex("[бпвмф]ить$")
    private val FLEET = Regex("^(.*[^аеиоуыэюя])([ое])([^аеиоуыэюя])$"); private const val VOWELS = "аеиоуыэюя"
    private val TURNS = listOf("нять" to listOf("ним", "йм", "м"), "взять" to listOf("возьм"), "брать" to listOf("бер"), "звать" to listOf("зов"), "рвать" to listOf("рв"), "слать" to listOf("шл"), "жать" to listOf("жм", "г"), "начать" to listOf("начн"),
        "ехать" to listOf("ед"), "быть" to listOf("буд"), "жить" to listOf("жив"), "пить" to listOf("пь"), "бить" to listOf("бь"), "лить" to listOf("ль"), "шить" to listOf("шь"), "гнать" to listOf("гон"), "овать" to listOf("у"), "евать" to listOf("у", "ю"), "давать" to listOf("да"), "дать" to listOf("дас", "дад"), "петь" to listOf("по"))
    /** Too short or too odd for the rules: their forms are looked for whole. */
    private val ODD = HashMap<String, List<String>>().apply { for (l in """
        рот рта рту ртом рте рты ртов|лоб лба лбу лбом|ров рва рву рвом|день дня дню днем дни дней дням днями днях|сон сна сну сном сне сны снов|лев льва льву львом львы львов|пес пса псу псом псы псов|лед льда льду льдом|дно дна дну дном дне
        человек люди людей людям людьми людях|люди человек человека человеку человеком|ребенок дети детей детям детьми детях|друг друзья друзей друзьям друзьями друзьях|ухо уши ушей ушам ушами ушах|год лет|мать матери матерью матерей|дочь дочери дочерью дочерей
        больной болен больна больны|хороший лучше лучший лучшая лучшее лучшие|плохой хуже худший|большой больше велик велика велики великий|маленький мал мала малы меньше|злой зол зла злы|оба обе обеих обоих обеим обоим|весь вся всю все всего всей всем всеми всех
        спать спал спала спали спит спят спишь спящий спящая|пить пил пила пили|петь пел пела пели|бить бил била били|лить лил лила лили|жить жил жила жили|мыть мыл мыла мыли|шить шил шила шили|рвать рвал рвала рвали|гнать гнал гнала гнали|брать брал брала брали|взять взял взяла взяли
        дать дал дала дали дам|знать знал знала знали знаю|ждать ждал ждала ждали жду ждет ждут|звать звал звала звали|лгать лгал лгала лгали лжет лгут|врать врал врала врали врет врут|есть ел ела ели ест едят|идти шел шла шло шли иду идет идут идем|ехать ехал ехала ехали еду едет едут|бояться боюсь бойся бойтесь боялся боялась|мочь может могут могу мог могла могли
    """.trim().split('|', '\n')) { val w = l.trim().split(' '); put(w[0], w.drop(1).map { "=$it" }) } }

    private fun cut(word: String, noun: Boolean): String {
        val w = word.lowercase().replace('ё', 'е'); val v = w.indexOfFirst { it in "аеиоуыэюя" }; if (v < 0) return w
        // «злой», «злым», «злая»: too short for the rules below
        if (w.length <= 5) ADJ.find(w)?.let { if (it.range.first >= 2 && it.range.first <= v) return w.substring(0, it.range.first) }
        val head = w.substring(0, v + 1); var r = w.substring(v + 1)
        fun drop(x: Regex): Boolean { val m = x.find(r) ?: return false; r = r.substring(0, m.range.first); return true }
        if (noun) drop(NOUN) else if (!drop(GERUND)) { drop(SELF); if (drop(ADJ)) drop(PART) else if (!drop(VERB)) drop(NOUN) }
        if (r.endsWith("и")) r = r.dropLast(1)
        if (Regex("[^аеиоуыэюя][аеиоуыэюя]+[^аеиоуыэюя]+[аеиоуыэюя].*ость?$").containsMatchIn(head + r)) r = r.replace(Regex("ость?$"), "")
        r = r.replace(Regex("(ейше|ейш)$"), "").removeSuffix("ь"); if (r.endsWith("нн")) r = r.dropLast(1)
        return head + r
    }
}
