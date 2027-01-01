package com.brahmadeo.supertonic.tts.catalog

import android.content.Context
import com.brahmadeo.supertonic.tts.read.Fit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.ln

/** EchoReaderTAT: a book of the catalogue. [shares] — how many words of a thousand a reader knows with the stocks of [Catalog.steps]. */
class CatBook(
    /** The publisher's name for it: «author/title/translator». */
    val path: String, val title: String, val authors: List<String>, val translators: List<String>, val tags: List<String>, val words: Int, private val steps: IntArray, private val shares: IntArray,
    /** Of a hundred paragraphs begin with speech; words in a sentence; old words of a thousand («thou», «hath»). */
    val said: Int, val sentence: Int, val old: Float, val gutenberg: Int, private val died: Int, val series: String, val about: String,
    /** Its place among the most read ones. */
    val place: Int, val titleRu: String, val authorsRu: List<String>, private val seriesRu: String = "",
    /** Of how many pages it is made: few are asked for one by one, many — all at once. */
    val files: Int = 99,
    /** What it is about, in Russian: written for the most read ones. */
    val aboutRu: String = ""
) {
    val repo get() = path.replace('/', '_')
    val author get() = authors.joinToString(", ")
    val authorRu get() = authorsRu.joinToString(", ")
    /** Of the words of the book a reader with [known] words knows. */
    fun share(known: Int): Float { val k = known.coerceIn(steps.first(), steps.last()); val i = steps.indexOfLast { it <= k }; if (i == steps.lastIndex) return shares[i] / 1000f
        return (shares[i] + (shares[i + 1] - shares[i]) * (k - steps[i]).toFloat() / (steps[i + 1] - steps[i])) / 1000f }
    /** In Russia the right to a book ends seventy years after its author's (its translator's) year of death. */
    fun free(year: Int) = died == 0 || year > died + 70
    /** The year on whose first day the book becomes free; 0 — it is free for long. */
    val opens get() = if (died == 0) 0 else died + 71
    /** The stock of words that knows [part] of the book; a very large number — even ten thousand words are not enough. */
    private fun need(part: Float): Float { val p = part * 1000; if (shares.last() < p) return 1e9f; val i = shares.indexOfFirst { it >= p }; if (i == 0) return steps[0].toFloat()
        return steps[i - 1] + (p - shares[i - 1]) / (shares[i] - shares[i - 1]) * (steps[i] - steps[i - 1]) }
    /**
     * The level of the book itself, A1…C2: by the words that make up 93 of a hundred in it; long sentences and old words make it
     * harder, short ones easier. A book for grown-ups is not easier than B1, and one of a thousand pages than B2. Where the manner
     * is harder than the words, it is set by hand.
     */
    val level: String by lazy { Catalog.BY_HAND[path.substringAfter('/').substringBefore('/')] ?: run {
        val f = 1 + 0.02f * maxOf(0, sentence - 16) + 0.04f * minOf(old, 20f) - 0.01f * maxOf(0, 12 - sentence); val k = need(0.93f) * f
        val l = if (need(0.92f) * f > 10_000) "C2" else if (k < 1100) "A1" else if (k < 2000) "A2" else if (k < 3500) "B1" else if (k < 5500) "B2" else "C1"
        if (l < "B2" && words > 150_000) "B2" else if (l < "B1" && "Children’s" !in tags) "B1" else l } }
    /** Minutes it takes at the pace of the app's episodes. */
    val minutes get() = Math.round(words / 130f)
    val short get() = words <= 40_000

    /** What suits the reader: the known words first of all, then how it is written, then how loved it is. For a beginner the common words are not all: the book is of his level, if there are such, and not of ten hours. */
    fun score(known: Int): Double = -3.0 * maxOf(0, Catalog.LEVELS.indexOf(level) - Catalog.LEVELS.indexOf(com.brahmadeo.supertonic.tts.read.Stock.level(known))) - (if (known < 2000) 0.4 * maxOf(0f, minutes / 60f - 3) else 0.0).toDouble() + 100.0 * share(known) - 0.25 * maxOf(0, sentence - 14) - 1.2 * old + 0.02 * minOf(said, 60) - 0.9 * ln(1 + place / 40.0) - (if (words > 150_000) 1.5 else 0.0)

    internal val index: String by lazy { Catalog.fold(title + " " + author + " " + titleRu + " " + authorRu + " " + series + " " + seriesRu) }
}

/** The free books of Standard Ebooks: the list comes with the app (made by tools/make_catalog.py), the books — from the net. */
object Catalog {
    @Volatile private var all: List<CatBook>? = null

    /** The whole list, with the books still protected. */
    private suspend fun every(c: Context): List<CatBook> = all ?: withContext(Dispatchers.IO) { all ?: synchronized(this@Catalog) { all ?: read(c.assets.open("catalog/books.tsv").bufferedReader().readLines(), c.assets.open("catalog/ru.tsv").bufferedReader().readLines(), c.assets.open("catalog/about.tsv").bufferedReader().readLines()).also { all = it } } }
    /** The free ones: on the first of January there are more of them. */
    suspend fun books(c: Context, year: Int = LocalDate.now().year): List<CatBook> = every(c).filter { it.free(year) }
    /** The books that become free on the first of January of [year]. */
    suspend fun opening(c: Context, year: Int): List<CatBook> = opening(every(c), year)
    internal fun opening(all: List<CatBook>, year: Int): List<CatBook> = all.filter { it.opens == year }.sortedWith(compareBy({ "Poetry" in it.tags }, { it.place }))

    internal fun read(lines: List<String>, ru: List<String>, about: List<String> = emptyList()): List<CatBook> {
        val told = about.mapNotNull { l -> l.indexOf('\t').takeIf { it > 0 }?.let { l.substring(0, it) to l.substring(it + 1).trim() } }.toMap()
        val steps = lines.first().removePrefix("#").trim().split(' ').map { it.toInt() }.toIntArray(); val names = HashMap<String, String>(); for (l in ru) { val i = l.indexOf('\t'); if (i > 0) names[l.substring(0, i)] = l.substring(i + 1).trim() }
        return lines.drop(1).filter { it.count { ch -> ch == '\t' } >= 13 }.mapIndexed { n, l -> val f = l.split('\t'); val authors = f[2].split("; ").filter { it.isNotEmpty() }
            CatBook(f[0], f[1], authors, f[3].split("; ").filter { it.isNotEmpty() }, f[4].split(',').filter { it.isNotEmpty() }, f[5].toInt(), steps, f[6].split(' ').map { it.toInt() }.toIntArray(), f[7].toInt(), f[8].toInt(), f[9].toFloat(), f[10].toIntOrNull() ?: 0, f[11].toIntOrNull() ?: 0, f[12], f[13], n,
                names[f[0].split('/').take(2).joinToString("/")].orEmpty(), authors.mapNotNull { names["=$it"] }, f[12].takeIf { it.isNotEmpty() }?.let { names["~$it"] }.orEmpty(), f.getOrNull(14)?.toIntOrNull() ?: 99, told[f[0].split('/').take(2).joinToString("/")].orEmpty()) }
    }

    /** What is looked for by: letters of one kind, no marks over them. */
    internal fun fold(s: String): String { val n = java.text.Normalizer.normalize(s.lowercase().replace('ё', 'е').replace("й", "и\u0306"), java.text.Normalizer.Form.NFD); val b = StringBuilder(n.length)
        for (ch in n) if (ch.isLetterOrDigit()) b.append(ch) else if (ch.isWhitespace() || ch == '-' || ch == '—') { if (b.isNotEmpty() && b.last() != ' ') b.append(' ') }
        return b.toString().trim() }

    /** The kinds of books a reader asks for, by the publisher's marks. */
    class Kind(val name: String, val tags: Set<String>)
    val KINDS = listOf(Kind("Детективы", setOf("Mystery")), Kind("Приключения", setOf("Adventure")), Kind("Фантастика", setOf("Science Fiction")), Kind("Сказки и детям", setOf("Children’s", "Fantasy")), Kind("Рассказы", setOf("Shorts")), Kind("Романы", setOf("Fiction")), Kind("Ужасы", setOf("Horror")), Kind("Юмор", setOf("Comedy", "Satire")), Kind("Пьесы", setOf("Drama")),
        Kind("О жизни", setOf("Autobiography", "Memoir", "Biography", "Travel")), Kind("Мысли", setOf("Nonfiction", "Philosophy", "Spirituality")), Kind("Стихи", setOf("Poetry")))

    val LEVELS = listOf("A1", "A2", "B1", "B2", "C1", "C2")
    /** The words are common, but who speaks, when and of what is to be guessed; or the thought itself is hard. */
    internal val BY_HAND = HashMap<String, String>().apply {
        for (x in listOf("the-sound-and-the-fury", "in-search-of-lost-time", "thus-spake-zarathustra", "beyond-good-and-evil", "the-genealogy-of-morals", "a-treatise-of-human-nature", "an-enquiry-concerning-human-understanding", "an-enquiry-concerning-the-principles-of-morals", "the-wealth-of-nations", "tractatus-logico-philosophicus")) put(x, "C2")
        for (x in listOf("as-i-lay-dying", "to-the-lighthouse", "mrs-dalloway", "orlando", "jacobs-room", "a-portrait-of-the-artist-as-a-young-man", "the-portrait-of-a-lady", "the-turn-of-the-screw", "the-ambassadors", "the-wings-of-the-dove", "pride-and-prejudice", "emma", "persuasion", "sense-and-sensibility", "mansfield-park", "northanger-abbey", "jane-eyre", "wuthering-heights", "the-brothers-karamazov", "war-and-peace", "meditations", "dialogues", "the-republic", "the-diary")) put(x, "C1")
        for (x in listOf("three-lives", "the-prophet", "aesop")) put(x, "B1")
    }

    /** What was found, and how many there would be with one mark more: nothing is offered that ends in an empty list. */
    class Found(val books: List<CatBook>, val byKind: Map<String, Int>, val byLevel: Map<String, Int>)
    /** The marks go together: every kind narrows the list («детективы» that are «рассказы»), the levels widen it (A2 or B1), and both hold at once with the words asked for. */
    fun look(all: List<CatBook>, ask: String, kinds: Set<String>, levels: Set<String>, order: Order, known: Int): Found {
        val marks = KINDS.filter { it.name in kinds }; val wide = find(all, ask, marks, emptySet(), order, known); val some = if (levels.isEmpty()) wide else wide.filter { it.level in levels }
        return Found(some, KINDS.associate { k -> k.name to some.count { b -> b.tags.any { it in k.tags } } }, LEVELS.associateWith { l -> wide.count { it.level == l } })
    }

    enum class Order(val label: String) { YOURS("Для вас"), LOVED("Популярные"), SHORT("Короткие"), EASY("Полегче") }

    /** [ask] — words of a name or a title, in either language; all of them must be there. Of the [kinds] — all, of the [levels] — any. */
    fun find(all: List<CatBook>, ask: String, kinds: List<Kind>, levels: Set<String>, order: Order, known: Int): List<CatBook> {
        val w = fold(ask).split(' ').filter { it.isNotEmpty() }
        val some = all.filter { b -> kinds.all { k -> b.tags.any { it in k.tags } } && (levels.isEmpty() || b.level in levels) && (order != Order.SHORT || b.short) && w.all { hits(b.index, it) } }
        val line = when (order) {
            Order.LOVED -> some
            // plays and poems are read otherwise: they come only when asked for
            Order.YOURS, Order.SHORT -> (if (kinds.isEmpty() && w.isEmpty()) some.filter { b -> b.tags.none { it == "Poetry" || it == "Drama" } } else some).sortedByDescending { it.score(known) }
            Order.EASY -> (if (kinds.isEmpty() && w.isEmpty()) some.filter { b -> b.tags.none { it == "Poetry" || it == "Drama" } } else some).sortedByDescending { it.share(known) - 0.002f * maxOf(0, it.sentence - 12) - 0.012f * it.old }
        }
        // asked by a title, one means the title: those that have all the words in it stand before those that only know the author or the hero
        return if (w.isEmpty()) line else { val all2 = w.joinToString(" "); line.sortedByDescending { b -> val t = fold(b.title); val r = fold(b.titleRu); if (t.startsWith(all2) || r.startsWith(all2)) 2 else if (w.all { hits("$t $r", it) }) 1 else 0 } }
    }
    /** The word begins with it: «холм» finds «Холмса». */
    private fun hits(index: String, w: String): Boolean { var i = index.indexOf(w); while (i >= 0) { if (i == 0 || index[i - 1] == ' ') return true; i = index.indexOf(w, i + 1) }; return false }

    fun fit(b: CatBook, known: Int): Fit = Fit.of(b.share(known))
}
