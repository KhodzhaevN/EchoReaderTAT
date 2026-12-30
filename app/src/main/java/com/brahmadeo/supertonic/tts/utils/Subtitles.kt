package com.brahmadeo.supertonic.tts.utils

/**
 * EchoReaderTAT: the subtitles of a film or a lecture (SRT, WebVTT, ASS/SSA) as a book: what is said, joined into sentences and lines of a
 * talk, in parts of ten minutes. The times, the marks and the sounds in brackets are left out: it is read and heard, not shown over a picture.
 */
object Subtitles {
    class Cue(val from: Int, val to: Int, val lines: List<String>)

    private val TIME = Regex("(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})[.,](\\d{1,3})")
    private fun ms(m: MatchResult): Int { val g = m.groupValues; return ((g[1].toIntOrNull() ?: 0) * 3600 + g[2].toInt() * 60 + g[3].toInt()) * 1000 + g[4].padEnd(3, '0').toInt() }

    fun cues(text: String): List<Cue> {
        val t = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        if (Regex("(?m)^Dialogue:").containsMatchIn(t)) return t.lineSequence().filter { it.startsWith("Dialogue:") }.mapNotNull { l -> val f = l.substringAfter(':').split(',', limit = 10); if (f.size < 10) return@mapNotNull null
            val a = TIME.find(f[1]) ?: return@mapNotNull null; val b = TIME.find(f[2]) ?: return@mapNotNull null
            // (drawn figures are text there too: «m 0 0 l 100 …»)
            if (f[9].contains("\\p1")) null else Cue(ms(a), ms(b), f[9].replace(Regex("\\{[^}]*\\}"), "").split("\\N", "\\n").map { clean(it) }.filter { it.isNotEmpty() }) }.filter { it.lines.isNotEmpty() }.sortedBy { it.from }.toList()
        val out = ArrayList<Cue>(); val lines = t.split('\n'); var i = 0
        while (i < lines.size) { val l = lines[i]; if ("-->" !in l) { i++; continue }
            val time = TIME.findAll(l).toList(); i++; val body = ArrayList<String>()
            while (i < lines.size && lines[i].isNotBlank() && "-->" !in lines[i]) body += lines[i++]
            // no empty line before the next one: its number was taken for a line of the talk
            if (i < lines.size && "-->" in lines[i] && body.lastOrNull()?.trim()?.all { it.isDigit() } == true) body.removeAt(body.lastIndex)
            val said = body.map { clean(it) }.filter { it.isNotEmpty() }
            if (time.size >= 2 && said.isNotEmpty()) out += Cue(ms(time[0]), ms(time[1]), said) }
        return out
    }

    private val TAG = Regex("<[^>]*>|\\{\\\\[^}]*\\}"); private val SOUND = Regex("\\[[^\\]]*\\]|\\([^)]*\\)|[♪♫#*]+"); private val NAME = Regex("^[A-Z][A-Z .'’-]{1,24}:\\s+")
    private fun clean(s: String): String { val x = TAG.replace(s, "").replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
        // «[door creaks]», «(SIGHS)», notes: nobody says them; «JOHN: Hello» — only what is said
        return NAME.replace(SOUND.replace(x, " ").replace(Regex("\\s+"), " ").trim(), "").trim().trimStart('>', ' ').takeIf { it.any(Char::isLetterOrDigit) }.orEmpty() }

    private const val PART = 10 * 60_000
    private fun ended(s: String) = s.trimEnd('"', '”', '»', '\'', ')').lastOrNull()?.let { it in ".!?…" } != false
    private val DASH = Regex("^[-–—]\\s*")

    /** What is said, line after line: [Cue]s are cut by the width of the screen, sentences go on through them. */
    fun chapters(cues: List<Cue>): List<BookConverter.Chapter> {
        val out = ArrayList<BookConverter.Chapter>(); var part = -1; var till = -10_000; var last = ""; val cur = StringBuilder(); var lastCue = ""
        fun flush() { val t = cur.toString().trim(); cur.setLength(0); if (t.isNotEmpty()) out.last().paragraphs += t }
        for (c in cues) {
            // the captions a machine makes roll: each says again what the one before said
            val lines = c.lines.filter { it != last || c.lines.size == 1 && c.from - till > 3000 }; if (lines.isEmpty()) continue
            val all = lines.joinToString(" "); if (all == lastCue && c.from - till < 1500) continue; lastCue = all
            if (c.from / PART != part && (cur.isEmpty() || ended(cur.toString()))) { if (out.isNotEmpty()) flush(); part = c.from / PART; out += BookConverter.Chapter(name(part)) }
            for ((n, l) in lines.withIndex()) { val talk = DASH.containsMatchIn(l); val t = DASH.replace(l, "")
                // another one speaks, a pause, the sentence is over and the line is long enough: a new paragraph
                if (talk || n == 0 && (c.from - till > 2500 && ended(cur.toString()) || c.from - till > 8000) || ended(cur.toString()) && cur.length > 160) flush()
                if (cur.isNotEmpty()) cur.append(' '); cur.append(t) }
            last = c.lines.last(); till = c.to
        }
        if (out.isNotEmpty()) flush()
        return out.filter { it.paragraphs.isNotEmpty() }
    }
    private fun clock(m: Int) = if (m >= 60) "%d:%02d:00".format(m / 60, m % 60) else "%d:00".format(m)
    private fun name(part: Int): String = clock(part * 10) + " – " + clock(part * 10 + 10)

    fun parse(text: String, title: String): BookConverter.Book { val ch = chapters(cues(text)); if (ch.isEmpty()) throw IllegalArgumentException("no lines in the subtitles")
        val sample = ch.flatMap { it.paragraphs }.take(60).joinToString(" "); return BookConverter.Book(title, "", ch, lang = if (sample.count { it in 'а'..'я' } * 2 > sample.count { it.isLetter() }) "ru" else "en") }
}
