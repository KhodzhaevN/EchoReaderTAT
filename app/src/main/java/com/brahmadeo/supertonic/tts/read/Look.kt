package com.brahmadeo.supertonic.tts.read

import android.content.Context
import com.brahmadeo.supertonic.tts.bi.Interpreter
import com.brahmadeo.supertonic.tts.bi.Sentences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * EchoReaderTAT: a word looked up. [range] — its place in the text (or of the phrase it belongs to: «gave up»), [said] — as it
 * stands there, [word] — its dictionary form, [main] — what it means in this sentence, [more] — what else it can mean.
 */
class Look(val range: IntRange, val said: String, val word: String, val ipa: String, val main: String, val more: List<String>,
    /** The phrasal verb or the expression it is, where its words stand, and what they mean one by one. */
    val phrase: Phrasal.Item? = null, val parts: List<IntRange> = listOf(range), val apart: String = "") {
    companion object {
        /**
         * The word at [at] of an English [text]. Its meanings come from the app's own dictionary, with no net; which of them is
         * meant here is told by the sentence translated on the phone: the meaning heard in the translation is the one.
         */
        suspend fun at(c: Context, text: String, at: IntRange): Look? = withContext(Dispatchers.Default) {
            val book = ReadStore.wordBook(c); val words = ReadStore.words(c)
            val ph = ReadStore.phrasal(c); val one = ph.of(text, at); val said = text.substring(at)
            // the phrase the word belongs to, by the rules of the list; what the dictionary alone would take for one («put on the table») is not
            val hits = if (one != null) listOf(WordBook.Hit(one.range, text.substring(one.range), one.item.entry), WordBook.Hit(at, said, book.of(words, said))) else book.hits(words, text, at).filter { it.entry == null || ' ' !in it.entry.word || ph.named(it.entry.word) == null }
            val some = hits.filter { it.entry != null }
            // one meaning only: nothing to choose from
            if (one != null && one.item.senses.size == 1) return@withContext phrase(book, words, hits[0], one, 0)
            some.firstOrNull()?.let { h -> if (h.entry!!.senses.size == 1 && some.size == 1) return@withContext of(h, 0) }
            val s = if (some.isEmpty()) "" else around(sentence(text, at.first), said); val ru = if (some.isEmpty()) null else russian(c, s)
            // (a phrase is far longer than its word: where in it the word stands helps to find it in the translation)
            val where = s.indexOf(said).let { if (it < 0 || s.indexOf(said, it + 1) >= 0) -1f else it / s.length.toFloat() }
            if (one != null) return@withContext phrase(book, words, hits[0], one, (if (ru == null) -1 else book.sense(one.item.entry, ru, where)).let { if (it >= 0) it else one.sense.coerceAtLeast(0) })
            if (ru != null) for (h in some) { val i = book.sense(h.entry!!, ru, where); if (i >= 0) return@withContext of(h, i) }
            // nothing told by the translation: by the word's place among the others («fearing» is what one does, not «страх»)
            some.firstOrNull()?.let { h -> val t = Words.WORD.findAll(text.substring(0, minOf(text.length, at.last + 60))).toList(); val k = t.indexOfFirst { it.range.first == at.first }
                val part = if (k < 0 || h.range != at) null else book.part(words, t, k); return@withContext of(h, h.entry!!.senses.indexOfFirst { it.pos == part }.coerceAtLeast(0)) }
            // not in the dictionary: a name, a rare word — the translator alone
            val t = try { Interpreter.one(c, said, "en", sentence(text, at.first)).lines[0]?.takeIf { it.isNotBlank() } } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            t?.let { Look(at, said, said, "", it, emptyList()) }
        }

        private fun phrase(book: WordBook, words: Words, h: WordBook.Hit, f: Phrasal.Found, i: Int): Look { val e = h.entry!!
            // «give: давать, up: вверх»: why the two together are a thing of their own
            val own = if (!f.item.verb) "" else f.item.words.mapIndexedNotNull { k, w -> if (w[0] in "$@*") null else w + (book.of(words, w)?.senses?.let { s -> s.firstOrNull { if (k == 0) it.pos == 'v' else it.pos == 'd' || it.pos == 'p' } ?: s.firstOrNull() }?.tr?.firstOrNull()?.let { ": $it" } ?: "") }.joinToString(", ")
            return Look(h.range, h.said, f.item.title, "", e.senses[i].line, e.senses.indices.filter { it != i }.map { e.senses[it].line }, f.item, f.parts, own) }
        private fun of(h: WordBook.Hit, i: Int): Look { val e = h.entry!!; return Look(h.range, h.said, e.word, e.ipa, e.senses[i].line, e.senses.indices.filter { it != i }.map { e.senses[it].line }.distinct().take(4)) }

        /** A word explained by the story itself ([tr]): the dictionary adds its sound and its other meanings. */
        suspend fun told(c: Context, text: String, at: IntRange, tr: String): Look = withContext(Dispatchers.Default) {
            val said = text.substring(at); val e = ReadStore.wordBook(c).let { b -> b.find(said.lowercase()) ?: b.of(ReadStore.words(c), said) }
            Look(at, said, said.lowercase(), e?.ipa.orEmpty(), tr, e?.senses.orEmpty().map { it.line }.filter { l -> l.split(", ").none { it in tr } }.distinct().take(3))
        }

        /** A word met in the player, with the [phrase] it is in. Null — the text is not English, or there is nothing to say. */
        suspend fun word(c: Context, word: String, phrase: String?): Look? = withContext(Dispatchers.Default) {
            val t = phrase?.takeIf { it.contains(word, true) } ?: word; val words = ReadStore.words(c); val all = Words.WORD.findAll(t).toList()
            if (all.isEmpty() || all.count { words.rank(it.value) != Words.UNKNOWN } * 10 < all.size * 6) return@withContext null
            val m = all.firstOrNull { it.value.equals(word, true) } ?: return@withContext null
            at(c, t, m.range)
        }

        /** The sentence in Russian; null — the translator is not there or thinks too long: the word is waited for by the finger. */
        private suspend fun russian(c: Context, s: String): String? = try { Interpreter.soon(c, s, 1500)?.takeIf { t -> t.any { it in 'а'..'я' } } } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        /** Cut as the translation under the paragraph is: then its translation is there already. */
        private fun sentence(text: String, at: Int): String { val a = text.lastIndexOf('\n', maxOf(0, at - 1)) + 1; val z = text.indexOf('\n', at).let { if (it < 0) text.length else it }
            val p = text.substring(a, z); return Sentences.at(Sentences.of(p), at - a)?.let { p.substring(it).trim() } ?: ReadStore.sentence(text, at) }

        /** Not more than a couple of lines around the word: a long sentence takes long. */
        private fun around(s: String, word: String): String {
            if (s.length <= 260) return s
            val i = s.indexOf(word).coerceAtLeast(0); val a = if (i < 130) 0 else s.indexOf(' ', i - 130) + 1; val b = if (i + 130 >= s.length) s.length else s.lastIndexOf(' ', i + 130)
            return s.substring(a, maxOf(b, minOf(s.length, i + word.length)))
        }
    }
}
