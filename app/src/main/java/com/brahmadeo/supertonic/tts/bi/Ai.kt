package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * EchoReaderTAT: a language model by the reader's own key: explains a phrase, says it simpler, answers a question about it.
 * Any service that speaks as OpenAI does will do. Without a key none of this is offered in the way.
 */
object Ai {
    /** [quick] — what the service wants to be told so that it answers without thinking for a minute first. */
    class Service(val id: String, val name: String, val url: String, val model: String, val about: String, val site: String, val quick: String? = null)
    val SERVICES = listOf(
        Service("deepseek", "DeepSeek", "https://api.deepseek.com/chat/completions", "deepseek-flash", "Платный. Деньги кладут на счёт заранее.", "https://platform.deepseek.com/api_keys", "{\"thinking\":{\"type\":\"disabled\"}}"),
        Service("openrouter", "OpenRouter", "https://openrouter.ai/api/v1/chat/completions", "openrouter/free", "Много моделей по одному ключу, есть бесплатные с дневным ограничением.", "https://openrouter.ai/settings/keys"),
        Service("own", "Другой", "", "", "Любой сервис, который отвечает по правилам OpenAI (chat/completions).", ""))

    private const val PREFS = "BilingualKeys"
    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun service(c: Context): Service = p(c).getString("ai_service", null).let { s -> SERVICES.firstOrNull { it.id == s } } ?: SERVICES[0]
    fun setService(c: Context, id: String) { p(c).edit().putString("ai_service", id).apply(); Interpreter.changed.value++ }
    fun key(c: Context, s: Service = service(c)): String = p(c).getString("ai_key_${s.id}", "").orEmpty()
    fun model(c: Context, s: Service = service(c)): String = p(c).getString("ai_model_${s.id}", "").orEmpty().ifEmpty { s.model }
    fun url(c: Context, s: Service = service(c)): String = p(c).getString("ai_url_${s.id}", "").orEmpty().ifEmpty { s.url }
    fun set(c: Context, s: Service, key: String, model: String, url: String) { p(c).edit().putString("ai_key_${s.id}", key.trim()).putString("ai_model_${s.id}", model.trim().takeIf { it != s.model }.orEmpty())
        .putString("ai_url_${s.id}", whole(url.trim()).takeIf { it != s.url }.orEmpty()).apply(); Interpreter.changed.value++ }
    fun ready(c: Context) = key(c).isNotEmpty() && url(c).startsWith("https://") && model(c).isNotEmpty()

    /** «https://host/v1» is how the address is given on many sites: the rest of it is always the same. */
    internal fun whole(u: String): String = if (u.isEmpty() || u.endsWith("/chat/completions")) u else u.trimEnd('/') + "/chat/completions"

    /** What can be asked about a phrase. */
    class Ask(val id: String, val name: String, internal val task: (lang: String) -> String)
    val ASKS = listOf(
        Ask("explain", "Объяснить") { l -> "Объясни фразу читателю, который учит английский и знает его на уровне B1. Пиши по-$l, коротко: сначала точный перевод одной строкой, потом что в ней трудно (устойчивые выражения, фразовые глаголы, намёк, шутка, устаревшее слово). Если трудного нет, так и скажи." },
        Ask("grammar", "Разобрать грамматику") { l -> "Разбери грамматику фразы для читателя с уровнем B1. Пиши по-$l: какие времена и конструкции здесь стоят, почему именно они и как строятся. Не больше пяти коротких пунктов." },
        Ask("simple", "Сказать проще") { l -> "Перескажи фразу по-английски простыми словами уровня A2, смысл сохрани. Второй строкой дай перевод своего пересказа на $l." },
        Ask("more", "Ещё примеры") { l -> "Возьми из фразы самое полезное для изучающего английский выражение (не имя) и дай с ним четыре живых коротких примера из обычной речи. После каждого примера перевод на $l через тире." })

    /** «русски», «немецки»… for «пиши по-…»; the name of the language itself after «на». */
    private fun tongue(of: String): Pair<String, String> { val t = Interpreter.target(); if (t == "ru") return "русски" to "русский"
        val n = Locale(t).getDisplayLanguage(Locale("ru")).ifEmpty { "русский" }; return n.removeSuffix("й") to n }

    /** [phrase] with what stands around it; [own] — the reader's own question instead of a ready one. */
    suspend fun ask(c: Context, a: Ask?, phrase: String, around: String, own: String = "", word: String = ""): String = withContext(Dispatchers.IO) {
        val (by, on) = tongue(""); val task = a?.task?.invoke(if (a.id == "simple" || a.id == "more") on else by) ?: ("Ответь на вопрос читателя о фразе, пиши по-$by, коротко и по делу. Вопрос: " + own.take(600))
        val s = StringBuilder(task).append("\nОтвечай обычным текстом, без таблиц и заголовков.\n\nФраза: «").append(phrase.take(1200)).append("»"); if (word.isNotEmpty()) s.append("\nЧитатель спрашивает о слове «$word».")
        if (around.isNotEmpty() && around != phrase) s.append("\n\nГде она стоит: «").append(around.take(1800)).append("»")
        plain(talk(c, listOf("user" to s.toString()), 900))
    }

    /** The answer as it is shown: the marks of Markdown are for screens that can draw them. */
    internal fun plain(t: String): String = t.replace("\r", "").replace(Regex("(?m)^#{1,6}\\s*"), "").replace(Regex("\\*\\*(.+?)\\*\\*"), "$1").replace(Regex("(?m)^\\s*[*-]\\s+"), "• ").replace(Regex("`([^`]*)`"), "$1").replace(Regex("\n{3,}"), "\n\n").trim()

    /** The sentences of one place translated together: each knows what was said before it. */
    internal fun translate(c: Context, lines: List<String>, around: String): List<String> {
        val (_, on) = tongue(""); val o = JSONObject(); lines.forEachIndexed { i, s -> o.put((i + 1).toString(), s) }
        val q = "Переведи предложения из книги на $on живым литературным языком. Это соседние предложения, учитывай связь между ними. Ничего не добавляй и не объясняй.\n" +
            "Ответ: только JSON-объект с теми же номерами, {\"1\": \"перевод\", …}, всего ${lines.size}.\n" + (if (around.isNotEmpty() && lines.size == 1) "Абзац, где стоит предложение: «${around.take(1500)}»\n" else "") + "\n" + o
        return numbered(talk(c, listOf("user" to q), 200 + lines.sumOf { it.length }), lines.size)
    }
    internal fun numbered(t: String, n: Int): List<String> { val a = t.indexOf('{'); val b = t.lastIndexOf('}'); if (a < 0 || b <= a) throw NetError(-1, "ответ не разобран")
        val o = try { JSONObject(t.substring(a, b + 1)) } catch (e: Exception) { throw NetError(-1, "ответ не разобран") }
        return (1..n).map { i -> o.optString(i.toString()).ifBlank { throw NetError(-1, "нет строки $i") } } }

    /** Something longer, and freer than an explanation: a story. */
    internal fun write(c: Context, ask: String): String = talk(c, listOf("user" to ask), 3500, 0.9, 200_000)

    private fun talk(c: Context, said: List<Pair<String, String>>, most: Int, heat: Double = 0.3, wait: Int = 75_000): String {
        val s = service(c); val o = JSONObject().put("model", model(c, s)).put("temperature", heat).put("max_tokens", maxOf(most, 400) * 2).put("stream", false)
            .put("messages", JSONArray().apply { for ((who, t) in said) put(JSONObject().put("role", who).put("content", t)) })
        s.quick?.let { q -> val x = JSONObject(q); for (k in x.keys()) o.put(k, x.get(k)) }
        val r = Net.ask(url(c, s), o.toString(), mapOf("Authorization" to "Bearer " + key(c, s)), wait)
        return content(r)
    }
    internal fun content(r: String): String { val m = try { JSONObject(r).getJSONArray("choices").getJSONObject(0).getJSONObject("message") } catch (e: Exception) { throw NetError(-1, r.take(200)) }
        // some models put their thoughts before the answer
        val t = m.optString("content").let { if (it == "null") "" else it }.substringAfterLast("</think>").trim(); if (t.isEmpty()) throw NetError(-1, "пустой ответ"); return t }

    suspend fun probe(c: Context): Pair<Boolean, String> = withContext(Dispatchers.IO) { try { true to talk(c, listOf("user" to "Ответь одним словом: готов?"), 60).take(60) } catch (e: CancellationException) { throw e } catch (e: Exception) { false to Interpreter.said(Interpreter.AI, e) } }
}
