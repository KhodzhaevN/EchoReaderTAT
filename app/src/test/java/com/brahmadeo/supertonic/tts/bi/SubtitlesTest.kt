package com.brahmadeo.supertonic.tts.bi

import com.brahmadeo.supertonic.tts.utils.Subtitles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitlesTest {
    private fun said(t: String) = Subtitles.chapters(Subtitles.cues(t)).map { it.title to it.paragraphs.toList() }

    @Test fun srt() {
        val t = "\uFEFF1\r\n00:00:01,000 --> 00:00:03,000\r\n<i>I never thought</i>\r\nit would end\r\n\r\n2\r\n00:00:03,100 --> 00:00:05,000\r\nlike this.\r\n\r\n3\r\n00:00:09,000 --> 00:00:11,000\r\n- Where are you going?\r\n- Home.\r\n\r\n4\r\n00:00:12,000 --> 00:00:13,000\r\n[DOOR CREAKS]\r\n\r\n5\r\n00:10:20,500 --> 00:10:22,000\r\nJOHN: It is late.\r\n"
        assertEquals(listOf("0:00 – 10:00" to listOf("I never thought it would end like this.", "Where are you going?", "Home."), "10:00 – 20:00" to listOf("It is late.")), said(t))
    }

    @Test fun noEmptyLinesBetween() = assertEquals(listOf("0:00 – 10:00" to listOf("One. Two.")), said("1\n00:00:01,000 --> 00:00:02,000\nOne.\n2\n00:00:02,100 --> 00:00:03,000\nTwo.\n"))

    @Test fun rollingCaptions() {
        val t = "WEBVTT\nKind: captions\n\n00:00:00.000 --> 00:00:02.000 align:start\nso today<00:00:00.500><c> we</c>\n\n00:00:02.000 --> 00:00:04.000\nso today we\nare going to read\n\n00:00:04.000 --> 00:00:06.000\nare going to read\na book.\n"
        assertEquals("so today we are going to read a book.", said(t).single().second.joinToString(" "))
    }

    @Test fun ass() {
        val t = "[Script Info]\n[Events]\nDialogue: 0,0:00:01.00,0:00:02.50,Default,,0,0,0,,{\\an8}Hello,\\Nmy friend.\nDialogue: 0,0:00:00.00,0:00:09.00,Sign,,0,0,0,,{\\p1}m 0 0 l 100 0\n"
        assertEquals(listOf("Hello, my friend."), said(t).single().second)
    }

    @Test fun aLongFilm() {
        val b = StringBuilder(); for (i in 0 until 1200) { val s = i * 5; b.append("${i + 1}\n%02d:%02d:%02d,000 --> %02d:%02d:%02d,500\n".format(s / 3600, s / 60 % 60, s % 60, (s + 3) / 3600, (s + 3) / 60 % 60, (s + 3) % 60)).append("This is the line number $i of the film.\n\n") }
        val book = Subtitles.parse(b.toString(), "Film"); assertEquals("en", book.lang); assertEquals(10, book.chapters.size); assertTrue(book.chapters.all { c -> c.paragraphs.all { it.length < 400 } })
    }
}
