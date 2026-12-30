package com.brahmadeo.supertonic.tts.catalog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.brahmadeo.supertonic.tts.bi.Net
import com.brahmadeo.supertonic.tts.bi.NetError
import com.brahmadeo.supertonic.tts.utils.BookConverter
import com.brahmadeo.supertonic.tts.utils.EbookManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.ZipInputStream

/** A book found in Project Gutenberg. */
class GutBook(val id: Int, val title: String, val author: String)
/** All that is told of it there. [died] — the last year of the author's (the translator's) life, 0 — not told; [american] — first printed in the USA. */
class GutInfo(val book: GutBook, val summary: String, val ease: String, val language: String, val died: Int, val american: Boolean, val text: Boolean) {
    /** The same rule as for the list: seventy years; an American book free at home is free here too. */
    fun free(year: Int) = american || died in 1 until year - 70
}

/** EchoReaderTAT: a book brought from the net into the library: as clean chapters, with a cover, whatever it was there. */
object Fetch {
    private const val REPO = "https://codeload.github.com/standardebooks/%s/zip/refs/heads/master"
    private const val RAW = "https://raw.githubusercontent.com/standardebooks/%s/master/%s"
    private const val GUT = "https://www.gutenberg.org"
    /** Pictures of an illustrated book weigh a hundred megabytes and lie before its text: such a book is taken page by page. */
    private const val HEAVY = 9_000_000L

    /** Where the book lies once it is here. The same book taken again is the same file: its place and its cards stay. */
    fun file(c: Context, key: String): File = File(c.filesDir, "ebooks/book_" + java.security.MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).take(8).joinToString("") { "%02x".format(it) } + ".epub")
    fun file(c: Context, b: CatBook) = file(c, "se:" + b.path)
    fun file(c: Context, b: GutBook) = file(c, "pg:" + b.id)
    fun has(c: Context, f: File) = f.isFile && EbookManager.getRecentBooks(c).any { it.path == f.absolutePath }

    /** The book in the library, opened or not. [say] — what is going on, for the screen. */
    suspend fun bring(c: Context, b: CatBook, say: (String) -> Unit): File = withContext(Dispatchers.IO) {
        val to = file(c, b); if (to.isFile) { EbookManager.addBook(c, b.title, to.absolutePath); return@withContext to }
        var got: BookConverter.Book? = null; var why: Exception? = null
        // (one archive for a book of many chapters; a book of few is quicker, and if it is full of pictures much lighter, page by page)
        val byPages: suspend () -> BookConverter.Book = { pages(b, say) }; val byArchive: suspend () -> BookConverter.Book = { whole(b, say) }
        for (way in (if (b.files <= 30) listOf(byPages, byArchive) else listOf(byArchive, byPages)) + listOf<suspend () -> BookConverter.Book>({ if (b.gutenberg > 0) gutenberg(c, b.gutenberg, b.title, b.author, say) else throw IOException("нет") }))
            try { got = way(); break } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Catalog", "${b.path}: ${e.message}"); if (why == null || (why as? NetError)?.code == 0) why = e; if (!Net.online(c)) break }
        keep(c, got ?: throw why ?: IOException("не получилось"), to, b.title, b.author, say)
    }
    suspend fun bring(c: Context, b: GutBook, say: (String) -> Unit): File = withContext(Dispatchers.IO) {
        val to = file(c, b); if (to.isFile) { EbookManager.addBook(c, b.title, to.absolutePath); return@withContext to }
        keep(c, gutenberg(c, b.id, b.title, b.author, say), to, b.title, b.author, say)
    }

    private fun keep(c: Context, raw: BookConverter.Book, to: File, title: String, author: String, say: (String) -> Unit): File {
        say("Собирается книга"); if (raw.chapters.sumOf { it.textLength } < 2000) throw IOException("в файле нет текста")
        val cover = try { Cover.jpeg(raw.cover, title, author) } catch (_: Throwable) { raw.cover }
        BookConverter.writeEpub(BookConverter.postprocess(BookConverter.Book(title, author, raw.chapters, cover, if (cover == null) null else "image/jpeg", raw.notes, "en")), to)
        EbookManager.setAuthor(c, to.absolutePath, author); EbookManager.addBook(c, title, to.absolutePath)
        // its words are counted right here: the library shows at once how many of them are known
        try { kotlinx.coroutines.runBlocking { com.brahmadeo.supertonic.tts.read.ReadStore.counted(c, to.absolutePath, raw.chapters.joinToString("\n") { it.paragraphs.joinToString("\n") }) } } catch (_: Exception) { }
        return to
    }

    // ------------------------------------------------------------------ Standard Ebooks, from their own pages on GitHub

    /** The whole book by one question: an archive of its folder. Only what is needed of it is kept. */
    private suspend fun whole(b: CatBook, say: (String) -> Unit): BookConverter.Book = withContext(Dispatchers.IO) {
        say("Соединение"); val con = open(REPO.format(b.repo)); val here = coroutineContext
        try {
            val got = HashMap<String, ByteArray>(); var cover: ByteArray? = null; var said = 0L
            val counted = Counted(con.inputStream) { n -> here.ensureActive(); if (got.none { it.key.startsWith("text/") } && n > HEAVY) throw IOException("большая"); if (n - said > 80_000) { said = n; say("Скачано " + megabytes(n)) } }
            ZipInputStream(counted).use { z -> var inText = false
                while (true) { val e = z.nextEntry ?: break; val n = e.name.substringAfter('/')
                    if (n == "images/cover.jpg") cover = z.readBytes()
                    else if (n == "src/epub/content.opf") got["opf"] = z.readBytes()
                    else if (n.startsWith("src/epub/text/") && n.endsWith(".xhtml")) { got[n.removePrefix("src/epub/")] = z.readBytes(); inText = true }
                    // the text is the last thing of worth in it
                    else if (inText && !e.isDirectory) break } }
            val p = PageText.opf((got["opf"] ?: throw IOException("нет описания")).toString(Charsets.UTF_8))
            PageText.book(p, b.title, b.author, cover) { (got[it] ?: throw IOException("нет страницы $it")).toString(Charsets.UTF_8) }
        } finally { con.disconnect() }
    }

    /** The same page by page. */
    private suspend fun pages(b: CatBook, say: (String) -> Unit): BookConverter.Book = coroutineScope {
        val dir = "src/epub/"; val p = PageText.opf(Net.ask(RAW.format(b.repo, dir + "content.opf"))); val need = p.spine.filter { PageText.counts(it) }; val gate = Semaphore(6); val done = java.util.concurrent.atomic.AtomicInteger()
        val cover = async(Dispatchers.IO) { try { bytes(RAW.format(b.repo, "images/cover.jpg"), 3_000_000) } catch (_: Exception) { null } }
        val got = need.map { path -> async(Dispatchers.IO) { gate.withPermit { val t = try { Net.ask(RAW.format(b.repo, dir + path)) } catch (e: NetError) { if (e.code == 404) throw e; Thread.sleep(700); Net.ask(RAW.format(b.repo, dir + path)) }
            say("Глава ${done.incrementAndGet()} из ${need.size}"); path to t } } }.awaitAll().toMap()
        PageText.book(p, b.title, b.author, cover.await()) { got.getValue(it) }
    }

    // ------------------------------------------------------------------ Project Gutenberg

    private suspend fun gutenberg(c: Context, id: Int, title: String, author: String, say: (String) -> Unit): BookConverter.Book = withContext(Dispatchers.IO) {
        say("Соединение"); val tmp = File(c.cacheDir, "pg$id.epub"); val here = coroutineContext
        try { var last: Exception? = null
            for (kind in listOf("epub.noimages", "epub3.images")) try { val con = open("$GUT/ebooks/$id.$kind"); var said = 0L
                try { Counted(con.inputStream) { n -> here.ensureActive(); if (n > 60_000_000) throw IOException("большая"); if (n - said > 80_000) { said = n; say("Скачано " + megabytes(n)) } }.use { i -> tmp.outputStream().use { i.copyTo(it, 1 shl 16) } } } finally { con.disconnect() }
                return@withContext PageText.epub(tmp, title, author) } catch (e: CancellationException) { throw e } catch (e: Exception) { last = e; if ((e as? NetError)?.code == 0) break }
            throw last ?: IOException("не получилось") } finally { tmp.delete() }
    }

    /** What Gutenberg has by these words, the most read first. */
    suspend fun search(ask: String): List<GutBook> = withContext(Dispatchers.IO) { entries(Net.ask("$GUT/ebooks/search.opds/?query=" + URLEncoder.encode(ask.trim() + " l.en", "UTF-8"), headers = PLAIN, timeout = 20_000)) }
    internal fun entries(xml: String): List<GutBook> = ENTRY.findAll(xml).mapNotNull { m -> val e = m.groupValues[1]; val id = Regex("<id>[^<]*/ebooks/(\\d+)\\.opds</id>").find(e)?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
        GutBook(id, one(e, "title"), one(e, "content")) }.filter { it.title.isNotEmpty() }.distinctBy { it.id }.toList()

    suspend fun info(b: GutBook): GutInfo = withContext(Dispatchers.IO) { about(b, Net.ask("$GUT/ebooks/${b.id}.opds", headers = PLAIN, timeout = 20_000)) }
    internal fun about(b: GutBook, xml: String): GutInfo {
        val e = ENTRY.find(xml)?.groupValues?.get(1).orEmpty(); val lines = Regex("<p>(.*?)</p>", RegexOption.DOT_MATCHES_ALL).findAll(e).map { PageText.clean(it.groupValues[1].replace(Regex("<[^>]+>"), "")) }.toList()
        fun line(name: String) = lines.firstOrNull { it.startsWith("$name:") }?.substringAfter(':')?.trim().orEmpty()
        // whoever wrote or translated it last to die: «Doyle, Arthur Conan, 1859-1930»
        val years = lines.filter { l -> listOf("Author:", "Translator:", "Editor:", "Contributor:", "Adapter:").any { l.startsWith(it) } }.map { Regex("-\\s*(\\d{4})\\??$").find(it)?.groupValues?.get(1)?.toInt() ?: 0 }
        return GutInfo(GutBook(b.id, one(e, "title").ifEmpty { b.title }, b.author), line("Summary").removeSuffix("(This is an automatically generated summary.)").trim(), line("Reading Level").removePrefix("Reading ease score:").trim(), Regex("<dcterms:language>(\\w+)").find(e)?.groupValues?.get(1).orEmpty(),
            if (years.isEmpty() || 0 in years) 0 else years.max(), Regex("terms/LCC\"\\s+term=\"PS\"").containsMatchIn(e), !e.contains("term=\"Sound\"") && e.contains("epub"))
    }
    private val ENTRY = Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL)
    private fun one(e: String, tag: String) = Regex("<$tag\\b[^>]*>(.*?)</$tag>", RegexOption.DOT_MATCHES_ALL).find(e)?.groupValues?.get(1)?.let { PageText.clean(it.replace(Regex("<[^>]+>"), " ")) }.orEmpty()
    private val PLAIN = mapOf("Accept" to "application/atom+xml,text/xml,*/*", "Accept-Language" to "en")

    // ------------------------------------------------------------------

    private fun open(url: String): HttpURLConnection { val con = try { URL(url).openConnection() as HttpURLConnection } catch (e: Exception) { throw NetError(0, e.message.orEmpty()) }
        con.connectTimeout = 15_000; con.readTimeout = 30_000; con.instanceFollowRedirects = true
        val code = try { con.responseCode } catch (e: IOException) { con.disconnect(); throw NetError(0, e.message.orEmpty()) }
        if (code !in 200..299) { con.disconnect(); throw NetError(code, "ответ $code") }; return con }
    internal fun bytes(url: String, most: Int): ByteArray { val con = open(url); try { val o = ByteArrayOutputStream(); val part = ByteArray(1 shl 15); con.inputStream.use { i -> while (true) { val n = i.read(part); if (n < 0) break; o.write(part, 0, n); if (o.size() > most) throw IOException("большая") } }; return o.toByteArray() } finally { con.disconnect() } }
    private fun megabytes(n: Long) = String.format(java.util.Locale("ru"), "%.1f МБ", n / 1_048_576.0)

    private class Counted(i: InputStream, val on: (Long) -> Unit) : FilterInputStream(i) { private var n = 0L
        override fun read(): Int = super.read().also { if (it >= 0) { n++; on(n) } }
        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) { n += it; on(n) } } }

    fun said(e: Exception): String = when { (e as? NetError)?.code == 0 -> "Нет связи с сайтом. Проверьте интернет и попробуйте ещё раз."; e is NetError && e.code == 429 -> "Сайт просит подождать. Попробуйте через несколько минут."; e is NetError && e.code == 404 -> "Этой книги там больше нет."; e is NetError && e.code > 0 -> "Сайт ответил ошибкой ${e.code}."; e.message == "в файле нет текста" -> "В файле книги нет текста."; else -> "Книгу скачать не получилось. Попробуйте ещё раз." }
}

/** The cover of a book from the catalogue: its picture with the name on a dark band, as its publisher makes them; no picture — a cover of one colour. */
internal object Cover {
    private const val W = 480; private const val H = 720
    /** Quiet colours; a book has always the same one. */
    val COLOURS = intArrayOf(0xFF2F4B4E.toInt(), 0xFF5B3A35.toInt(), 0xFF3B4664.toInt(), 0xFF55502F.toInt(), 0xFF4A3552.toInt(), 0xFF2E5140.toInt(), 0xFF6A4A2B.toInt(), 0xFF3A3F44.toInt())
    fun colour(title: String) = COLOURS[Math.floorMod(title.hashCode(), COLOURS.size)]

    fun jpeg(picture: ByteArray?, title: String, author: String): ByteArray {
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); val k = Canvas(b); k.drawColor(colour(title))
        val img = picture?.let { p -> val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(p, 0, p.size, o); o.inSampleSize = maxOf(1, minOf(o.outWidth / W, o.outHeight / H)); o.inJustDecodeBounds = false; BitmapFactory.decodeByteArray(p, 0, p.size, o) }
        if (img != null) { val r = maxOf(W.toFloat() / img.width, H.toFloat() / img.height); val w = (W / r).toInt(); val h = (H / r).toInt(); val x = (img.width - w) / 2; val y = (img.height - h) / 2
            k.drawBitmap(img, Rect(x, y, x + w, y + h), Rect(0, 0, W, H), Paint(Paint.FILTER_BITMAP_FLAG)); img.recycle() }
        fun lines(t: String, size: Float, bold: Boolean) = StaticLayout.Builder.obtain(t, 0, t.length, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; color = Color.WHITE; typeface = Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL) }, W - 56).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(4).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        val a = lines(title, if (title.length < 24) 48f else if (title.length < 50) 40f else 32f, true); val z = lines(author, 28f, false); val tall = a.height + z.height + 76
        if (img != null) k.drawRect(0f, (H - tall).toFloat(), W.toFloat(), H.toFloat(), Paint().apply { color = 0xD9151515.toInt() })
        k.save(); k.translate(28f, if (img != null) (H - tall + 26).toFloat() else (H - tall) / 2f); a.draw(k); k.translate(0f, a.height + 20f); z.draw(k); k.restore()
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 86, it); b.recycle() }.toByteArray()
    }
}
