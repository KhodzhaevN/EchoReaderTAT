package com.brahmadeo.supertonic.tts.utils

import android.content.Context

/**
 * EchoReaderTAT: «Всего одна минута» — for the days when reading is not wanted. The sleep timer is set for
 * a minute (no fading: it is short), the voice stops at the end of a phrase, and the player asks:
 * «Ещё минутку?». Starting is the hard part; going on is easy.
 */
object OneMinute {
    private fun p(c: Context) = c.getSharedPreferences("LearnCards", Context.MODE_PRIVATE)

    /** Set when the minute is over (the service stopped the voice); the player shows its question. */
    val ended = androidx.compose.runtime.mutableStateOf(false)

    fun isArmed(c: Context) = p(c).getBoolean("one_min", false)

    /** [minutes] of listening, then the question. */
    fun start(c: Context, minutes: Int = 1) {
        val today = java.time.LocalDate.now()
        val e = p(c).edit().putBoolean("one_min", true)
        // (how long «one minute» grows into — a medal of its own: counted from the day's first one)
        if (p(c).getLong("one_day", -1L) != today.toEpochDay()) e.putLong("one_day", today.toEpochDay()).putInt("one_from", GoalCoach.minutesOn(c, today))
        e.apply()
        ended.value = false
        SleepTimer.set(c, minutes, remember = false)
    }

    /** The sleep timer stopped the voice: if it was our minute — the question. */
    fun onStopped(c: Context) {
        if (!isArmed(c)) return
        p(c).edit().putBoolean("one_min", false).apply()
        ended.value = true
    }

    fun dismiss() { ended.value = false }
}
