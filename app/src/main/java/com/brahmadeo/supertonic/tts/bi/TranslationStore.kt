package com.brahmadeo.supertonic.tts.bi

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.MessageDigest

/**
 * EchoReaderTAT: what was translated once is never asked again: a book read a second time, or on the train, has its
 * translation at hand. Kept by who translated it ([Interpreter.Engine]) and by the sentence itself, not by the book.
 */
internal class TranslationStore private constructor(c: Context) : SQLiteOpenHelper(c, "translations.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) { db.execSQL("CREATE TABLE t (k TEXT PRIMARY KEY NOT NULL, v TEXT NOT NULL, at INTEGER NOT NULL) WITHOUT ROWID") }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {}

    /** The last ones used are in the memory: the page scrolled back is drawn at once. */
    private val near = object : LinkedHashMap<String, String>(256, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, String>?) = size > 4000 }

    fun get(engine: String, lines: List<String>): Map<String, String> {
        val out = HashMap<String, String>(); val ask = ArrayList<Pair<String, String>>()
        for (l in lines) { val k = key(engine, l); val v = synchronized(near) { near[k] }; if (v != null) out[l] = v else ask += k to l }
        try { for (part in ask.chunked(200)) { val by = part.toMap()
            readableDatabase.rawQuery("SELECT k, v FROM t WHERE k IN (" + part.joinToString(",") { "?" } + ")", part.map { it.first }.toTypedArray()).use { r ->
                while (r.moveToNext()) { val k = r.getString(0); val v = r.getString(1); by[k]?.let { out[it] = v }; synchronized(near) { near[k] = v } } } } } catch (_: Exception) { }
        return out
    }

    fun put(engine: String, found: Map<String, String>) {
        if (found.isEmpty()) return
        val now = System.currentTimeMillis()
        synchronized(near) { for ((l, v) in found) near[key(engine, l)] = v }
        try { val db = writableDatabase; db.beginTransaction()
            try { for ((l, v) in found) db.insertWithOnConflict("t", null, ContentValues().apply { put("k", key(engine, l)); put("v", v); put("at", now) }, SQLiteDatabase.CONFLICT_REPLACE); db.setTransactionSuccessful() } finally { db.endTransaction() }
            if (++writes % 200 == 0) trim(db) } catch (_: Exception) { }
    }
    private var writes = 0
    /** About twenty books; the oldest quarter goes when there is more. */
    private fun trim(db: SQLiteDatabase) { val n = db.compileStatement("SELECT COUNT(*) FROM t").simpleQueryForLong(); if (n > MOST) db.execSQL("DELETE FROM t WHERE k IN (SELECT k FROM t ORDER BY at LIMIT ${MOST / 4})") }

    fun count(): Long = try { readableDatabase.compileStatement("SELECT COUNT(*) FROM t").simpleQueryForLong() } catch (_: Exception) { 0 }
    fun clear() { synchronized(near) { near.clear() }; try { writableDatabase.execSQL("DELETE FROM t") } catch (_: Exception) { } }

    companion object {
        private const val MOST = 150_000
        @Volatile private var it: TranslationStore? = null
        fun of(c: Context): TranslationStore = it ?: synchronized(this) { it ?: TranslationStore(c.applicationContext).also { s -> it = s } }
        fun key(engine: String, line: String): String { val d = MessageDigest.getInstance("SHA-1").digest(line.trim().toByteArray(Charsets.UTF_8)); val b = StringBuilder(engine).append(':'); for (x in d) { val i = x.toInt() and 255; b.append(HEX[i shr 4]).append(HEX[i and 15]) }; return b.toString() }
        private const val HEX = "0123456789abcdef"
    }
}
