package com.brahmadeo.supertonic.tts.read

/**
 * EchoReaderTAT, «Читать»: an adapted story — short episodes, each cut off where it is most interesting.
 * Kept as plain text (assets/read/stories): «key: value» lines, then «# Episode», its paragraphs,
 * «? question | right | wrong | wrong», «> what comes next», «~ word: перевод; word, word: перевод».
 */
class Story(
    val id: String, val title: String, val ru: String, val level: String, val kind: String, val by: String,
    val icon: String, val color: Int, val about: String, val relic: Relic, val episodes: List<Episode>
) {
    /** Minutes to read all of it, about (130 words a minute: a foreign language, no hurry). */
    val minutes: Int get() = episodes.sumOf { it.minutes }

    /** The translations given in the story up to episode [n]: a word explained once stays explained. */
    fun gloss(n: Int): Map<String, String> = HashMap<String, String>().also { m -> for (i in 0..n.coerceIn(0, episodes.lastIndex)) m.putAll(episodes[i].gloss) }
}

/** What stays with the reader when the story is finished. */
class Relic(val icon: String, val en: String, val ru: String, val flavor: String)

class Question(val text: String, val right: String, val wrong: List<String>)

class Episode(val title: String, val paragraphs: List<String>, val question: Question?, val hook: String, val gloss: Map<String, String>) {
    val words: Int by lazy { paragraphs.sumOf { p -> Words.WORD.findAll(p).count() } }
    val minutes: Int get() = minutesOf(words)
    companion object { fun minutesOf(words: Int) = Math.round(words / 130f).coerceAtLeast(1) }
}

object StoryParser {
    fun parse(id: String, lines: Sequence<String>): Story {
        val head = HashMap<String, String>(); val eps = ArrayList<Episode>()
        var title = ""; var text = ArrayList<String>(); var q: Question? = null; var hook = ""; var gloss = LinkedHashMap<String, String>()
        fun close() { if (title.isNotEmpty()) eps += Episode(title, text, q, hook, gloss); text = ArrayList(); q = null; hook = ""; gloss = LinkedHashMap() }
        for (raw in lines) {
            val l = raw.trim()
            when {
                l.isEmpty() -> {}
                l.startsWith("# ") -> { close(); title = l.substring(2).trim() }
                title.isEmpty() -> head[l.substringBefore(':').trim()] = l.substringAfter(':').trim()
                l.startsWith("? ") -> { val p = l.substring(2).split('|').map { it.trim() }; if (p.size >= 3) q = Question(p[0], p[1], p.drop(2)) }
                l.startsWith("> ") -> hook = l.substring(2).trim()
                l.startsWith("~ ") -> for (g in l.substring(2).split(';')) {
                    val tr = g.substringAfter(':').trim(); for (w in g.substringBefore(':').split(',')) gloss[w.trim().lowercase()] = tr }
                else -> text.add(l)
            }
        }
        close()
        val r = head["relic"].orEmpty().split('|').map { it.trim() }
        return Story(id, head["title"].orEmpty(), head["ru"].orEmpty(), head["level"] ?: "A2", head["kind"].orEmpty(), head["by"].orEmpty(), head["icon"] ?: "open-book",
            (0xFF000000 or (head["color"]?.toLongOrNull(16) ?: 0x2E6A6E)).toInt(), head["about"].orEmpty(),
            Relic(r.getOrElse(0) { "open-book" }, r.getOrElse(1) { "" }, r.getOrElse(2) { "" }, r.getOrElse(3) { "" }), eps)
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
