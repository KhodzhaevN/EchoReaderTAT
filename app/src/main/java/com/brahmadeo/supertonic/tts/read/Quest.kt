package com.brahmadeo.supertonic.tts.read

import com.brahmadeo.supertonic.tts.utils.Tier
import kotlin.random.Random

/**
 * EchoReaderTAT, «Подземелье библиотеки»: the rules of the game around reading. An episode read is a room passed.
 * Every room has a find; every fifth — a chest; after every tenth stands a guard, beaten with the reader's own words.
 * The torch is the app's one count of days in a row: a day is counted by an episode read or by the day's minutes
 * reached in the player ([light]); oil keeps it through a day missed. Nothing is ever taken away.
 */
data class Quest(
    val rooms: Int = 0, val guards: Int = 0, val torch: Int = 0, val best: Int = 0, val oil: Int = 1, val day: Long = 0, val today: Int = 0,
    val dry: Int = 0, val bag: Map<String, Int> = emptyMap(), val relics: Set<String> = emptySet(), val keys: Int = 0
) {
    /** The guard of the floor is waiting: ten more rooms were passed than guards beaten. */
    val guardWaits get() = rooms / FLOOR > guards
    val floor get() = rooms / FLOOR
    val depth get() = rooms * 3
    /** Rooms to the next chest, 1…5. */
    val toChest get() = CHEST - rooms % CHEST

    /** The torch as it is on [now] (day number): it goes out only when the missed days are more than the oil. */
    fun torchOn(now: Long): Int = if (torch == 0 || now - day - 1 <= oil) torch else 0
    fun todayOn(now: Long) = if (now == day) today else 0

    /** The day counts without a room: the day's minutes were heard or read elsewhere in the app. */
    fun light(now: Long): Quest {
        if (now <= day && torch > 0) return this
        val t = torchOn(now); val missed = if (t > 0) (now - day - 1).coerceAtLeast(0).toInt() else 0
        return copy(torch = t + 1, best = maxOf(best, t + 1), oil = oil - missed, day = now, today = 0)
    }

    class Room(val quest: Quest, val finds: List<Loot>, val chest: Boolean, val oil: Boolean, val saved: Int, val lit: Boolean)

    /** A room passed on [now]. [key]: the keeper's question was answered right — the finds are better. */
    fun pass(now: Long, key: Boolean, rnd: Random): Room {
        val first = now != day || torch == 0
        val missed = if (torch == 0 || now <= day) 0L else now - day - 1
        val saved = if (torchOn(now) > 0 && missed > 0) missed.toInt() else 0
        val t = if (!first) torch else torchOn(now) + 1
        val n = rooms + 1; val chest = n % CHEST == 0
        val got = ArrayList<Loot>(); var d = dry; val have = HashMap(bag)
        repeat(if (chest) 2 else 1) { i ->
            val l = LootCatalog.draw(rnd, have, key, atLeast = if (d >= DRY) Tier.EPIC else if (chest && i == 0) Tier.RARE else Tier.COMMON)
            d = if (l.tier >= Tier.EPIC) 0 else d + 1
            have[l.id] = (have[l.id] ?: 0) + 1; got += l
        }
        val o = oil - saved; val gives = chest && o < OIL
        return Room(copy(rooms = n, torch = t, best = maxOf(best, t), oil = if (gives) o + 1 else o, day = now, today = todayOn(now) + 1,
            dry = d, bag = have, keys = keys + if (key) 1 else 0), got, chest, gives, saved, first)
    }

    /** The guard is beaten: a find not lower than epic. */
    fun beat(rnd: Random): Pair<Quest, Loot> {
        val l = LootCatalog.draw(rnd, bag, true, atLeast = Tier.EPIC)
        return copy(guards = guards + 1, dry = 0, bag = bag + (l.id to (bag[l.id] ?: 0) + 1)) to l
    }

    fun encode() = listOf(rooms, guards, torch, best, oil, day, today, dry, keys, bag.entries.joinToString(",") { "${it.key}:${it.value}" }, relics.joinToString(",")).joinToString("|")

    companion object {
        const val FLOOR = 10; const val CHEST = 5; const val OIL = 3; const val DRY = 14
        fun decode(s: String?): Quest = try {
            val p = s!!.split('|'); fun i(k: Int) = p[k].toInt()
            Quest(i(0), i(1), i(2), i(3), i(4), p[5].toLong(), i(6), i(7), p[9].split(',').filter { ':' in it }.associate { it.substringBefore(':') to it.substringAfter(':').toInt() },
                p[10].split(',').filter { it.isNotEmpty() }.toSet(), i(8))
        } catch (_: Exception) { Quest() }
    }
}

/** The guard's fight: words with four answers each. */
class Fight(val questions: List<Ask>) {
    class Ask(val word: String, val phrase: String, val right: String, val options: List<String>)
    var at = 0; private set
    var hearts = HEARTS; private set
    val over get() = hearts == 0 || at >= questions.size
    val won get() = hearts > 0 && at >= questions.size
    fun answer(option: String): Boolean { val ok = option == questions[at].right; if (!ok) hearts--; if (hearts > 0) at++; return ok }

    companion object {
        const val HEARTS = 3; const val SIZE = 6
        /** [mine] — the reader's words (word, translation, phrase), the ones to repeat first; [other] — the stories' words, for the rest and for wrong answers. */
        fun make(mine: List<Triple<String, String, String>>, other: List<Triple<String, String, String>>, rnd: Random): Fight {
            fun clean(t: String) = t.substringBefore(';').substringBefore('(').trim().trimEnd('.').lowercase()
            val ask = (mine.take(SIZE) + other.shuffled(rnd)).map { Triple(it.first, clean(it.second), it.third) }
                .filter { it.second.isNotEmpty() && it.second.length <= 40 && !it.second.equals(it.first, true) }.distinctBy { it.first.lowercase() }.distinctBy { it.second }.take(SIZE)
            val pool = (mine + other).map { clean(it.second) }.filter { it.isNotEmpty() && it.length <= 40 }.distinct()
            return Fight(ask.map { a -> Ask(a.first, a.third, a.second, (pool.filter { it != a.second && !near(it, a.second) }.shuffled(rnd).take(3) + a.second).shuffled(rnd)) }.filter { it.options.size == 4 })
        }
        /** «красивый» and «красивая» are one answer, not two. */
        private fun near(a: String, b: String): Boolean { val n = minOf(a.length, b.length); return n >= 4 && a.commonPrefixWith(b).length >= maxOf(4, n - 2) }
    }
}
