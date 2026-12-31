package com.brahmadeo.supertonic.tts.utils

import android.content.Context
import android.os.SystemClock
import java.time.LocalDate

/**
 * EchoReaderTAT: how many words were read and how fast. The words of a day («w:ДАТА») are those read by eye and those heard; the
 * pace is told by the eye alone: the words between two places and the time between them. A page flipped through is not a page read.
 */
object Pace {
    private fun p(c: Context) = c.getSharedPreferences("ReadingTools", Context.MODE_PRIVATE)
    const val FAST = 420; const val SLOW = 25
    /** So many words must be measured before the pace is spoken of. */
    private const val SURE = 400

    /** The words of a text: runs of letters, an apostrophe or a hyphen inside does not part them. */
    fun words(t: CharSequence): Int { var n = 0; var on = false
        for (i in t.indices) { val ch = t[i]; val l = ch.isLetter() || on && (ch == '\'' || ch == '’' || ch == '-') && i + 1 < t.length && t[i + 1].isLetter(); if (l && !on) n++; on = l }
        return n }

    /** How a step from one place to the next is taken: 0 — flipped through, 1 — read, but the time says nothing (something else was done meanwhile), 2 — read in this time. */
    fun step(words: Int, ms: Long): Int { if (words <= 0 || ms <= 0) return 0; val v = words * 60_000L / ms; return if (v > FAST) 0 else if (v < SLOW || ms > 12 * 60_000L) 1 else 2 }
    /** The pace after [words] more read at [now] words a minute: a long step says more than a short one. */
    fun next(was: Float, sum: Int, words: Int, now: Float): Float { val k = (words / (if (sum < 1500) 600f else 2500f)).coerceIn(0.01f, 0.5f); return if (was <= 0f) now else was + (now - was) * k }

    @Synchronized fun step(c: Context, words: Int, ms: Long) {
        val k = step(words, ms); if (k == 0) return
        val s = p(c); val day = "w:" + LocalDate.now(); val e = s.edit().putInt(day, s.getInt(day, 0) + words)
        if (k == 2) { val sum = s.getInt("pace_of", 0); e.putFloat("pace", next(s.getFloat("pace", 0f), sum, words, words * 60_000f / ms)).putInt("pace_of", (sum + words).coerceAtMost(1_000_000)) }
        e.apply()
    }
    private var ear = 0; private var earAt = 0L
    /** A phrase said by the voice to its end. Written down once in a while, not every phrase. */
    @Synchronized fun heard(c: Context, phrase: String?) { if (phrase != null) ear += words(phrase); val now = SystemClock.elapsedRealtime()
        if (ear > 0 && (phrase == null || now - earAt > 15_000)) { val s = p(c); val day = "w:" + LocalDate.now(); s.edit().putInt(day, s.getInt(day, 0) + ear).apply(); ear = 0; earAt = now } }

    /** Words a minute, by eye; 0 — not known yet. */
    fun perMinute(c: Context): Int = p(c).let { if (it.getInt("pace_of", 0) < SURE) 0 else Math.round(it.getFloat("pace", 0f)) }
    fun minutes(c: Context, words: Int): Int? { val v = perMinute(c); return if (v < SLOW) null else (words + v - 1) / v }
    class Sum(val today: Int, val week: Int, val all: Int)
    fun sum(c: Context, now: LocalDate = LocalDate.now()): Sum { var t = 0; var w = 0; var a = 0; val from = now.minusDays(6).toString(); val today = now.toString()
        for ((k, v) in p(c).all) if (k.startsWith("w:") && v is Int) { val d = k.substring(2); a += v; if (d == today) t += v; if (d in from..today) w += v }
        return Sum(t, w, a) }

    /** «7 мин», «3 ч 20 мин» */
    fun time(min: Int): String = if (min < 60) "$min мин" else if (min < 600) "${min / 60} ч" + (if (min % 60 >= 5) " ${min % 60 / 5 * 5} мин" else "") else "${(min + 30) / 60} ч"

    /** A size one can imagine: the books of the catalogue (words in thousands). */
    private val SIZES = listOf(2.1f to "«Дары волхвов»", 3.5f to "«Счастливый принц»", 6f to "«Пёстрая лента»", 12f to "половину «Алисы в Стране чудес»", 26f to "«Алису в Стране чудес»", 32f to "«Машину времени»", 40f to "«Волшебника страны Оз»", 60f to "«Собаку Баскервилей»", 80f to "«Дориана Грея»", 105f to "«Приключения Шерлока Холмса»", 160f to "«Дракулу»", 260f to "«Собаку Баскервилей», «Дракулу» и «Машину времени»", 500f to "три больших романа")
    fun like(words: Int): String? = SIZES.lastOrNull { words >= it.first * 1000 }?.second
}

/** The eye going over a chapter by hand: each place it stops at is measured from the one before. */
class EyePace {
    private var said: List<String> = emptyList(); private var sums = IntArray(1); private var at = -1; private var since = 0L
    /** Grows with every chapter counted: what is shown of it is counted anew. */
    val seq = androidx.compose.runtime.mutableIntStateOf(0)
    private fun sum(all: List<String>) = IntArray(all.size + 1).also { for (i in all.indices) it[i + 1] = it[i] + Pace.words(all[i]) }

    /** Another chapter; what was left of the one before it was read too, if the time allows it. */
    fun open(c: Context, all: List<String>, i: Int) { rest(c); if (all !== said) { said = all; sums = sum(all); seq.intValue++ }; at = i.coerceIn(0, all.size); since = SystemClock.elapsedRealtime() }
    fun stop(c: Context) { rest(c); at = -1 }
    private fun rest(c: Context) { if (at < 0 || at >= said.size) return; val left = sums[said.size] - sums[at]; if (left in 1..700) Pace.step(c, left, SystemClock.elapsedRealtime() - since) }
    fun moved(c: Context, i: Int) { val now = SystemClock.elapsedRealtime(); if (at < 0 || i !in said.indices) { at = i; since = now; return }
        if (i > at) Pace.step(c, sums[i] - sums[at], now - since); if (i != at) { at = i; since = now } }
    /** The words from phrase [i] to the end of the chapter. */
    fun left(all: List<String>, i: Int): Int { if (all !== said || i !in all.indices) return 0; return sums[all.size] - sums[i] }
}
