package com.brahmadeo.supertonic.tts.read

/** EchoReaderTAT, «Читать»: the reader's own book cut into episodes of three minutes or so — where it is most interesting to stop. */
object Episodes {
    const val MIN = 1100; const val AIM = 1900; const val MAX = 2900

    /** Where each episode of a chapter begins and ends. A short chapter is one episode. */
    fun split(text: String): List<IntRange> {
        val out = ArrayList<IntRange>(); var at = 0; val n = text.trimEnd().length
        while (at < n) {
            if (n - at <= MAX) { out += at until n; break }
            var best = -1; var score = Float.NEGATIVE_INFINITY
            var i = text.indexOf('\n', at + MIN)
            while (i in 0..at + MAX) {
                val rest = n - i
                val s = hook(text, at, i) - Math.abs(i - at - AIM) / 900f - (if (rest < MIN) 3f else 0f)
                if (s > score) { score = s; best = i }
                i = text.indexOf('\n', i + 1)
            }
            if (best < 0) best = sentence(text, at + AIM, at + MAX) ?: (at + AIM)       // one endless paragraph
            out += at until best
            at = best; while (at < n && text[at].isWhitespace()) at++
        }
        return out
    }

    /** How strongly the end of the paragraph before [end] makes one want to go on. */
    private fun hook(t: String, from: Int, end: Int): Float {
        var e = end; while (e > from && t[e - 1].isWhitespace()) e--
        if (e <= from) return -5f
        var q = e; while (q > from && t[q - 1] in "\"”’'»)") q--
        val start = t.lastIndexOf('\n', e - 1).coerceAtLeast(from); val len = e - start
        var s = when (t.getOrNull(q - 1)) { '?' -> 1.6f; '!' -> 1.1f; '…' -> 1.4f; '.' -> 0.4f; ':' -> -2f; ',' -> -2f; else -> 0f }
        if (t.startsWith("...", q - 3)) s = 1.4f
        if (len in 8..90) s += 0.7f                 // a short line on its own is a blow
        return s
    }
    private fun sentence(t: String, from: Int, to: Int): Int? { for (i in from until minOf(to, t.length - 1)) if (t[i] in ".!?" && t[i + 1].isWhitespace()) return i + 1; return null }

    private val LOUD = Regex("\\b[A-Z]{2,}(?:['’][A-Z]+)?(?:[ ,]+(?:[A-Z]{2,}(?:['’][A-Z]+)?|[AI]))+\\b|\\b[A-Z]{3,}\\b|\\b(?:HE|ME|WE|IT|GO|NO|SO|MY|IS|DO|TO|ON|IN|OF|AT|UP)\\b")
    private val SHORT = setOf("USA", "FBI", "CIA", "VIP", "BBC", "ATM", "GPS")

    /** For the voice: words in capitals are said, not spelled («WHICH ONE OF US?»); real short names stay as they are. */
    fun aloud(text: String): String = LOUD.replace(text) { m ->
        m.value.split(' ').joinToString(" ") { w -> if (w == "I" || w.trimEnd(',') in SHORT) w else w.lowercase() }.replaceFirstChar { it.uppercase() } }

    /** The first sentence of [text] from [at]: what waits in the next episode. */
    fun opening(text: String, at: Int, max: Int = 160): String {
        val s = text.substring(at.coerceIn(0, text.length)).trimStart().replace(Regex("\\s+"), " ")
        var cut = -1
        for (i in 0 until minOf(s.length - 1, max)) if (s[i] in ".!?…" && s[i + 1] == ' ' && i > 24) { cut = i + 1; break }
        if (cut > 0) return s.substring(0, cut)
        if (s.length <= max) return s
        return s.substring(0, s.lastIndexOf(' ', max).coerceAtLeast(max / 2)) + "…"
    }
}
