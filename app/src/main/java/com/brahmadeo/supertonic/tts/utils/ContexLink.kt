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
 * counts. The words saved there — in games, on the computer — come into the cards too, and are met in the books.
 * No ContexTAT on the phone — nothing happens.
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
                    answer(c, q.text, o)
                }
            }
            theirs(c, client, words.map { it.text.trim().lowercase() }.toHashSet())
        } finally { client.close() }
    }

    /** The later answer of the two counts. */
    private fun answer(c: Context, word: String, o: JSONObject) {
        val at = (o.optDouble("srs", 0.0) * 1000).toLong()
        if (at <= 0L || at <= (Cards.record(c, word)?.third ?: 0L) + 500) return
        val learnt = o.optString("state") == "review"
        val days = o.optDouble("interval", 0.0)
        val box = if (learnt) Cards.STEPS.indexOfLast { it <= days + 0.5 }.coerceAtLeast(1) else 0
        val due = if (learnt) Instant.ofEpochMilli((o.optDouble("due") * 1000).toLong()).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() else LocalDate.now().toEpochDay()
        Cards.keep(c, word, box, due, at)
    }

    /** The words saved in ContexTAT itself, each taken once: one removed from the cards here does not come back. An older ContexTAT does not know this question. */
    private fun theirs(c: Context, client: android.content.ContentProviderClient, have: HashSet<String>) {
        val p = c.getSharedPreferences("ContexLink", Context.MODE_PRIVATE); var after = p.getLong("theirs", 0L)
        repeat(20) {
            val back = client.call("mine", null, Bundle().apply { putLong("after", after) })?.getString("words") ?: return
            val a = JSONArray(back); if (a.length() == 0) return
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue; val term = o.optString("term").trim(); after = maxOf(after, o.optLong("id"))
                if (term.isEmpty() || term.count { it == ' ' } > 4 || !term.any { it in 'a'..'z' || it in 'A'..'Z' } || !have.add(term.lowercase())) continue
                Quotes.add(c, o.optString("source").trim().take(60).ifEmpty { "ContexTAT" }, "", term, tr = o.optString("tr"), ex = o.optString("ex").ifBlank { term })
                answer(c, term, o)
            }
            p.edit().putLong("theirs", after).apply()
        }
    }
}
