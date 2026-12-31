package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import com.brahmadeo.supertonic.tts.read.Words
import com.brahmadeo.supertonic.tts.utils.BookSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A sentence of the book and where it stands. [chapter] — the name of the chapter, or its number. */
class Said(val chapter: String, val text: String)
/**
 * EchoReaderTAT: who a name belongs to, in the words of the book itself and only of what has been read by now: nothing from further on.
 * [times] — how often the name was met before this place, [first] — where it came up, [about] — what was said of its owner, [last] —
 * where it was seen the last time (null — on this very page).
 */
class Who(val name: String, val times: Int, val first: Said?, val about: List<Said>, val last: Said?)

object WhoIs {
    private const val KIN = "father|mother|brother|sister|wife|husband|son|daughter|uncle|aunt|cousin|nephew|niece|grandfather|grandmother|friend|friends|doctor|captain|master|mistress|servant|maid|butler|housekeeper|king|queen|prince|princess|lord|lady|lawyer|teacher|professor|colonel|major|sergeant|inspector|detective|partner|clerk|girl|boy|man|woman|gentleman|child|dog|cat|horse|ship|town|village|city|house|river|island|castle"

    /**
     * [chapters] — the names and the texts of the chapters up to this one, of which only the first [upTo] letters have been read;
     * [name] — the word touched. Null — it was not met before.
     */
    fun about(chapters: List<Pair<String, String>>, upTo: Int, name: String): Who? {
        if (chapters.isEmpty() || name.length < 2) return null
        val n = Regex.escape(name)
        // (no regular expression over the whole text: Android copies it each time one is begun)
        fun whole(t: String, i: Int): Boolean { val b = t.getOrNull(i - 1); val e = t.getOrNull(i + name.length); return (b == null || !b.isLetter() && b != '-' && b != '\'' && b != '’') && (e == null || !e.isLetter() && e != '-') }
        val a = "(?:a|an|the|my|his|her|their|our|one of|your)"
        val rules = listOf(
            Regex("\\b$n,? (?:was|is|had been|has been|became) (?:$a)\\b") to 6,
            Regex("\\b$n,? (?:was|is) (?:not|still|only|now)\\b") to 3,
            // «Come, Watson, the game is afoot»: he is spoken to, not of
            Regex(", $n[,.!?]") to -4,
            Regex("\\b$n (?:the|a) (?:$KIN)\\b") to 6,
            Regex("\\b$n, (?:$a) [\\p{L} -]{2,60}") to 5,
            Regex("\\b(?:named|called|name was|name is|name of|known as|I am|I'm|this is|This is) (?:\\p{Lu}[\\p{L}.]* )?$n\\b") to 7,
            Regex("\\b(?:$KIN),? (?:\\p{Lu}[\\p{L}.]* )?$n\\b") to 5,
            Regex("\\b$n (?:was|looked|seemed) [\\p{Ll}-]+") to 2,
            Regex("\\b$n\\b[^.!?]{0,60}\\b(?:$KIN)\\b") to 2)
        class Met(val c: Int, val p: String, val text: String, val score: Int, val no: Int)
        val met = ArrayList<Met>(); var times = 0; var lastAt: Pair<Int, Int>? = null
        for ((c, ch) in chapters.withIndex()) { val t = if (c == chapters.lastIndex) ch.second.take(upTo) else ch.second
            var from = 0; var before = -1
            while (true) { val i = t.indexOf(name, from); if (i < 0) break; from = i + name.length
                if (!whole(t, i)) continue
                times++; lastAt = c to i
                // (a book holds some thousands of mentions of its hero: the first hundreds are enough to tell who he is)
                if (met.size > 400) continue
                val pa = t.lastIndexOf('\n', i) + 1; val pz = t.indexOf('\n', i).let { if (it < 0) t.length else it }; val para = t.substring(pa, pz)
                val r = Sentences.at(Sentences.of(para), i - pa) ?: continue; val at = pa + r.first; if (at == before) continue; before = at
                val s = para.substring(r).trim(); var score = rules.sumOf { (x, w) -> if (x.containsMatchIn(s)) w else 0 }
                if (s.length > 220) score -= 2; if (s.length > 340) score -= 4; if (s.length < 24) score -= 3; if (s[0] in "\"“‘'") score -= 1
                met += Met(c, ch.first, s, score, times) } }
        if (times == 0 || met.isEmpty()) return null
        val first = met[0]; val best = met.drop(1).filter { it.score >= 4 && it.text != first.text }.sortedByDescending { it.score * 10 - minOf(it.no, 60) / 6 }.take(2).sortedBy { it.no }
        // the last time: worth saying when it was long ago, in another chapter
        val last = lastAt?.takeIf { (c, _) -> c < chapters.lastIndex }?.let { met.lastOrNull { it.text != first.text && it !in best } }
        fun cut(s: String) = if (s.length <= 340) s else { val i = s.indexOf(name).coerceAtLeast(0); val a0 = if (i < 170) 0 else s.indexOf(' ', i - 170) + 1; val z = if (a0 + 330 >= s.length) s.length else s.lastIndexOf(' ', a0 + 330); (if (a0 > 0) "…" else "") + s.substring(a0, z) + (if (z < s.length) "…" else "") }
        return Who(name, times, Said(first.p, cut(first.text)), best.map { Said(it.p, cut(it.text)) }, last?.let { Said(it.p, cut(it.text)) })
    }

    /**
     * The word at [at] of [paragraph] is somebody's (or some place's) name: with a capital letter inside a sentence, or in no list of
     * words. At the beginning of a sentence every word has one: then it is seen by the rest of the chapter, [text].
     */
    fun isName(words: Words, paragraph: String, at: IntRange, text: String = paragraph): Boolean {
        val w = paragraph.substring(at); if (w.length < 2 || !w[0].isUpperCase() || w in NOT || w.drop(1).any { it.isUpperCase() } && w.length < 4) return false
        var i = at.first - 1; while (i >= 0 && (paragraph[i] == ' ' || paragraph[i] in "\"“”‘'(—–-")) i--
        val opens = i < 0 || paragraph[i] in ".!?…:"
        // «Mr. Utterson»: the point is not the end of a sentence
        val title = Regex("(?:Mr|Mrs|Ms|Dr|St|Miss|Sir|Lady|Lord|Captain|Colonel)\\.? $").containsMatchIn(paragraph.substring(0, at.first))
        if (title || !opens || words.rank(w) == Words.UNKNOWN) return true
        return Regex("[\\p{Ll},;] " + Regex.escape(w) + "(?![\\p{L}'’])").containsMatchIn(text) && !Regex("(?<![\\p{L}'’])" + Regex.escape(w.lowercase()) + "(?![\\p{L}'’])").containsMatchIn(text)
    }
    private val NOT = setOf("I", "I'm", "I'll", "I've", "I'd", "Mr", "Mrs", "Ms", "Dr", "Miss", "Sir", "Madam", "God", "Lord", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday", "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December", "English", "French", "German", "Russian", "American", "Christmas", "OK")

    // ---- the book open in the player ----
    @Volatile private var kept: Pair<String, List<BookSession.TitledChapter>>? = null
    /** [text] — the chapter on the screen, read up to [upTo]. */
    suspend fun inBook(c: Context, name: String, text: String, upTo: Int): Who? = withContext(Dispatchers.IO) {
        val path = BookSession.currentPath(c); val i = if (path == null) null else BookSession.indexOf(c, text)
        val before = if (path == null || i == null) emptyList() else { val all = kept?.takeIf { it.first == path }?.second ?: try { BookSession.chaptersWithTitles(c, path) } catch (_: Exception) { emptyList() }.also { if (it.isNotEmpty()) kept = path to it }; all.filter { it.index < i } }
        about(before.mapIndexed { k, x -> (x.title?.takeIf { it.isNotBlank() && it.length < 60 } ?: "глава ${k + 1}") to x.text } + ("" to text), upTo, name)
    }
    fun forget() { kept = null }
}
