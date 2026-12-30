package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import android.net.ConnectivityManager
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** EchoReaderTAT: one short talk with a server. [NetError.code] — its answer; 0 — it was not reached at all. */
internal class NetError(val code: Int, message: String) : IOException(message)

internal object Net {
    /** (Not known — try: the question itself will tell.) */
    fun online(c: Context): Boolean = try { val m = c.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager; m == null || m.activeNetwork != null } catch (_: Exception) { true }
    /** The net costs nothing (Wi-Fi): what may be needed later can be brought now. */
    fun free(c: Context): Boolean = try { (c.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)?.let { it.activeNetwork != null && !it.isActiveNetworkMetered } == true } catch (_: Exception) { false }

    /** Asks [url] (with [body] — by POST) and gives the whole answer; not more than [limit] letters of it. */
    fun ask(url: String, body: String? = null, headers: Map<String, String> = emptyMap(), timeout: Int = 15_000, limit: Int = 4_000_000): String {
        val con = try { URL(url).openConnection() as HttpURLConnection } catch (e: Exception) { throw NetError(0, e.message ?: "адрес") }
        try {
            con.connectTimeout = minOf(timeout, 12_000); con.readTimeout = timeout; con.instanceFollowRedirects = true
            for ((k, v) in headers) con.setRequestProperty(k, v)
            if (body != null) { con.requestMethod = "POST"; con.doOutput = true
                if (headers.keys.none { it.equals("Content-Type", true) }) con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                con.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) } }
            val code = con.responseCode
            val text = (if (code in 200..299) con.inputStream else con.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { r -> val b = StringBuilder(); val part = CharArray(8192)
                while (b.length < limit) { val n = r.read(part); if (n < 0) break; b.append(part, 0, n) }; b.toString() }.orEmpty()
            if (code !in 200..299) throw NetError(code, text.take(300))
            return text
        } catch (e: NetError) { throw e } catch (e: IOException) { throw NetError(0, e.message ?: e.javaClass.simpleName) } catch (e: Exception) { throw NetError(0, e.message ?: e.javaClass.simpleName) } finally { con.disconnect() }
    }
}
