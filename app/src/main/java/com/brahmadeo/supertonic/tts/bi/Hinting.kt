package com.brahmadeo.supertonic.tts.bi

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
    class Find(val hit: WordBook.Hit, val base: String, val k: Int, val part: Char?, val rank: Int, val phrase: Boolean)

    /**
     * The words of [t] a reader who knows [known] words most likely does not know, the rarest of them if there are many.
     * [gone] — not to be hinted any more, by the dictionary form.
     */
    fun pick(words: Words, book: WordBook, t: String, known: Int, level: Int, gone: (String) -> Boolean = { false }): List<Find> {
        if (level == OFF) return emptyList()
        val all = Words.WORD.findAll(t).toList(); val from = from(level, known); val out = ArrayList<Find>(); val taken = HashSet<Int>()
        for ((k, m) in all.withIndex()) {
            val w = m.value; if (w.length < 3 || !w[0].isLowerCase() && !opens(t, m.range.first)) continue
            val base = words.baseOf(w); val r = words.rank(w)
            // a verb and its particle («gave up»): each word is known, together they are not
            if (r <= from && known < 6500 && level != FEW && base !in LITERAL && goes(all, k)) { val h = book.hits(words, t, all, k).firstOrNull()?.takeIf { it.entry != null && ' ' in it.entry.word && it.entry.senses.any { s -> s.pos == 'v' } }
                if (h != null && !gone(h.entry!!.word)) { out += Find(h, h.entry.word, k, 'v', from + from / 4, true); taken += h.range.first; continue } }
            if (r <= from || gone(base) || m.range.first in taken) continue
            // at the beginning of a sentence a word that is in no list is a name
            if (!w[0].isLowerCase() && r == Words.UNKNOWN) continue
            val e = book.of(words, w) ?: continue; val own = if (r == Words.UNKNOWN) e.word else base
            if (e.senses.isEmpty() || akin(w, e) || own != base && gone(own)) continue
            out += Find(WordBook.Hit(m.range, w, e), own, k, book.part(words, all, k), if (r == Words.UNKNOWN) 16000 else r, false)
        }
        // the same word twice in a paragraph: once is enough
        val seen = HashSet<String>(); val once = out.filter { seen.add(it.base) }
        return once.sortedByDescending { it.rank }.take(all.size / per(level) + 1).sortedBy { it.hit.range.first }
    }

    /** What is written over the word: by the translated sentence [ru] ([where] in it the word stands, 0…1); with none, by the word's place among the others. */
    fun hint(book: WordBook, f: Find, ru: String?, closed: Boolean, where: Float = -1f): Hint? {
        val e = f.hit.entry ?: return null; val at = if (ru == null) null else book.heard(e, ru, where)
        // a phrase is hinted only when it is meant: «turned out» may be two plain words
        if (f.phrase && at == null) return null
        val s = at?.first ?: e.senses.indexOfFirst { it.pos == f.part }.coerceAtLeast(0); val tr = e.senses[s].tr.filter { !crude(it) }; if (tr.isEmpty()) return null
        val own = if (at == null) null else e.senses[s].tr[at.second].takeIf { it in tr }; val best = if (own == null) tr else listOf(own) + tr.filter { it != own }
        return Hint(f.hit.range, f.base, best, e, s, at != null || e.senses.size == 1, closed)
    }

    /** By what a word is remembered: its dictionary form, by the list of words or, if it is too rare for the list, by the dictionary. */
    fun baseOf(words: Words, book: WordBook, w: String): String = if (words.rank(w) != Words.UNKNOWN) words.baseOf(w) else book.of(words, w)?.word ?: w.lowercase()

    /**
     * The hints of a story's paragraph: its [hard] words are explained by the story ([gloss]), and of the others those that have one
     * meaning in the dictionary. No net and no guessing.
     */
    fun story(words: Words, book: WordBook, t: String, hard: List<IntRange>, gloss: Map<String, String>, count: (String) -> Int): List<Hint> {
        val seen = HashSet<String>()
        val phrases = gloss.keys.filter { ' ' in it }.mapNotNull { k -> Regex("\\b" + Regex.escape(k) + "\\b", RegexOption.IGNORE_CASE).find(t)?.let { it.range to k } }
        val all = phrases + hard.filter { r -> phrases.none { it.first.first <= r.last && it.first.last >= r.first } }.map { it to t.substring(it).lowercase().replace('’', '\'') }
        return all.sortedBy { it.first.first }.mapNotNull { (r, w) -> val base = if (' ' in w) w else baseOf(words, book, w); val stage = Hints.stage(count(base)); if (stage == 2 || !seen.add(base)) return@mapNotNull null
            val e = book.of(words, w); val told = gloss[w]?.split(", ")
            if (told != null) Hint(r, base, told, e ?: WordBook.Entry(w, "", emptyList()), -1, true, stage == 1)
            else if (e != null && e.senses.size == 1 && !akin(w, e)) e.senses[0].tr.filter { !crude(it) }.takeIf { it.isNotEmpty() }?.let { Hint(r, base, it, e, 0, true, stage == 1) } else null }
    }

    /** The word shown to the translator in quotes: they are kept, and what stands in them is the word's translation in this very sentence. */
    fun quote(s: String, a: Int, z: Int): String = s.replace('“', ' ').replace('”', ' ').replace('"', ' ').replace('«', ' ').replace('»', ' ').let { it.substring(0, a) + "\"" + it.substring(a, z + 1) + "\"" + it.substring(z + 1) }.trim()
    /** What stands in the quotes of the answer; null — nothing of use. */
    fun unquote(t: String): String? = QUOTED.find(t)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.trim()?.trim('.', ',', '!', '?', ';', ':')?.lowercase()?.takeIf { it.length in 2..26 && it.count { c -> c == ' ' } < 3 && it.all { c -> c in 'а'..'я' || c == 'ё' || c == ' ' || c == '-' } }
    private val QUOTED = Regex("«([^»]+)»|“([^”]+)”|„([^“]+)“|\"([^\"]+)\"")
    /** A hint of what stood in the quotes: the dictionary's own word, if it is one of the meanings, otherwise as it was said. */
    fun said(book: WordBook, f: Find, q: String, closed: Boolean): Hint? { val e = f.hit.entry ?: return null; val at = book.heard(e, q)
        return if (at != null) hint(book, f, q, closed) else if (crude(q)) null else Hint(f.hit.range, f.base, listOf(q), e, -1, true, closed) }

    /** Words that do not show themselves unasked. */
    internal fun crude(s: String) = CRUDE.containsMatchIn(s)
    private val CRUDE = Regex("(?<![а-яё])(жид(?!к)|негр|ниггер|хуй|хер(?![а-яё])|пизд|еба|ебл|бляд|шлюх|сук[аи]?(?![а-яё])|дерьм|гомн|говн|жоп|срак|срат|ссат|трах(?!е)|педик|пидор|гомик|гомосек|лесби|сись|титьк|минет|сперм|мастурб|онан|отсос|узкоглаз|косорыл|черномаз|чурка|кацап|москал|задниц|ублюд|муда|мудо|вагин|клитор|пенис|влагалищ|потаскух|проститут|курва|шалав|писюн|письк|итальяшк|япошк)")

    private fun opens(t: String, at: Int): Boolean { var i = at - 1; while (i >= 0 && (t[i] == ' ' || t[i] in "\"“”‘'(—–-")) i--; return i < 0 || t[i] in ".!?…:\n" }
    private val PARTICLES = setOf("up", "down", "off", "on", "out", "away", "over", "back", "through", "apart", "aside", "along", "about")
    private fun goes(t: List<MatchResult>, k: Int) = (k + 1..minOf(t.size - 1, k + 3)).any { t[it].value.lowercase() in PARTICLES }
    /** «went out», «came back» say what they say. */
    private val LITERAL = setOf("go", "come", "walk", "run", "sit", "stand", "lie", "look", "climb", "fall", "be", "move", "step", "jump", "fly", "ride", "drive", "send", "hurry", "return")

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
