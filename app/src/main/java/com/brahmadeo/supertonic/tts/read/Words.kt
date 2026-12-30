package com.brahmadeo.supertonic.tts.read

/**
 * One match after another, by one and the same matcher. Kotlin's own findAll makes a new one for every match, and Android copies the
 * whole text into each: a book of a hundred thousand words was counted for minutes. For anything longer than a page.
 */
internal inline fun Regex.each(text: CharSequence, f: (java.util.regex.Matcher) -> Unit) { val m = toPattern().matcher(text); while (m.find()) f(m) }

/**
 * EchoReaderTAT, «Читать»: how hard a text is for this reader. English words stand in the list by how often
 * they are met (assets/read/ranks.txt: a word and its forms a line); a reader who knows about N words knows,
 * most likely, the first N of them. A book fits when nearly all its words are among them.
 */
class Words(lines: Sequence<String>) {
    private val at = HashMap<String, Int>(40000)
    private val base = ArrayList<String>(14000)
    init { for (l in lines) if (l.isNotEmpty()) { val f = l.split(' '); base.add(f[0]); for (w in f) if (w !in at) at[w] = base.size } }

    /** The word's place in the list, 1…; [UNKNOWN] — not there. */
    fun rank(word: String): Int { val w = plain(word); return place(w) ?: if (w in SHORT) 50 else UNKNOWN }
    /** The word's dictionary form, if the list has it. */
    fun baseOf(word: String): String { val w = plain(word); return place(w)?.let { base[it - 1] } ?: w }

    private fun plain(word: String) = word.lowercase().replace('’', '\'').trim('\'')
    private fun place(w: String): Int? {
        if (w in SHORT) return null
        if (w.endsWith("'s")) at[w.dropLast(2)]?.let { return it }
        at[w]?.let { return it }
        for (e in ENDS) if (w.endsWith(e)) at[w.dropLast(e.length)]?.let { return it }
        return null
    }
    /** The words of a paragraph worth colouring: those the story explains, and of the others the rarest, about one in twelve — a page all in colour helps nobody. */
    fun hard(t: String, known: Int, hints: Set<String>): List<IntRange> {
        val all = WORD.findAll(t).toList(); val (told, rest) = all.filter { rank(it.value) > known }.partition { it.value.lowercase() in hints }
        val rare = rest.filter { it.value[0].isLowerCase() && rank(it.value) < 15000 }.sortedByDescending { rank(it.value) }.take(((all.size + 11) / 12 - told.size).coerceAtLeast(0))
        return (told + rare).map { it.range }.sortedBy { it.first }
    }
    /** The word at a place in the list. */
    fun at(rank: Int): String? = base.getOrNull(rank - 1)

    /** A text looked through: how many words of each hundred of the list are in it. Names do not count. */
    fun mix(text: String): Mix {
        val n = IntArray(BINS + 1); var total = 0
        // a word met with a capital letter inside a sentence is a name wherever it stands with one
        val names = HashSet<String>()
        WORD.each(text) { m -> if (text[m.start()].isUpperCase()) { val w = m.group(); if (w !in names && rank(w) > 700 && inside(text, m.start())) names += w } }
        // (a book has some thousands of different words: each is looked for in the list once)
        val seen = HashMap<String, Int>()
        WORD.each(text) { m -> val w = m.group(); if (w !in names) { total++; n[seen.getOrPut(w) { val r = rank(w); if (r == UNKNOWN) BINS else ((r - 1) / STEP).coerceAtMost(BINS - 1) }]++ } }
        return Mix(n, total)
    }
    /** Not the first word of a sentence: a capital letter here means a name. */
    private fun inside(t: String, at: Int): Boolean {
        var i = at - 1
        while (i >= 0 && (t[i] == ' ' || t[i] in "\"“”‘'(—–-")) i--
        return i >= 0 && t[i] !in ".!?…:\n\r"
    }

    class Mix(val bins: IntArray, val total: Int) {
        /** Share of the words that a reader with [known] words knows. */
        fun share(known: Int): Float {
            if (total == 0) return 0f
            var s = 0f; val whole = (known / STEP).coerceAtMost(BINS)
            for (i in 0 until whole) s += bins[i]
            if (whole < BINS) s += bins[whole] * (known % STEP) / STEP.toFloat()
            return s / total
        }
        /** How many words one must know to read it with ease ([share] known). */
        fun need(share: Float = 0.96f): Int { var k = 300; while (k < BINS * STEP && share(k) < share) k += STEP; return k }
        fun encode() = "$total;" + bins.joinToString(",")
        companion object {
            fun decode(s: String?): Mix? = try { s?.takeIf { it.isNotEmpty() }?.let { val b = it.substringAfter(';').split(',').map(String::toInt).toIntArray(); if (b.size == BINS + 1) Mix(b, it.substringBefore(';').toInt()) else null } } catch (_: Exception) { null }
        }
    }

    companion object {
        const val UNKNOWN = 1_000_000; private const val STEP = 100; private const val BINS = 140
        val WORD = Regex("[A-Za-z]+(?:['’][A-Za-z]+)*")
        private val ENDS = listOf("'ll", "'re", "'ve", "'d", "n't", "'m")
        private val SHORT = setOf("can't", "won't", "shan't", "ain't", "ma'am", "mr", "mrs", "dr", "st", "etc")
    }
}

/** How a text suits the reader. */
enum class Fit(val label: String) { EASY("легко"), RIGHT("в самый раз"), HARD("с усилием"), EARLY("пока трудно");
    companion object { fun of(share: Float) = when { share >= 0.985f -> EASY; share >= 0.945f -> RIGHT; share >= 0.90f -> HARD; else -> EARLY } } }

/**
 * What is thought of the reader's stock of words: how likely each size of it is. A word known or not known, met in the
 * test or in a book, makes some sizes likelier than others; so every answer counts, and it is seen how sure the estimate is.
 */
class Belief private constructor(private val p: DoubleArray) {
    /** The middle of it: about so many words. */
    val known: Int by lazy { Math.exp(mean).toInt() }
    private val mean: Double by lazy { var s = 0.0; for (i in p.indices) s += p[i] * ln(i); s }
    /** How unsure it is: 0.2 — give or take a fifth. */
    val sd: Double by lazy { var s = 0.0; for (i in p.indices) s += p[i] * (ln(i) - mean) * (ln(i) - mean); Math.sqrt(s) }
    /** Four times of five the stock is between these. */
    val range: Pair<Int, Int> get() = Math.exp(mean - 1.28 * sd).toInt() to Math.exp(mean + 1.28 * sd).toInt()

    /** Something was seen that a reader with a stock k shows with the probability [chance] (k). [weight] below 1 — half believed. */
    fun see(weight: Double = 1.0, chance: (Double) -> Double): Belief {
        val q = DoubleArray(p.size) { p[it] * Math.pow(chance(Math.exp(ln(it))).coerceAtLeast(1e-300), weight) }
        val s = q.sum(); if (s <= 0.0) return this
        for (i in q.indices) q[i] /= s
        return Belief(q)
    }

    companion object {
        private const val N = 76; private const val STEP = 0.05
        private fun ln(i: Int) = 5.7 + i * STEP                                   // 300 … 12 700
        fun of(known: Int, sd: Double): Belief {
            val m = Math.log(known.coerceIn(300, 12500).toDouble()); val q = DoubleArray(N) { val d = (ln(it) - m) / sd.coerceAtLeast(0.02); Math.exp(-d * d / 2) }
            val s = q.sum(); for (i in q.indices) q[i] /= s
            return Belief(q)
        }
        /** The chance that one with [stock] words knows the word at [rank] of the list: the first ones surely, the later ones less and less. */
        fun knows(rank: Int, stock: Double): Double = 1.0 / (1.0 + Math.pow(rank * 1.32 / stock, 2.5))
    }
}

/** The reader's stock of words: an estimate that reading itself makes better. */
object Stock {
    private val LEVELS = listOf("A1" to 1100, "A2" to 2000, "B1" to 3500, "B2" to 5500, "C1" to 9000)
    fun level(known: Int): String = LEVELS.firstOrNull { known < it.second }?.first ?: "C1"
    /** «A2» or, close to the edge, «между A2 и B1». */
    fun levelLine(b: Belief): String { val (a, z) = b.range; val m = level(b.known); val lo = level(maxOf(a, (b.known * 0.88).toInt())); val hi = level(minOf(z, (b.known * 1.13).toInt()))
        return if (lo != m) "между $lo и $m" else if (hi != m) "между $m и $hi" else m }
    /** What a reader of this level knows, about: for one who does not want the test. */
    fun of(level: String): Int = when (level) { "A1" -> 900; "A2" -> 1600; "B1" -> 2700; "B2" -> 4400; else -> 7000 }
    /** How unsure the first guess is; and never surer than this: people do learn. */
    const val GUESS = 0.45; const val SURE = 0.06

    /** What is remembered of the reader: the stock and how unsure it is. */
    class Reader(val known: Int, val sd: Double = GUESS)

    /**
     * After an episode: the words met (their places in the list) and those of them looked up. It is not how many were
     * looked up that tells the stock — some touch every word, some nearly none — but which: rare ones, when the common ones
     * are known, or the common ones too. An episode without a look says nothing, and nothing is changed.
     */
    fun after(r: Reader, met: Collection<Int>, looked: Collection<Int>): Reader {
        val up = looked.toHashSet(); up.retainAll(met.toHashSet()); val was = Belief.of(r.known, Math.hypot(r.sd, 0.02))
        if (up.isEmpty()) return Reader(r.known, was.sd.coerceIn(SURE, GUESS))
        fun strange(x: Int, k: Double) = 1.01 - Belief.knows(x, k)
        val b = was.see(0.7) { k -> val all = met.sumOf { strange(it, k) }; Math.exp(up.sumOf { Math.log(strange(it, k) / all) } + up.size * 3.0) }
        // one episode is one evening's mood: it does not turn everything over
        return Reader(b.known.coerceIn((r.known * 0.8).toInt(), (r.known * 1.25).toInt()).coerceIn(300, 12000), b.sd.coerceIn(SURE, GUESS))
    }
}
