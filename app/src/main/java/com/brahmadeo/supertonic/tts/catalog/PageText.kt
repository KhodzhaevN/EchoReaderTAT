package com.brahmadeo.supertonic.tts.catalog

import com.brahmadeo.supertonic.tts.utils.BookConverter

/**
 * EchoReaderTAT: a book of the catalogue as its publisher keeps it: XHTML pages and a list of their order (content.opf), made into
 * chapters and paragraphs. The pages are taken from GitHub (Standard Ebooks) or out of an EPUB (Project Gutenberg).
 * No Android here: the rules are tried on the computer against all the books of the catalogue.
 */
object PageText {
    /** What content.opf says of the book. The paths are as they are given there: counted from its own folder. */
    class Package(val title: String, val authors: List<String>, val spine: List<String>, val cover: String?)

    private val ITEM = Regex("<item\\b([^>]*)>"); private val REF = Regex("<itemref\\b([^>]*)>"); private val ATTR = Regex("([\\w:-]+)\\s*=\\s*(\"([^\"]*)\"|'([^']*)')")
    private fun attrs(s: String): Map<String, String> = ATTR.findAll(s).associate { it.groupValues[1] to unescape(it.groupValues[3] + it.groupValues[4]) }

    fun opf(xml: String): Package {
        val items = ITEM.findAll(xml).map { attrs(it.groupValues[1]) }.toList(); val by = items.associateBy { it["id"].orEmpty() }
        val spine = REF.findAll(xml).map { attrs(it.groupValues[1]) }.filter { it["linear"] != "no" }.mapNotNull { by[it["idref"].orEmpty()] }.filter { it["media-type"].orEmpty().let { m -> m.contains("html") || m.isEmpty() } }.mapNotNull { it["href"] }.map { it.substringBefore('#') }.distinct().toList()
        fun all(tag: String) = Regex("<dc:$tag\\b[^>]*>(.*?)</dc:$tag>", RegexOption.DOT_MATCHES_ALL).findAll(xml).map { unescape(it.groupValues[1]).trim() }.filter { it.isNotEmpty() }.toList()
        val pic = items.firstOrNull { it["properties"].orEmpty().split(' ').contains("cover-image") } ?: Regex("<meta\\b[^>]*name=\"cover\"[^>]*>").find(xml)?.let { by[attrs(it.value)["content"].orEmpty()] }
        return Package(all("title").firstOrNull().orEmpty(), all("creator"), spine, pic?.takeIf { it["media-type"].orEmpty().let { m -> m == "image/jpeg" || m == "image/png" } }?.get("href"))
    }

    /** Pages about the file, not of the book. */
    private val SKIP = Regex("(?i)(^|/)(titlepage|halftitlepage|imprint|colophon|uncopyright|endnotes|loi|toc|nav|cover|wrap0000|pg-header|pg-footer)[^/]*\\.x?html?$")
    fun counts(path: String) = !SKIP.containsMatchIn(path)

    private val BLOCKS = setOf("p", "h1", "h2", "h3", "h4", "h5", "h6", "li", "dt", "dd", "tr", "blockquote", "div", "section", "article", "header", "hgroup", "footer", "table", "ul", "ol", "dl", "hr", "figure", "figcaption", "pre", "body", "main", "aside", "center", "caption", "tbody", "thead")
    private val DROP = setOf("head", "script", "style", "svg", "math", "audio", "video", "object", "iframe", "figure", "img", "nav", "title")
    private val VOID = setOf("br", "hr", "img", "meta", "link", "input", "wbr", "col", "source")

    /**
     * The chapters of one page: a heading begins a new one. [part] — the name of the volume or part the page goes on with; a page with nothing but
     * a heading («Part II») is a chapter without paragraphs: its name goes to the next one ([BookConverter.postprocess]).
     */
    fun chapters(xhtml: String): List<BookConverter.Chapter> {
        val out = ArrayList<BookConverter.Chapter>(); var cur: BookConverter.Chapter? = null; val b = StringBuilder(); val head = ArrayList<String>()
        class Tag(val name: String, val drop: Boolean, val heading: Boolean, val verse: Boolean, val letter: Boolean)
        val stack = ArrayList<Tag>(); var dropping = 0; var heading = 0; var verse = 0
        fun chapter() = cur ?: BookConverter.Chapter("").also { cur = it; out += it }
        /** The heading is over: its lines are one name. */
        fun name() { if (head.isEmpty()) return; val t = title(head); head.clear(); if (t.isEmpty()) return
            val c = cur; if (c != null && c.paragraphs.isEmpty() && c.title.isEmpty()) c.title = t else if (c != null && c.paragraphs.isEmpty()) c.title = join(c.title, t) else cur = BookConverter.Chapter(t).also { out += it } }
        fun flush() { val t = clean(b.toString()); b.setLength(0); if (t.isEmpty()) return; if (heading > 0) { head += t; return }; name(); chapter().paragraphs += t }
        var i = 0; val n = xhtml.length
        while (i < n) {
            val lt = xhtml.indexOf('<', i).let { if (it < 0) n else it }
            if (lt > i && dropping == 0) b.append(xhtml, i, lt)
            if (lt >= n) break
            if (xhtml.startsWith("<!--", lt)) { i = xhtml.indexOf("-->", lt).let { if (it < 0) n else it + 3 }; continue }
            if (xhtml.startsWith("<![CDATA[", lt)) { val z = xhtml.indexOf("]]>", lt).let { if (it < 0) n else it }; if (dropping == 0) b.append(xhtml, minOf(lt + 9, z), z); i = minOf(n, z + 3); continue }
            val gt = xhtml.indexOf('>', lt).let { if (it < 0) n - 1 else it }; val raw = xhtml.substring(lt + 1, gt); i = gt + 1
            if (raw.isEmpty() || raw[0] == '!' || raw[0] == '?') continue
            val close = raw[0] == '/'; val nm = raw.trimStart('/').takeWhile { it.isLetterOrDigit() || it == ':' }.lowercase().substringAfter(':'); if (nm.isEmpty()) continue
            if (close) {
                val k = stack.indexOfLast { it.name == nm }; if (k < 0) continue
                while (stack.size > k) { val t = stack.removeAt(stack.lastIndex); if (t.name in BLOCKS && dropping == 0) flush(); if (t.drop) dropping--; if (t.verse) verse--; if (t.heading) { heading--; if (heading == 0) name() } }
                if (nm == "td" || nm == "th") if (dropping == 0) b.append("  ")
                continue
            }
            val a = if (raw.length > nm.length + 2) attrs(raw) else emptyMap(); val kind = a["epub:type"].orEmpty() + " " + a["class"].orEmpty()
            if (nm == "br") { if (dropping == 0) if (heading > 0) b.append(' ') else if (verse > 0) flush() else b.append(' '); continue }
            if (nm == "hr") { if (dropping == 0) { flush(); val c = cur; if (c != null && c.paragraphs.isNotEmpty() && c.paragraphs.last() != STARS) c.paragraphs += STARS }; continue }
            if (nm in VOID || raw.endsWith("/")) continue
            // (the footnote's number in the text, the page's number of the paper book, what the library writes about itself)
            val drop = nm in DROP || kind.contains("noteref") || kind.contains("pagenum") || kind.contains("pagebreak") || kind.contains("pg-boilerplate") || kind.contains("pgheader") || kind.contains("pgfooter") || kind.contains("footnote") || a["id"].orEmpty().let { it == "pg-header" || it == "pg-footer" } || a["hidden"] != null || a["role"] == "doc-pagebreak" || a["class"].orEmpty().split(' ').any { it in PICTURES }
            val h = nm == "hgroup" || nm.length == 2 && nm[0] == 'h' && nm[1] in '1'..'6'
            // the heading of a letter or a poem inside a chapter is its line, not a chapter
            val inside = h && stack.any { it.letter }
            val v = VERSE.any { kind.contains(it) }
            if (nm in BLOCKS && dropping == 0) flush()
            if (drop) dropping++; if (h && !inside) heading++; if (v) verse++
            // a tag that is never closed in such pages would hold the rest of the page
            if (nm == "p" || nm == "li") { val k = stack.indexOfLast { it.name == nm }; if (k >= 0 && nm == "p") { while (stack.size > k) { val t = stack.removeAt(stack.lastIndex); if (t.drop) dropping--; if (t.verse) verse--; if (t.heading) heading-- } } }
            stack += Tag(nm, drop, h && !inside, v, nm == "blockquote" || kind.contains("z3998:letter") || kind.contains("poem") || kind.contains("z3998:verse"))
        }
        flush(); name()
        for (c in out) while (c.paragraphs.lastOrNull() == STARS) c.paragraphs.removeAt(c.paragraphs.lastIndex)
        // the parts of a story are called by its name: «A Scandal in Bohemia. II», not «II»
        var over = ""; for (c in out) { val m = PART.matchEntire(c.title); if (m != null) over = m.groupValues[1] else if (over.isNotEmpty() && NUMBER.matches(c.title)) c.title = join(over, c.title) else over = "" }
        return out.filter { it.title.isNotEmpty() || it.paragraphs.isNotEmpty() }
    }
    private val PART = Regex("(.{4,}?)\\. (?:I|1)"); private val NUMBER = Regex("[IVXLC]{1,7}|\\d{1,3}")
    const val STARS = "* * *"
    /** A picture and what is written under it: there is no picture here. */
    private val PICTURES = setOf("fig", "figcenter", "figleft", "figright", "figure", "illus", "illustration", "illo", "caption", "imgcaption", "toc", "covernote", "transnote", "tnote", "transcriber")
    private val LISTS = Regex("(?i)^(table of )?contents\\.?$|^(list of )?illustrations\\.?$|^transcriber.{0,3}s? notes?.*")
    private val VERSE = listOf("z3998:poem", "z3998:verse", "z3998:song", "z3998:hymn", "poetry", "stanza", "verse", "poem")

    /** «Chapter I» and «Down the Rabbit-Hole» are one name; a number alone is made readable. */
    private fun title(lines: List<String>): String { val l = lines.map { it.trim().trimEnd('.') }.filter { it.isNotEmpty() && it != STARS }; if (l.isEmpty()) return ""
        val first = l[0]; val rest = l.drop(1).joinToString(". "); return if (rest.isEmpty()) first.take(160) else "$first. $rest".take(160) }
    private fun join(a: String, b: String) = if (a == b) a else "${a.trimEnd('.')}. $b".take(200)

    private val SPACE = Regex("[\\s\\u00A0\\u2000-\\u200B\\u202F\\u205F\\u3000]+"); private val NOTHING = Regex("[\\u2060\\uFEFF\\u00AD\\u200C\\u200D]")
    internal fun clean(s: String): String = SPACE.replace(NOTHING.replace(unescape(s), ""), " ").trim()

    private val ENTITY = Regex("&(#x?[0-9A-Fa-f]+|\\w+);")
    private val NAMED = mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "mdash" to "—", "ndash" to "–", "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”", "hellip" to "…", "eacute" to "é", "egrave" to "è", "agrave" to "à", "ccedil" to "ç", "oelig" to "œ", "aelig" to "æ", "AElig" to "Æ", "pound" to "£", "deg" to "°", "frac12" to "½", "frac14" to "¼", "ecirc" to "ê", "ocirc" to "ô", "uuml" to "ü", "ouml" to "ö", "auml" to "ä", "iuml" to "ï", "shy" to "", "thinsp" to " ", "ensp" to " ", "emsp" to " ", "copy" to "©", "sect" to "§", "times" to "×", "middot" to "·", "bull" to "•")
    fun unescape(s: String): String = if ('&' !in s) s else ENTITY.replace(s) { m -> val x = m.groupValues[1]
        if (x[0] == '#') try { String(Character.toChars(if (x[1] == 'x' || x[1] == 'X') x.substring(2).toInt(16) else x.substring(1).toInt())) } catch (_: Exception) { "" } else NAMED[x] ?: m.value }

    /** The whole book out of its pages. [read] gives a page by its path; what it cannot give is a mistake, not a hole in the book. */
    fun book(p: Package, title: String, author: String, cover: ByteArray?, read: (String) -> String): BookConverter.Book {
        val all = p.spine.filter { counts(it) }.flatMap { chapters(read(it)) }
        // what Gutenberg itself puts at the end or the beginning of a page without a mark
        for (c in all) c.paragraphs.removeAll { it.startsWith("*** START OF") || it.startsWith("*** END OF") || it.startsWith("End of the Project Gutenberg") || it.startsWith("End of Project Gutenberg") }
        // a list of the chapters is not a chapter: nearly every line of it is the name of one
        val names = all.map { bare(it.title) }.filter { it.length > 3 }
        fun contents(c: BookConverter.Chapter) = c.paragraphs.size >= 5 && c.paragraphs.count { p -> p.length < 120 && bare(p).let { x -> x.length > 3 && names.any { it.contains(x) || x.contains(it) && it.length * 2 > x.length } } } * 10 >= c.paragraphs.size * 7
        return BookConverter.Book(title, author, all.filterNot { LISTS.matches(it.title) || contents(it) }, cover, if (cover == null) null else "image/jpeg", lang = "en")
    }

    private fun bare(s: String) = s.filter { it.isLetter() }.lowercase()

    /** A book out of an EPUB made by somebody else: the same rules, so nothing but the book itself is left of it. */
    fun epub(file: java.io.File, title: String = "", author: String = ""): BookConverter.Book = java.util.zip.ZipFile(file).use { z ->
        fun text(n: String) = z.getEntry(n)?.let { e -> z.getInputStream(e).use { it.readBytes().toString(Charsets.UTF_8) } }
        val opf = text("META-INF/container.xml")?.let { Regex("full-path=\"([^\"]+)\"").find(it)?.groupValues?.get(1) } ?: throw java.io.IOException("не EPUB")
        val dir = opf.substringBeforeLast('/', ""); fun at(p: String) = java.net.URLDecoder.decode(p.replace("+", "%2B"), "UTF-8").let { if (dir.isEmpty()) it else "$dir/$it" }
        val p = opf(text(opf) ?: throw java.io.IOException("не EPUB")); val pic = p.cover?.let { c -> z.getEntry(at(c))?.takeIf { it.size in 1..4_000_000 && c.endsWith("jpg", true) || c.endsWith("jpeg", true) }?.let { e -> z.getInputStream(e).use { it.readBytes() } } }
        book(p, title.ifEmpty { p.title }, author.ifEmpty { p.authors.joinToString(", ") }, pic) { text(at(it)) ?: throw java.io.IOException("нет страницы $it") }
    }
}
