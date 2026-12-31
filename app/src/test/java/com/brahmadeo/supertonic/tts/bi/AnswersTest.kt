package com.brahmadeo.supertonic.tts.bi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the servers answer is somebody else's text: it is taken only in the shape it was asked for. */
class AnswersTest {
    private fun bad(f: () -> Unit) = try { f(); false } catch (_: NetError) { true }

    @Test fun google() {
        assertEquals(listOf("Привет", "Пока"), Interpreter.parseGoogle("[\"Привет\",\"Пока\"]", 2))
        assertEquals(listOf("Привет"), Interpreter.parseGoogle("[[\"Привет\",\"en\"]]", 1))
        assertEquals(listOf("Привет"), Interpreter.parseGoogle("[\"Привет\",\"de\"]", 1))
        assertTrue(bad { Interpreter.parseGoogle("<html>429</html>", 1) }); assertTrue(bad { Interpreter.parseGoogle("[\"а\"]", 2) }); assertTrue(bad { Interpreter.parseGoogle("[1,2]", 2) })
    }

    @Test fun languageModel() {
        assertEquals(listOf("Раз", "Два"), Ai.numbered("Вот:\n```json\n{\"1\": \"Раз\", \"2\": \"Два\"}\n```", 2))
        assertTrue(bad { Ai.numbered("{\"1\": \"Раз\"}", 2) }); assertTrue(bad { Ai.numbered("не знаю", 1) })
        assertEquals("Да", Ai.content("{\"choices\":[{\"message\":{\"content\":\"<think>м</think> Да\"}}]}"))
        assertTrue(bad { Ai.content("{\"error\":\"нет денег\"}") })
        assertEquals("Итог\nВажно: go\n• раз\n• два", Ai.plain("### Итог\n**Важно**: `go`\n* раз\n- два"))
        assertEquals("https://x.ru/v1/chat/completions", Ai.whole("https://x.ru/v1/")); assertEquals("", Ai.whole(""))
    }

    @Test fun theNumberOfAChapterIsNotAWord() { for (x in listOf("I", "IV.", " XII ")) assertTrue(x, Interpreter.ordinal(x)); for (x in listOf("I?", "Mix it", "I am", "Civil", "")) assertTrue(x, !Interpreter.ordinal(x)) }

    @Test fun troubleIsSaidPlainly() {
        assertEquals("Google не отвечает. Проверьте интернет.", Interpreter.said(Interpreter.AUTO, NetError(0, "x")))
        assertEquals("DeepL: месячный объём израсходован.", Interpreter.said(Interpreter.DEEPL, NetError(456, "x")))
        assertEquals("DeepL не принял ключ.", Interpreter.said(Interpreter.DEEPL, NetError(403, "x")))
    }

    @Test fun theKeyOfAKeptLine() {
        val a = TranslationStore.key("g>ru", "It is cold. "); assertEquals(a, TranslationStore.key("g>ru", "It is cold.")); assertTrue(a != TranslationStore.key("p>ru", "It is cold.")); assertEquals(45, a.length)
    }
}
