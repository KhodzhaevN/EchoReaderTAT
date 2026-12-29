package com.brahmadeo.supertonic.tts.read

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
    fun rank(word: String): Int {
        val w = word.lowercase().replace('’', '\'').trim('\'')
        if (w.endsWith("'s")) at[w.dropLast(2)]?.let { return it }
        at[w]?.let { return it }
        for (e in ENDS) if (w.endsWith(e)) at[w.dropLast(e.length)]?.let { return it }
        return if (w in SHORT) 50 else UNKNOWN
    }
    /** The word's dictionary form, if the list has it. */
    fun baseOf(word: String): String = rank(word).let { if (it <= base.size) base[it - 1] else word.lowercase() }

    /** A text looked through: how many words of each hundred of the list are in it. Names do not count. */
    fun mix(text: String): Mix {
        val n = IntArray(BINS + 1); var total = 0
        // a word met with a capital letter inside a sentence is a name wherever it stands with one
        val names = HashSet<String>()
        for (m in WORD.findAll(text)) if (m.value[0].isUpperCase() && m.value !in names && rank(m.value) > 700 && inside(text, m.range.first)) names += m.value
        for (m in WORD.findAll(text)) {
            if (m.value in names) continue
            val r = rank(m.value)
            total++; n[if (r == UNKNOWN) BINS else ((r - 1) / STEP).coerceAtMost(BINS - 1)]++
        }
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
enum class Fit(val label: String) { EASY("легко"), RIGHT("в самый раз"), HARD("с усилием"), EARLY("пока рано");
    companion object { fun of(share: Float) = when { share >= 0.985f -> EASY; share >= 0.945f -> RIGHT; share >= 0.90f -> HARD; else -> EARLY } } }

/** The reader's stock of words: an estimate that reading itself makes better. */
object Stock {
    private val LEVELS = listOf("A1" to 1100, "A2" to 2000, "B1" to 3500, "B2" to 5500, "C1" to 9000)
    fun level(known: Int): String = LEVELS.firstOrNull { known < it.second }?.first ?: "C1"
    /** What a reader of this level knows, about: for one who does not want the test. */
    fun of(level: String): Int = when (level) { "A1" -> 1000; "A2" -> 1800; "B1" -> 2800; "B2" -> 4500; else -> 7000 }

    /**
     * After an episode: a word looked up that should have been known lowers the estimate, words above it that
     * went by without a look raise it. Little by little: a day's reading moves it by ten or twenty words.
     */
    fun after(known: Int, met: Collection<Int>, looked: Collection<Int>): Int {
        val top = (known * 1.8f).toInt()
        val up = met.count { it in known + 1..top && it !in looked }
        val down = looked.count { it <= known } * 4
        return (known + up.coerceAtMost(10) - down.coerceAtMost(16)).coerceIn(300, 12000)
    }

    /** The test: bands of the list with the share of right answers in each → how many words are known. */
    fun fromTest(answers: List<Triple<Int, Int, Int>>): Int {          // (band, right, asked)
        var sum = 0f; var from = 0
        for ((i, to) in BANDS.withIndex()) {
            val a = answers.firstOrNull { it.first == i }
            // one of four can be hit by chance
            val share = if (a == null || a.third == 0) 0f else ((a.second - (a.third - a.second) / 3f) / a.third).coerceIn(0f, 1f)
            sum += (to - from) * (if (i == 0) maxOf(share, 0.6f) else share); from = to
        }
        return sum.toInt().coerceIn(300, 9500)
    }
    val BANDS = listOf(700, 1300, 2100, 3100, 4500, 6500, 9500)
}
