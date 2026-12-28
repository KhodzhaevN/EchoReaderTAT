package com.brahmadeo.supertonic.tts.utils

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Log
import com.brahmadeo.supertonic.tts.Cards
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * EchoReaderTAT: one dictionary with ContexTAT on the same phone (and, through it, with the computer). The words of the
 * books and the answers in the cards are given to it; answers given there come back into the cards: the later one
 * counts. No ContexTAT on the phone — nothing happens.
 */
object ContexLink {
    private val AT: Uri = Uri.parse("content://io.github.khodzhaevn.contextat.reader")
    private const val PART = 150            // words in one call (a call between apps holds a megabyte)
    private val worker = Executors.newSingleThreadExecutor()
    private val waiting = AtomicBoolean(false)
    @Volatile private var last = 0L

    /** In the background; [force] — a word was just kept or cards answered, otherwise not oftener than every 5 minutes. */
    fun soon(c: Context, force: Boolean = false) {
        if (!force && System.currentTimeMillis() - last < 300_000L) return
        if (!waiting.compareAndSet(false, true)) return
        val app = c.applicationContext
        worker.execute {
            waiting.set(false)
            try { exchange(app) } catch (e: Exception) { Log.w("ContexLink", "not exchanged: ${e.message}") }
        }
    }

    private fun exchange(c: Context) {
        val client = c.contentResolver.acquireUnstableContentProviderClient(AT) ?: return
        try {
            last = System.currentTimeMillis()
            val titles = HashMap<String, String>()
            val words = Quotes.archive(c).filter { it.isWord && it.text.isNotBlank() }.distinctBy { it.text.trim().lowercase() }
            for (part in words.chunked(PART)) {
                val a = JSONArray()
                for (q in part) {
                    val o = JSONObject().put("term", q.text.trim()).put("tr", q.tr).put("ex", q.ex.takeIf { it != q.text }.orEmpty())
                        .put("source", titles.getOrPut(q.book) { BookAch.titleOf(c, q.book) }).put("created", q.at / 1000.0)
                    Cards.record(c, q.text)?.let { (box, due, at) ->
                        o.put("srs", at / 1000.0).put("interval", Cards.STEPS[box].toDouble())
                            .put("due", LocalDate.ofEpochDay(due).atTime(4, 0).atZone(ZoneId.systemDefault()).toEpochSecond().toDouble())
                    }
                    a.put(o)
                }
                val back = client.call("words", null, Bundle().apply { putString("words", a.toString()) })?.getString("words") ?: return
                val r = JSONObject(back)
                for (q in part) {
                    val o = r.optJSONObject(q.text.trim()) ?: continue
                    if (q.tr.isBlank() && o.optString("tr").isNotBlank()) Quotes.setTranslation(c, q.book, q.text, o.optString("tr"))
                    val at = (o.optDouble("srs", 0.0) * 1000).toLong()
                    val mine = Cards.record(c, q.text)
                    if (at <= 0L || at <= (mine?.third ?: 0L) + 500) continue
                    val learnt = o.optString("state") == "review"
                    val days = o.optDouble("interval", 0.0)
                    val box = if (learnt) Cards.STEPS.indexOfLast { it <= days + 0.5 }.coerceAtLeast(1) else 0
                    val due = if (learnt) Instant.ofEpochMilli((o.optDouble("due") * 1000).toLong()).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() else LocalDate.now().toEpochDay()
                    Cards.keep(c, q.text, box, due, at)
                }
            }
        } finally { client.close() }
    }
}
