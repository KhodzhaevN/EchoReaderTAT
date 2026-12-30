package com.brahmadeo.supertonic.tts.utils

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.brahmadeo.supertonic.tts.Cards
import com.brahmadeo.supertonic.tts.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * EchoReaderTAT: what keeps the reading going day after day.
 *  - A reminder at the reader's hour (20:00 by default) — only when the day does not count yet: the streak at stake,
 *    the cards waiting, or a word of encouragement (a different one each day).
 *  - «Goal reached» when the voice has read the day's minutes.
 *  - One count of days in a row for the whole app (the torch of «Читать», [com.brahmadeo.supertonic.tts.read.Quest]):
 *    a day counts by the goal reached or by an episode read.
 *  - Experience and levels: minutes read + cards repeated + books finished (the medals: [Achievements]).
 * The numbers come from ReadingTools (listening minutes by day) and the cards (LearnActivity).
 */
object GoalCoach {
    private const val CHANNEL = "echo_goal"
    private const val ID_REMIND = 7301
    private const val ID_DONE = 7302
    const val ACTION_REMIND = "com.brahmadeo.supertonic.tts.GOAL_REMIND"

    private fun p(c: Context) = c.getSharedPreferences("LearnCards", Context.MODE_PRIVATE)
    private fun reading(c: Context) = c.getSharedPreferences("ReadingTools", 0)

    // ------------------------------------------------------------------ settings

    fun remindOn(c: Context) = p(c).getBoolean("remind_on", true)
    fun remindHour(c: Context) = p(c).getInt("remind_hour", 20)
    fun setRemind(c: Context, on: Boolean, hour: Int) {
        p(c).edit().putBoolean("remind_on", on).putInt("remind_hour", hour).apply()
        schedule(c)
    }

    // ------------------------------------------------------------------ the numbers

    class Stats(
        val today: Int, val goal: Int, val streak: Int, val streakAtStake: Int, val due: Int,
        val words: Int, val learnt: Int, val totalMin: Int, val books: Int, val reviews: Int,
        val xp: Int, val level: Int, val levelFrom: Int, val levelTo: Int,
        /** Today counts already: by the minutes or by an episode. */
        val counted: Boolean = false
    )

    fun minutesOn(c: Context, d: LocalDate): Int = (reading(c).getLong("ms:$d", 0L).let { if (it in 1L..59_999L) 60_000L else it } / 60000L).toInt()      // half a minute is not a zero

    fun stats(c: Context): Stats {
        val goal = Cards.goal(c)
        val now = LocalDate.now()
        val today = minutesOn(c, now)
        // the streak with today (once it counts) and the one that today can still save
        val read = com.brahmadeo.supertonic.tts.read.ReadStore
        read.oneStreak(c) { byMinutes(c, goal) }
        if (today >= goal) read.light(c)
        val q = read.quest(c); val s = q.torchOn(read.today())
        val counted = q.torch > 0 && q.day == read.today()
        val atStake = if (counted) 0 else s
        val all = reading(c).all
        val totalMin = (all.filterKeys { it.startsWith("ms:") }.values.sumOf { (it as? Long) ?: 0L } / 60000L).toInt()
        val books = all.filterKeys { it.startsWith("done:") }.values.flatMap { (it as? Set<*>) ?: emptySet<Any>() }.distinct().size
        val cards = Cards.all(c)
        val todayDay = now.toEpochDay()
        val reviews = Cards.reviews(c)
        val xp = totalMin + reviews * 3 + books * 50 + cards.count { it.box >= Cards.LEARNT_BOX } * 10
        // level n starts at 50·(n−1)² XP: quick at first, slower later
        var level = 1
        while (50 * level * level <= xp) level++
        return Stats(today, goal, s, atStake, cards.count { it.isNew || it.due <= todayDay }, cards.size,
            cards.count { it.box >= Cards.LEARNT_BOX }, totalMin, books, reviews, xp, level,
            50 * (level - 1) * (level - 1), 50 * level * level, counted)
    }

    /** The days in a row with the goal reached by minutes alone, and the last of them: how it was counted before the one streak. */
    private fun byMinutes(c: Context, goal: Int): Pair<Int, Long> {
        val now = LocalDate.now(); val last = if (minutesOn(c, now) >= goal) now else now.minusDays(1)
        var s = 0; var d = last
        while (minutesOn(c, d) >= goal && s < 3650) { s++; d = d.minusDays(1) }
        return s to last.toEpochDay()
    }

    // ------------------------------------------------------------------ the best streak

    fun bestStreak(c: Context, st: Stats): Int {
        val best = maxOf(p(c).getInt("best_streak", 0), st.streak, com.brahmadeo.supertonic.tts.read.ReadStore.quest(c).best)
        if (best != p(c).getInt("best_streak", 0)) p(c).edit().putInt("best_streak", best).apply()
        return best
    }

    // ------------------------------------------------------------------ the words

    /** One line for the top of «Прогресс» and the reminder: what today's reading would give. */
    fun nudge(st: Stats): Pair<String, String> {
        val left = (st.goal - st.today).coerceAtLeast(0)
        return when {
            st.counted && st.streak > 1 -> "🔥 ${st.streak} ${days(st.streak)} подряд" to "Сегодняшний день засчитан."
            st.counted -> "День засчитан" to "Завтра он станет вторым подряд."
            st.streakAtStake > 0 -> "🔥 ${st.streakAtStake} ${days(st.streakAtStake)} подряд, не прерывайте" to
                "Хватит одной серии на три минуты. Или $left мин в плеере."
            st.due > 0 -> "📚 ${st.due} ${cardsWord(st.due)} ждут повторения" to "Пара минут — и слова останутся с вами надолго."
            else -> CHEERS[(LocalDate.now().dayOfYear) % CHEERS.size] to "До цели $left мин."
        }
    }

    private val CHEERS = listOf(
        "Каждая страница — шаг к свободному английскому",
        "20 минут в день — это 120 часов в год",
        "Мозг запоминает лучше понемногу, но каждый день",
        "Сегодняшнее чтение — завтрашнее понимание",
        "Чем больше слушаете, тем легче понимаете",
        "Одна глава сегодня — уже прогресс",
        "Привычка сильнее мотивации: просто начните",
        "Новые слова ждут вас в книге",
        "Маленький шаг каждый день — большой результат",
        "Слушайте — и английский станет вашим"
    )

    fun days(n: Int): String { val a = n % 10; val b = n % 100
        return when { a == 1 && b != 11 -> "день"; a in 2..4 && b !in 12..14 -> "дня"; else -> "дней" } }
    private fun cardsWord(n: Int): String { val a = n % 10; val b = n % 100
        return when { a == 1 && b != 11 -> "карточка"; a in 2..4 && b !in 12..14 -> "карточки"; else -> "карточек" } }

    // ------------------------------------------------------------------ a bigger goal, when the small one is easy

    /** After a week in a row the goal could grow: the next step, or null (not now / asked this week). */
    fun raiseTo(c: Context, st: Stats): Int? {
        if (st.streak < 7 || st.today < st.goal) return null
        val next = listOf(5, 10, 15, 20, 30, 45, 60).firstOrNull { it > st.goal } ?: return null
        val asked = p(c).getLong("raise_asked", -100L)
        if (LocalDate.now().toEpochDay() - asked < 7) return null
        return next
    }
    fun raiseAnswered(c: Context) = p(c).edit().putLong("raise_asked", LocalDate.now().toEpochDay()).apply()

    // ------------------------------------------------------------------ the month's recap

    class Recap(
        val month: java.time.YearMonth, val minutes: Int, val days: Int, val bestDay: Int, val bestDate: LocalDate?,
        val books: Int, val wordsAdded: Int, val wordsLearnt: Int, val timeOfDay: String, val topBook: String?, val topBookMin: Int
    )

    /** The months that have any reading, the latest first. */
    fun recapMonths(c: Context): List<java.time.YearMonth> =
        reading(c).all.keys.filter { it.startsWith("ms:") && it.length >= 10 }
            .mapNotNull { try { java.time.YearMonth.parse(it.substring(3, 10)) } catch (_: Exception) { null } }
            .distinct().sortedDescending()

    fun recap(c: Context, ym: java.time.YearMonth): Recap {
        val all = reading(c).all
        val pre = ym.toString()
        val days = all.filter { it.key.startsWith("ms:$pre-") }.mapNotNull { (k, v) ->
            val ms = (v as? Long) ?: return@mapNotNull null
            try { LocalDate.parse(k.substring(3)) to (ms / 60000L).toInt() } catch (_: Exception) { null }
        }
        val best = days.maxByOrNull { it.second }
        val books = all.filterKeys { it.startsWith("done:$pre") }.values.flatMap { (it as? Set<*>) ?: emptySet<Any>() }.distinct().size
        // when it is heard most: morning, day, evening or night
        val hours = IntArray(24)
        for ((k, v) in all) if (k.startsWith("hr:$pre:")) k.substringAfterLast(':').toIntOrNull()?.let { h ->
            if (h in 0..23) hours[h] += (((v as? Long) ?: 0L) / 1000L).toInt() }
        val parts = listOf("🌅 Утренний читатель" to (5..11), "☀️ Дневной читатель" to (12..17),
            "🌆 Вечерний читатель" to (18..22), "🦉 Ночной читатель" to ((23..23) + (0..4)))
        val tod = parts.maxByOrNull { (_, r) -> r.sumOf { hours[it] } }?.takeIf { (_, r) -> r.sumOf { hours[it] } > 0 }?.first ?: ""
        // the book heard most this month
        val bm = c.getSharedPreferences("BookAch", Context.MODE_PRIVATE).all
            .filterKeys { it.startsWith("bm:$pre:") }
            .mapValues { ((it.value as? Long) ?: 0L) / 60000L }
            .maxByOrNull { it.value }
        val start = ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val end = ym.plusMonths(1).atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val added = try { Quotes.archive(c).count { it.isWord && it.at in start until end } } catch (_: Exception) { 0 }
        return Recap(ym, days.sumOf { it.second }, days.count { it.second > 0 }, best?.second ?: 0, best?.first,
            books, added, p(c).getInt("learnt:$pre", 0), tod,
            bm?.key?.substringAfter("bm:$pre:")?.let { BookAch.titleOf(c, it) }, (bm?.value ?: 0L).toInt())
    }

    /** The recap as text, to share. */
    fun recapText(r: Recap): String {
        val name = r.month.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale("ru"))
            .replaceFirstChar { it.uppercase() }
        return buildString {
            append("📖 Мой $name ${r.month.year} в EchoReaderTAT\n")
            append("⏱ ${r.minutes / 60} ч ${r.minutes % 60} мин чтения, ${r.days} ${days(r.days)} с книгой\n")
            if (r.bestDay > 0) append("🔥 Лучший день: ${r.bestDay} мин\n")
            if (r.topBook != null) append("🏆 Книга месяца: ${r.topBook}\n")
            if (r.wordsAdded > 0) append("🧠 Новых слов: ${r.wordsAdded}, выучено: ${r.wordsLearnt}\n")
            if (r.books > 0) append("🎓 Дочитано книг: ${r.books}\n")
            if (r.timeOfDay.isNotEmpty()) append(r.timeOfDay)
        }
    }

    // ------------------------------------------------------------------ while the voice reads

    @Volatile private var scheduledThisRun = false

    /** Once per run of the app: the evening reminder set (it sets itself again each day). */
    fun ensureScheduled(c: Context) {
        if (scheduledThisRun) return
        scheduledThisRun = true
        try { schedule(c.applicationContext) } catch (_: Exception) {}
    }

    /** Called when listening minutes are written: the goal just reached — a «well done» once a day. */
    fun onListened(c: Context) {
        try {
            val today = LocalDate.now().toString()
            if (p(c).getString("celebrated", "") == today) return
            // cheap first: the minutes against the goal (the full numbers read the cards file)
            if (minutesOn(c, LocalDate.now()) < Cards.goal(c)) return
            com.brahmadeo.supertonic.tts.read.ReadStore.light(c)
            val st = stats(c)
            if (st.today < st.goal) return
            p(c).edit().putString("celebrated", today).apply()
            // reached with the day almost over: a medal of its own; the streak's medals — at once
            val now = java.time.LocalTime.now()
            Achievements.check(c, if (now.hour == 23 && now.minute >= 30) setOf("lastcall") else emptySet())
            val title = if (st.streak > 1) "🎉 Цель выполнена! 🔥 ${st.streak} ${days(st.streak)} подряд" else "🎉 Цель на сегодня выполнена!"
            val text = "${st.today} мин сегодня · уровень ${st.level}. Так держать!"
            notify(c, ID_DONE, title, text)
            // nothing to remind of tonight
            NotificationManagerCompat.from(c).cancel(ID_REMIND)
        } catch (_: Exception) {}
    }

    // ------------------------------------------------------------------ the reminder

    fun schedule(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(c, ID_REMIND, Intent(c, GoalReminder::class.java).setAction(ACTION_REMIND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.cancel(pi)
        if (!remindOn(c)) return
        var at = LocalDateTime.now().withHour(remindHour(c)).withMinute(0).withSecond(0).withNano(0)
        if (!at.isAfter(LocalDateTime.now())) at = at.plusDays(1)
        val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // a 15-minute window: no exact-alarm permission needed, the battery spared
        am.setWindow(AlarmManager.RTC_WAKEUP, ms, 15 * 60 * 1000L, pi)
    }

    internal fun remindNow(c: Context) {
        if (!remindOn(c)) return
        val st = stats(c)
        if (st.counted) return
        // the story itself calls, if one is begun
        com.brahmadeo.supertonic.tts.read.ReadStore.hook(c)?.let { (book, line) ->
            notify(c, ID_REMIND, line.ifEmpty { book }, "$book. Три минуты, и узнаете, что дальше." + if (st.streakAtStake > 1) " Уже ${st.streakAtStake} ${days(st.streakAtStake)} подряд." else "",
                com.brahmadeo.supertonic.tts.read.ReadActivity.intent(c, go = true))
            return
        }
        val (title, text) = nudge(st)
        notify(c, ID_REMIND, title, text)
    }

    private fun notify(c: Context, id: Int, title: String, text: String, to: Intent? = null) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Цель и серия", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Вечернее напоминание о цели дня и поздравления"
            })
        // a tap: into the app where it was left; the button: to «Учёба»
        val open = to?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: c.packageManager.getLaunchIntentForPackage(c.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val openPi = open?.let { PendingIntent.getActivity(c, id, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        val learnPi = PendingIntent.getActivity(c, id + 100,
            Intent(c, com.brahmadeo.supertonic.tts.LearnActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tera)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(0, "Учёба", learnPi)
            .build()
        try { NotificationManagerCompat.from(c).notify(id, n) } catch (_: SecurityException) {}
    }
}

/** The evening alarm (and the phone's start: the alarm set again). */
class GoalReminder : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        try {
            if (intent.action == GoalCoach.ACTION_REMIND) GoalCoach.remindNow(c)
            GoalCoach.schedule(c)
        } catch (_: Exception) {}
    }
}
