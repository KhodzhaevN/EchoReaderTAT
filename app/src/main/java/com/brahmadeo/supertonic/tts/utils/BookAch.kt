package com.brahmadeo.supertonic.tts.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.brahmadeo.supertonic.tts.R
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/**
 * EchoReaderTAT: funny achievements of each book — earned while it is read (the voice's minutes, the hour,
 * the days, the words and phrases kept from it, how far it is read). A new one comes as a notification;
 * all of them, earned and not, are in «Учёба» → «Книги».
 * The book is its file name (as the quotes and places keep it).
 */
object BookAch {
    class Ach(val id: String, val icon: String, val title: String, val hint: String)

    val ALL = listOf(
        Ach("first", "👋", "Привет, книга!", "Первые 5 минут с этой книгой"),
        Ach("word1", "🩸", "Первая кровь", "Первое слово из книги в «Мои слова»"),
        Ach("word10", "🐿️", "Белка-запасливка", "10 слов из этой книги"),
        Ach("word50", "🧹", "Пылесос словаря", "50 слов из этой книги"),
        Ach("quote5", "🦜", "Цитатник", "5 сохранённых фраз"),
        Ach("note", "🤔", "Философ", "Заметка к цитате"),
        Ach("owl", "🦉", "Сова", "Слушали после полуночи"),
        Ach("lark", "🐓", "Жаворонок", "Слушали до 7 утра"),
        Ach("binge", "🍿", "Ещё одну главу…", "Час с книгой за один день"),
        Ach("binge3", "🛋️", "Диван победил", "3 часа с книгой за один день"),
        Ach("loyal", "💍", "Верность", "5 дней подряд с этой книгой"),
        Ach("back", "🧟", "Восставший из пыли", "Вернулись к книге после недели перерыва"),
        Ach("hours3", "🏃", "Марафонец", "3 часа с книгой всего"),
        Ach("half", "⛰️", "Экватор", "Прочитана половина"),
        Ach("almost", "🏁", "Финишная прямая", "Прочитано 90 %"),
        Ach("done", "🎓", "А говорили — не осилит!", "Книга дочитана")
    )
    private val BY_ID = ALL.associateBy { it.id }

    private fun p(c: Context) = c.getSharedPreferences("BookAch", Context.MODE_PRIVATE)

    fun earned(c: Context, book: String): Set<String> = p(c).getStringSet("got:$book", emptySet()).orEmpty()
    fun minutes(c: Context, book: String): Int = (p(c).getLong("ms:$book", 0L) / 60000L).toInt()

    // ------------------------------------------------------------------ while the voice reads

    @Volatile private var lastCheck = 0L

    /** [ms] of the current book heard (called when ReadingTools writes the minutes down). */
    fun onListened(c: Context, ms: Long) {
        try {
            val path = BookSession.currentPath(c) ?: return
            val book = File(path).name
            val p = p(c)
            val today = LocalDate.now()
            val day = today.toEpochDay()
            val e = p.edit()
            val total = p.getLong("ms:$book", 0L) + ms
            e.putLong("ms:$book", total)
            // today's minutes with the book
            val td = p.getString("today:$book", "")?.split(',')
            val todayMs = (if (td?.getOrNull(0)?.toLongOrNull() == day) td.getOrNull(1)?.toLongOrNull() ?: 0L else 0L) + ms
            e.putString("today:$book", "$day,$todayMs")
            // the month's time with the book (the recap's «книга месяца»)
            val bm = "bm:" + today.toString().take(7) + ":" + book
            e.putLong(bm, p.getLong(bm, 0L) + ms)
            // the days in a row with it, and a return after a pause
            val last = p.getLong("last:$book", -1L)
            val fresh = HashSet<String>()
            if (last != day) {
                val run = if (last == day - 1) p.getInt("run:$book", 0) + 1 else 1
                e.putInt("run:$book", run).putLong("last:$book", day)
                if (run >= 5) fresh += "loyal"
                if (last >= 0 && day - last >= 7) fresh += "back"
            }
            e.apply()
            val hour = LocalTime.now().hour
            if (hour in 0..4) fresh += "owl"
            if (hour in 5..6) fresh += "lark"
            if (total >= 5 * 60_000L) fresh += "first"
            if (todayMs >= 60 * 60_000L) fresh += "binge"
            if (todayMs >= 3 * 60 * 60_000L) fresh += "binge3"
            if (total >= 3 * 60 * 60_000L) fresh += "hours3"
            // the words and how far: not every 10 s (they read files) — once a minute
            val now = System.currentTimeMillis()
            if (now - lastCheck > 60_000L) {
                lastCheck = now
                fresh += fromBook(c, book, path)
            }
            give(c, book, fresh)
        } catch (_: Exception) {}
    }

    /** The voice reached the book's end. */
    fun onFinished(c: Context, book: String) = try { give(c, book, setOf("done")) } catch (_: Exception) {}

    /** What the kept words, phrases, notes and the read share earn. */
    private fun fromBook(c: Context, book: String, path: String?): Set<String> {
        val out = HashSet<String>()
        val qs = Quotes.of(c, book)
        val words = qs.count { it.isWord }
        val phrases = qs.count { !it.isWord }
        if (words >= 1) out += "word1"
        if (words >= 10) out += "word10"
        if (words >= 50) out += "word50"
        if (phrases >= 5) out += "quote5"
        if (qs.any { it.note.isNotBlank() }) out += "note"
        val share = path?.let { BookProgress.savedShare(c, it) } ?: 0f
        if (share >= 0.5f) out += "half"
        if (share >= 0.9f) out += "almost"
        return out
    }

    /** Looked at from «Книги»: the words and share counted now (no waiting for the voice). */
    fun refresh(c: Context, book: String, path: String) = try { give(c, book, fromBook(c, book, path), quiet = true) } catch (_: Exception) {}

    private fun give(c: Context, book: String, ids: Set<String>, quiet: Boolean = false) {
        if (ids.isEmpty()) return
        val have = earned(c, book)
        val fresh = ids.filter { it !in have && it in BY_ID }
        if (fresh.isEmpty()) return
        p(c).edit().putStringSet("got:$book", have + fresh)
            .putStringSet("unseen", p(c).getStringSet("unseen", emptySet()).orEmpty() + fresh.map { "$book|$it" }).apply()
        if (!quiet) for (id in fresh.take(2)) notify(c, book, BY_ID.getValue(id))
    }

    /** «book|id» of achievements not yet seen in «Книги» (they pop there once). */
    fun unseen(c: Context): Set<String> = p(c).getStringSet("unseen", emptySet()).orEmpty()
    fun markSeen(c: Context) = p(c).edit().remove("unseen").apply()

    /** The library's name for the book (its file name if it is not in the library). */
    fun titleOf(c: Context, book: String): String =
        EbookManager.getRecentBooks(c).firstOrNull { File(it.path).name == book }?.let { EbookManager.displayTitle(c, it) }
            ?: book.substringBeforeLast('.')

    private fun notify(c: Context, book: String, a: Ach) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = "echo_book_ach"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(ch) == null)
            nm.createNotificationChannel(NotificationChannel(ch, "Ачивки книг", NotificationManager.IMPORTANCE_DEFAULT))
        val title = titleOf(c, book)
        val pi = PendingIntent.getActivity(c, 7400,
            Intent(c, com.brahmadeo.supertonic.tts.LearnActivity::class.java)
                .putExtra("tab", 2).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, ch)
            .setSmallIcon(R.drawable.ic_stat_tera)
            .setContentTitle("${a.icon} Ачивка: ${a.title}")
            .setContentText("$title — ${a.hint.replaceFirstChar { it.lowercase() }}")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try { NotificationManagerCompat.from(c).notify(("ach" + book + a.id).hashCode(), n) } catch (_: SecurityException) {}
    }
}
