package com.brahmadeo.supertonic.tts.utils

import android.content.Context
import java.time.LocalDate
import java.time.ZoneId

/**
 * EchoReaderTAT, «Гирлянда года»: every day with English lights a lamp. Nothing new is written down for it: the days are the
 * app's own minutes (the voice, the eyes, the episodes), so the lamps of the days before it are lit as well.
 */
class YearLights(
    val year: Int,
    /** Minutes of each day, from the first of January; 0 — no lamp. */
    val minutes: IntArray,
    /** Today's place in the year, from 1; 0 — another year. */
    val today: Int
) {
    val lamps = minutes.count { it > 0 }
    val total = minutes.sum()
    /** The brightest day: its place in the year, from 1; 0 — there was none. */
    val best = minutes.indices.maxByOrNull { minutes[it] }?.takeIf { minutes[it] > 0 }?.plus(1) ?: 0
    /** The longest row of lamps without a gap. */
    val row: Int = run { var most = 0; var n = 0; for (m in minutes) { n = if (m > 0) n + 1 else 0; most = maxOf(most, n) }; most }
    fun day(n: Int): LocalDate = LocalDate.ofYearDay(year, n)
    /** The lamps of a month, from its first day. */
    fun month(m: Int): IntArray { val from = LocalDate.of(year, m, 1).dayOfYear - 1; return minutes.copyOfRange(from, from + java.time.YearMonth.of(year, m).lengthOfMonth()) }

    /** What the year gave besides the days. */
    class Told(val episodes: Int, val words: Int, val learnt: Int, val books: Int, val book: String?, val bookMinutes: Int)

    companion object {
        private val DAY = Regex("""ms:(\d{4}-\d{2}-\d{2})""")

        /** [ms] — milliseconds by day, as the app keeps them («ms:2026-12-31»). A day with half a minute is a day. */
        fun of(year: Int, ms: Map<String, *>, now: LocalDate): YearLights {
            val out = IntArray(java.time.Year.of(year).length())
            for ((k, v) in ms) { val t = (v as? Long) ?: continue; if (t <= 0) continue; val d = DAY.matchEntire(k)?.let { try { LocalDate.parse(it.groupValues[1]) } catch (_: Exception) { null } } ?: continue
                if (d.year == year) out[d.dayOfYear - 1] = maxOf(1, (t / 60_000L).toInt()) }
            return YearLights(year, out, if (now.year == year) now.dayOfYear else 0)
        }

        private fun prefs(c: Context) = c.getSharedPreferences("ReadingTools", 0)
        fun of(c: Context, year: Int, now: LocalDate = LocalDate.now()) = of(year, prefs(c).all, now)
        /** The years that have lamps, and this one: the latest first. */
        fun years(c: Context, now: LocalDate = LocalDate.now()): List<Int> = (prefs(c).all.keys.mapNotNull { DAY.matchEntire(it)?.groupValues?.get(1)?.take(4)?.toIntOrNull() } + now.year).distinct().sortedDescending()

        fun told(c: Context, year: Int): Told {
            val zone = ZoneId.systemDefault(); val from = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli(); val to = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            val words = try { Quotes.archive(c).count { it.isWord && it.at in from until to } } catch (_: Exception) { 0 }
            val learnt = c.getSharedPreferences("LearnCards", 0).all.entries.sumOf { (k, v) -> if (k.startsWith("learnt:$year-")) (v as? Int) ?: 0 else 0 }
            val books = prefs(c).all.filterKeys { it.startsWith("done:$year-") }.values.flatMap { (it as? Set<*>) ?: emptySet<Any>() }.distinct().size
            // the book that had the most of the year's time
            val by = HashMap<String, Long>(); for ((k, v) in BookAch.prefs(c).all) if (k.startsWith("bm:$year-")) { val b = k.substringAfter(':').substringAfter(':'); by[b] = (by[b] ?: 0L) + ((v as? Long) ?: 0L) }
            val top = by.maxByOrNull { it.value }?.takeIf { it.value >= 600_000L }
            return Told(com.brahmadeo.supertonic.tts.read.ReadStore.episodes(c, year), words, learnt, books, top?.let { BookAch.titleOf(c, it.key) }, ((top?.value ?: 0L) / 60_000L).toInt())
        }
    }
}
