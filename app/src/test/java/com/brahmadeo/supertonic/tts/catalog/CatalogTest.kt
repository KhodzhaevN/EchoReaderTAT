package com.brahmadeo.supertonic.tts.catalog

import com.brahmadeo.supertonic.tts.utils.BookConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogTest {
    private fun asset(n: String) = File("src/main/assets/catalog/$n").let { if (it.isFile) it else File("app/src/main/assets/catalog/$n") }.readLines()
    private fun books(year: Int) = Catalog.read(asset("books.tsv"), asset("ru.tsv"), year)

    @Test fun theListIsWhole() {
        val all = books(2026); assertTrue(all.size > 1300); assertEquals(all.size, all.map { it.path }.toSet().size)
        for (b in all) { assertTrue(b.path, b.title.isNotEmpty() && b.authors.isNotEmpty() && b.words > 1000 && b.about.isNotEmpty())
            for (k in listOf(900, 1600, 2700, 4400, 7000)) assertTrue(b.path, b.share(k) in 0.3f..1f && b.share(k) <= b.share(k + 500)) }
    }

    /** Seventy years after the author's death, from the first of January of the next one: Milne died in 1956. */
    @Test fun protectedBooksWait() {
        assertTrue(books(2026).none { it.authors.contains("A. A. Milne") }); assertTrue(books(2027).any { it.title == "Winnie-the-Pooh" })
        assertTrue(books(2026).none { it.authors.contains("Agatha Christie") })
        assertTrue(GutInfo(GutBook(1, "", ""), "", "", "en", 1930, false, true).free(2026)); assertFalse(GutInfo(GutBook(1, "", ""), "", "", "en", 1956, false, true).free(2026)); assertTrue(GutInfo(GutBook(1, "", ""), "", "", "en", 1956, false, true).free(2027))
        assertFalse(GutInfo(GutBook(1, "", ""), "", "", "en", 0, false, true).free(2026)); assertTrue(GutInfo(GutBook(1, "", ""), "", "", "en", 0, true, true).free(2026))
    }

    @Test fun foundInBothLanguages() {
        val all = books(2026); fun first(q: String) = Catalog.find(all, q, null, Catalog.Order.LOVED, 2700).firstOrNull()?.title
        assertEquals("The Adventures of Sherlock Holmes", first("холмс")); assertEquals("Treasure Island", first("остров сокр")); assertEquals("Jane Eyre", first("бронте джейн")); assertEquals("Jane Eyre", first("bronte jane"))
        assertEquals("War and Peace", first("Толстой война")); assertEquals(null, first("нет такой книги")); assertEquals(all.size, Catalog.find(all, "  ", null, Catalog.Order.LOVED, 2700).size)
        assertTrue(Catalog.find(all, "", null, Catalog.Order.SHORT, 2700).all { it.words <= 40_000 })
        for (k in Catalog.KINDS) assertTrue(k.name, Catalog.find(all, "", k, Catalog.Order.YOURS, 2700).size > 10)
    }

    @Test fun theFirstAdviceIsNotTooHard() { val all = books(2026); for (k in listOf(1600, 2700, 4400)) { val top = Catalog.find(all, "", null, Catalog.Order.YOURS, k).take(10); val rest = all.sumOf { it.share(k).toDouble() } / all.size; assertTrue(top.all { it.share(k) > rest }) } }

    private val page = """<?xml version="1.0"?><html xmlns:epub="x"><head><title>I</title></head><body epub:type="bodymatter"><section id="chapter-1" epub:type="chapter"><hgroup><h2 epub:type="ordinal">I</h2><p epub:type="title">Down the <i>Rabbit</i>-Hole</p></hgroup>
<p>Alice was beginning<a href="endnotes.xhtml#note-1" epub:type="noteref">1</a> to get&#160;very tired of&#x2060;—what?</p>
<figure><img alt="x" src="a.svg"/><figcaption>A picture.</figcaption></figure>
<p>“Oh dear &amp; dear!”<br/>she said.</p><hr/><p>Next.</p>
<blockquote epub:type="z3998:letter"><h3>A Letter</h3><p>Dear Alice,</p></blockquote>
<blockquote epub:type="z3998:verse"><p><span>How doth the little</span><br/><span>crocodile</span></p></blockquote></section></body></html>"""

    @Test fun aPageBecomesAChapter() {
        val c = PageText.chapters(page).single(); assertEquals("I. Down the Rabbit-Hole", c.title)
        assertEquals(listOf("Alice was beginning to get very tired of—what?", "“Oh dear & dear!” she said.", PageText.STARS, "Next.", "A Letter", "Dear Alice,", "How doth the little", "crocodile"), c.paragraphs)
    }

    @Test fun theOrderOfPagesAndWhatIsLeftOut() {
        val p = PageText.opf("""<package><metadata><dc:title id="t">Emma &amp; I</dc:title><dc:creator>Jane Austen</dc:creator></metadata><manifest><item href="text/b.xhtml" id="b" media-type="application/xhtml+xml"/><item id="a" media-type="application/xhtml+xml" href="text/a.xhtml"/>
<item href="text/imprint.xhtml" id="i" media-type="application/xhtml+xml"/><item href="images/cover.jpg" id="c" media-type="image/jpeg" properties="cover-image"/></manifest><spine><itemref idref="i"/><itemref idref="a"/><itemref linear="no" idref="x"/><itemref idref="b"/></spine></package>""")
        assertEquals("Emma & I", p.title); assertEquals(listOf("text/imprint.xhtml", "text/a.xhtml", "text/b.xhtml"), p.spine); assertEquals("images/cover.jpg", p.cover)
        val long = "word ".repeat(120)
        val b = PageText.book(p, "Emma", "Austen", null) { if (it.endsWith("a.xhtml")) "<body><h2>Part One</h2></body>" else "<body><h2>I</h2><p>$long</p></body>" }
        val done = BookConverter.postprocess(b); assertEquals(listOf("Part One. I"), done.chapters.map { it.title }); assertEquals("en", done.lang)
        assertFalse(PageText.counts("text/endnotes.xhtml")); assertTrue(PageText.counts("text/chapter-1.xhtml"))
    }

    @Test fun whatGutenbergAnswers() {
        val s = Fetch.entries("""<feed><entry><id>https://www.gutenberg.org/ebooks/subjects/search.opds/?query=x</id><title>Subjects</title><content type="text">2</content></entry><entry><id>https://www.gutenberg.org/ebooks/1661.opds</id>
<title>The Adventures of &amp; Holmes</title><content type="text">Arthur Conan Doyle</content></entry></feed>"""); assertEquals(1, s.size); assertEquals(1661, s[0].id); assertEquals("The Adventures of & Holmes", s[0].title)
        val i = Fetch.about(s[0], """<entry><title>T</title><content><p>Summary:
It is a book. (This is an automatically generated summary.)</p><p>Author: Doyle, Arthur Conan, 1859-1930</p><p>Translator: Nobody, John, 1900-1980</p></content><category scheme="http://purl.org/dc/terms/LCC" term="PR" label="x"/><dcterms:language>en</dcterms:language><link href="x.epub.noimages"/></entry>""")
        assertEquals(1980, i.died); assertEquals("It is a book.", i.summary); assertFalse(i.american); assertTrue(i.text); assertFalse(i.free(2026)); assertTrue(i.free(2051))
        val unknown = Fetch.about(s[0], "<entry><p>Author: Doyle, 1859-1930</p><p>Translator: Somebody</p>epub</entry>"); assertEquals(0, unknown.died)
    }

    @Test fun howItIsSaid() { assertEquals("45 минут", near(44)); assertEquals("часа", near(61)); assertEquals("11 часов", near(660)); assertEquals("21 часа", near(1260)); assertEquals("незнакомо примерно каждое 14-е слово", strange(0.93f)) }
}
