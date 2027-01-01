package com.brahmadeo.supertonic.tts.bi

import com.brahmadeo.supertonic.tts.read.Phrasal
import com.brahmadeo.supertonic.tts.read.WordBook
import com.brahmadeo.supertonic.tts.read.Words

/**
 * EchoReaderTAT: a word with its translation written over it. [range] — its place in the paragraph (or that of the phrase it is a
 * part of), [base] — what is remembered of it, [tr] — what may be written, the best first, [sense] — which of the meanings it is,
 * [told] — the translated sentence says so (or there is one meaning only), [closed] — covered: the reader is asked to remember.
 */
class Hint(val range: IntRange, val base: String, val tr: List<String>, val entry: WordBook.Entry, val sense: Int, val told: Boolean, val closed: Boolean)

/** Which words of a paragraph get a hint and what it says. No Android here: the rules are tried by the tests. */
object Hinting {
    const val OFF = 0; const val FEW = 1; const val USUAL = 2; const val MANY = 3
    /** One word of so many at most. */
    private fun per(level: Int) = when (level) { FEW -> 18; MANY -> 6; else -> 10 }
    /** From which place in the list of words on. */
    internal fun from(level: Int, known: Int) = when (level) { FEW -> known * 8 / 5; MANY -> known * 3 / 5; else -> known }

    /** A word worth a hint: [hit] with its meanings, the sentence it is in, how rare it is. */
    class Find(val hit: WordBook.Hit, val base: String, val k: Int, val part: Char?, val rank: Int, val phrase: Boolean, /** The meaning told by the words around it. */ val cue: Int = -1)

    /**
     * The words of [t] a reader who knows [known] words most likely does not know, the rarest of them if there are many.
     * [gone] — not to be hinted any more, by the dictionary form; [ph] — the phrases: of «gave up» each word is known, together they are not.
     */
    fun pick(words: Words, book: WordBook, t: String, known: Int, level: Int, ph: Phrasal? = null, gone: (String) -> Boolean = { false }): List<Find> {
        if (level == OFF) return emptyList()
        val all = Words.WORD.findAll(t).toList(); val from = from(level, known); val out = ArrayList<Find>(); val taken = HashSet<Int>()
        if (ph != null && known < 6500) for (f in ph.find(t)) { if (f.item.plain) continue; for (r in f.parts) for (m in all) if (m.range.first in r) taken += m.range.first
            if (level != FEW && !gone(f.item.name)) out += Find(WordBook.Hit(f.range, t.substring(f.range), f.item.entry), f.item.name, all.indexOfFirst { it.range.first == f.range.first }, 'v', from + from / 4, true, f.sense) }
        for ((k, m) in all.withIndex()) {
            val w = m.value; if (w.length < 3 || !w[0].isLowerCase() && !opens(t, m.range.first)) continue
            val base = words.baseOf(w); val r = words.rank(w)
            if (r <= from || gone(base) || m.range.first in taken) continue
            // at the beginning of a sentence a word that is in no list is a name
            if (!w[0].isLowerCase() && r == Words.UNKNOWN) continue
            val e = book.of(words, w) ?: continue; val own = if (r == Words.UNKNOWN) e.word else base
            if (e.senses.isEmpty() || akin(w, e) || own != base && gone(own)) continue
            out += Find(WordBook.Hit(m.range, w, e), own, k, book.part(words, all, k), if (r == Words.UNKNOWN) 16000 else r, false)
        }
        // the same word twice in a paragraph: once is enough
        val seen = HashSet<String>(); val once = out.filter { seen.add(it.base) }
        // (the phrases do not take the place of words: some of them will stay silent, and there are few of them in a book)
        val most = all.size / per(level) + 1; return (once.filter { !it.phrase }.sortedByDescending { it.rank }.take(most) + once.filter { it.phrase }.take(most)).sortedBy { it.hit.range.first }
    }

    /** What is written over the word: by the translated sentence [ru] ([where] in it the word stands, 0…1); with none, by the word's place among the others. */
    fun hint(book: WordBook, f: Find, ru: String?, closed: Boolean, where: Float = -1f): Hint? {
        val e = f.hit.entry ?: return null; val at = if (ru == null) null else book.heard(e, ru, where)
        // (a phrase has its own meanings; which of several is meant only the sentence tells)
        if (f.phrase && at == null && f.cue < 0) return null
        val s = at?.first ?: if (f.cue >= 0) f.cue else e.senses.indexOfFirst { it.pos == f.part }.coerceAtLeast(0); val tr = e.senses[s].tr.filter { !crude(it) }; if (tr.isEmpty()) return null
        val own = if (at == null) null else e.senses[s].tr[at.second].takeIf { it in tr }; val best = if (own == null) tr else listOf(own) + tr.filter { it != own }
        return Hint(f.hit.range, f.base, best, e, s, at != null || f.cue >= 0 || e.senses.size == 1 && suits(f, e.senses[0].pos), closed)
    }
    /** The only meaning the dictionary has is of another part of speech: «she eclipses them all» is not «затмение». */
    private fun suits(f: Find, pos: Char): Boolean { val w = f.hit.said.lowercase(); return when (f.part) { 'v' -> pos == 'v' || w.endsWith("ed") || w.endsWith("ing"); 'n', 'a' -> pos != 'v' || w.endsWith("ed") || w.endsWith("ing"); else -> true } }

    /** By what a word is remembered: its dictionary form, by the list of words or, if it is too rare for the list, by the dictionary. */
    fun baseOf(words: Words, book: WordBook, w: String): String = if (words.rank(w) != Words.UNKNOWN) words.baseOf(w) else book.of(words, w)?.word ?: w.lowercase()

    /**
     * The hints of a story's paragraph: its [hard] words are explained by the story ([gloss]), and of the others those that have one
     * meaning in the dictionary. No net and no guessing.
     */
    fun story(words: Words, book: WordBook, t: String, hard: List<IntRange>, gloss: Map<String, String>, ph: Phrasal? = null, count: (String) -> Int): List<Hint> {
        val seen = HashSet<String>()
        val phrases = gloss.keys.filter { ' ' in it }.mapNotNull { k -> Regex("\\b" + Regex.escape(k) + "\\b", RegexOption.IGNORE_CASE).find(t)?.let { it.range to k } }
        val all = phrases + hard.filter { r -> phrases.none { it.first.first <= r.last && it.first.last >= r.first } }.map { it to t.substring(it).lowercase().replace('’', '\'') }
        // the phrasal verbs of one meaning that the story does not explain itself
        val more = ph?.find(t).orEmpty().filter { f -> !f.item.plain && f.item.senses.size == 1 && all.none { (r, _) -> f.parts.any { it.first <= r.last && r.first <= it.last } } }.mapNotNull { f -> val stage = Hints.stage(count(f.item.name)); if (stage == 2 || !seen.add(f.item.name)) null else Hint(f.range, f.item.name, f.item.senses[0], f.item.entry, 0, true, stage == 1) }
        return (more + all.sortedBy { it.first.first }.mapNotNull { (r, w) -> val base = if (' ' in w) w else baseOf(words, book, w); val stage = Hints.stage(count(base)); if (stage == 2 || !seen.add(base)) return@mapNotNull null
            val e = book.of(words, w); val told = gloss[w]?.split(", ")
            if (told != null) Hint(r, base, told, e ?: WordBook.Entry(w, "", emptyList()), -1, true, stage == 1)
            else if (e != null && e.senses.size == 1 && !akin(w, e)) e.senses[0].tr.filter { !crude(it) }.takeIf { it.isNotEmpty() }?.let { Hint(r, base, it, e, 0, true, stage == 1) } else null }).sortedBy { it.range.first }
    }

    /** The word shown to the translator in quotes: they are kept, and what stands in them is the word's translation in this very sentence. */
    fun quote(s: String, a: Int, z: Int): String = s.replace('“', ' ').replace('”', ' ').replace('"', ' ').replace('«', ' ').replace('»', ' ').let { it.substring(0, a) + "\"" + it.substring(a, z + 1) + "\"" + it.substring(z + 1) }.trim()
    /** What stands in the quotes of the answer; null — nothing of use. */
    fun unquote(t: String): String? = QUOTED.find(t)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.trim()?.trim('.', ',', '!', '?', ';', ':')?.lowercase()?.takeIf { it.length in 2..26 && it.count { c -> c == ' ' } < 3 && it.all { c -> c in 'а'..'я' || c == 'ё' || c == ' ' || c == '-' } }
    private val QUOTED = Regex("«([^»]+)»|“([^”]+)”|„([^“]+)“|\"([^\"]+)\"")
    /**
     * A hint of what stood in the quotes, as it was said there. Quotes confuse a weak translator («they paced» comes back as «уступали»),
     * so it is believed only when the plain translation of the sentence, [ru], has the same word: of a hundred such hints some
     * ninety-five are right, without this it is sixty.
     */
    fun said(f: Find, q: String, ru: String?, closed: Boolean): Hint? { val e = f.hit.entry ?: return null; if (ru == null || crude(q) || !agrees(ru, q)) return null
        return Hint(f.hit.range, f.base, listOf(q), e, -1, true, closed) }
    private val CYR = Regex("[а-яё]+")
    private fun stems(s: String) = CYR.findAll(s.lowercase()).map { com.brahmadeo.supertonic.tts.read.Stem.of(it.value) }.filter { it.length > 1 }.toSet()
    internal fun agrees(ru: String, q: String) = stems(q).let { it.isNotEmpty() && stems(ru).containsAll(it) }

    /** Words that do not show themselves unasked. */
    internal fun crude(s: String) = CRUDE.containsMatchIn(s)
    private val CRUDE = Regex("(?<![а-яё])(жид(?!к)|негр|ниггер|хуй|хер(?![а-яё])|пизд|еба|ебл|бляд|шлюх|сук[аи]?(?![а-яё])|дерьм|гомн|говн|жоп|срак|срат|ссат|трах(?!е)|педик|пидор|гомик|гомосек|лесби|сись|титьк|минет|сперм|мастурб|онан|отсос|узкоглаз|косорыл|черномаз|чурка|кацап|москал|задниц|ублюд|муда|мудо|вагин|клитор|пенис|влагалищ|потаскух|проститут|курва|шалав|писюн|письк|итальяшк|япошк)")

    private fun opens(t: String, at: Int): Boolean { var i = at - 1; while (i >= 0 && (t[i] == ' ' || t[i] in "\"“”‘'(—–-")) i--; return i < 0 || t[i] in ".!?…:\n" && !titled(t, i) }
    /** «Mr. Turner»: the point at [i] does not end a sentence, and after it stands a name. */
    internal fun titled(t: String, i: Int): Boolean { if (t[i] != '.') return false; var a = i; while (a > 0 && t[a - 1].isLetter()) a--; return t.substring(a, i).lowercase() in TITLES || i - a == 1 && t[a].isUpperCase() && t[a] != 'I' }
    private val TITLES = setOf("mr", "mrs", "ms", "dr", "st", "prof", "capt", "col", "gen", "lieut", "lt", "sgt", "rev", "hon", "messrs", "mme", "mlle", "jr", "sr")
    /** «statue» and «статуя», «sapphire» and «сапфир»: the word explains itself. */
    internal fun akin(word: String, e: WordBook.Entry): Boolean { val w = plain(word.lowercase()); if (w.length < 5) return false
        return e.senses.size == 1 && e.senses[0].tr.any { t -> val r = plain(latin(t)); r.length > 3 && r.take(5) == w.take(5) } }
    private fun plain(s: String): String { val o = StringBuilder(); var i = 0
        while (i < s.length) { val c = s[i]; val n = s.getOrNull(i + 1)
            when { c == 'p' && n == 'h' -> { o.append('f'); i++ }; c == 't' && n == 'h' -> { o.append('t'); i++ }; c == 'c' && n == 'h' -> { o.append('h'); i++ }; c == 'c' || c == 'q' -> o.append('k'); c == 'y' -> o.append('i'); c == 'z' -> o.append('s'); c == 'w' -> o.append('v'); else -> o.append(c) }
            if (o.length > 1 && o[o.length - 1] == o[o.length - 2]) o.setLength(o.length - 1); i++ }
        return o.toString() }
    private fun latin(s: String): String = buildString { for (c in s.lowercase()) append(when (c) { 'а' -> "a"; 'б' -> "b"; 'в' -> "v"; 'г' -> "g"; 'д' -> "d"; 'е', 'ё', 'э' -> "e"; 'ж' -> "j"; 'з' -> "s"; 'и', 'й', 'ы' -> "i"; 'к' -> "k"; 'л' -> "l"; 'м' -> "m"; 'н' -> "n"; 'о' -> "o"; 'п' -> "p"; 'р' -> "r"; 'с' -> "s"; 'т' -> "t"; 'у' -> "u"; 'ф' -> "f"; 'х' -> "h"; 'ц' -> "k"; 'ч' -> "h"; 'ш', 'щ' -> "sh"; 'ю' -> "u"; 'я' -> "a"; else -> "" }) }
}
