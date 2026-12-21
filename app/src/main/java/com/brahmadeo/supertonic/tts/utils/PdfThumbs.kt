package com.brahmadeo.supertonic.tts.utils

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * EchoReaderTAT: page pictures of a PDF for the «Страницы» grid. Before, every thumbnail opened the whole PDF
 * anew, and a fast scroll started dozens of them at once on the IO threads — the phone choked (the system's
 * own UI stopped answering). Now: one renderer kept open for the book, the pages drawn one after another
 * (PdfRenderer can only have one page open anyway), and the pictures kept in memory (12 MB), so scrolling
 * back shows them at once.
 */
object PdfThumbs {
    private val lock = Mutex()
    private var path: String? = null
    private var pfd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private val cache = object : android.util.LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    /** The cached picture of page [page], or null (not drawn yet) — for the first frame, without waiting. */
    fun cached(file: File, page: Int): Bitmap? = cache.get(file.path + "#" + page)

    suspend fun get(file: File, page: Int, w: Int = 300, h: Int = 400): Bitmap? {
        val key = file.path + "#" + page
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            lock.withLock {
                cache.get(key)?.let { return@withLock it }
                try {
                    if (path != file.path || renderer == null) {
                        close()
                        val d = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                        pfd = d
                        renderer = PdfRenderer(d)
                        path = file.path
                    }
                    val r = renderer ?: return@withLock null
                    if (page !in 0 until r.pageCount) return@withLock null
                    val p = r.openPage(page)
                    try {
                        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        b.eraseColor(android.graphics.Color.WHITE)
                        p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        cache.put(key, b)
                        b
                    } finally {
                        try { p.close() } catch (_: Exception) {}
                    }
                } catch (e: Exception) {
                    close()
                    null
                }
            }
        }
    }

    private fun close() {
        try { renderer?.close() } catch (_: Exception) {}
        try { pfd?.close() } catch (_: Exception) {}
        renderer = null; pfd = null; path = null
    }
}
