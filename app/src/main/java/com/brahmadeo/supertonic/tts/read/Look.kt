package com.brahmadeo.supertonic.tts.read

import android.content.Context
import com.brahmadeo.supertonic.tts.utils.PhraseTranslator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * EchoReaderTAT: a word looked up. [range] — its place in the text (or of the phrase it belongs to: «gave up»), [said] — as it
 * stands there, [word] — its dictionary form, [main] — what it means in this sentence, [more] — what else it can mean.
 */
class Look(val range: IntRange, val said: String, val word: String, val ipa: String, val main: String, val more: List<String>) {
    companion object {
        /**
         * The word at [at] of an English [text]. Its meanings come from the app's own dictionary, with no net; which of them is
         * meant here is told by the sentence translated on the phone: the meaning heard in the translation is the one.
         */
        suspend fun at(c: Context, text: String, at: IntRange): Look? = withContext(Dispatchers.Default) {
            val book = ReadStore.wordBook(c); val words = ReadStore.words(c)
            val hits = book.hits(words, text, at); val said = text.substring(at)
            val some = hits.filter { it.entry != null }
            // one meaning only: nothing to choose from
            some.firstOrNull()?.let { h -> if (h.entry!!.senses.size == 1 && some.size == 1) return@withContext of(h, 0) }
            val ru = if (some.isEmpty()) null else russian(around(ReadStore.sentence(text, at.first), said))
            if (ru != null) for (h in some) { val i = book.sense(h.entry!!, ru); if (i >= 0) return@withContext of(h, i) }
            some.firstOrNull()?.let { return@withContext of(it, 0) }
            // not in the dictionary: a name, a rare word — the translator alone
            val t = try { withTimeoutOrNull(20_000) { PhraseTranslator.translate(said, ReadStore.sentence(text, at.first)) } } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            t?.let { Look(at, said, said, "", it, emptyList()) }
        }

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

        /** The sentence in Russian; null — the translator is not there yet (its model comes at the first use) or thinks too long. */
        private suspend fun russian(s: String): String? = try { withTimeoutOrNull(1500) { PhraseTranslator.translate(s) }?.takeIf { t -> t.any { it in 'а'..'я' } } } catch (e: CancellationException) { throw e } catch (_: Exception) { null }

        /** Not more than a couple of lines around the word: a long sentence takes long. */
        private fun around(s: String, word: String): String {
            if (s.length <= 260) return s
            val i = s.indexOf(word).coerceAtLeast(0); val a = if (i < 130) 0 else s.indexOf(' ', i - 130) + 1; val b = if (i + 130 >= s.length) s.length else s.lastIndexOf(' ', i + 130)
            return s.substring(a, maxOf(b, minOf(s.length, i + word.length)))
        }
    }
}
