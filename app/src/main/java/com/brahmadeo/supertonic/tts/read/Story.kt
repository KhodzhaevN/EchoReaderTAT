package com.brahmadeo.supertonic.tts.read

/**
 * EchoReaderTAT, «Читать»: a story of the app — short episodes, each cut off where it is most interesting.
 * Kept as plain text: «key: value» lines, then «# Episode», its paragraphs, «? question | right | wrong | wrong»,
 * «> what comes next», «~ word: перевод; word, word: перевод» (assets/read/stories).
 * A whole book (assets/read/books, made by tools/make_books.py) is kept the same way, only «# » is a chapter there and
 * a line «=» — the end of an episode inside it; it has no questions and no hints of its own, and its text is read when needed.
 */
class Story(
    val id: String, val title: String, val ru: String, val level: String, val kind: String, val by: String,
    val icon: String, val color: Int, val about: String, val relic: Relic,
    /** How many episodes and words there are: known before the text itself is read. */
    val size: Int, val words: Int, val whole: Boolean, internal val counted: String?, load: () -> List<Episode>,
    /** The version of the app it came with. */
    val since: String = ""
) {
    /** One of the last that were added. */
    val fresh get() = since == NEWEST
    val episodes: List<Episode> by lazy(load)
    /** Minutes to read all of it, about (130 words a minute: a foreign language, no hurry). */
    val minutes: Int get() = Math.round(words / 130f).coerceAtLeast(1)

    companion object { /** «since» of the stories that are called new. */ const val NEWEST = "5.1" }

    /** The translations given in the story up to episode [n]: a word explained once stays explained. */
    fun gloss(n: Int): Map<String, String> = if (whole) emptyMap() else HashMap<String, String>().also { m -> for (i in 0..n.coerceIn(0, episodes.lastIndex)) m.putAll(episodes[i].gloss) }
}

/** What stays with the reader when the story is finished. */
class Relic(val icon: String, val en: String, val ru: String, val flavor: String)

class Question(val text: String, val right: String, val wrong: List<String>)

/** What the reader decides at the end of an episode; the story remembers it. */
class Choice(val prompt: String, val ways: List<Way>) {
    /** [flag] — by it the later episodes know what was chosen; [reply] — what comes of it at once. */
    class Way(val text: String, val flag: String, val reply: String)
}

/** [slanted] — what stands in italics, by the paragraph: a letter, a sign on a door («*…*» in the text). */
class Episode(val title: String, val paragraphs: List<String>, val question: Question?, val hook: String, val gloss: Map<String, String>, val slanted: Map<Int, List<IntRange>> = emptyMap(), val choice: Choice? = null, private val all: All? = null) {
    /** Everything the episode has for every way the story may go: a line and when it is told («[a]», «[!a]», «[a&!b]»; "" — always). */
    class All(val lines: List<Triple<String, String, List<IntRange>>>, val hooks: List<Pair<String, String>>) { val flags get() = (lines.map { it.first } + hooks.map { it.first }).flatMap { it.split('&') }.map { it.trim().removePrefix("!") }.filter { it.isNotEmpty() }.toSet() }
    val asks: Set<String> get() = all?.flags.orEmpty()
    /** The episode as it goes after these decisions. */
    fun after(flags: Set<String>): Episode {
        val a = all ?: return this
        fun on(cond: String) = cond.isEmpty() || cond.split('&').map { it.trim() }.all { if (it.startsWith("!")) it.substring(1) !in flags else it in flags }
        val l = a.lines.filter { on(it.first) }
        return Episode(title, l.map { it.second }, question, a.hooks.lastOrNull { on(it.first) }?.second.orEmpty(), gloss, l.indices.filter { l[it].third.isNotEmpty() }.associateWith { l[it].third }, choice, all)
    }
    val words: Int by lazy { paragraphs.sumOf { p -> Words.WORD.findAll(p).count() } }
    val minutes: Int get() = minutesOf(words)
    companion object { fun minutesOf(words: Int) = Math.round(words / 130f).coerceAtLeast(1) }
}

object StoryParser {
    /** An adapted story, read at once. */
    fun parse(id: String, lines: Sequence<String>): Story { val l = lines.toList(); val eps = episodes(l.asSequence()); return story(id, head(l.asSequence()), eps.size, eps.sumOf { it.words }) { eps } }
    /** The same, but the text itself ([open]) is read when it is needed: how many episodes and words there are stands in the head (tools/check_stories.py --count). */
    fun short(id: String, open: () -> java.io.Reader): Story {
        val h = open().buffered().use { r -> head(generateSequence { r.readLine() }) }; val n = h["episodes"]?.toIntOrNull(); val w = h["words"]?.toIntOrNull()
        return if (n == null || w == null) open().buffered().use { r -> parse(id, generateSequence { r.readLine() }) } else story(id, h, n, w) { open().buffered().use { r -> episodes(generateSequence { r.readLine() }) } }
    }

    /** A whole book: its head now, its text ([open]) when it is needed. */
    fun book(id: String, open: () -> java.io.Reader): Story {
        val h = open().buffered().use { r -> head(generateSequence { r.readLine() }) }
        return story(id, h, h["episodes"]?.toIntOrNull() ?: 0, h["words"]?.toIntOrNull() ?: 0) { open().buffered().use { r -> chapters(generateSequence { r.readLine() }) } }
    }

    private fun head(lines: Sequence<String>): Map<String, String> = lines.map { it.trim() }.takeWhile { !it.startsWith("# ") }.filter { ':' in it }.associate { it.substringBefore(':').trim() to it.substringAfter(':').trim() }

    private fun story(id: String, head: Map<String, String>, size: Int, words: Int, load: () -> List<Episode>): Story {
        val r = head["relic"].orEmpty().split('|').map { it.trim() }
        return Story(id, head["title"].orEmpty(), head["ru"].orEmpty(), head["level"] ?: "A2", head["kind"].orEmpty(), head["by"].orEmpty(), head["icon"] ?: "open-book",
            (0xFF000000 or (head["color"]?.toLongOrNull(16) ?: 0x2E6A6E)).toInt(), head["about"].orEmpty(),
            Relic(r.getOrElse(0) { "open-book" }, r.getOrElse(1) { "" }, r.getOrElse(2) { "" }, r.getOrElse(3) { "" }), size, words, "mix" in head, head["mix"] ?: head["count"], load, head["since"].orEmpty())
    }

    private fun episodes(lines: Sequence<String>): List<Episode> {
        val eps = ArrayList<Episode>()
        var title = ""; var text = ArrayList<String>(); var q: Question? = null; var hook = ""; var gloss = LinkedHashMap<String, String>(); var slanted = HashMap<Int, List<IntRange>>()
        var ask = ""; var ways = ArrayList<Choice.Way>(); var lines3 = ArrayList<Triple<String, String, List<IntRange>>>(); var hooks = ArrayList<Pair<String, String>>()
        val first = HashSet<String>()                                       // the first way of every choice so far: how the story goes when nothing else is known
        fun close() {
            if (title.isNotEmpty()) { val c = if (ways.isEmpty()) null else Choice(ask, ways)
                val branchy = lines3.any { it.first.isNotEmpty() } || hooks.any { it.first.isNotEmpty() }
                val e = Episode(title, text, q, hook, gloss, slanted, c, if (branchy) Episode.All(lines3, hooks) else null)
                eps += e.after(first); c?.let { first += it.ways[0].flag } }
            text = ArrayList(); q = null; hook = ""; gloss = LinkedHashMap(); slanted = HashMap(); ask = ""; ways = ArrayList(); lines3 = ArrayList(); hooks = ArrayList()
        }
        fun cond(l: String): Pair<String, String> = if (l.startsWith("[") && ']' in l) l.substring(1, l.indexOf(']')) to l.substring(l.indexOf(']') + 1).trim() else "" to l
        for (raw in lines) {
            val l = raw.trim()
            when {
                l.isEmpty() -> {}
                l.startsWith("# ") -> { close(); title = l.substring(2).trim() }
                title.isEmpty() -> {}
                l.startsWith("? ") -> { val p = l.substring(2).split('|').map { it.trim() }; if (p.size >= 3) q = Question(p[0], p[1], p.drop(2)) }
                l.startsWith("> ") -> { val (k, h) = cond(l.substring(2).trim()); hooks += k to h.replace("*", ""); if (k.isEmpty()) hook = h.replace("*", "") }
                l.startsWith("! ") -> ask = l.substring(2).trim()
                l.startsWith("+ ") -> { val p = l.substring(2).split('|').map { it.trim() }; if (p.size == 3) ways += Choice.Way(p[0], p[1], p[2]) }
                l.startsWith("~ ") -> for (g in l.substring(2).split(';')) {
                    val tr = g.substringAfter(':').trim(); for (w in g.substringBefore(':').split(',')) gloss[w.trim().lowercase()] = tr }
                else -> { val (k, line) = cond(l); val (t, r) = slant(line); if (r.isNotEmpty()) slanted[text.size] = r; text.add(t); lines3.add(Triple(k, t, r)) }
            }
        }
        close()
        return eps
    }

    /** A line without its asterisks, and where the words between them stand. */
    private fun slant(l: String): Pair<String, List<IntRange>> {
        if ('*' !in l) return l to emptyList()
        val sb = StringBuilder(); val r = ArrayList<IntRange>(); var from = -1
        for (ch in l) if (ch != '*') sb.append(ch) else if (from < 0) from = sb.length else { if (sb.length > from) r += from until sb.length; from = -1 }
        return sb.toString() to r
    }

    /** The chapters of a whole book cut into episodes; what comes next is the first line of the next one. */
    private fun chapters(lines: Sequence<String>): List<Episode> {
        class Part(val title: String, val first: Boolean, val text: ArrayList<String> = ArrayList())
        val parts = ArrayList<Part>(); var chapter = ""; var k = 0
        for (raw in lines) {
            val l = raw.trim()
            when {
                l.isEmpty() -> {}
                l.startsWith("# ") -> { chapter = l.substring(2).trim(); k = 1; parts += Part(chapter, true) }
                chapter.isEmpty() -> {}
                l == "=" -> { k++; parts += Part("$chapter ($k)", false) }
                else -> parts.last().text += l
            }
        }
        return parts.mapIndexed { i, x -> val n = parts.getOrNull(i + 1)
            Episode(x.title, x.text, null, n?.text?.take(5)?.joinToString(" ")?.let { (if (n.first) n.title + ". " else "") + Episodes.opening(it, 0) }.orEmpty(), emptyMap()) }
    }

    /** The story as an FB2 book — to be listened to in the player, with its characters' voices. */
    fun fb2(s: Story): String {
        fun e(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<FictionBook xmlns=\"http://www.gribuser.ru/xml/fictionbook/2.0\"><description><title-info>")
        sb.append("<book-title>").append(e(s.title)).append("</book-title><lang>en</lang></title-info></description><body>")
        for ((i, x) in s.episodes.withIndex()) {
            sb.append("<section><title><p>").append(i + 1).append(". ").append(e(x.title)).append("</p></title>")
            for (p in x.paragraphs) sb.append("<p>").append(e(p)).append("</p>")
            sb.append("</section>")
        }
        return sb.append("</body></FictionBook>").toString()
    }
}
