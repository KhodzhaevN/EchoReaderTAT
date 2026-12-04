package com.brahmadeo.supertonic.tts.utils

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Quotes and words: phrases the listener kept (★ while the voice reads, or a long press on the text)
 * and words kept from a double tap on a foreign word — per book, with the chapter they are from,
 * their translation and (a word) the phrase it was met in. One small JSON file in the app.
 */
object Quotes {
    /** [tr]: the translation ("" — not yet); [ex]: for a word, the phrase it was met in ("" — a phrase). */
    class Quote(val book: String, val chapter: String, val text: String, val at: Long, val tr: String = "", val ex: String = "") {
        val isWord: Boolean get() = ex.isNotEmpty()
    }

    private fun file(c: Context) = File(c.filesDir, "quotes.json")

    @Synchronized
    private fun all(c: Context): MutableList<Quote> = try {
        val a = JSONArray(file(c).takeIf { it.isFile }?.readText() ?: "[]")
        (0 until a.length()).mapTo(ArrayList()) { i ->
            val o = a.getJSONObject(i)
            Quote(o.optString("b"), o.optString("c"), o.optString("t"), o.optLong("at"), o.optString("tr"), o.optString("ex"))
        }
    } catch (_: Exception) { ArrayList() }

    @Synchronized
    private fun save(c: Context, list: List<Quote>) {
        val a = JSONArray()
        for (q in list) {
            val o = JSONObject().put("b", q.book).put("c", q.chapter).put("t", q.text).put("at", q.at)
            if (q.tr.isNotEmpty()) o.put("tr", q.tr)
            if (q.ex.isNotEmpty()) o.put("ex", q.ex)
            a.put(o)
        }
        val part = File(file(c).path + ".part")
        part.writeText(a.toString())
        if (!part.renameTo(file(c))) { part.copyTo(file(c), overwrite = true); part.delete() }
    }

    /** Keeps [text] (once: the same phrase or word of the same book is not kept twice). False if it was there. */
    fun add(c: Context, book: String, chapter: String, text: String, tr: String = "", ex: String = ""): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        val list = all(c)
        if (list.any { it.book == book && it.text == t }) return false
        list.add(Quote(book, chapter.trim().take(80), t, System.currentTimeMillis(), tr.trim(), ex.trim()))
        save(c, list)
        return true
    }

    /** The translation of a kept phrase / word, found later (in the background or on export). */
    fun setTranslation(c: Context, book: String, text: String, tr: String) {
        val t = text.trim()
        val v = tr.trim()
        if (v.isEmpty()) return
        var changed = false
        val out = all(c).map { q ->
            if (q.book == book && q.text == t && q.tr != v) { changed = true; Quote(q.book, q.chapter, q.text, q.at, v, q.ex) } else q
        }
        if (changed) save(c, out)
    }

    /** The quotes of [book], the latest first. */
    fun of(c: Context, book: String): List<Quote> = all(c).filter { it.book == book }.sortedByDescending { it.at }

    fun remove(c: Context, q: Quote) = save(c, all(c).filterNot { it.book == q.book && it.text == q.text && it.at == q.at })

    /**
     * [list] as a table (TSV, oldest first), in the layout of the user's word lists:
     * term, translation, example, its translation, kind, chapter number, and three columns left empty
     * (emoji, explanation in English, explanation in Russian). What is not translated yet is translated
     * here (offline after the first time). Call off the main thread.
     */
    suspend fun tsv(c: Context, list: List<Quote>): String {
        val clean = { s: String -> s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim() }
        val sb = StringBuilder()
        for (q in list.sortedBy { it.at }) {
            var tr = q.tr
            if (tr.isEmpty()) {
                tr = try { PhraseTranslator.translate(q.text, q.ex.ifEmpty { q.text }) } catch (_: Exception) { "" }
                if (tr.isNotEmpty()) setTranslation(c, q.book, q.text, tr)
            }
            val exTr = if (q.ex.isEmpty()) "" else try { PhraseTranslator.translate(q.ex) } catch (_: Exception) { "" }
            val kind = if (q.isWord) "" else "03_фразы"
            val chapter = Regex("\\d+").find(q.chapter)?.value ?: ""
            sb.append(listOf(q.text, tr, q.ex, exTr, kind, chapter, "", "", "").joinToString("\t") { clean(it) }).append('\n')
        }
        return sb.toString()
    }
}
