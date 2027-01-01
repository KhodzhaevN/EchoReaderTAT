package com.brahmadeo.supertonic.tts.bi

import com.brahmadeo.supertonic.tts.read.WordBook
import com.brahmadeo.supertonic.tts.read.Words
import com.brahmadeo.supertonic.tts.utils.Pace
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class HintsTest {
    private val dir = listOf("src/main/assets/read", "app/src/main/assets/read").map { File(it) }.first { it.isDirectory }
    private val words by lazy { File(dir, "ranks.txt").bufferedReader().useLines { Words(it) } }
    private val book by lazy { WordBook(File(dir, "dict.txt").readBytes()) }
    private val ph by lazy { File(dir, "phrasal.txt").bufferedReader().useLines { com.brahmadeo.supertonic.tts.read.Phrasal(it) } }
    private fun hints(t: String, ru: String?, known: Int = 1600, level: Int = Hinting.USUAL, gone: (String) -> Boolean = { false }) =
        Hinting.pick(words, book, t, known, level, ph, gone).mapNotNull { f -> Hinting.hint(book, f, ru, false, f.hit.range.first / t.length.toFloat()) }.associate { t.substring(it.range) to it }

    /** The meaning is the one the translated sentence speaks of, not the first in the dictionary. */
    @Test fun meaningOfThisSentence() {
        assertEquals("сундук", hints("He put the letter into the chest and locked it.", "Он положил письмо в сундук и запер его.", 900, Hinting.MANY)["chest"]?.tr?.first())
        assertEquals("грудь", hints("He felt a pain in his chest.", "Он почувствовал боль в груди.", 900, Hinting.MANY)["chest"]?.tr?.first())
        assertEquals("благоразумный", hints("asked a sensible mother of her little boy", "спросила благоразумная мать своего маленького сына")["sensible"]?.tr?.first())
        // two words of the translation fit: the one that stands where the word does
        assertEquals("рад", book.find("glad")!!.let { e -> val (s, j) = book.heard(e, "Я рад, что хоть кто-то на свете вполне счастлив", 0.05f)!!; e.senses[s].tr[j] })
    }

    /** Known words, names and words that explain themselves have no hint; the rarest come first when there are many. */
    @Test fun onlyWhatIsNeeded() {
        assertTrue(hints("The man went to the house and sat down at the table.", null).isEmpty())
        assertFalse("Utterson" in hints("Suddenly Utterson muttered something.", null)); assertTrue("muttered" in hints("Suddenly Utterson muttered something.", "Вдруг Аттерсон что-то пробормотал."))
        assertFalse("statue" in hints("There was a statue in the garden.", null))
        assertTrue(hints("He muttered something.", null, gone = { it == "mutter" }).isEmpty())
        val t = File(dir, "books/sherlock.txt").readLines().filter { it.length > 400 }.take(40)
        for (p in t) { val n = Words.WORD.findAll(p).count(); assertTrue(Hinting.pick(words, book, p, 1600, Hinting.USUAL, ph).count { !it.phrase } <= n / 10 + 1); assertTrue(Hinting.pick(words, book, p, 1600, Hinting.FEW, ph).size <= Hinting.pick(words, book, p, 1600, Hinting.MANY, ph).size) }
    }

    /** A verb and its particle are one word when they mean something of their own. */
    @Test fun phrases() {
        val h = hints("At last he gave up and went home.", "Наконец он сдался и пошёл домой."); assertEquals("сдаться", h["gave up"]?.tr?.first())
        assertEquals("уступить", hints("He gave up his seat to her.", "Он уступил ей место.")["gave up"]?.tr?.first())
        // (of many meanings none is heard: silence; of one only: it is that one)
        assertNull(hints("He gave it up.", null)["gave it up"]); assertEquals("лучше", hints("You had better go.", null)["had better"]?.tr?.first())
        // «she eclipses them all»: what the dictionary has must be of the same part of speech
        assertFalse(hints("In his eyes she weathercocks them all.", null).values.any { it.told })
    }

    /** The forms of a Russian word are one word, and another word is not one of them. */
    @Test fun russianForms() {
        fun same(a: String, b: String, pos: Char) = com.brahmadeo.supertonic.tts.read.Stem.keys(b).toSet().let { k -> com.brahmadeo.supertonic.tts.read.Stem.forms(a, pos).any { it in k } }
        for ((a, b, p) in listOf(Triple("держать", "держит", 'v'), Triple("поднять", "поднимет", 'v'), Triple("идти", "шла", 'v'), Triple("вырасти", "вырос", 'v'), Triple("сесть", "сядет", 'v'), Triple("бояться", "боюсь", 'v'), Triple("готовый", "готов", 'a'), Triple("злой", "зол", 'a'), Triple("угол", "угла", 'n'), Triple("сумка", "сумок", 'n'), Triple("тридцать", "тридцати", 'm'), Triple("ребёнок", "детей", 'n'))) assertTrue("$a $b", same(a, b, p))
        for ((a, b, p) in listOf(Triple("гореть", "гора", 'v'), Triple("сова", "совет", 'n'), Triple("бить", "билет", 'v'), Triple("стоять", "сто", 'v'), Triple("спать", "спина", 'v'), Triple("дать", "дата", 'v'))) assertFalse("$a $b", same(a, b, p))
    }

    /** Nothing crude shows itself unasked. */
    @Test fun decent() {
        for (w in listOf("guinea", "moon", "hinder", "drab", "black", "spook", "ass", "tart", "behind", "blow")) { val e = book.find(w)!!; assertFalse(w, Hinting.crude(e.senses[0].tr[0])); assertTrue(w, e.senses.flatMap { it.tr }.count { Hinting.crude(it) } <= 1) }
        assertTrue(Hinting.crude("проститутка")); assertFalse(Hinting.crude("суконный")); assertFalse(Hinting.crude("жидкий")); assertFalse(Hinting.crude("скучный"))
    }

    /** The word in quotes: what comes back between them is its translation here. */
    @Test fun quotes() {
        val s = "He put the chest down."; assertEquals("He put the \"chest\" down.", Hinting.quote(s, 11, 15))
        assertEquals("сундук", Hinting.unquote("Он поставил «сундук» на пол.")); assertEquals("сундук", Hinting.unquote("Он поставил \"Сундук\" на пол.")); assertNull(Hinting.unquote("Он поставил сундук.")); assertNull(Hinting.unquote("Он поставил «chest»."))
    }

    @Test fun fading() {
        assertEquals(listOf(0, 0, 0, 1, 1, 2), (0..5).map { Hints.stage(it) })
        val a = "gaze\t2\t100\nmutter\t5\t50"; val b = "gaze\t4\t90\nmutter\t1\t60\nwhisper\t1\t10"
        assertEquals("gaze\t2\t100\nmutter\t1\t60\nwhisper\t1\t10", Hints.merged(a, b)); assertEquals(Hints.merged(a, b), Hints.merged(b, a))
    }

    @Test fun wrongAnswers() { val e = book.find("weathercock")!!; val w = book.others(words, e, "флюгер", 'n', Random(1)); assertEquals(2, w.size); assertTrue("флюгер" !in w && w[0] != w[1]) }

    // ---- who is it ----
    @Test fun whoIsIt() {
        val hound = File(dir, "books/hound.txt").readLines().filter { it.isNotEmpty() && it[0] !in "#=~?>" }.joinToString("\n")
        val w = WhoIs.about(listOf("" to hound), hound.length * 7 / 10, "Barrymore")!!; assertTrue(w.times > 30); assertTrue("butler" in w.first!!.text || w.about.any { "butler" in it.text })
        // nothing from beyond the place reached
        val early = hound.indexOf("Barrymore") + 200; assertEquals(1, WhoIs.about(listOf("" to hound), early, "Barrymore")!!.times)
        assertNull(WhoIs.about(listOf("" to hound), 200, "Barrymore"))
        fun name(s: String, w: String, t: String = s) = s.indexOf(w).let { WhoIs.isName(words, s, it until it + w.length, t) }
        assertTrue(name("I saw Holmes there.", "Holmes")); assertTrue(name("Mr. Bell laughed.", "Bell")); assertFalse(name("The door opened.", "The")); assertFalse(name("Then he came.", "Then", "Then he came. It was then."))
        assertTrue(name("Holmes was silent.", "Holmes", "Holmes was silent. I looked at Holmes.")); assertFalse(name("I am here.", "I"))
    }

    // ---- how much and how fast ----
    @Test fun pace() {
        assertEquals(5, Pace.words("It's a well-known fact, sir")); assertEquals(0, Pace.words("... — !")); assertEquals(3, Pace.words("Он не пришёл."))
        assertEquals(0, Pace.step(200, 5_000)); assertEquals(2, Pace.step(200, 100_000)); assertEquals(1, Pace.step(20, 300_000)); assertEquals(1, Pace.step(2000, 15 * 60_000L))
        var v = 0f; var sum = 0; repeat(30) { v = Pace.next(v, sum, 120, 130f); sum += 120 }; assertEquals(130f, v, 0.5f)
        repeat(60) { v = Pace.next(v, sum, 120, 180f); sum += 120 }; assertTrue("$v", v > 165f)
        assertEquals("7 мин", Pace.time(7)); assertEquals("3 ч 20 мин", Pace.time(203)); assertEquals("12 ч", Pace.time(720))
        assertNull(Pace.like(500)); assertEquals("«Алису в Стране чудес»", Pace.like(27_000))
    }
}
