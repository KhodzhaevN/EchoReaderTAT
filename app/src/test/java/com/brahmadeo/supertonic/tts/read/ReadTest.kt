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

    private val books by lazy { File(assets, "books").listFiles()!!.sorted().map { f -> StoryParser.book(f.nameWithoutExtension) { f.reader() } } }
    private val dict by lazy { WordBook(File(assets, "dict.txt").readBytes()) }

    /** The mistakes made here once: present for past, «How long are you here?», «heard that she pulled». */
    @Test fun storiesSpeakGoodEnglish() {
        val slips = listOf("""\b[Hh]ow long (am|are|is) (I|you|he|she|it|we|they|these|those|the)\b""", """\b[Hh]ow do(es)? (you|he|she|they) (come|get) here\b""", """\bheard that (he|she|somebody|someone|they|it) \w+(ed|ing)\b""",
            """\b[Ww]hen is that\?""", """\bfor \w+ (years|months|weeks|days) \w+ (do|does) not\b""", """\b(got|came) so far\.""", """\bago\b[^.!?"]{0,60}\b(walk|walks|goes|comes|runs|falls|opens|finds|takes|sees|says)\b""", """\b(a) [aeio][a-z]+\b(?<!a one)(?<!a once)""", """\b(\w+) \1\b(?<!had had)(?<!that that)(?<!very very)""").map(::Regex)
        for (x in stories) for (e in allWays(x)) for (t in e.paragraphs + e.hook + listOfNotNull(e.question?.text, e.choice?.prompt) + e.choice?.ways.orEmpty().flatMap { listOf(it.text, it.reply) }) for (r in slips) r.find(t)?.let { m -> if (m.value.lowercase().split(' ').let { w -> w.size != 2 || w[0] != w[1] || w[0] !in FINE }) assertTrue("${x.id}, «${e.title}»: ${m.value} — $t", false) }
    }
    private val FINE = setOf("very", "no", "yes", "eleven", "beep", "on", "down", "door", "doors", "knock", "tick", "ha", "oh", "never", "thud", "louder", "slowly", "up", "again", "and", "wait", "please", "well", "now", "look")

    /** Every episode of a story for every way it may go. */
    private fun allWays(s: Story): List<Episode> { var ways = listOf(emptySet<String>()); val out = ArrayList<Episode>()
        for (e in s.episodes) { e.choice?.let { c -> ways = ways.flatMap { w -> c.ways.map { w + it.flag } }.distinct() }           // (what comes next is known when the choice is made)
            if (e.asks.isEmpty()) out += e else ways.forEach { out += e.after(it) } }
        return out }

    /** The right answer cannot be told by its length. */
    @Test fun questionsAreFair() {
        val q = stories.flatMap { it.episodes }.mapNotNull { it.question }
        val long = q.count { it.right.length >= 1.25 * it.wrong.maxOf(String::length) }; val short = q.count { it.right.length <= 0.75 * it.wrong.minOf(String::length) }
        assertTrue("long $long, short $short of ${q.size}", long <= q.size / 8 && short <= q.size / 6)
    }

    /** «*…*» in a story is italics, not asterisks; capitals are said as words. */
    @Test fun italicsAndCapitals() {
        val e = StoryParser.parse("x", sequenceOf("title: T", "# One", "It said: *Stop* now, *go*.", "Plain.", "> *Ding*, and that was all.")).episodes[0]
        assertEquals("It said: Stop now, go.", e.paragraphs[0]); assertEquals(listOf("Stop", "go"), e.slanted[0]!!.map { e.paragraphs[0].substring(it) }); assertEquals(null, e.slanted[1]); assertEquals("Ding, and that was all.", e.hook)
        for (x in stories) for (y in x.episodes) for (t in y.paragraphs + y.hook + listOfNotNull(y.question?.text)) assertTrue("${x.id}: $t", '*' !in t)
        assertEquals("\"Which one of us?\" shouted both.", Episodes.aloud("\"WHICH ONE OF US?\" shouted both."))
        assertEquals("Good evening, ben carter, it said.", Episodes.aloud("GOOD EVENING, BEN CARTER, it said."))
        assertEquals("I saw the FBI on TV in the US. He got a B. He knows! No!", Episodes.aloud("I saw the FBI on TV in the US. He got a B. HE knows! NO!"))
    }

    @Test fun booksAreWhole() {
        assertTrue(books.size >= 9)
        for (b in books) {
            for (t in listOf(b.title, b.ru, b.kind, b.by, b.about, b.relic.en, b.relic.ru, b.relic.flavor)) assertTrue(b.id, t.isNotBlank())
            assertTrue(b.whole); assertEquals(b.id, b.size, b.episodes.size)
            assertTrue(b.id, Math.abs(b.words - b.episodes.sumOf { it.words }) < b.words / 100)
            for (e in b.episodes.dropLast(1)) assertTrue("${b.id}: ${e.title}", e.hook.length > 5 && e.paragraphs.isNotEmpty() && e.words < 700)
            val m = Words.Mix.decode(b.counted)!!; assertTrue(b.id, Math.abs(m.share(2500) - words.mix(b.episodes.joinToString("\n") { it.paragraphs.joinToString("\n") }).share(2500)) < 0.01f)
        }
        assertEquals(books.size + stories.size, (books + stories).map { it.id }.toSet().size)
    }

    @Test fun dictionary() {
        assertTrue(dict.size > 30000); assertEquals(null, dict.find("vlkoslak")); assertEquals("reluctant", dict.find("reluctant")!!.word)
        fun look(text: String, w: String, ru: String): Pair<String, String> {
            val at = Words.WORD.findAll(text).first { it.value == w }.range; val hits = dict.hits(words, text, at).filter { it.entry != null }
            for (h in hits) { val i = dict.sense(h.entry!!, ru); if (i >= 0) return h.said to h.entry!!.senses[i].line }
            return hits.first().let { it.said to it.entry!!.senses[0].line }
        }
        assertEquals("берег", look("He sat on the bank of the river.", "bank", "Он сидел на берегу реки.").second)
        assertEquals("банк", look("He put his money in the bank.", "bank", "Он положил деньги в банк.").second)
        assertTrue("спичка" in look("The match went out.", "match", "Спичка погасла.").second)
        assertEquals("gave up", look("He gave up and went home.", "up", "Он сдался и пошёл домой.").first)
        assertEquals("Turn the light off", look("Turn the light off, please.", "Turn", "Выключите свет, пожалуйста.").first)
        assertTrue("идти" in look("They went home.", "went", "Они отправились туда.").second)
        assertEquals(Stem.of("поклониться"), Stem.of("поклонился")); assertEquals(Stem.of("берег"), Stem.of("берегу"))
        // every word of the list that is met often is there
        assertTrue((700..3000).count { dict.of(words, words.at(it)!!) == null } < 350)
    }

    @Test fun keeperAsksOfAnyText() {
        for (e in books.first { it.id == "oz" }.episodes.take(30)) { val q = dict.question(words, e.paragraphs, 2000, Random(1)) ?: continue
            assertEquals(3, (q.wrong + q.right).toSet().size); assertTrue(q.text, q.right.any { it in 'а'..'я' }) }
        assertTrue(books.flatMap { it.episodes.take(20) }.count { dict.question(words, it.paragraphs, 2500, Random(2)) != null } > books.size * 18)
    }

    @Test fun levelTest() {
        for (k in listOf(1300, 2400, 4000)) {
            val rnd = Random(k); val got = List(60) { val r = LevelWords.Run(words, rnd)
                while (!r.over) r.answer(if (rnd.nextDouble() < Belief.knows(r.ask.rank, k.toDouble())) r.ask.right else null)
                assertTrue(r.count in LevelWords.LEAST..LevelWords.MOST); r.belief.known }.sorted()
            assertTrue("$k: ${got[30]}", got[30] in (k * 0.8).toInt()..(k * 1.2).toInt()); assertTrue(got[6] > k * 0.55 && got[53] < k * 1.7)
        }
        val b = Belief.of(1950, 0.15); assertEquals("между A2 и B1", Stock.levelLine(b)); assertEquals("B1", Stock.levelLine(Belief.of(2700, 0.1)))
        assertTrue(b.range.first < 1950 && b.range.second > 1950)
    }

    @Test fun storiesAreWhole() {
        assertTrue(stories.size >= 13)
        for (s in stories) {
            for (t in listOf(s.title, s.ru, s.kind, s.by, s.about, s.relic.en, s.relic.ru, s.relic.flavor)) assertTrue(s.id, t.isNotBlank())
            assertTrue(s.level in listOf("A1", "A2", "B1", "B2")); assertTrue(s.episodes.size >= 3)
            for (e in allWays(s)) {
                assertTrue("${s.id}: ${e.title}, ${e.words}", e.words in 120..900 && e.hook.isNotEmpty() && e.gloss.isNotEmpty() && (e.question == null) != (e.choice == null))
                e.question?.let { q -> assertEquals("${s.id}: ${q.text}", 4, (q.wrong + q.right).toSet().size + 1) }
                for (t in e.paragraphs + e.hook) assertTrue("${s.id}: $t", t[0] !in "[+!")
            }
            // the head says the truth about the text, so the text need not be read for the hall (tools/check_stories.py --count)
            val h = StoryParser.short(s.id) { File(assets, "stories/${s.id}.txt").reader() }
            assertEquals(s.id, s.episodes.size, h.size); assertEquals(s.id, s.episodes.sumOf { it.words }, h.words); assertEquals(s.title, h.title); assertFalse(h.whole)
            assertEquals(s.id, words.mix(s.episodes.joinToString("\n") { it.paragraphs.joinToString("\n") }).encode(), h.counted)
            assertEquals(s.episodes.map { it.paragraphs }, h.episodes.map { it.paragraphs })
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
        val met = (100..6000 step 50).toList(); val r = Stock.Reader(2000, 0.2)
        assertEquals(2000, Stock.after(r, met, emptyList()).known)                                                    // nothing looked up — nothing is learnt of the reader
        assertTrue(Stock.after(r, met, listOf(4500, 5200, 5900)).known > 2000)                                        // only the rare ones are not known
        assertTrue(Stock.after(r, met, listOf(500, 900, 1200, 1500)).known < 2000)
        var x = Stock.Reader(1400, 0.2); val rnd = Random(5)                                                         // the reader knows 2600 words in truth
        repeat(40) { val look = met.filter { m -> rnd.nextDouble() > Belief.knows(m, 2600.0) && rnd.nextDouble() < 0.3 }; x = Stock.after(x, met, look) }
        assertTrue("${x.known}", x.known in 2000..3300)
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
        // the day counts by the minutes heard too, and only once
        val torch = q.torch; day++; q = q.light(day); assertEquals(torch + 1, q.torch); assertEquals(0, q.todayOn(day)); assertEquals(q, q.light(day))
        r = q.pass(day, false, rnd); q = r.quest; assertFalse(r.lit); assertEquals(torch + 1, q.torch); assertEquals(1, q.todayOn(day))
        assertEquals(1, Quest().light(50).torch); assertEquals(2, Quest().light(50).light(51).torch); assertEquals(1, Quest(oil = 0).light(50).light(53).torch)
        assertEquals(q, Quest.decode(q.encode())); assertEquals(Quest(), Quest.decode("")); assertEquals(Quest(), Quest.decode(null))
    }

    /** The finds last long after a habit is made: new ones come for months, old ones come back with something new. */
    @Test fun findsLast() {
        val rooms = List(40) { k -> val rnd = Random(k); var q = Quest(); var n = 0; while (q.bag.size < LootCatalog.ALL.size && n < 3000) { q = q.pass(100, rnd.nextDouble() < 0.7, rnd).quest; if (q.guardWaits) q = q.beat(rnd).first; n++ }; n }.sorted()
        assertTrue("all found after ${rooms[20]}", rooms[20] > 180)
        val rnd = Random(7); var q = Quest(); repeat(20) { q = q.pass(100, false, rnd).quest }; assertTrue("${q.bag.size}", q.bag.size >= 18)                 // at first nearly all is new
        var epic = 0; var q2 = Quest(); repeat(400) { val r = q2.pass(100, false, rnd); q2 = r.quest; epic = if (r.finds.any { it.tier >= Tier.EPIC }) 0 else epic + 1; assertTrue(epic <= Quest.DRY + 1) }
        assertEquals(LootCatalog.ALL.size, LootCatalog.byId.size); assertEquals(120, LootCatalog.ALL.size); assertTrue(LootCatalog.FLOORS_ALL >= 24)
        assertTrue(LootCatalog.ALL.all { it.more.isNotBlank() && it.more != it.flavor }); assertEquals(listOf(0, 1, 2, 2, 3, 3), (0..5).map(Loot::stars))
        val icons = File(assets, "../ach/icons.txt").readLines().map { it.substringBefore('\t') }.toSet()
        for (i in LootCatalog.ALL.map { it.icon } + (0 until LootCatalog.FLOORS_ALL).map { LootCatalog.floor(it).icon } + (stories + books).flatMap { listOf(it.icon, it.relic.icon) }) assertTrue(i, i in icons)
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

    /** What was decided is remembered: the later episodes and the line that calls on go by it. */
    @Test fun storyWithChoice() {
        val s = StoryParser.parse("x", sequenceOf("title: T", "# One", "Hello.", "! Say it?", "+ Yes | told | Good.", "+ No | kept | Hm.", "> [told] He knows.", "> [kept] He waits.", "# Two", "[told] \"I know,\" he said.", "[!told] \"Tell me,\" he *said*.", "The end.", "> Bye."))
        assertEquals("Say it?", s.episodes[0].choice!!.prompt); assertEquals(listOf("told", "kept"), s.episodes[0].choice!!.ways.map { it.flag })
        assertEquals("He knows.", s.episodes[0].after(setOf("told")).hook); assertEquals("He waits.", s.episodes[0].after(setOf("kept")).hook)
        assertEquals(listOf("\"I know,\" he said.", "The end."), s.episodes[1].paragraphs)                              // nothing decided yet — the first way
        val e = s.episodes[1].after(setOf("kept")); assertEquals(listOf("\"Tell me,\" he said.", "The end."), e.paragraphs); assertEquals(1, e.slanted[0]!!.size); assertEquals("Bye.", e.hook)
        val i = stories.first { it.id == "interpreter" }; val flags = i.episodes.flatMap { x -> x.choice?.ways.orEmpty().map { it.flag } }.toSet()
        assertEquals(5, i.episodes.count { it.choice != null }); assertTrue(i.episodes.flatMap { it.asks }.all { it in flags })
        assertTrue(allWays(i).filter { it.title == "The First Tram" }.map { it.paragraphs }.toSet().size >= 12)              // so many ends it has
        // the words saved in the game are all in the story
        val m = Meet(words); val text = allWays(i).flatMap { it.paragraphs + it.hook + it.choice?.ways.orEmpty().flatMap { w -> listOf(w.text, w.reply) } }.distinct()
        for (w in listOf("suspect", "interrogation", "cooperate", "urgent", "confirm", "permit", "objective", "reckless", "ambush", "honestly", "prank", "privilege", "bring up", "figure out", "after all")) {
            val k = m.mine(listOf(w)); val apart = w == "bring up" || w == "figure out"                                      // «bring it up», «figure this out»
            assertTrue(w, if (apart) text.any { t -> Regex("${w.substringBefore(' ')} (it|this) ${w.substringAfter(' ')}").containsMatchIn(t) } else text.any { m.find(it, k).isNotEmpty() }) }
    }

    /** The reader's own words are found in a text in whatever form, and a sentence with a word is found in the books. */
    @Test fun ownWordsAreMet() {
        val m = Meet(words); val mine = m.mine(listOf("suspect", "give up", "whisper", "the", "ancient tomb of the king of kings"))
        assertEquals(3, mine.size)                                                                                          // the commonest words and whole sentences are not looked for
        assertEquals(listOf("suspected" to "suspect", "gave up" to "give up"), m.find("Nobody suspected him, so he gave up.", mine).let { l -> l.map { (r, w) -> "Nobody suspected him, so he gave up.".substring(r) to w } })
        assertTrue(m.find("He gave it, up to the end.", mine).isEmpty()); assertTrue(m.find("A door.", Meet(words).mine(emptyList())).isEmpty())
        val (s, _) = m.example("whisper", stories.asSequence().flatMap { it.episodes.asSequence() }.flatMap { it.paragraphs.asSequence() }, 2000)!!
        assertTrue(s, m.find(s, m.mine(listOf("whisper"))).isNotEmpty() && s.length in 18..150); assertEquals(null, m.example("vlkoslak", sequenceOf("He was here."), 2000))
        val hard = words.hard("The reluctant ghost whispered something ghastly to the bewildered old gentleman, and he fainted at once.", 1500, setOf("ghost")); assertTrue("${hard.size}", hard.size in 1..2)
        assertTrue(words.hard("He was there and I saw him.", 1500, emptySet()).isEmpty())
    }

    @Test fun saidAloud() {
        fun say(line: String, heard: String) = Say.check(line, heard).let { h -> Say.places(line).filterIndexed { i, _ -> !h.ok[i] }.map { line.substring(it) } }
        assertEquals(emptyList<String>(), say("I don't know her, Mr Holt!", "i do not know her mister Holt")); assertEquals(listOf("painting"), say("Where is the painting now?", "where is the pain now"))
        assertEquals(emptyList<String>(), say("There are two of them.", "their are too of them")); assertEquals(5, Say.check("One two three four five", "").all); assertEquals(0, Say.check("One two", "").right)
        for (e in stories.flatMap { it.episodes }) { val l = Say.line(e.paragraphs, emptyList()); assertTrue("${e.title}: $l", l != null && Words.WORD.findAll(l).count() in 5..13 && e.paragraphs.any { l in it })
            val k = Say.keys(words, e.paragraphs, 2000, e.gloss.keys); assertTrue("${e.title}: $k", k.size in 3..5 && k.toSet().size == k.size) }
        assertEquals(setOf("steal"), Say.used(words, listOf("steal", "prank"), "Somebody stole it."))
    }

    @Test fun whyItIsSaidSo() {
        fun names(t: String, w: String) = Grammar.of(words, t, t.indexOf(w)).map { it.name }
        assertTrue("Past Perfect" in names("When he came, she had already gone home.", "gone")); assertTrue("Present Perfect" in names("You have never seen her before.", "seen"))
        assertTrue("Пассив" in names("The window was broken by a stone.", "broken")); assertTrue("Past Continuous" in names("The sun was shining on the river.", "shining"))
        assertTrue("used to" in names("He used to live here.", "used")); assertTrue(names("He was used to the noise.", "used").let { "be used to" in it && "used to" !in it })
        assertTrue(names("She was taller than her brother.", "than").any { "равнен" in it }); assertTrue(names("If I had known, I would have come.", "If").any { "Условие" in it })
        assertTrue(names("The old man sat in the garden.", "garden").isEmpty()); assertTrue(names("He took the key.", "took").single() == "Неправильный глагол")
        for (e in stories.flatMap { it.episodes }) for (p in e.paragraphs) for (m in Words.WORD.findAll(p)) { val n = Grammar.of(words, p, m.range.first); assertTrue(n.size <= 2 && n.all { it.said.isNotBlank() && it.why.length > 10 && it.said in p }) }
    }
}
