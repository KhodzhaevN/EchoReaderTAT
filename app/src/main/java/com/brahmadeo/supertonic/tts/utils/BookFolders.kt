package com.brahmadeo.supertonic.tts.utils

import android.content.Context
import java.io.File

/** EchoReaderTAT: the reader's own folders in the library. A book is in one folder or in none; the folder of a book removed is forgotten with it. */
object BookFolders {
    private fun p(c: Context) = c.getSharedPreferences("BookFolders", Context.MODE_PRIVATE)
    private fun key(path: String) = "in:" + File(path).name

    fun all(c: Context): List<String> = p(c).getString("names", "").orEmpty().split('\n').filter { it.isNotEmpty() }
    fun of(c: Context, path: String): String? = p(c).getString(key(path), null)?.takeIf { it in all(c) }

    /** A new folder; the name as it was kept, or null — there is nothing in it. */
    fun add(c: Context, name: String): String? {
        val n = name.replace('\n', ' ').trim().take(40); if (n.isEmpty()) return null
        val now = all(c); now.firstOrNull { it.equals(n, true) }?.let { return it }
        p(c).edit().putString("names", (now + n).joinToString("\n")).apply(); return n
    }
    fun rename(c: Context, old: String, new: String) {
        val n = new.replace('\n', ' ').trim().take(40); if (n.isEmpty() || n == old || all(c).any { it != old && it.equals(n, true) }) return
        val e = p(c).edit().putString("names", all(c).joinToString("\n") { if (it == old) n else it })
        for ((k, v) in p(c).all) if (k.startsWith("in:") && v == old) e.putString(k, n)
        e.apply()
    }
    /** The folder goes, its books stay in the library. */
    fun remove(c: Context, name: String) {
        val e = p(c).edit().putString("names", all(c).filter { it != name }.joinToString("\n"))
        for ((k, v) in p(c).all) if (k.startsWith("in:") && v == name) e.remove(k)
        e.apply()
    }
    fun put(c: Context, path: String, folder: String?) = p(c).edit().apply { if (folder == null) remove(key(path)) else putString(key(path), folder) }.apply()
}
