package com.brahmadeo.supertonic.tts.bi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SentencesTest {
    private fun cut(t: String) = Sentences.of(t).map { t.substring(it) }

    @Test fun plain() = assertEquals(listOf("It is cold.", "Anna is at the bus stop!", "Is she?"), cut("It is cold. Anna is at the bus stop!  Is she? "))

    @Test fun namesAndShortWords() {
        assertEquals(listOf("Mr. Holmes met Dr. Watson in St. James Street.", "They talked."), cut("Mr. Holmes met Dr. Watson in St. James Street. They talked."))
        assertEquals(listOf("It was J. K. Smith, e.g. the first one.", "He left."), cut("It was J. K. Smith, e.g. the first one. He left."))
        assertEquals(listOf("He came at 5 p.m.", "The door was shut."), cut("He came at 5 p.m. The door was shut."))
        assertEquals(listOf("He came at 5 p.m. Tuesday."), cut("He came at 5 p.m. Tuesday."))
    }

    @Test fun talk() {
        assertEquals(listOf("“What is it?” he asked.", "“Nothing.”", "“Are you sure?”"), cut("“What is it?” he asked. “Nothing.” “Are you sure?”"))
        assertEquals(listOf("\"Stop!\" said Bill.", "\"Wait... what?\""), cut("\"Stop!\" said Bill. \"Wait... what?\""))
        assertEquals(listOf("“I saw him—” She stopped.", "“Where?”"), cut("“I saw him—” She stopped. “Where?”"))
    }

    @Test fun everyLetterIsKept() {
        val t = "Well... I don't know. “No!” he cried; “never.” It cost $3.50, i.e. nothing. No. 7 was empty."
        val r = Sentences.of(t)
        assertEquals(t.filterNot { it.isWhitespace() }, r.joinToString("") { t.substring(it) }.filterNot { it.isWhitespace() })
        for (k in 1 until r.size) assertTrue(r[k].first > r[k - 1].last)
        assertEquals("“No!” he cried; “never.”", t.substring(Sentences.at(r, t.indexOf("cried"))!!))
        assertTrue(Sentences.of("   ").isEmpty())
    }

    @Test fun aVeryLongSentenceIsCutAtItsBreaths() {
        val t = "It was the best of times, it was the worst of times; ".repeat(30).trim().trimEnd(';') + "."
        val r = Sentences.of(t)
        assertTrue(r.size > 1 && r.all { it.last - it.first < 700 })
        assertEquals(t.filterNot { it.isWhitespace() }, r.joinToString("") { t.substring(it) }.filterNot { it.isWhitespace() })
        assertEquals(1, Sentences.of("a".repeat(2000)).size)
    }

    @Test fun englishIsKnown() {
        assertTrue(Bi.english("It is cold, and it is raining. Anna is at the bus stop. She wants to go home."))
        assertFalse(Bi.english("Холодно, идёт дождь. Анна стоит на остановке. It is cold."))
        assertFalse(Bi.english("Il fait froid et il pleut. Anne attend son autobus depuis une heure; elle veut rentrer chez elle, mais personne ne vient."))
        assertFalse(Bi.english(""))
    }

    @Test fun boldLetters() { assertEquals(listOf(1, 1, 1, 2, 3, 4), listOf(1, 2, 3, 4, 6, 8).map { Bi.boldOf(it) }) }
}
