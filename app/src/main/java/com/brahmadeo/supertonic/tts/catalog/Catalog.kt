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
    val files: Int = 99
) {
    val repo get() = path.replace('/', '_')
    val author get() = authors.joinToString(", ")
    val authorRu get() = authorsRu.joinToString(", ")
    /** Of the words of the book a reader with [known] words knows. */
    fun share(known: Int): Float { val k = known.coerceIn(steps.first(), steps.last()); val i = steps.indexOfLast { it <= k }; if (i == steps.lastIndex) return shares[i] / 1000f
        return (shares[i] + (shares[i + 1] - shares[i]) * (k - steps[i]).toFloat() / (steps[i + 1] - steps[i])) / 1000f }
    /** In Russia the right to a book ends seventy years after its author's (its translator's) year of death. */
    fun free(year: Int) = died == 0 || year > died + 70
    /** Minutes it takes at the pace of the app's episodes. */
    val minutes get() = Math.round(words / 130f)
    val short get() = words <= 40_000

    /** What suits the reader: the known words first of all, then how it is written, then how loved it is. */
    fun score(known: Int): Double = 100.0 * share(known) - 0.25 * maxOf(0, sentence - 14) - 1.2 * old + 0.02 * minOf(said, 60) - 0.9 * ln(1 + place / 40.0) - (if (words > 150_000) 1.5 else 0.0)

    internal val index: String by lazy { Catalog.fold(title + " " + author + " " + titleRu + " " + authorRu + " " + series + " " + seriesRu) }
}

/** The free books of Standard Ebooks: the list comes with the app (made by tools/make_catalog.py), the books — from the net. */
object Catalog {
    @Volatile private var all: List<CatBook>? = null

    suspend fun books(c: Context): List<CatBook> = all ?: withContext(Dispatchers.IO) { all ?: synchronized(this@Catalog) { all ?: read(c.assets.open("catalog/books.tsv").bufferedReader().readLines(), c.assets.open("catalog/ru.tsv").bufferedReader().readLines(), LocalDate.now().year).also { all = it } } }

    internal fun read(lines: List<String>, ru: List<String>, year: Int): List<CatBook> {
        val steps = lines.first().removePrefix("#").trim().split(' ').map { it.toInt() }.toIntArray(); val names = HashMap<String, String>(); for (l in ru) { val i = l.indexOf('\t'); if (i > 0) names[l.substring(0, i)] = l.substring(i + 1).trim() }
        return lines.drop(1).filter { it.count { ch -> ch == '\t' } >= 13 }.mapIndexed { n, l -> val f = l.split('\t'); val authors = f[2].split("; ").filter { it.isNotEmpty() }
            CatBook(f[0], f[1], authors, f[3].split("; ").filter { it.isNotEmpty() }, f[4].split(',').filter { it.isNotEmpty() }, f[5].toInt(), steps, f[6].split(' ').map { it.toInt() }.toIntArray(), f[7].toInt(), f[8].toInt(), f[9].toFloat(), f[10].toIntOrNull() ?: 0, f[11].toIntOrNull() ?: 0, f[12], f[13], n,
                names[f[0].split('/').take(2).joinToString("/")].orEmpty(), authors.mapNotNull { names["=$it"] }, f[12].takeIf { it.isNotEmpty() }?.let { names["~$it"] }.orEmpty(), f.getOrNull(14)?.toIntOrNull() ?: 99) }.filter { it.free(year) }
    }

    /** What is looked for by: letters of one kind, no marks over them. */
    internal fun fold(s: String): String { val n = java.text.Normalizer.normalize(s.lowercase().replace('ё', 'е').replace("й", "и\u0306"), java.text.Normalizer.Form.NFD); val b = StringBuilder(n.length)
        for (ch in n) if (ch.isLetterOrDigit()) b.append(ch) else if (ch.isWhitespace() || ch == '-' || ch == '—') { if (b.isNotEmpty() && b.last() != ' ') b.append(' ') }
        return b.toString().trim() }

    /** The kinds of books a reader asks for, by the publisher's marks. */
    class Kind(val name: String, val tags: Set<String>)
    val KINDS = listOf(Kind("Детективы", setOf("Mystery")), Kind("Приключения", setOf("Adventure")), Kind("Фантастика", setOf("Science Fiction")), Kind("Сказки и детям", setOf("Children’s", "Fantasy")), Kind("Рассказы", setOf("Shorts")), Kind("Романы", setOf("Fiction")), Kind("Ужасы", setOf("Horror")), Kind("Юмор", setOf("Comedy", "Satire")), Kind("Пьесы", setOf("Drama")),
        Kind("О жизни", setOf("Autobiography", "Memoir", "Biography", "Travel")), Kind("Мысли", setOf("Nonfiction", "Philosophy", "Spirituality")), Kind("Стихи", setOf("Poetry")))

    enum class Order(val label: String) { YOURS("Для вас"), LOVED("Популярные"), SHORT("Короткие"), EASY("Полегче") }

    /** [ask] — words of a name or a title, in either language; all of them must be there. */
    fun find(all: List<CatBook>, ask: String, kind: Kind?, order: Order, known: Int): List<CatBook> {
        val w = fold(ask).split(' ').filter { it.isNotEmpty() }
        val some = all.filter { b -> (kind == null || b.tags.any { it in kind.tags }) && (order != Order.SHORT || b.short) && w.all { hits(b.index, it) } }
        return when (order) {
            Order.LOVED -> some
            // plays and poems are read otherwise: they come only when asked for
            Order.YOURS, Order.SHORT -> (if (kind == null && w.isEmpty()) some.filter { b -> b.tags.none { it == "Poetry" || it == "Drama" } } else some).sortedByDescending { it.score(known) }
            Order.EASY -> (if (kind == null && w.isEmpty()) some.filter { b -> b.tags.none { it == "Poetry" || it == "Drama" } } else some).sortedByDescending { it.share(known) - 0.002f * maxOf(0, it.sentence - 12) - 0.012f * it.old }
        }
    }
    /** The word begins with it: «холм» finds «Холмса». */
    private fun hits(index: String, w: String): Boolean { var i = index.indexOf(w); while (i >= 0) { if (i == 0 || index[i - 1] == ' ') return true; i = index.indexOf(w, i + 1) }; return false }

    fun fit(b: CatBook, known: Int): Fit = Fit.of(b.share(known))
}
