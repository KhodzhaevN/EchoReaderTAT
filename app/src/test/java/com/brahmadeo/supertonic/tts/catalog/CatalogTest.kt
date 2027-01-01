package com.brahmadeo.supertonic.tts.catalog

import com.brahmadeo.supertonic.tts.utils.BookConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogTest {
    private fun asset(n: String) = File("src/main/assets/catalog/$n").let { if (it.isFile) it else File("app/src/main/assets/catalog/$n") }.readLines()
    private fun books(year: Int) = whole.filter { it.free(year) }
    private val whole by lazy { Catalog.read(asset("books.tsv"), asset("ru.tsv"), asset("about.tsv")) }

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

    /** The shelf of the first of January: what comes, when it is said of, and in what words. */
    @Test fun theFirstOfJanuary() {
        val new = Catalog.opening(whole, 2027); assertEquals(10, new.size); assertTrue(new.any { it.titleRu == "Винни-Пух" }); assertTrue(new.all { it.titleRu.isNotEmpty() && it.authorsRu.isNotEmpty() && it.aboutRu.isNotEmpty() && !it.free(2026) && it.free(2027) })
        assertEquals(books(2026).size + new.size, books(2027).size)
        fun day(m: Int, d: Int, y: Int = 2026) = java.time.LocalDate.of(y, m, d)
        assertEquals(0, openingYear(day(12, 24))); assertEquals(2027, openingYear(day(12, 25))); assertEquals(2027, openingYear(day(1, 1, 2027))); assertEquals(2027, openingYear(day(1, 31, 2027))); assertEquals(0, openingYear(day(2, 1, 2027)))
        fun line(m: Int, d: Int, h: Int, min: Int, y: Int = 2026) = openingLine(java.time.LocalDateTime.of(y, m, d, h, min), 10).let { it.first + " | " + it.second }
        assertEquals("В полночь откроются 10 книг | Права на них истекают. Осталось 4\u00A0ч 15\u00A0мин.", line(12, 31, 19, 45)); assertEquals("В полночь откроются 10 книг | Права на них истекают. Осталось 1\u00A0мин.", line(12, 31, 23, 59)); assertEquals("1 января откроются 10 книг | В России истекают права на них.", line(12, 28, 10, 0))
        assertTrue(line(1, 1, 0, 0, 2027).startsWith("С Новым годом! Новых книг: 10")); assertTrue(line(1, 9, 12, 0, 2027).startsWith("Свободны с 1 января 2027"))
    }

    /** The levels are those a teacher would name, give or take one. */
    @Test fun theLevelOfABook() {
        fun level(p: String) = whole.first { it.path.startsWith(p) }.level
        assertEquals("A2", level("a-a-milne/winnie-the-pooh")); assertEquals("B1", level("l-frank-baum/the-wonderful-wizard-of-oz")); assertEquals("B1", level("ernest-hemingway/a-farewell-to-arms")); assertEquals("B2", level("arthur-conan-doyle/the-adventures-of-sherlock-holmes"))
        assertEquals("B2", level("f-scott-fitzgerald/the-great-gatsby")); assertEquals("C1", level("jane-austen/pride-and-prejudice")); assertEquals("C1", level("george-eliot/middlemarch")); assertEquals("C1", level("jack-london/the-call-of-the-wild"))
        for (p in listOf("james-joyce/ulysses", "john-milton/paradise-lost", "herman-melville/moby-dick", "william-shakespeare/hamlet", "geoffrey-chaucer/the-canterbury-tales")) assertEquals(p, "C2", level(p))
        val n = whole.groupingBy { it.level }.eachCount(); for (l in listOf("B1", "B2", "C1", "C2")) assertTrue("$l: ${n[l]}", n.getValue(l) >= 80); assertTrue(n.keys.all { it in Catalog.LEVELS })
    }

    /** Kinds narrow, levels widen, and the number promised on a mark is the number found with it. */
    @Test fun theMarksGoTogether() {
        val all = books(2027); fun look(k: Set<String>, l: Set<String>, ask: String = "") = Catalog.look(all, ask, k, l, Catalog.Order.LOVED, 2700)
        val both = look(setOf("Детективы", "Рассказы"), setOf("B2")); assertTrue(both.books.isNotEmpty() && both.books.all { "Mystery" in it.tags && "Shorts" in it.tags && it.level == "B2" })
        assertEquals(look(setOf("Детективы"), setOf("B1")).books.size + look(setOf("Детективы"), setOf("B2")).books.size, look(setOf("Детективы"), setOf("B1", "B2")).books.size)
        val one = look(setOf("Приключения"), setOf("B2")); for ((k, n) in one.byKind) assertEquals(k, n, look(setOf("Приключения", k), setOf("B2")).books.size); for ((l, n) in one.byLevel) assertEquals(l, n, look(setOf("Приключения"), setOf(l)).books.size)
        assertEquals("The Adventures of Sherlock Holmes", look(setOf("Детективы"), setOf("B2"), "холмс").books.first().title)
    }

    /** The descriptions belong to books of the list. */
    @Test fun everyDescriptionHasItsBook() { val known = whole.map { it.path.split('/').take(2).joinToString("/") }.toSet(); val told = asset("about.tsv").filter { it.isNotBlank() }.map { it.substringBefore('\t') }; assertEquals(told.size, told.toSet().size); for (k in told) assertTrue(k, k in known); assertTrue(whole.count { it.aboutRu.isNotEmpty() } >= 210) }

    @Test fun foundInBothLanguages() {
        val all = books(2026); fun first(q: String) = Catalog.find(all, q, emptyList(), emptySet(), Catalog.Order.LOVED, 2700).firstOrNull()?.title
        assertEquals("The Adventures of Sherlock Holmes", first("холмс")); assertEquals("Treasure Island", first("остров сокр")); assertEquals("Jane Eyre", first("бронте джейн")); assertEquals("Jane Eyre", first("bronte jane"))
        // one who asks for a title means the title, not the hero of some other book
        val h = Catalog.find(all, "holmes", emptyList(), emptySet(), Catalog.Order.YOURS, 2700); assertTrue(h.first().title, "Holmes" in h.first().title); assertTrue(first("emma")!!.startsWith("Emma")); assertTrue(first("dracula")!!.startsWith("Dracula"))
        assertEquals("War and Peace", first("Толстой война")); assertEquals(null, first("нет такой книги")); assertEquals(all.size, Catalog.find(all, "  ", emptyList(), emptySet(), Catalog.Order.LOVED, 2700).size)
        assertTrue(Catalog.find(all, "", emptyList(), emptySet(), Catalog.Order.SHORT, 2700).all { it.words <= 40_000 })
        for (k in Catalog.KINDS) assertTrue(k.name, Catalog.find(all, "", listOf(k), emptySet(), Catalog.Order.YOURS, 2700).size > 10)
    }

    @Test fun theFirstAdviceIsNotTooHard() { val all = books(2026); for (k in listOf(1600, 2700, 4400)) { val top = Catalog.find(all, "", emptyList(), emptySet(), Catalog.Order.YOURS, k).take(10); val rest = all.sumOf { it.share(k).toDouble() } / all.size; assertTrue(top.all { it.share(k) > rest }) } }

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

    @Test fun thePartsOfAStoryKeepItsName() {
        fun titles(body: String) = PageText.chapters("<body>$body</body>").map { it.title }
        assertEquals(listOf("A Scandal in Bohemia. I", "A Scandal in Bohemia. II", "A Scandal in Bohemia. III"), titles("<h2>A Scandal in Bohemia</h2><section><h3>I</h3><p>a</p></section><section><h3>II</h3><p>b</p></section><section><h3>III</h3><p>c</p></section>"))
        assertEquals(listOf("I", "II"), titles("<h2>I</h2><p>a</p><h2>II</h2><p>b</p>")); assertEquals(listOf("The Man. I", "The End", "II"), titles("<h2>The Man</h2><h3>I</h3><p>a</p><h2>The End</h2><p>b</p><h2>II</h2><p>c</p>"))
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
