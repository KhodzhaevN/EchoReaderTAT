package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/** EchoReaderTAT: how an English book is helped along while it is read: chosen once, kept for every book. */
object Bi {
    /** The translation under every paragraph: not shown; shown; there, but covered until touched. */
    const val OFF = "off"; const val SHOWN = "shown"; const val COVERED = "covered"
    private const val PREFS = "Bilingual"
    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val mode = mutableStateOf(OFF)
    /** A word is explained by one touch (or, as before, by two). */
    val oneTouch = mutableStateOf(true)
    /** The words the reader most likely does not know are coloured. */
    val colour = mutableStateOf(false)
    /** The words of the reader's cards are underlined. */
    val mine = mutableStateOf(true)
    /** The beginning of every word is bold («bionic» reading). */
    val bold = mutableStateOf(false)
    /** A word looked up goes to the cards by itself. */
    val keep = mutableStateOf(false)
    private var loaded = false

    fun load(c: Context) {
        if (loaded) return
        loaded = true; val s = p(c)
        mode.value = s.getString("mode", OFF)?.takeIf { it == SHOWN || it == COVERED } ?: OFF
        oneTouch.value = s.getBoolean("one_touch", true); colour.value = s.getBoolean("colour", false); mine.value = s.getBoolean("mine", true)
        bold.value = s.getBoolean("bold", false); keep.value = s.getBoolean("keep", false); Hints.load(c); Phrases.load(c)
    }
    /** The settings came from a copy: they work at once. */
    fun again(c: Context) { synchronized(this) { sure.clear(); sureRead = false }; loaded = false; load(c); Hints.again(c); Phrases.again(c); sureSeq.value++ }
    fun setMode(c: Context, m: String) { mode.value = m; val e = p(c).edit().putString("mode", m); if (m != OFF) e.putString("last_mode", m); e.apply() }
    /** The button in the reader: on (as it was the last time) or off. */
    fun toggle(c: Context) = setMode(c, if (mode.value != OFF) OFF else p(c).getString("last_mode", SHOWN)?.takeIf { it == COVERED } ?: SHOWN)
    fun setOneTouch(c: Context, on: Boolean) { oneTouch.value = on; p(c).edit().putBoolean("one_touch", on).apply() }
    fun setColour(c: Context, on: Boolean) { colour.value = on; p(c).edit().putBoolean("colour", on).apply() }
    fun setMine(c: Context, on: Boolean) { mine.value = on; p(c).edit().putBoolean("mine", on).apply() }
    fun setBold(c: Context, on: Boolean) { bold.value = on; p(c).edit().putBoolean("bold", on).apply() }
    fun setKeep(c: Context, on: Boolean) { keep.value = on; p(c).edit().putBoolean("keep", on).apply() }

    // ---- the words the reader said they know: never marked again ----
    private val sure = HashSet<String>()
    val sureSeq = mutableStateOf(0)
    private var sureRead = false
    @Synchronized private fun sureAll(c: Context): HashSet<String> { if (!sureRead) { sureRead = true; p(c).getString("sure", "").orEmpty().split('\n').filterTo(sure) { it.isNotEmpty() } }; return sure }
    /** [base] — the dictionary form: «went» and «gone» are one word. */
    @Synchronized fun isSure(c: Context, base: String) = base.lowercase() in sureAll(c)
    @Synchronized fun setSure(c: Context, base: String, on: Boolean) { val s = sureAll(c); if (if (on) s.add(base.lowercase()) else s.remove(base.lowercase())) { p(c).edit().putString("sure", s.sorted().joinToString("\n")).apply(); sureSeq.value++ } }
    @Synchronized fun sureList(c: Context): List<String> = sureAll(c).sorted()

    /** The three lines about how to read here are shown once. */
    fun hinted(c: Context) = p(c).getBoolean("hinted", false)
    fun setHinted(c: Context) = p(c).edit().putBoolean("hinted", true).apply()

    /** A text in another language than Russian, in Latin letters: a translation under it makes sense. */
    fun foreign(text: String): Boolean { var lat = 0; var cyr = 0
        for (ch in text.take(6000)) if (ch in 'а'..'я' || ch in 'А'..'Я' || ch == 'ё') cyr++ else if (ch.isLetter() && ch.code < 0x250) lat++
        return lat >= 40 && cyr * 4 < lat }

    /** English prevails in the text: then the words have their dictionary, their sound and their grammar. */
    fun english(text: String): Boolean {
        var lat = 0; var other = 0
        for (ch in text.take(6000)) if (ch in 'a'..'z' || ch in 'A'..'Z') lat++ else if (ch.isLetter()) other++
        if (lat < 40 || other * 5 > lat) return false
        // Latin letters are not yet English: its small words tell
        val w = WORD.findAll(text.take(6000)).map { it.value.lowercase() }.toList()
        return w.size < 12 || w.count { it in SMALL } * 12 >= w.size
    }
    private val WORD = Regex("[A-Za-z]+")
    private val SMALL = setOf("the", "and", "of", "to", "a", "in", "is", "was", "he", "she", "it", "you", "that", "i", "his", "her", "for", "with", "they", "on", "are", "be", "at", "not", "have", "had", "this", "we", "but", "my")

    /** How many first letters of a word are bold. */
    fun boldOf(n: Int): Int = if (n <= 1) n else if (n <= 3) 1 else (n * 0.45f + 0.5f).toInt()
}
