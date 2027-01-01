package com.brahmadeo.supertonic.tts.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.mutableStateListOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.brahmadeo.supertonic.tts.Cards
import com.brahmadeo.supertonic.tts.R
import com.brahmadeo.supertonic.tts.ui.MedalArt
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * EchoReaderTAT: the collection — which medals are earned, when, and what is still missing to the others.
 * The rules are in [AchCatalog]; here the numbers are gathered (listening time, cards, quotes, books) and a new
 * medal is given: over the page while the app is open ([pops]), as a notification while it is not.
 * A book's medals are kept with its other numbers ([BookAch]).
 */
object Achievements {
    /** [book]: the file name of the book the medal is of; null — of the reader's own collection. */
    class Got(val medal: Medal, val book: String?, val look: MedalArt.Look, val from: String, val at: Long)

    /** Medals just earned, waiting to be shown over the page. */
    val pops = mutableStateListOf<Got>()
    /** A screen of the app is on (set by [com.brahmadeo.supertonic.tts.TeraApp]). */
    @Volatile var front = false

    private fun p(c: Context) = c.getSharedPreferences("AchGlobal", Context.MODE_PRIVATE)

    fun sound(c: Context) = p(c).getBoolean("sound", true)
    fun setSound(c: Context, on: Boolean) = p(c).edit().putBoolean("sound", on).apply()

    /** id → when it was earned. */
    fun got(c: Context): Map<String, Long> = p(c).all.filterKeys { it.startsWith("got:") }
        .mapNotNull { (k, v) -> (v as? Long)?.let { k.substring(4) to it } }.toMap()

    /** Something that happens once (a date, an hour, a phrase repeated…): [id] of a medal with the metric «f:id». */
    fun flag(c: Context, id: String) {
        if (p(c).contains("got:$id")) return
        Thread { check(c.applicationContext, setOf(id)) }.start()
    }

    fun look(m: Medal, s: Series, locked: Boolean) =
        MedalArt.Look(s.shape, s.color, m.tier, if (locked && m.secret) "uncertainty" else m.icon, locked)

    /** The files the drawing needs (once a run). */
    fun prepare(c: Context) {
        if (!MedalArt.loaded) try { c.assets.open("ach/icons.txt").bufferedReader().useLines { MedalArt.load(it) } } catch (_: Exception) {}
    }

    // ------------------------------------------------------------------ the reader's numbers

    fun facts(c: Context, extra: Set<String> = emptySet()): Map<String, Float> {
        val f = HashMap<String, Float>()
        val st = GoalCoach.stats(c)
        f["min"] = st.totalMin.toFloat()
        f["streak"] = GoalCoach.bestStreak(c, st).toFloat()
        f["learnt"] = st.learnt.toFloat(); f["reviews"] = st.reviews.toFloat(); f["books"] = st.books.toFloat()
        f["combo"] = c.getSharedPreferences("LearnCards", 0).getInt("combo_best", 0).toFloat()
        val all = c.getSharedPreferences("ReadingTools", 0).all
        val today = LocalDate.now().toString()
        val days = all.filterKeys { it.startsWith("ms:") }.mapNotNull { (k, v) -> ((v as? Long) ?: 0L).takeIf { it >= 60_000L }?.let { k.substring(3) to (it / 60_000L).toInt() } }
        f["days"] = days.size.toFloat()
        f["bestday"] = (days.maxOfOrNull { it.second } ?: 0).toFloat()
        f["hours"] = all.filter { (k, v) -> k.startsWith("hr:") && ((v as? Long) ?: 0L) >= 60_000L }.keys.map { it.substringAfterLast(':') }.toSet().size.toFloat()
        f["phrases"] = Quotes.archive(c).count { !it.isWord }.toFloat()
        val b = BookAch.prefs(c)
        val done = all.filterKeys { it.startsWith("done:") }.values.flatMap { (it as? Set<*>) ?: emptySet<Any>() }.map { it.toString() }.toSet()
        f["genres"] = done.mapNotNull { b.getString("genre:$it", null) }.toSet().size.toFloat()
        val sets = b.all.filterKeys { it.startsWith("got:") }.values.map { (it as? Set<*>) ?: emptySet<Any>() }
        f["plat"] = sets.count { "plat" in it }.toFloat()
        val q = com.brahmadeo.supertonic.tts.read.ReadStore.quest(c)
        f["rooms"] = q.rooms.toFloat(); f["torch"] = q.best.toFloat(); f["stories"] = q.relics.size.toFloat(); f["guards"] = q.guards.toFloat()
        f["finds"] = q.bag.size.toFloat(); f["legend"] = q.bag.keys.count { com.brahmadeo.supertonic.tts.read.LootCatalog.byId[it]?.tier == Tier.LEGEND }.toFloat()
        f["gold"] = q.bag.values.count { com.brahmadeo.supertonic.tts.read.Loot.stars(it) == com.brahmadeo.supertonic.tts.read.Loot.STARS }.toFloat()
        val whole = try { c.assets.list("read/books").orEmpty().map { it.substringBefore('.') }.toSet() } catch (_: Exception) { emptySet() }
        f["whole"] = q.relics.count { it in whole }.toFloat()
        val got = got(c)
        f["medals"] = (got.size + sets.sumOf { it.size }).toFloat()
        // what happens by itself
        if (days.any { it.first != today && it.second == 42 }) f["f:s42"] = 1f
        val dates = days.mapNotNull { try { LocalDate.parse(it.first).toEpochDay() } catch (_: Exception) { null } }.sorted()
        if (dates.zipWithNext().any { (a, z) -> z - a > 30 }) f["f:prodigal"] = 1f
        for (id in extra) f["f:$id"] = 1f
        for (id in got.keys) f["f:$id"] = 1f
        return f
    }

    @Volatile private var checkedAt = 0L

    /** While the voice reads (every ~10 s): the moment's own medals at once, the rest once a minute. */
    fun onListened(c: Context) {
        try {
            val now = System.currentTimeMillis()
            val extra = HashSet(AchCatalog.flagsAt(LocalDateTime.now()))
            val pr = p(c)
            // the voice went on through midnight
            val last = pr.getLong("lastAt", 0L); val day = LocalDate.now().toEpochDay()
            if (last > 0L && now - last in 0..90_000L && pr.getLong("lastDay", day) == day - 1) extra += "midnight"
            pr.edit().putLong("lastAt", now).putLong("lastDay", day).apply()
            val lc = c.getSharedPreferences("LearnCards", 0)
            if (lc.getLong("one_day", -1L) == day && GoalCoach.minutesOn(c, LocalDate.now()) - lc.getInt("one_from", 0) >= 30) extra += "onemin"
            if (BookAch.booksToday(c) >= 3) extra += "juggle"
            extra.removeAll { pr.contains("got:$it") }
            if (extra.isEmpty() && now - checkedAt < 60_000L) return
            check(c, extra)
        } catch (_: Exception) {}
    }

    /** What is earned by now is given. */
    @Synchronized
    fun check(c: Context, extra: Set<String> = emptySet()) {
        try {
            checkedAt = System.currentTimeMillis()
            val pr = p(c)
            val first = !pr.contains("since")          // the collection opens: what was earned before is given at once, without a parade
            for (round in 0..1) {                       // (the medals for medals: after the others)
                val f = facts(c, extra)
                val got = got(c)
                val fresh = AchCatalog.GLOBAL.flatMap { s -> s.medals.map { s to it } }.filter { (_, m) -> m.id !in got && m.earned(f) }
                if (fresh.isEmpty()) break
                val now = System.currentTimeMillis()
                val e = pr.edit()
                for ((_, m) in fresh) e.putLong("got:${m.id}", now)
                e.putStringSet("unseen", pr.getStringSet("unseen", emptySet()).orEmpty() + fresh.map { it.second.id }).apply()
                if (!first) show(c, fresh.map { (s, m) -> Got(m, null, look(m, s, false), s.title, now) })
            }
            if (first) pr.edit().putLong("since", System.currentTimeMillis()).apply()
        } catch (e: Exception) { android.util.Log.w("Achievements", "check: ${e.message}") }
    }

    fun unseen(c: Context): Set<String> = p(c).getStringSet("unseen", emptySet()).orEmpty()
    fun markSeen(c: Context) = p(c).edit().remove("unseen").apply()

    // ------------------------------------------------------------------ showing a new one

    /** Over the page if the app is open, else a notification. Several at once: the rarest first, three at most. */
    fun show(c: Context, list: List<Got>) {
        if (list.isEmpty()) return
        prepare(c)
        val best = list.sortedByDescending { it.medal.tier }.take(3)
        if (front) pops.addAll(best) else best.forEachIndexed { i, g -> notify(c, g, if (i == 0) list.size - best.size else 0) }
    }

    private fun notify(c: Context, g: Got, more: Int) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = "echo_book_ach"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            nm.createNotificationChannel(NotificationChannel(ch, "Медали коллекции", NotificationManager.IMPORTANCE_DEFAULT))
        val pi = PendingIntent.getActivity(c, 7400,
            Intent(c, com.brahmadeo.supertonic.tts.LearnActivity::class.java)
                .putExtra("tab", 2).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text = "${g.medal.flavor}\n${g.from} · ${g.medal.tier.title}, +${g.medal.tier.points}" + if (more > 0) "\nИ ещё $more в коллекции" else ""
        val n = NotificationCompat.Builder(c, ch)
            .setSmallIcon(R.drawable.ic_stat_tera)
            .setLargeIcon(com.brahmadeo.supertonic.tts.ui.art.Medals.bitmap(c, 256, g.look))
            .setContentTitle("Новая медаль: ${g.medal.title}")
            .setContentText(g.medal.flavor)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try { NotificationManagerCompat.from(c).notify(("ach" + g.book + g.medal.id).hashCode(), n) } catch (_: SecurityException) {}
    }

    // ------------------------------------------------------------------ the collection as a whole

    /** Points of all the medals earned (the books' too) and their number. */
    fun points(c: Context): Pair<Int, Int> {
        var pts = 0; var n = 0
        for (id in got(c).keys) AchCatalog.globalById[id]?.let { pts += it.tier.points; n++ }
        val b = BookAch.prefs(c)
        for ((k, v) in b.all) if (k.startsWith("pts:")) pts += (v as? Int) ?: 0 else if (k.startsWith("got:")) n += (v as? Set<*>)?.size ?: 0
        return pts to n
    }

    /** The medals put on show: up to three keys («id» or «book|id»); none chosen — null. */
    fun showcase(c: Context): List<String> = p(c).getString("show", "").orEmpty().split('\n').filter { it.isNotEmpty() }
    fun toShowcase(c: Context, key: String): Boolean {
        val now = showcase(c)
        val next = if (key in now) now - key else (now + key).takeLast(3)
        p(c).edit().putString("show", next.joinToString("\n")).apply()
        return key in next
    }
}
