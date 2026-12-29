package com.brahmadeo.supertonic.tts.read

import com.brahmadeo.supertonic.tts.utils.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class ReadTest {
    private val assets = listOf("src/main/assets/read", "app/src/main/assets/read").map(::File).first { it.isDirectory }
    private val words by lazy { Words(File(assets, "ranks.txt").readLines().asSequence()) }
    private val stories by lazy { File(assets, "stories").listFiles()!!.sorted().map { StoryParser.parse(it.nameWithoutExtension, it.readLines().asSequence()) } }

    @Test fun storiesAreWhole() {
        assertTrue(stories.size >= 13)
        for (s in stories) {
            for (t in listOf(s.title, s.ru, s.kind, s.by, s.about, s.relic.en, s.relic.ru, s.relic.flavor)) assertTrue(s.id, t.isNotBlank())
            assertTrue(s.level in listOf("A1", "A2", "B1", "B2")); assertTrue(s.episodes.size >= 3)
            for (e in s.episodes) {
                assertTrue("${s.id}: ${e.title}", e.words in 120..900 && e.hook.isNotEmpty() && e.gloss.isNotEmpty())
                val q = e.question!!; assertEquals("${s.id}: ${q.text}", 4, (q.wrong + q.right).toSet().size + 1)
            }
            assertTrue(StoryParser.fb2(s).contains("</FictionBook>"))
        }
    }

    /** A story of a level can be read by one who has reached that level. */
    @Test fun storiesFitTheirLevel() {
        for (s in stories) {
            val share = words.mix(s.episodes.joinToString("\n") { it.paragraphs.joinToString("\n") }).share(Stock.of(s.level) + 700)
            assertTrue("${s.id} ${s.level}: $share", share > 0.90f)
        }
        fun need(l: String) = stories.filter { it.level == l }.map { s -> words.mix(s.episodes.joinToString("\n") { it.paragraphs.joinToString("\n") }).need(0.95f) }.average()
        assertTrue(need("A1") < need("A2") && need("A2") < need("B1") && need("B1") < need("B2"))
    }

    @Test fun ranksAndForms() {
        assertTrue(words.rank("the") < 5); assertEquals(words.rank("door"), words.rank("Doors")); assertEquals(words.rank("go"), words.rank("went"))
        assertTrue(words.rank("clock") < 900 && words.rank("didn't") < 300 && words.rank("mother's") < 900 && words.rank("can’t") < 400)
        assertEquals(Words.UNKNOWN, words.rank("vlkoslak")); assertEquals("knock", words.baseOf("knocking"))
        val m = words.mix("Then Mordecai opened the door. Mordecai smiled at Zev."); assertEquals(6, m.total)          // a name does not count, wherever it stands
        assertEquals(m.share(2000), Words.Mix.decode(m.encode())!!.share(2000), 1e-6f); assertEquals(null, Words.Mix.decode("junk"))
        assertTrue(m.share(500) <= m.share(5000))
    }

    @Test fun stockOfWords() {
        assertEquals("A1", Stock.level(900)); assertEquals("A2", Stock.level(1500)); assertEquals("B1", Stock.level(2400)); assertEquals("C1", Stock.level(8000))
        val all = Stock.BANDS.indices.map { Triple(it, 3, 3) }
        assertEquals(9500, Stock.fromTest(all)); assertTrue(Stock.fromTest(listOf(Triple(0, 3, 3), Triple(1, 3, 3), Triple(2, 1, 3), Triple(3, 0, 3))) in 1200..1700)
        assertTrue(Stock.fromTest(listOf(Triple(0, 0, 3))) in 300..700)
        assertTrue(Stock.after(2000, listOf(2100, 2500, 3000), emptyList()) > 2000)                                   // read on without a look
        assertTrue(Stock.after(2000, listOf(2100), listOf(900, 1500)) < 2000)
        assertTrue(Stock.after(2000, (2001..2600).toList(), emptyList()) <= 2045)
    }

    @Test fun ownBookInEpisodes() {
        val p = { n: Int, end: String -> "word ".repeat(n).trim() + end }
        val text = List(40) { i -> if (i % 7 == 3) "Who was there?" else p(60, ".") }.joinToString("\n")
        val e = Episodes.split(text)
        assertTrue(e.size > 3); assertEquals(0, e.first().first); assertEquals(text.length, e.last().last + 1)
        for ((a, b) in e.zipWithNext()) { assertTrue(b.first > a.last); assertTrue(text.substring(a.last + 1, b.first).isBlank()) }
        for (r in e.dropLast(1)) assertTrue((r.last - r.first) in Episodes.MIN - 1..Episodes.MAX)
        assertTrue(e.dropLast(1).count { text.substring(it).trimEnd().endsWith("?") } >= e.size / 2)                   // stops at a question
        assertEquals(1, Episodes.split("A short chapter.").size); assertEquals(0, Episodes.split("  \n ").size)
        val wall = "One two three four five. ".repeat(500); for (r in Episodes.split(wall)) assertTrue(r.last - r.first <= Episodes.MAX)
        assertEquals("The door opened very slowly.", Episodes.opening("x\n The door opened very slowly. Nobody came in.", 1))
    }

    @Test fun roomsAndTorch() {
        val rnd = Random(1); var q = Quest(); var day = 100L
        var r = q.pass(day, false, rnd); q = r.quest
        assertTrue(r.lit); assertEquals(1, q.torch); assertEquals(1, q.rooms); assertEquals(1, r.finds.size)
        r = q.pass(day, true, rnd); q = r.quest; assertFalse(r.lit); assertEquals(1, q.torch); assertEquals(2, q.today)
        day++; q = q.pass(day, false, rnd).quest; assertEquals(2, q.torch)
        day += 2                                                              // a day missed: the oil burns
        assertEquals(2, q.torchOn(day)); r = q.pass(day, false, rnd); q = r.quest; assertEquals(1, r.saved); assertEquals(0, q.oil); assertEquals(3, q.torch)
        r = q.pass(day, false, rnd); q = r.quest; assertTrue(r.chest && r.oil); assertEquals(2, r.finds.size); assertEquals(1, q.oil); assertTrue(r.finds[0].tier >= Tier.RARE)
        day += 5; assertEquals(0, q.torchOn(day)); q = q.pass(day, false, rnd).quest; assertEquals(1, q.torch); assertEquals(3, q.best)
        assertEquals(q, Quest.decode(q.encode())); assertEquals(Quest(), Quest.decode("")); assertEquals(Quest(), Quest.decode(null))
    }

    @Test fun findsDoNotRepeatWhileThereAreNew() {
        val rnd = Random(7); var q = Quest(); val seen = ArrayList<String>()
        while (seen.size < LootCatalog.ALL.size) { q = q.pass(100, rnd.nextBoolean(), rnd).also { r -> seen += r.finds.map { it.id } }.quest }
        assertTrue(seen.take(40).toSet().size == 40)
        var epic = 0; var q2 = Quest(); repeat(400) { val r = q2.pass(100, false, rnd); q2 = r.quest; epic = if (r.finds.any { it.tier >= Tier.EPIC }) 0 else epic + 1; assertTrue(epic <= Quest.DRY + 1) }
        assertEquals(LootCatalog.ALL.size, LootCatalog.byId.size)
    }

    @Test fun guards() {
        var q = Quest(rooms = 9, day = 100, torch = 3); assertFalse(q.guardWaits)
        q = q.pass(100, false, Random(2)).quest; assertTrue(q.guardWaits)
        val (after, l) = q.beat(Random(3)); assertFalse(after.guardWaits); assertTrue(l.tier >= Tier.EPIC); assertEquals(1, after.guards)
        val mine = listOf(Triple("whisper", "шептать", "She whispered."), Triple("candle", "свеча; свечка", "A candle."))
        val other = stories.flatMap { s -> s.episodes.flatMap { e -> e.gloss.map { Triple(it.key, it.value, "") } } }
        val f = Fight.make(mine, other, Random(4))
        assertEquals(Fight.SIZE, f.questions.size); assertEquals("whisper", f.questions[0].word); assertEquals("свеча", f.questions[1].right)
        for (a in f.questions) { assertEquals(4, a.options.toSet().size); assertTrue(a.right in a.options) }
        while (!f.over) f.answer(f.questions[f.at].right); assertTrue(f.won)
        val g = Fight.make(mine, other, Random(5)); while (!g.over) { val a = g.questions[g.at]; g.answer(a.options.first { it != a.right }) }; assertFalse(g.won); assertEquals(0, g.hearts)
    }
}
