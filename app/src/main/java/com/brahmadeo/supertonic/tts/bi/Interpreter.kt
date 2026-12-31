package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.brahmadeo.supertonic.tts.utils.PhraseTranslator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

/**
 * EchoReaderTAT: who translates. By default Google without a key, and the phone itself when there is no net or Google does
 * not answer; the phone alone, if nothing may leave it; or DeepL, Yandex, a language model — by the reader's own key.
 */
object Interpreter {
    const val AUTO = "auto"; const val PHONE = "phone"; const val DEEPL = "deepl"; const val YANDEX = "yandex"; const val AI = "ai"
    class Engine(val id: String, val name: String, val about: String, val keyed: Boolean = false)
    val ENGINES = listOf(
        Engine(AUTO, "Google, а без сети телефон", "Без ключа и регистрации. Предложения уходят на сервер Google. Если интернета нет или Google не ответил, переводит сам телефон."),
        Engine(PHONE, "Только телефон", "Из телефона ничего не уходит. Модель скачивается один раз, около 30 МБ. Перевод грубее, чем у остальных."),
        Engine(DEEPL, "DeepL", "По вашему ключу DeepL API. На бесплатном тарифе до 500 000 знаков в месяц, это примерно одна книга.", true),
        Engine(YANDEX, "Яндекс Переводчик", "По вашему ключу Yandex Cloud. Услуга платная, цена на сайте Яндекса.", true),
        Engine(AI, "ИИ", "Языковая модель, которую вы настроили ниже. Переводит с оглядкой на соседние фразы, но медленнее остальных.", true))

    private const val PREFS = "Bilingual"
    /** The keys lie apart: neither the copy of the reading nor the phone's own backup takes them. */
    private const val KEYS = "BilingualKeys"
    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun k(c: Context) = c.getSharedPreferences(KEYS, Context.MODE_PRIVATE)
    /** Bumped when the translator is changed: the pages ask again. */
    val changed = mutableStateOf(0)

    fun engine(c: Context): String = p(c).getString("engine", AUTO)?.takeIf { e -> ENGINES.any { it.id == e } } ?: AUTO
    fun setEngine(c: Context, id: String) { p(c).edit().putString("engine", id).apply(); fails = 0; rest = 0; trouble.value = null; changed.value++ }
    fun key(c: Context, id: String): String = k(c).getString(id, "").orEmpty()
    fun setKey(c: Context, id: String, v: String) { k(c).edit().putString(id, v.trim()).apply(); fails = 0; rest = 0; trouble.value = null; changed.value++ }
    fun ready(c: Context, id: String = engine(c)) = when (id) { DEEPL, YANDEX -> key(c, id).isNotEmpty(); AI -> Ai.ready(c); else -> true }
    fun name(c: Context) = ENGINES.first { it.id == engine(c) }.name
    /** Asked by the piece and paid for by the letter: only what is on the screen is translated beforehand. */
    fun dear(c: Context) = engine(c).let { it == DEEPL || it == YANDEX || it == AI }

    /** Into what: the phone's language; for a phone in English — Russian. */
    fun target(): String = Locale.getDefault().language.let { if (it.isEmpty() || it == "en") "ru" else it }

    /** What went wrong the last time, in the reader's words; null — all is well. */
    val trouble = mutableStateOf<String?>(null)

    class Answer(val lines: List<String?>, val trouble: String? = null) { val whole get() = lines.all { it != null } }

    private fun letters(s: String) = s.any { it.isLetter() }

    /** What is known already, without asking anybody. */
    fun known(c: Context, lines: List<String>, from: String = "en"): List<String?> {
        val s = TranslationStore.of(c); val ask = lines.filter { letters(it) && !ordinal(it) }.distinct(); val out = HashMap<String, String>()
        for (tag in tags(c, from)) { val left = ask.filter { it !in out }; if (left.isEmpty()) break; out += s.get(tag, left) }
        return lines.map { if (!letters(it)) "" else if (ordinal(it)) it.trim() else out[it] }
    }
    private val ORDINAL = Regex("[IVXLC]{1,7}\\.?")
    /** «A Scandal in Bohemia. I»: the number of a chapter is no word (it came back as «Я»). */
    internal fun ordinal(line: String) = ORDINAL.matches(line.trim())
    /** Where to look: the chosen translator first; what the phone did while Google was away is good too, till Google is back. */
    private fun tags(c: Context, from: String): List<String> { val e = engine(c); val t = tag(c, e, from); return if (e == PHONE || (e == AUTO || !ready(c, e)) && Net.online(c) && System.currentTimeMillis() >= rest) listOf(t) else listOf(t, tag(c, PHONE, from)) }
    private fun tag(c: Context, e: String, from: String) = when (e) { AUTO -> "g"; PHONE -> "p"; DEEPL -> "d"; YANDEX -> "y"; else -> "a" + Ai.model(c).hashCode().toString(36) } + ">" + target() + (if (from == "en") "" else from)

    /** Google (or the one with the key) did not answer some times in a row: it is left alone for a while. */
    @Volatile private var fails = 0
    @Volatile private var rest = 0L
    private fun failed() { fails++; rest = System.currentTimeMillis() + minOf(15 * 60_000L, 30_000L shl minOf(fails - 1, 6)) }

    /**
     * [lines] translated, each on its own; [around] — the paragraph they are from, for those who can make use of it. What cannot be
     * translated now is null, and [Answer.trouble] says why.
     */
    suspend fun translate(c: Context, lines: List<String>, from: String = "en", around: String = ""): Answer = withContext(Dispatchers.IO) {
        val out = known(c, lines, from).toMutableList(); val left = lines.indices.filter { out[it] == null }
        if (left.isEmpty()) return@withContext Answer(out)
        val ask = left.map { lines[it] }.distinct(); val e = engine(c); val got = HashMap<String, String>(); var why: String? = null
        if (e != PHONE) {
            if (!ready(c, e)) why = "Для «${ENGINES.first { it.id == e }.name}» нужен ключ. Пока переводит телефон."
            else if (!Net.online(c)) why = null
            else if (System.currentTimeMillis() < rest) why = trouble.value
            else try {
                for (part in parts(ask, e)) { val tr = when (e) { AUTO -> google(part, from); DEEPL -> deepl(c, part, from, around); YANDEX -> yandex(c, part, from); else -> Ai.translate(c, part, around) }
                    if (tr.size != part.size) throw NetError(-1, "ответ не разобран")
                    val m = part.indices.filter { tr[it].isNotBlank() }.associate { part[it] to tr[it].trim() }; got += m; TranslationStore.of(c).put(tag(c, e, from), m) }
                fails = 0; rest = 0
            } catch (x: CancellationException) { throw x } catch (x: Exception) { android.util.Log.w("Interpreter", "$e: ${(x as? NetError)?.code} ${x.message?.take(80)?.replace('\n', ' ')}"); failed(); why = said(e, x) }
        }
        val over = ask.filter { it !in got }
        if (over.isNotEmpty()) try {
            val m = HashMap<String, String>()
            for (s in over) { val t = withTimeoutOrNull(if (m.isEmpty()) 60_000 else 20_000) { PhraseTranslator.translate(s, around.ifEmpty { s }) } ?: throw java.io.IOException("долго"); if (t.isNotBlank()) m[s] = t }
            got += m; TranslationStore.of(c).put(tag(c, PHONE, from), m)
        } catch (x: CancellationException) { throw x } catch (_: Exception) {
            why = if (!Net.online(c)) "Нет интернета, а переводчик телефона ещё не загружен. Ему один раз нужен интернет." else why ?: "Перевести не получилось. Попробуйте ещё раз или выберите другой переводчик." }
        trouble.value = why
        for (i in left) out[i] = got[lines[i]]
        Answer(out, why)
    }

    suspend fun one(c: Context, line: String, from: String = "en", around: String = ""): Answer = translate(c, listOf(line), from, around)

    private val aside = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** The sentence translated if that takes no longer than [ms]; if it does, it goes on by itself and is at hand the next time. */
    suspend fun soon(c: Context, line: String, ms: Long): String? { withContext(Dispatchers.IO) { known(c, listOf(line)) }[0]?.let { return it }
        val d = aside.async { try { one(c, line).lines[0] } catch (_: Exception) { null } }; return withTimeoutOrNull(ms) { d.await() } }

    /** Whatever language it is in: a Russian phrase goes into English, as before. */
    suspend fun any(c: Context, text: String, around: String = ""): String { val probe = around.ifEmpty { text }
        if (probe.any { it in 'а'..'я' || it in 'А'..'Я' }) return PhraseTranslator.translate(text, probe)
        return one(c, text, if (Bi.english(probe) || probe.length < 60) "en" else "auto", around).let { it.lines[0] ?: throw java.io.IOException(it.trouble ?: "не получилось") } }

    /** The phone's own translator is brought while the net is free: later it helps out without any. */
    suspend fun spare(c: Context) { if (p(c).getBoolean("spare", false) || !Net.free(c)) return
        try { PhraseTranslator.translate("It is cold.", "It is cold. Anna is at the bus stop."); p(c).edit().putBoolean("spare", true).apply() } catch (e: CancellationException) { throw e } catch (_: Exception) { } }

    /** A sentence tried with the chosen translator alone, for the settings: what it says, or what is wrong. */
    suspend fun probe(c: Context, id: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val s = "She put the letter away and looked at the door."
        try { val r = when (id) { AUTO -> google(listOf(s), "en"); DEEPL -> deepl(c, listOf(s), "en", ""); YANDEX -> yandex(c, listOf(s), "en"); AI -> Ai.translate(c, listOf(s), ""); else -> listOf(PhraseTranslator.translate(s)) }
            fails = 0; rest = 0; trouble.value = null; true to r.first() } catch (e: CancellationException) { throw e } catch (e: Exception) { false to said(id, e) }
    }

    internal fun said(id: String, e: Exception): String { val name = if (id == AUTO) "Google" else ENGINES.firstOrNull { it.id == id }?.name ?: "Сервер"; val n = (e as? NetError)?.code ?: -1
        return when { id == PHONE -> "Переводчик телефона не загрузился. Нужен интернет, один раз."
            n == 0 -> "$name не отвечает. Проверьте интернет."
            n == 401 || n == 403 -> if (id == AUTO) "Google не принимает запросы с этого адреса." else "$name не принял ключ."
            n == 402 -> "$name: на счёте не хватает денег."
            n == 404 -> "$name: такой модели или адреса нет."
            n == 429 -> "$name просит подождать: слишком много запросов подряд."
            n == 456 -> "$name: месячный объём израсходован."
            n >= 500 -> "$name сейчас не работает (ошибка $n)."
            n > 0 -> "$name ответил ошибкой $n."
            else -> "$name ответил непонятно." } }

    /** Short questions are answered fast, and what was answered is shown at once. */
    private fun parts(all: List<String>, e: String): List<List<String>> {
        val most = when (e) { AUTO -> 1600; AI -> 2400; else -> 6000 }; val count = when (e) { AUTO -> 24; AI -> 16; else -> 40 }
        val out = ArrayList<List<String>>(); var cur = ArrayList<String>(); var n = 0
        for (s in all) { if (cur.isNotEmpty() && (n + s.length > most || cur.size >= count)) { out += cur; cur = ArrayList(); n = 0 }; cur += s; n += s.length }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    // ------------------------------------------------------------------ the translators

    private val GOOGLE = listOf("https://translate.googleapis.com/translate_a/t?client=gtx", "https://clients5.google.com/translate_a/t?client=dict-chrome-ex")
    private fun google(lines: List<String>, from: String): List<String> {
        val q = "&sl=" + (if (from == "en") "en" else "auto") + "&tl=${target()}&format=text" + lines.joinToString("") { "&q=" + URLEncoder.encode(it.replace('\n', ' '), "UTF-8") }
        var last: NetError? = null
        for (base in GOOGLE) try { return parseGoogle(Net.ask(base + q, timeout = 9_000), lines.size) } catch (e: NetError) { last = e; if (e.code == 0) break }
        throw last ?: NetError(-1, "")
    }
    /** The answer is a list as long as the question: each is the translation, or it and the language guessed. */
    internal fun parseGoogle(text: String, n: Int): List<String> {
        val a = try { JSONArray(text) } catch (e: Exception) { throw NetError(-1, text.take(80)) }
        // one sentence of a language guessed may come as ["перевод","de"]
        if (n == 1 && a.length() == 2 && a.opt(0) is String && a.opt(1) is String) return listOf(a.getString(0))
        if (a.length() != n) throw NetError(-1, "ждали $n, пришло ${a.length()}")
        return (0 until n).map { i -> when (val x = a.opt(i)) { is JSONArray -> x.optString(0); is String -> x; else -> throw NetError(-1, "ответ не разобран") } }
    }

    private fun deepl(c: Context, lines: List<String>, from: String, around: String): List<String> { val key = key(c, DEEPL)
        val o = JSONObject().put("text", JSONArray(lines)).put("target_lang", target().uppercase()); if (from == "en") o.put("source_lang", "EN"); if (around.isNotEmpty()) o.put("context", around.take(1500))
        // a key of the free plan ends in «:fx» and has an address of its own
        val a = JSONObject(Net.ask(if (key.endsWith(":fx")) "https://api-free.deepl.com/v2/translate" else "https://api.deepl.com/v2/translate", o.toString(), mapOf("Authorization" to "DeepL-Auth-Key $key"), 20_000)).getJSONArray("translations")
        return (0 until a.length()).map { a.getJSONObject(it).getString("text") } }

    /** The key may be followed by the folder's name after a space or a comma: some keys want it. */
    private fun yandex(c: Context, lines: List<String>, from: String): List<String> { val key = key(c, YANDEX).split(' ', ',', ';').filter { it.isNotEmpty() }
        val o = JSONObject().put("texts", JSONArray(lines)).put("targetLanguageCode", target()).put("format", "PLAIN_TEXT"); if (from == "en") o.put("sourceLanguageCode", "en"); key.getOrNull(1)?.let { o.put("folderId", it) }
        val a = JSONObject(Net.ask("https://translate.api.cloud.yandex.net/translate/v2/translate", o.toString(), mapOf("Authorization" to "Api-Key " + key.first()), 20_000)).getJSONArray("translations")
        return (0 until a.length()).map { a.getJSONObject(it).optString("text") } }
}
