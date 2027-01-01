package com.brahmadeo.supertonic.tts.read

import com.brahmadeo.supertonic.tts.bi.Phrases
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class PhrasalTest {
    private val dir = listOf("src/main/assets/read", "app/src/main/assets/read").map { File(it) }.first { it.isDirectory }
    private val ph by lazy { File(dir, "phrasal.txt").bufferedReader().useLines { Phrasal(it) } }
    private val course by lazy { File(dir, "phrasal_course.txt").bufferedReader().useLines { Phrases.tasks(it) } }
    /** The names of what is found; those clear from their words are in brackets. */
    private fun names(t: String) = ph.find(t).map { if (it.item.plain) "(${it.item.name})" else it.item.name }

    /** Together, apart, in any form; the words between stay out of it. */
    @Test fun found() {
        for ((t, n) in listOf("She gave up sugar last year." to "give up", "She put her coat on." to "put on", "He took his hat off and bowed." to "take off", "He picked the little boy up and smiled." to "pick up", "If you don't know it, look it up." to "look up", "They had made up their minds." to "make up \$ mind",
            "The light went out suddenly." to "go out", "It's over." to "be over", "I was about to leave." to "be about to", "We ran out of money." to "run out of", "What are you looking for?" to "look for", "He went on talking." to "go on", "The frog turned into a prince." to "turn into", "She was brought up by her aunt." to "bring up",
            "He woke up the next morning." to "wake up", "I saw through him" to "see through", "The garden was well looked after." to "look after", "She kept him company all day." to "keep * company", "He laid down his pen." to "lay down", "Pull yourself together!" to "pull @ together", "It's up to you." to "be up to", "He was right after all." to "after all"))
            assertEquals(t, listOf(n), names(t))
        val f = ph.find("He picked the little boy up.").single(); assertTrue(f.apart); assertEquals(listOf("picked", "up"), f.parts.map { "He picked the little boy up.".substring(it) })
    }

    /** With no translator the meaning is told by the words around, if they tell it. */
    @Test fun meaningByNeighbours() {
        fun m(t: String) = ph.find(t).first { it.item.verb }.let { if (it.sense < 0) "" else it.item.senses[it.sense][0] }
        for ((t, r) in listOf("The alarm went off." to "зазвонить", "The gun went off in his hand." to "выстрелить", "The plane took off at nine." to "взлететь", "He took his hat off." to "снять", "She turned down the radio." to "сделать тише", "She turned down his offer." to "отвергнуть", "He gave up smoking." to "бросать",
            "The war broke out in May." to "вспыхнуть", "I woke him up." to "разбудить", "She put out the candle." to "потушить", "He put out his hand." to "протянуть", "It turned out that he was right." to "оказаться", "He went off." to "")) assertEquals(t, r, m(t))
    }

    /** The same words, each by itself. */
    @Test fun notFound() {
        for (t in listOf("He put the book on the table.", "He put it on the table.", "He took it off the shelf.", "He ran out of the house.", "He came across the field.", "They turned down the lane.", "They turned into the street.", "He was carried out of the room.", "The evening came on a Sunday.", "The bridge was over the river.", "They took the initiative in promoting it.",
            "She turned on her creaking bed.", "It was too long for me.", "She was up to her chin in water.", "The doors led on to the garden."))
            assertEquals(t, emptyList<String>(), names(t).filter { it[0] != '(' })
        assertEquals(listOf("(come back)"), names("He came back.")); assertEquals(listOf("(lie down)"), names("He lay down on the bed."))
    }

    /** Every rule is read, every name has a meaning; nothing breaks at the edge of a text. */
    @Test fun list() {
        assertTrue(ph.size > 850); for (i in ph.items) { assertTrue(i.name, i.senses.isNotEmpty() && i.senses.all { s -> s.isNotEmpty() && s.all { it.isNotBlank() && it == it.trim() && it.all { c -> c in 'а'..'я' || c == 'ё' || c == ' ' || c == '-' || c == ',' } } }); assertFalse(i.title, i.title.any { it in "$@*" }) }
        for (i in ph.items) { val w = i.name.replace("$", "his").replace("@", "himself").replace("*", "him"); for (t in listOf(w, "He $w", "$w the", "to $w, and", "$w…", "«$w»")) ph.find(t) }
        for (t in listOf("", " ", "up", "give", "give up", "He gave up", "up up up", "on in out of")) ph.find(t)
    }

    /** On a page of a book they are met, and not at every word. */
    @Test fun inBooks() {
        for (b in listOf("sherlock", "alice", "hound")) { val p = File(dir, "books/$b.txt").readLines().filter { it.length > 60 && it[0] !in "#=~?>" }; val n = p.sumOf { Words.WORD.findAll(it).count() }; val k = p.sumOf { t -> ph.find(t).count { !it.item.plain } }; assertTrue("$b $k of $n", k * 1000 / n in 4..20) }
    }

    /** The exercise: every sentence has its verb by the same rules as a book, and no wrong particle is right. */
    @Test fun tasks() {
        assertTrue(course.size >= 150); assertEquals(course.size, course.map { it.name }.toSet().size)
        for (t in course) { assertTrue(t.name, t.name in ph.find(t.whole).map { it.item.name }); assertTrue(t.name, t.part in t.name.split(' ')); assertEquals(t.name, 3, (t.wrong - t.part).toSet().size); assertTrue(t.ru, t.ru.isNotBlank())
            // (with a wrong particle it must not become another verb of the same meaning: «gave in» for «gave up»)
            for (w in t.wrong) assertFalse("${t.name}, $w", ph.find(t.before + w + t.after).any { f -> f.item.verb && f.item.name != t.name && f.item.senses[0].any { it in ph.named(t.name)!!.senses[0] } }) }
    }

    @Test fun whatComesNext() {
        val seen = mapOf("give up" to Phrases.Seen(3, 0, 1, 100), "find out" to Phrases.Seen(0, 0, 2, 200), "shake off" to Phrases.Seen(7, 0, 0, 0))
        val n = Phrases.next(course, seen, 150, 10, Random(1)).map { it.name }; assertEquals(10, n.toSet().size)
        // due today; not due yet; met in the books, so the first of the new ones
        assertTrue("give up" in n); assertFalse("find out" in n); assertTrue("shake off" in n); assertTrue("go on" in n)
        // all is known and nothing is due: still ten, the nearest ones
        val all = course.associate { it.name to Phrases.Seen(1, 0, 4, 500) }; assertEquals(10, Phrases.next(course, all, 150, 10, Random(1)).size)
    }

    @Test fun twoPhones() {
        val a = "give up\t3\t100\t1\t50\ngo on\t9\t300\t0\t0"; val b = "give up\t5\t90\t2\t60\nlook for\t1\t10\t0\t0"
        assertEquals("give up\t5\t100\t2\t60\ngo on\t9\t300\t0\t0\nlook for\t1\t10\t0\t0", Phrases.merged(a, b)); assertEquals(Phrases.merged(a, b), Phrases.merged(b, a))
    }
}
