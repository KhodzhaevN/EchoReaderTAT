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
import org.readium.r2.shared.publication.Publication

/** One episode ready to be read: of a story of the app or of the reader's own book. */
class Piece(
    /** «s:<story>» or «b:<path>» */
    val key: String, val book: String, val number: Int, val total: Int, val name: String, val paragraphs: List<String>,
    val gloss: Map<String, String>, val question: Question?, val hook: String, val story: Story?,
    internal val chapter: Int = -1, internal val next: Triple<Int, Float, String>? = null, val slanted: Map<Int, List<IntRange>> = emptyMap(), val choice: Choice? = null
) {
    val last get() = if (story != null) number == total else next == null
    val words by lazy { paragraphs.sumOf { p -> Words.WORD.findAll(p).count() } }
    val minutes get() = Episode.minutesOf(words)
    /** This very episode and no other. */
    val id get() = "$key#$chapter#$number"
    /** Nobody reads it faster than in this time (ms), even in one's own language: 450 words a minute. */
    val least: Long get() = words * 60_000L / 450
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
    /** The same if they are read already: for the first picture of a screen. */
    fun storiesNow(): List<Story>? = stories
    /** A story was added or removed: they are looked for anew. */
    fun again() { stories = null }
    private fun load(c: Context): List<Story> {
        fun all(dir: String, read: (String, String) -> Story) = c.assets.list("read/$dir").orEmpty().filter { it.endsWith(".txt") }.mapNotNull { f ->
            try { read(f.removeSuffix(".txt"), "read/$dir/$f") } catch (e: Exception) { android.util.Log.w("Read", "story $f: ${e.message}"); null } }
        return (all("stories") { id, f -> val app = c.applicationContext; StoryParser.short(id) { app.assets.open(f).reader() } } +
            all("books") { id, f -> val app = c.applicationContext; StoryParser.book(id) { app.assets.open(f).reader() } } + MyStory.all(c))
            .sortedWith(compareBy({ it.whole }, { it.level }, { ORDER.indexOf(it.id).let { i -> if (i < 0) 99 else i } }, { it.title }))
    }
    private val ORDER = listOf("last_bus", "interpreter", "night_train", "red_headed", "red_chief", "going_down", "requirement", "invisible_man", "dangerous_game", "signalman")

    /** The dictionary of the app: opened at the first word looked up. */
    @Volatile private var book: WordBook? = null
    /** The phrasal verbs and the set expressions. */
    @Volatile private var phrasal: Phrasal? = null
    suspend fun phrasal(c: Context): Phrasal = phrasal ?: withContext(Dispatchers.IO) { lock.withLock { phrasal ?: c.assets.open("read/phrasal.txt").bufferedReader().useLines { Phrasal(it) }.also { phrasal = it } } }
    suspend fun wordBook(c: Context): WordBook = book ?: withContext(Dispatchers.IO) { lock.withLock { book ?: WordBook(c.assets.open("read/dict.txt").use { it.readBytes() }).also { book = it } } }

    /** How hard a story is: counted once a run. */
    private val mixes = HashMap<String, Words.Mix>()
    suspend fun mix(c: Context, s: Story): Words.Mix {
        synchronized(mixes) { mixes[s.id] ?: Words.Mix.decode(s.counted)?.also { mixes[s.id] = it } }?.let { return it }
        val w = words(c); return withContext(Dispatchers.Default) { synchronized(mixes) { mixes.getOrPut(s.id) { w.mix(s.episodes.joinToString("\n") { it.paragraphs.joinToString("\n") }) } } }
    }

    class Advice(val need: Int, val title: String, val by: String, val kind: String, val why: String)
    suspend fun advice(c: Context): List<Advice> = withContext(Dispatchers.IO) { c.assets.open("read/books.txt").bufferedReader().useLines { l ->
        l.filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { val x = it.split('|'); if (x.size == 5) Advice(x[0].toInt(), x[1], x[2], x[3], x[4]) else null }.toList() } }

    // ------------------------------------------------------------------ the reader

    fun quest(c: Context): Quest = Quest.decode(p(c).getString("quest", null))
    fun started(c: Context) = quest(c).rooms > 0 || current(c) != null
    /** The episodes read in [year]. They are counted by years since the last day of 2026: all that were before are of that year. */
    fun episodes(c: Context, year: Int): Int = if (year != 2026) p(c).getInt("ep:$year", 0) else (quest(c).rooms - p(c).all.entries.sumOf { (k, v) -> if (k.startsWith("ep:") && k != "ep:2026") (v as? Int) ?: 0 else 0 }).coerceAtLeast(0)
    @Synchronized private fun keep(c: Context, q: Quest) = p(c).edit().putString("quest", q.encode()).apply()

    /** The day's minutes are reached: the day counts, as it does after an episode. */
    @Synchronized fun light(c: Context) { val q = quest(c); val n = q.light(today()); if (n !== q) { keep(c, n); HookWidget.refresh(c) } }

    /** Till now the days of the minutes and the days of the torch were counted apart: the longer of the two goes on. */
    @Synchronized fun oneStreak(c: Context, minutes: () -> Pair<Int, Long>) {
        if (p(c).getBoolean("one_streak", false)) return
        val (n, last) = minutes(); val q = quest(c)
        if (n > q.torchOn(today())) keep(c, q.copy(torch = n, best = maxOf(q.best, n), day = last, today = q.todayOn(last)))
        p(c).edit().putBoolean("one_streak", true).apply()
    }

    /** The stock of words; before the test — as the materials of the app are meant for (A2). */
    fun known(c: Context): Int = p(c).getInt("known", Stock.of("A2"))
    fun tested(c: Context) = p(c).getBoolean("test", false)
    fun reader(c: Context) = Stock.Reader(known(c), p(c).getFloat("sure", Stock.GUESS.toFloat()).toDouble())
    /** What the level test showed. */
    fun setTested(c: Context, b: Belief) = p(c).edit().putInt("known", b.known).putFloat("sure", b.sd.toFloat()).putBoolean("test", true).apply()

    fun size(c: Context) = p(c).getInt("size", 19)
    fun setSize(c: Context, s: Int) = p(c).edit().putInt("size", s.coerceIn(15, 28)).apply()

    /** The hour to read at was asked about. */
    fun whenAsked(c: Context) = p(c).getBoolean("when", false)
    fun setWhenAsked(c: Context) = p(c).edit().putBoolean("when", true).apply()

    /** Episodes are read aloud by the app's own voice, if it is there; else — by the phone's. */
    fun ownVoice(c: Context) = p(c).getBoolean("own_voice", true)
    fun setOwnVoice(c: Context, on: Boolean) = p(c).edit().putBoolean("own_voice", on).apply()

    fun slowVoice(c: Context) = p(c).getBoolean("slow_voice", false)
    fun setSlowVoice(c: Context, on: Boolean) = p(c).edit().putBoolean("slow_voice", on).apply()

    /** Episodes of the story read so far. */
    fun read(c: Context, story: String) = p(c).getInt("st:$story", 0)
    fun current(c: Context): String? = p(c).getString("cur", null)
    /** The book the next room is in. [line] — what waits there, if it is known already. */
    fun choose(c: Context, key: String, book: String, line: String) { if (key != current(c)) { p(c).edit().putString("cur", key).putString("hook", book + "\n" + line).apply(); HookWidget.refresh(c) } }

    /** The line that waits where the reading stopped: for the library, the reminder and the widget. (the book, the line) */
    fun hook(c: Context): Pair<String, String>? = p(c).getString("hook", null)?.takeIf { '\n' in it }?.let { it.substringBefore('\n') to it.substringAfter('\n') }
    fun roomsToday(c: Context) = quest(c).todayOn(today())

    // ------------------------------------------------------------------ in the middle of an episode

    /** What is done in the episode being read. It lives through a turn of the screen and a visit elsewhere; the place and the time — through a restart too. */
    class Trace(val id: String) { val looked = LinkedHashMap<String, Looked>(); @Volatile var ms = 0L; @Volatile var line = 0; @Volatile var answer: String? = null }
    @Volatile private var trace: Trace? = null
    fun trace(c: Context, x: Piece): Trace = trace?.takeIf { it.id == x.id } ?: Trace(x.id).also { t ->
        p(c).getString("trace", null)?.split('\n')?.takeIf { it.size == 3 && it[0] == x.id }?.let { t.ms = it[1].toLongOrNull() ?: 0; t.line = it[2].toIntOrNull() ?: 0 }; trace = t }
    fun keepTrace(c: Context, t: Trace) = p(c).edit().putString("trace", "${t.id}\n${t.ms}\n${t.line}").apply()

    // ------------------------------------------------------------------ the next episode

    suspend fun piece(c: Context, key: String): Piece? = withContext(Dispatchers.IO) { try { if (key.startsWith("s:")) ofStory(c, key.substring(2)) else ofBook(c, key.substring(2)) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Read", "piece: ${e.message}"); null } }

    private suspend fun ofStory(c: Context, id: String, at: Int = -1): Piece? {
        val s = stories(c).firstOrNull { it.id == id } ?: return null
        val n = (if (at >= 0) at else read(c, id)).takeIf { it < s.episodes.size } ?: 0           // read to the end: from the beginning again
        val e = s.episodes[n].after(decided(c, id).filterKeys { it < n }.values.toSet())
        return Piece("s:$id", s.title, n + 1, s.episodes.size, e.title, e.paragraphs, s.gloss(n), if (e.choice != null) null else e.question ?: ask(c, e.paragraphs), e.hook, s, slanted = e.slanted, choice = e.choice)
    }

    /** What the reader decided in a story: the episode (from 0) — the flag of the way taken. */
    fun decided(c: Context, id: String): Map<Int, String> = p(c).getString("way:$id", "").orEmpty().split(',').mapNotNull { x -> x.substringBefore('=').toIntOrNull()?.let { it to x.substringAfter('=') } }.toMap()
    /** A decision stands until the story is read anew; what was decided after it goes. */
    fun decide(c: Context, id: String, episode: Int, flag: String) = p(c).edit().putString("way:$id", (decided(c, id).filterKeys { it < episode } + (episode to flag)).entries.joinToString(",") { "${it.key}=${it.value}" }).apply()

    // ------------------------------------------------------------------ the reader's own words in the books

    @Volatile private var meets: Meet? = null
    suspend fun meet(c: Context): Meet = meets ?: Meet(words(c)).also { meets = it }
    /** The words of the cards not learnt yet (the latest ones): from the books and, through ContexTAT, from the games. */
    suspend fun mine(c: Context): Meet.Mine { val m = meet(c); return withContext(Dispatchers.IO) { try { m.mine(Cards.all(c).filter { it.isWord && it.box < Cards.LEARNT_BOX && it.front.length < 40 }.take(500).map { it.front }) } catch (e: Exception) { m.mine(emptyList()) } } }
    /** How many of them are met in each of the adapted stories (counted when the hall is open already). */
    suspend fun mineIn(c: Context): Map<String, Int> { val m = mine(c); if (m.isEmpty) return emptyMap(); val k = meet(c)
        return withContext(Dispatchers.Default) { stories(c).filter { !it.whole }.associate { s -> s.id to s.episodes.asSequence().flatMap { it.paragraphs.asSequence() }.flatMap { k.find(it, m).asSequence() }.map { it.second }.toSet().size } } }

    /** How else a word is said: a sentence of another story or book and its name. "" — nothing was found (it is not looked for again). */
    private val elsewhere = HashMap<String, Pair<String, String>>()
    suspend fun elsewhere(c: Context, word: String, not: String): Pair<String, String>? {
        val id = word.lowercase(); synchronized(elsewhere) { elsewhere[id] }?.let { return it.takeIf { x -> x.first.isNotEmpty() } }
        val k = meet(c); val know = known(c)
        val found = withContext(Dispatchers.IO) {
            var best: Triple<String, String, Float>? = null
            for (s in stories(c)) {
                if (best != null && (best.third > 2.55f || s.whole && best.third > 2.2f)) break
                val text = if (!s.whole) s.episodes.asSequence().flatMap { it.paragraphs.asSequence() } else null
                val x = if (text != null) k.example(word, text, know, not) else try { c.assets.open("read/books/${s.id}.txt").bufferedReader().use { r -> k.example(word, r.lineSequence().dropWhile { !it.startsWith("# ") }.filter { it.length > 17 && it[0] != '#' }, know, not) } } catch (_: Exception) { null }
                if (x != null && (best == null || x.second > best.third)) best = Triple(x.first, s.title, x.second)
            }
            best?.let { it.first to it.second } ?: ("" to "")
        }
        synchronized(elsewhere) { elsewhere[id] = found }
        return found.takeIf { it.first.isNotEmpty() }
    }
    /** An episode of a story read before, to be looked at again. */
    suspend fun again(c: Context, id: String, n: Int): Piece? = ofStory(c, id, n)

    /** The own book being read: its chapters once taken out are kept, so the next episode opens at once. "" — a page without words. */
    private class Taken(val path: String, val stamp: Long) { var count = -1; val text = HashMap<Int, String>() }
    private var taken: Taken? = null
    private val bookLock = Mutex()

    private suspend fun <T> withBook(c: Context, f: File, use: suspend (count: suspend () -> Int, text: suspend (Int) -> String?) -> T): T = bookLock.withLock {
        val stamp = f.length() * 31 + f.lastModified(); val t = taken?.takeIf { it.path == f.path && it.stamp == stamp } ?: Taken(f.path, stamp).also { taken = it }
        val parser = EbookParser(c); var pub: Publication? = null
        suspend fun open(): Publication = pub ?: (parser.openPublication(f).getOrNull() ?: throw java.io.IOException("the book does not open")).also { pub = it; t.count = it.readingOrder.size }
        try {
            use({ if (t.count < 0) open(); t.count }) { i ->
                t.text[i]?.ifEmpty { null } ?: if (i in t.text) null else {
                    val x = open().let { b -> parser.extractText(b, b.readingOrder[i]).getOrNull()?.trim()?.takeIf { it.length >= BookSession.MIN_CHAPTER_CHARS } }
                    t.text.keys.filter { it < i - 2 }.forEach { t.text.remove(it) }                          // the chapters left behind
                    t.text[i] = x.orEmpty(); x
                }
            }
        } finally { try { pub?.close() } catch (_: Throwable) {} }
    }

    /** The place in an own book is the player's place too: one may read by eye and go on listening. */
    private suspend fun ofBook(c: Context, path: String): Piece? {
        val f = File(path); if (!f.isFile || BookSession.isPdf(path)) return null
        return withBook(c, f) { count, text ->
            val all = 0 until count()
            val pos = BookPositions.get(c, f.name)
            var ch = pos?.chapter?.coerceIn(all) ?: 0
            var t = text(ch); var off = if (t != null && pos != null) BookPositions.offsetIn(t, pos) else 0
            // the chapter is over (or a cover, a title page): the next one with words
            while (t == null || off > 0 && t.length - off < 120) { ch++; if (ch !in all) return@withBook null; t = text(ch); off = 0 }
            val parts = Episodes.split(t); if (parts.isEmpty()) return@withBook null
            val k = parts.indexOfLast { it.first <= off + 40 }.coerceAtLeast(0)
            val body = t.substring(maxOf(parts[k].first, if (off - parts[k].first > 300) t.lastIndexOf('\n', off).coerceAtLeast(parts[k].first) else 0), parts[k].last + 1)
            var next: Triple<Int, Float, String>? = null; var hook = ""
            if (k < parts.lastIndex) { val a = parts[k + 1].first; next = Triple(ch, a.toFloat() / t.length, t.substring(a).take(60)); hook = Episodes.opening(t, a) }
            else { var i = ch + 1; while (i in all) { val x = text(i); if (x != null) { next = Triple(i, 0f, x.take(60)); hook = Episodes.opening(x, x.indexOf('\n').let { n -> if (n in 1..80) n else 0 }); break }; i++ } }
            val lines = body.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            val head = lines.firstOrNull()?.takeIf { off <= 0 && k == 0 && it.length <= 70 && lines.size > 1 }
            val title = EbookManager.getRecentBooks(c).firstOrNull { it.path == path }?.let { EbookManager.displayTitle(c, it) } ?: f.nameWithoutExtension
            val own = if (head != null) lines.drop(1) else lines
            Piece("b:$path", title, k + 1, parts.size, head ?: "", own, emptyMap(), ask(c, own), hook, null, ch, next)
        }
    }

    /** The keeper's question for a text without one of its own: a word of it. The same text — the same question. */
    private suspend fun ask(c: Context, text: List<String>): Question? = try { wordBook(c).question(words(c), text, known(c), Random(text.firstOrNull().hashCode())) } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; null }

    // ------------------------------------------------------------------ an episode is read

    /** A word looked up; [kept] — it went to the cards by this look (and not long ago by another). */
    class Looked(val word: String, val tr: String, val phrase: String) { @Volatile var kept = false }
    /** [met] — the reader's own words that stood in the episode and were not looked up. */
    class Done(val room: Quest.Room, val before: Quest, val known: Int, val was: Int, val finished: Story?, val met: List<String> = emptyList(), val hook: String = "")

    /** The room is passed: the place moves on, the finds are given, the stock of words is corrected. Off the screen's thread. */
    suspend fun done(c: Context, x: Piece, key: Boolean, looked: List<Looked>): Done = withContext(Dispatchers.IO) {
        val met = try { val m = mine(c); val k = meet(c); val up = looked.map { k.key(it.word) }.toSet(); x.paragraphs.flatMap { k.find(it, m) }.map { it.second }.distinct().filter { k.key(it) !in up } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { emptyList() }
        // (a story once more read is reading too)
        try { com.brahmadeo.supertonic.tts.utils.Pace.step(c, x.words, trace?.takeIf { it.id == x.id }?.ms ?: 0L) } catch (_: Exception) { }
        finish(c, x, key, looked, words(c), met)
    }

    private fun finish(c: Context, x: Piece, key: Boolean, looked: List<Looked>, w: Words, mine: List<String>): Done {
        val before = quest(c)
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
        val reader = reader(c); val now = Stock.after(reader, met, looked.map { w.rank(it.word) }.toSet())
        e.putInt("known", now.known).putFloat("sure", now.sd.toFloat())
        val year = java.time.LocalDate.now().year; e.putInt("ep:$year", p(c).getInt("ep:$year", 0) + 1)
        // (what comes next may depend on what was decided a moment ago)
        val hook = if (x.choice != null && s != null) s.episodes[x.number - 1].after(decided(c, s.id).filterKeys { it < x.number }.values.toSet()).hook else x.hook
        if (x.last) { e.remove("cur"); e.remove("hook") } else e.putString("cur", x.key).putString("hook", x.book + "\n" + hook)
        e.remove("trace").putString("quest", q.encode()).apply(); trace = null
        // (an episode on the last night of the year is reading on it as well: the calendar's medals are not only the voice's)
        com.brahmadeo.supertonic.tts.utils.Achievements.check(c, com.brahmadeo.supertonic.tts.utils.AchCatalog.flagsAt(java.time.LocalDateTime.now()))
        HookWidget.refresh(c)
        return Done(Quest.Room(q, room.finds, room.chest, room.oil, room.saved, room.lit), before, now.known, reader.known, finished, mine, hook)
    }

    /** A word looked up goes to the cards at once (and from there — to the common dictionary): nothing is lost, whatever way the episode is left. */
    fun toCards(c: Context, book: String, l: Looked) { if (l.tr.isNotBlank() && Quotes.add(c, book, "", l.word, tr = l.tr, ex = l.phrase.ifEmpty { l.word })) l.kept = true }
    /** It is not needed there after all. */
    fun outOfCards(c: Context, book: String, l: Looked) { if (l.kept) Quotes.of(c, book).firstOrNull { it.isWord && it.text.equals(l.word, true) }?.let { Quotes.remove(c, it); l.kept = false } }

    // ------------------------------------------------------------------ the guard

    suspend fun fight(c: Context): Fight = withContext(Dispatchers.IO) {
        val day = today()
        val mine = Cards.all(c).filter { it.isWord && it.back.isNotBlank() }.sortedWith(compareBy({ if (!it.isNew && it.due <= day) 0 else if (it.isNew) 1 else 2 }, { it.due })).map { Triple(it.front, it.back, it.example) }
        val other = stories(c).filter { !it.whole }.flatMap { s -> s.episodes.take(maxOf(read(c, s.id), if (s.level <= Stock.level(known(c))) 1 else 0)).flatMap { e -> e.gloss.filter { !it.key.contains(' ') && it.value.length < 30 }.map { g -> Triple(g.key, g.value, phraseOf(e, g.key)) } } }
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

    /** The text of a book is at hand (it was made a moment ago): counted without opening it again. */
    suspend fun counted(c: Context, path: String, text: String) { val m = words(c).mix(text); p(c).edit().putString(mixKey(File(path)), m.encode()).apply() }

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

    /** From the 20th of December till the old New Year. */
    fun holidays(d: java.time.LocalDate) = d.monthValue == 12 && d.dayOfMonth >= 20 || d.monthValue == 1 && d.dayOfMonth <= 14

    /** The stories in the order they suit the reader: begun, then the ones with about 96 % of the words known. */
    suspend fun forYou(c: Context): List<Pair<Story, Float>> {
        val k = known(c)
        return stories(c).map { it to mix(c, it).share(k) }.filter { read(c, it.first.id) < it.first.size }
            // (the holiday's own story is offered on its days, if it is not too hard)
            .sortedWith(compareBy({ if (read(c, it.first.id) > 0) 0 else if (it.first.id == "christmas_carol" && it.second >= 0.88f && holidays(java.time.LocalDate.now())) 1 else 2 }, { val d = it.second - 0.962f; if (d < 0) -d * 2 else d }))
    }
}
