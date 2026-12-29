package com.brahmadeo.supertonic.tts.utils

import android.content.Context
import com.brahmadeo.supertonic.tts.Cards
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * EchoReaderTAT: every book's own medals. Here its numbers are kept while the voice reads (the minutes, the hours
 * and days, how far, the words and phrases kept from it); the set itself is made from the book ([BookLook],
 * [AchCatalog.book]) — chapters, names, its own words, its genre — and coloured by its cover.
 * The book is its file name (as the quotes and places keep it).
 */
object BookAch {
    internal fun prefs(c: Context) = c.getSharedPreferences("BookAch", Context.MODE_PRIVATE)
    private fun p(c: Context) = prefs(c)

    fun earned(c: Context, book: String): Set<String> = p(c).getStringSet("got:$book", emptySet()).orEmpty()
    fun minutes(c: Context, book: String): Int = (p(c).getLong("ms:$book", 0L) / 60000L).toInt()

    /** Different books heard today, three minutes or more each. */
    fun booksToday(c: Context): Int {
        val day = LocalDate.now().toEpochDay().toString()
        return p(c).all.count { (k, v) -> k.startsWith("today:") && v is String && v.substringBefore(',') == day && (v.substringAfter(',').toLongOrNull() ?: 0L) >= 180_000L }
    }

    // ------------------------------------------------------------------ the book's set

    /** A book as the collection shows it. */
    class Shelf(val book: String, val path: String, val title: String, val medals: List<Medal>, val got: Map<String, Long>,
                val facts: Map<String, Float>, val color: Int, val genre: Genre, val ready: Boolean) {
        val points get() = medals.filter { it.id in got }.sumOf { it.tier.points }
        val count get() = medals.count { it.id in got }
        /** 0 no frame yet, 1 bronze (a quarter of the set), 2 silver (a half), 3 gold (the book is finished), 4 platinum (all of it). */
        val frame get() = when { "plat" in got -> 4; "done" in got -> 3; count * 2 >= medals.size -> 2; count * 4 >= medals.size -> 1; else -> 0 }
        fun look(m: Medal, locked: Boolean) = lookOf(m, color, locked)
    }

    fun shapeOf(id: String) = when (id) {
        "act1", "act2", "half", "act4", "almost", "done" -> MedalShape.CREST
        "word1", "word10", "word50", "learn5", "own" -> MedalShape.SHIELD
        "g1", "g2" -> MedalShape.STAR
        "quote5", "note", "cast", "back" -> MedalShape.ROUND
        "plat" -> MedalShape.GEM
        else -> MedalShape.HEX
    }
    fun lookOf(m: Medal, color: Int, locked: Boolean) = com.brahmadeo.supertonic.tts.ui.MedalArt.Look(shapeOf(m.id), color, m.tier, m.icon, locked)

    /** The set with everything known of the book now. [look] true — the book is looked through first if it was not (slow). */
    fun shelf(c: Context, path: String, look: Boolean): Shelf {
        val book = File(path).name
        val info = if (look) BookLook.get(c, path) else BookLook.cached(c, book)
        val title = titleOf(c, book)
        val got = earned(c, book)
        val pr = p(c)
        val set = AchCatalog.book(title, info).toMutableList()
        if ("back" in got) set += AchCatalog.BACK
        set += AchCatalog.PLATINUM
        val genre = AchCatalog.packFor(title)?.genre ?: info?.genre ?: Genre.NOVEL
        if (info != null && pr.getString("genre:$book", null) != genre.name) pr.edit().putString("genre:$book", genre.name).apply()
        val f = facts(c, book, path, info, got)
        val open = set.filter { it.id != "plat" && it.id != "back" }
        f["all"] = open.count { it.id in got || it.earned(f) }.toFloat() / open.size
        val since = pr.getLong("ach_since", 0L)
        return Shelf(book, path, title, set, got.associateWith { pr.getLong("at:$book|$it", since) }, f,
            pr.getInt("color:$book", AchCatalog.genreColor(genre)), genre, info != null)
    }

    private fun facts(c: Context, book: String, path: String, info: BookTraits?, got: Set<String>): HashMap<String, Float> {
        val pr = p(c)
        val f = HashMap<String, Float>()
        fun min(k: String) = pr.getLong("$k:$book", 0L) / 60000f
        f["min"] = min("ms"); f["night"] = min("night"); f["morning"] = min("morn"); f["evening"] = min("eve"); f["weekend"] = min("wknd")
        f["sit"] = min("sitbest"); f["day"] = min("daybest"); f["days"] = pr.getInt("days:$book", 0).toFloat(); f["run"] = pr.getInt("runbest:$book", 0).toFloat()
        val qs = Quotes.of(c, book)
        val words = qs.filter { it.isWord }
        f["words"] = words.size.toFloat(); f["phrases"] = (qs.size - words.size).toFloat()
        f["notes"] = qs.count { it.note.isNotBlank() }.toFloat()
        val share = credit(c, book, path, info)
        f["share"] = share
        if (info != null) {
            f["names"] = info.names.count { it.second <= share }.toFloat()
            val w = words.map { it.text.trim().lowercase() }
            f["own"] = info.own.count { o -> w.any { it == o || it == o + "s" } }.toFloat()
        }
        if (words.isNotEmpty()) f["learnt"] = Cards.all(c).count { it.book == book && it.isWord && it.box >= Cards.LEARNT_BOX }.toFloat()
        for (id in got) f["f:$id"] = 1f
        if ("done" in got) f["done"] = 1f
        return f
    }

    /** How far is counted (see [AchCatalog.credit]); what was read before the collection counts whole. */
    @Synchronized
    private fun credit(c: Context, book: String, path: String, info: BookTraits?): Float {
        val pr = p(c)
        val place = BookProgress.savedShare(c, path) ?: 0f
        val now = System.currentTimeMillis()
        val had = pr.getFloat("far:$book", -1f)
        val v = if (had < 0f) (if (pr.getLong("ms:$book", 0L) >= 300_000L) place else minOf(place, 0.05f))
            else AchCatalog.credit(had, place, info?.chars ?: 300_000, now - pr.getLong("farAt:$book", now))
        pr.edit().putFloat("far:$book", v).putLong("farAt:$book", now).apply()
        return v
    }

    // ------------------------------------------------------------------ while the voice reads

    @Volatile private var lastCheck = 0L
    @Volatile private var looking = ""

    /** [ms] of the current book heard (called when ReadingTools writes the minutes down). */
    fun onListened(c: Context, ms: Long, of: String? = null) {
        try {
            val path = of ?: BookSession.currentPath(c) ?: return
            val book = File(path).name
            val p = p(c)
            val today = LocalDate.now()
            val day = today.toEpochDay()
            val now = System.currentTimeMillis()
            val e = p.edit()
            fun add(k: String) = e.putLong("$k:$book", p.getLong("$k:$book", 0L) + ms)
            add("ms")
            // today's minutes with the book
            val td = p.getString("today:$book", "")?.split(',')
            val todayMs = (if (td?.getOrNull(0)?.toLongOrNull() == day) td.getOrNull(1)?.toLongOrNull() ?: 0L else 0L) + ms
            e.putString("today:$book", "$day,$todayMs")
            if (todayMs > p.getLong("daybest:$book", 0L)) e.putLong("daybest:$book", todayMs)
            // the month's time with the book (the recap's «книга месяца»)
            val bm = "bm:" + today.toString().take(7) + ":" + book
            e.putLong(bm, p.getLong(bm, 0L) + ms)
            // in one go: a pause of up to three minutes does not break it
            val sit = (if (now - p.getLong("sitAt:$book", 0L) <= 180_000L + ms) p.getLong("sit:$book", 0L) else 0L) + ms
            e.putLong("sit:$book", sit).putLong("sitAt:$book", now)
            if (sit > p.getLong("sitbest:$book", 0L)) e.putLong("sitbest:$book", sit)
            // what part of the day and of the week
            val hour = LocalTime.now().hour
            if (hour >= 23 || hour < 5) add("night")
            if (hour in 5..9) add("morn")
            if (hour in 20..23) add("eve")
            if (today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY) add("wknd")
            if (!p.contains("start:$book")) e.putLong("start:$book", if (p.contains("last:$book")) 0L else day)
            // the days in a row with it, and a return after a pause
            val last = p.getLong("last:$book", -1L)
            val events = HashSet<String>()
            if (last != day) {
                val run = if (last == day - 1) p.getInt("run:$book", 0) + 1 else 1
                e.putInt("run:$book", run).putLong("last:$book", day).putInt("days:$book", p.getInt("days:$book", 0) + 1)
                if (run > p.getInt("runbest:$book", 0)) e.putInt("runbest:$book", run)
                if (last >= 0 && day - last >= 7) events += "back"
            }
            e.apply()
            if (hour in 0..4) events += "owl"
            if (hour in 5..6) events += "lark"
            events.removeAll(earned(c, book))
            // the words and how far: not every 10 s (they read files) — once a minute
            if (events.isNotEmpty() || now - lastCheck > 60_000L) {
                lastCheck = now
                val ready = BookLook.cached(c, book) != null
                give(c, path, events, ready)
                // the book not looked through yet: done aside, once
                if (!ready && looking != book) { looking = book; Thread { look(c.applicationContext, path) }.start() }
            }
        } catch (_: Exception) {}
        Achievements.onListened(c)
    }

    /** The book looked through and its cover's colour taken. */
    fun look(c: Context, path: String) {
        val book = File(path).name
        try {
            BookLook.get(c, path)
            if (!p(c).contains("color:$book")) kotlinx.coroutines.runBlocking { BookProgress.cover(c, path) }?.let { b ->
                val n = 40; val s = android.graphics.Bitmap.createScaledBitmap(b, n, n, true)
                val px = IntArray(n * n); s.getPixels(px, 0, n, 0, 0, n, n)
                CoverColor.of(px)?.let { p(c).edit().putInt("color:$book", it).apply() }
            }
        } catch (_: Throwable) {}
    }

    /** The voice reached the book's end. */
    fun onFinished(c: Context, book: String) {
        try {
            val path = BookSession.currentPath(c)?.takeIf { File(it).name == book }
                ?: EbookManager.getRecentBooks(c).firstOrNull { File(it.path).name == book }?.path ?: return
            p(c).edit().putFloat("far:$book", 1f).putLong("farAt:$book", System.currentTimeMillis()).apply()
            give(c, path, setOf("done"), true)
            val whole = p(c).getLong("start:$book", 0L) == LocalDate.now().toEpochDay() && p(c).getLong("ms:$book", 0L) >= 3_600_000L
            Achievements.check(c, if (whole) setOf("breath") else emptySet())
        } catch (_: Exception) {}
    }

    /** Looked at from the collection: counted now, without waiting for the voice; nothing pops over the page. */
    fun refresh(c: Context, path: String, look: Boolean): Shelf {
        if (look) look(c, path)
        try { give(c, path, emptySet(), BookLook.cached(c, File(path).name) != null, quiet = true) } catch (_: Exception) {}
        return shelf(c, path, false)
    }

    @Synchronized
    private fun give(c: Context, path: String, events: Set<String>, ready: Boolean, quiet: Boolean = false) {
        val book = File(path).name
        val pr = p(c)
        if (!pr.contains("ach_since")) pr.edit().putLong("ach_since", System.currentTimeMillis()).apply()
        // a book read before there was a collection: what it has earned already is put on the shelf without a parade
        val before = !pr.contains("far:$book") && pr.getLong("ms:$book", 0L) >= 300_000L
        val sh = shelf(c, path, false)
        val f = HashMap(sh.facts)
        for (id in events) { f["f:$id"] = 1f; if (id == "done") f["done"] = 1f }
        val set = if ("back" in events && sh.medals.none { it.id == "back" }) sh.medals + AchCatalog.BACK else sh.medals
        val fresh = set.filter { it.id !in sh.got && it.id != "plat" && it.earned(f) }.toMutableList()
        val have = sh.got.keys + fresh.map { it.id }
        // the platinum: only when the whole set is known
        if (ready && "plat" !in sh.got && set.all { it.id == "plat" || it.id == "back" || it.id in have }) fresh += AchCatalog.PLATINUM
        val pts = set.filter { it.id in have || it in fresh }.sumOf { it.tier.points }
        if (fresh.isEmpty()) { if (pr.getInt("pts:$book", -1) != pts) pr.edit().putInt("pts:$book", pts).apply(); return }
        val now = System.currentTimeMillis()
        val e = pr.edit().putStringSet("got:$book", have + fresh.map { it.id }).putInt("pts:$book", pts)
            .putStringSet("unseen", pr.getStringSet("unseen", emptySet()).orEmpty() + fresh.map { "$book|${it.id}" })
        for (m in fresh) e.putLong("at:$book|${m.id}", now)
        e.apply()
        if (!quiet && !before) Achievements.show(c, fresh.map { Achievements.Got(it, book, sh.look(it, false), sh.title, now) })
    }

    /** «book|id» of medals not yet seen in the collection (they pop there once). */
    fun unseen(c: Context): Set<String> = p(c).getStringSet("unseen", emptySet()).orEmpty()
    fun markSeen(c: Context) = p(c).edit().remove("unseen").apply()

    /** The library's name for the book (its file name if it is not in the library). */
    fun titleOf(c: Context, book: String): String =
        EbookManager.getRecentBooks(c).firstOrNull { File(it.path).name == book }?.let { EbookManager.displayTitle(c, it) }
            ?: book.substringBeforeLast('.')
}

/** The colour a cover is remembered by: the hue with the most weight, made deep enough for enamel; null — a grey cover. */
object CoverColor {
    fun of(px: IntArray): Int? {
        val w = FloatArray(24); val hs = FloatArray(24); val ss = FloatArray(24)
        for (c in px) {
            val r = (c shr 16 and 255) / 255f; val g = (c shr 8 and 255) / 255f; val b = (c and 255) / 255f
            val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val d = mx - mn
            if (mx < 0.15f || d < 0.12f) continue
            val s = d / mx
            val h = (when (mx) { r -> ((g - b) / d + 6f) % 6f; g -> (b - r) / d + 2f; else -> (r - g) / d + 4f }) * 60f
            val i = (h / 15f).toInt().coerceIn(0, 23)
            val k = s * mx
            w[i] += k; hs[i] += h * k; ss[i] += s * k
        }
        val i = w.indices.maxByOrNull { w[it] } ?: return null
        if (w[i] < px.size * 0.01f) return null
        return hsv(hs[i] / w[i], (ss[i] / w[i]).coerceIn(0.45f, 0.8f), 0.58f)
    }
    fun hsv(h: Float, s: Float, v: Float): Int {
        val c = v * s; val x = c * (1 - Math.abs((h / 60f) % 2 - 1)); val m = v - c
        val (r, g, b) = when ((h / 60f).toInt()) { 0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x); 3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x) }
        fun q(k: Float) = ((k + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (255 shl 24) or (q(r) shl 16) or (q(g) shl 8) or q(b)
    }
}
