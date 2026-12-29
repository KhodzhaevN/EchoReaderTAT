package com.brahmadeo.supertonic.tts.read

import android.content.Context
import com.brahmadeo.supertonic.tts.Cards
import com.brahmadeo.supertonic.tts.utils.BookPositions
import com.brahmadeo.supertonic.tts.utils.BookSession
import com.brahmadeo.supertonic.tts.utils.EbookManager
import com.brahmadeo.supertonic.tts.utils.EbookParser
import com.brahmadeo.supertonic.tts.utils.Quotes
import com.brahmadeo.supertonic.tts.utils.ReadingTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/** One episode ready to be read: of a story of the app or of the reader's own book. */
class Piece(
    /** «s:<story>» or «b:<path>» */
    val key: String, val book: String, val number: Int, val total: Int, val name: String, val paragraphs: List<String>,
    val gloss: Map<String, String>, val question: Question?, val hook: String, val story: Story?,
    internal val chapter: Int = -1, internal val next: Triple<Int, Float, String>? = null
) {
    val last get() = if (story != null) number == total else next == null
    val words by lazy { paragraphs.sumOf { p -> Words.WORD.findAll(p).count() } }
    val minutes get() = Episode.minutesOf(words)
}

/** EchoReaderTAT, «Читать»: what is kept between the readings — the game, the stock of words, the places. */
object ReadStore {
    const val PREFS = "ReadQuest"
    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun today(): Long = LocalDate.now().toEpochDay()

    // ------------------------------------------------------------------ what comes with the app

    @Volatile private var words: Words? = null
    @Volatile private var stories: List<Story>? = null
    private val lock = Mutex()

    suspend fun words(c: Context): Words = words ?: withContext(Dispatchers.IO) { lock.withLock { words ?: c.assets.open("read/ranks.txt").bufferedReader().useLines { Words(it) }.also { words = it } } }
    /** The stories, the easy ones first. */
    suspend fun stories(c: Context): List<Story> = stories ?: withContext(Dispatchers.IO) { lock.withLock { stories ?: load(c).also { stories = it } } }
    private fun load(c: Context) = c.assets.list("read/stories").orEmpty().filter { it.endsWith(".txt") }.mapNotNull { f ->
        try { c.assets.open("read/stories/$f").bufferedReader().useLines { StoryParser.parse(f.removeSuffix(".txt"), it) } } catch (_: Exception) { null } }
        .sortedWith(compareBy({ it.level }, { ORDER.indexOf(it.id).let { i -> if (i < 0) 99 else i } }, { it.title }))
    private val ORDER = listOf("last_bus", "going_down", "dangerous_game", "signalman")

    /** How hard a story is: counted once a run. */
    private val mixes = HashMap<String, Words.Mix>()
    suspend fun mix(c: Context, s: Story): Words.Mix { val w = words(c); return withContext(Dispatchers.Default) { synchronized(mixes) { mixes.getOrPut(s.id) { w.mix(s.episodes.joinToString("\n") { it.paragraphs.joinToString("\n") }) } } } }

    class Advice(val need: Int, val title: String, val by: String, val kind: String, val why: String)
    suspend fun advice(c: Context): List<Advice> = withContext(Dispatchers.IO) { c.assets.open("read/books.txt").bufferedReader().useLines { l ->
        l.filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { val x = it.split('|'); if (x.size == 5) Advice(x[0].toInt(), x[1], x[2], x[3], x[4]) else null }.toList() } }

    // ------------------------------------------------------------------ the reader

    fun quest(c: Context): Quest = Quest.decode(p(c).getString("quest", null))
    fun started(c: Context) = p(c).contains("quest")
    private fun keep(c: Context, q: Quest) = p(c).edit().putString("quest", q.encode()).apply()

    /** The stock of words; before the test — as the materials of the app are meant for (A2). */
    fun known(c: Context): Int = p(c).getInt("known", Stock.of("A2"))
    fun tested(c: Context) = p(c).contains("known")
    fun setKnown(c: Context, n: Int) = p(c).edit().putInt("known", n).apply()

    fun size(c: Context) = p(c).getInt("size", 19)
    fun setSize(c: Context, s: Int) = p(c).edit().putInt("size", s.coerceIn(15, 28)).apply()

    /** Episodes of the story read so far. */
    fun read(c: Context, story: String) = p(c).getInt("st:$story", 0)
    fun current(c: Context): String? = p(c).getString("cur", null)
    /** The book the next room is in. [line] — what waits there, if it is known already. */
    fun choose(c: Context, key: String, book: String, line: String) { if (key != current(c)) { p(c).edit().putString("cur", key).putString("hook", book + "\n" + line).apply(); HookWidget.refresh(c) } }

    /** The line that waits where the reading stopped: for the library, the reminder and the widget. (the book, the line) */
    fun hook(c: Context): Pair<String, String>? = p(c).getString("hook", null)?.takeIf { '\n' in it }?.let { it.substringBefore('\n') to it.substringAfter('\n') }
    fun roomsToday(c: Context) = quest(c).todayOn(today())

    // ------------------------------------------------------------------ the next episode

    suspend fun piece(c: Context, key: String): Piece? = withContext(Dispatchers.IO) { try { if (key.startsWith("s:")) ofStory(c, key.substring(2)) else ofBook(c, key.substring(2)) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Read", "piece: ${e.message}"); null } }

    private suspend fun ofStory(c: Context, id: String, at: Int = -1): Piece? {
        val s = stories(c).firstOrNull { it.id == id } ?: return null
        val n = (if (at >= 0) at else read(c, id)).takeIf { it < s.episodes.size } ?: 0           // read to the end: from the beginning again
        val e = s.episodes[n]
        return Piece("s:$id", s.title, n + 1, s.episodes.size, e.title, e.paragraphs, s.gloss(n), e.question, e.hook, s)
    }
    /** An episode of a story read before, to be looked at again. */
    suspend fun again(c: Context, id: String, n: Int): Piece? = ofStory(c, id, n)

    /** The place in an own book is the player's place too: one may read by eye and go on listening. */
    private suspend fun ofBook(c: Context, path: String): Piece? {
        val f = File(path); if (!f.isFile || BookSession.isPdf(path)) return null
        val parser = EbookParser(c); val pub = parser.openPublication(f).getOrNull() ?: return null
        try {
            val order = pub.readingOrder
            suspend fun text(i: Int) = parser.extractText(pub, order[i]).getOrNull()?.trim()?.takeIf { it.length >= BookSession.MIN_CHAPTER_CHARS }
            val pos = BookPositions.get(c, f.name)
            var ch = pos?.chapter?.coerceIn(order.indices) ?: 0
            var t = text(ch); var off = if (t != null && pos != null) BookPositions.offsetIn(t, pos) else 0
            // the chapter is over (or a cover, a title page): the next one with words
            while (t == null || off > 0 && t.length - off < 120) { ch++; if (ch !in order.indices) return null; t = text(ch); off = 0 }
            val parts = Episodes.split(t); if (parts.isEmpty()) return null
            val k = parts.indexOfLast { it.first <= off + 40 }.coerceAtLeast(0)
            val body = t.substring(maxOf(parts[k].first, if (off - parts[k].first > 300) t.lastIndexOf('\n', off).coerceAtLeast(parts[k].first) else 0), parts[k].last + 1)
            var next: Triple<Int, Float, String>? = null; var hook = ""
            if (k < parts.lastIndex) { val a = parts[k + 1].first; next = Triple(ch, a.toFloat() / t.length, t.substring(a).take(60)); hook = Episodes.opening(t, a) }
            else { var i = ch + 1; while (i in order.indices) { val x = text(i); if (x != null) { next = Triple(i, 0f, x.take(60)); hook = Episodes.opening(x, x.indexOf('\n').let { n -> if (n in 1..80) n else 0 }); break }; i++ } }
            val lines = body.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            val head = lines.firstOrNull()?.takeIf { off <= 0 && k == 0 && it.length <= 70 && lines.size > 1 }
            val title = EbookManager.getRecentBooks(c).firstOrNull { it.path == path }?.let { EbookManager.displayTitle(c, it) } ?: f.nameWithoutExtension
            return Piece("b:$path", title, k + 1, parts.size, head ?: "", if (head != null) lines.drop(1) else lines, emptyMap(), null, hook, null, ch, next)
        } finally { try { pub.close() } catch (_: Throwable) {} }
    }

    // ------------------------------------------------------------------ an episode is read

    class Looked(val word: String, val tr: String, val phrase: String)
    class Done(val room: Quest.Room, val before: Quest, val known: Int, val grew: Int, val finished: Story?)

    /** The room is passed: the place moves on, the finds are given, the stock of words is corrected. Off the screen's thread. */
    suspend fun done(c: Context, x: Piece, key: Boolean, looked: List<Looked>): Done = withContext(Dispatchers.IO) {
        val w = words(c); val before = quest(c)
        val room = before.pass(today(), key, Random.Default)
        var q = room.quest; val e = p(c).edit()
        val s = x.story; var finished: Story? = null
        if (s != null) {
            val was = read(c, s.id)
            if (x.number > was || was >= x.total) e.putInt("st:${s.id}", x.number)
            if (x.last) { if (s.id !in q.relics) q = q.copy(relics = q.relics + s.id); finished = s }
        } else {
            val file = File(x.key.substring(2)).name; val n = x.next
            if (n != null) BookPositions.save(c, file, n.first, n.second, n.third)
            else { BookPositions.save(c, file, x.chapter, 1f, x.paragraphs.lastOrNull().orEmpty().take(60)); ReadingTools.finish(c, file) }
        }
        // the words met: those looked up and those that went by without a look
        val names = { m: MatchResult, t: String -> m.value[0].isUpperCase() && m.range.first > 1 && t[m.range.first - 2] !in ".!?…:" }
        val met = x.paragraphs.flatMap { t -> Words.WORD.findAll(t).filter { !names(it, t) }.map { w.rank(it.value) }.toList() }.filter { it != Words.UNKNOWN }.toSet()
        val known = known(c); val now = Stock.after(known, met, looked.map { w.rank(it.word) }.toSet())
        e.putInt("known", now)
        if (x.last) { e.remove("cur"); e.remove("hook") } else e.putString("cur", x.key).putString("hook", x.book + "\n" + x.hook)
        e.putString("quest", q.encode()).apply()
        com.brahmadeo.supertonic.tts.utils.Achievements.check(c)
        HookWidget.refresh(c)
        Done(Quest.Room(q, room.finds, room.chest, room.oil, room.saved, room.lit), before, now, now - known, finished)
    }

    /** The words looked up go to the cards (and from there — to the common dictionary). */
    fun toCards(c: Context, book: String, list: List<Looked>) { for (l in list) if (l.tr.isNotBlank()) Quotes.add(c, book, "", l.word, tr = l.tr, ex = l.phrase.ifEmpty { l.word }) }

    // ------------------------------------------------------------------ the guard

    suspend fun fight(c: Context): Fight = withContext(Dispatchers.IO) {
        val day = today()
        val mine = Cards.all(c).filter { it.isWord && it.back.isNotBlank() }.sortedWith(compareBy({ if (!it.isNew && it.due <= day) 0 else if (it.isNew) 1 else 2 }, { it.due })).map { Triple(it.front, it.back, it.example) }
        val other = stories(c).flatMap { s -> s.episodes.take(maxOf(read(c, s.id), if (s.level <= Stock.level(known(c))) 1 else 0)).flatMap { e -> e.gloss.filter { !it.key.contains(' ') && it.value.length < 30 }.map { g -> Triple(g.key, g.value, phraseOf(e, g.key)) } } }
        Fight.make(mine, other, Random.Default)
    }
    private fun phraseOf(e: Episode, w: String): String { val r = Regex("\\b" + Regex.escape(w) + "\\b", RegexOption.IGNORE_CASE); return e.paragraphs.firstNotNullOfOrNull { t -> r.find(t)?.let { sentence(t, it.range.first) } }.orEmpty() }
    fun answered(c: Context, word: String, ok: Boolean) { Cards.all(c).firstOrNull { it.isWord && it.front.equals(word, true) }?.let { Cards.grade(c, it, ok) } }
    fun beaten(c: Context): Loot { val (q, l) = quest(c).beat(Random.Default); keep(c, q); com.brahmadeo.supertonic.tts.utils.Achievements.check(c); return l }

    fun sentence(t: String, at: Int): String {
        var a = at; while (a > 0 && !(t[a - 1] in ".!?…" && t[a].isWhitespace())) a--
        var b = at; while (b < t.length && t[b] !in ".!?…") b++
        while (b < t.length && t[b] in ".!?…\"”’'») ".trimEnd()) b++
        return t.substring(a, b).trim()
    }

    // ------------------------------------------------------------------ own books

    class Own(val path: String, val title: String, val mix: Words.Mix?)
    private fun mixKey(f: File) = "mix:${f.name}#${f.length()}"
    fun ownMix(c: Context, path: String): Words.Mix? = Words.Mix.decode(p(c).getString(mixKey(File(path)), null))

    /** The book's words counted (once): how many of them the reader knows. An empty count — the book is not in English. */
    suspend fun countOwn(c: Context, path: String): Words.Mix? {
        ownMix(c, path)?.let { return it }
        val w = words(c)
        return withContext(Dispatchers.IO) {
            val bins = IntArray(141); var total = 0; var letters = 0L; var latin = 0L
            val chapters = try { BookSession.chaptersWithTitles(c, path) } catch (_: Exception) { return@withContext null }
            if (chapters.isEmpty()) return@withContext null
            for (ch in chapters) { val m = w.mix(ch.text); total += m.total; for (i in bins.indices) bins[i] += m.bins[i]; for (x in ch.text) if (x.isLetter()) { letters++; if (x in 'a'..'z' || x in 'A'..'Z') latin++ } }
            val m = if (latin * 2 < letters) Words.Mix(IntArray(141), 0) else Words.Mix(bins, total)
            p(c).edit().putString(mixKey(File(path)), m.encode()).apply(); m
        }
    }

    // ------------------------------------------------------------------ what to read next

    /** The stories in the order they suit the reader: begun, then the ones with about 96 % of the words known. */
    suspend fun forYou(c: Context): List<Pair<Story, Float>> {
        val k = known(c)
        return stories(c).map { it to mix(c, it).share(k) }.filter { read(c, it.first.id) < it.first.episodes.size }
            .sortedWith(compareBy({ if (read(c, it.first.id) > 0) 0 else 1 }, { val d = it.second - 0.962f; if (d < 0) -d * 2 else d }))
    }
}
