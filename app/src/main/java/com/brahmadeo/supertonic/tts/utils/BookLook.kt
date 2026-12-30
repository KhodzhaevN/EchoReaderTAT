package com.brahmadeo.supertonic.tts.utils

import com.brahmadeo.supertonic.tts.read.each
import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * EchoReaderTAT: a book looked through once, for its own medals ([AchCatalog.book]): the chapters and where they
 * begin, the names met most, the words other books hardly have, the genre (by the words it is told with).
 * Everything on the phone; kept as a small file.
 */
object BookLook {
    private const val VERSION = 1
    private val WORD = Regex("""\p{L}+(?:['’]\p{L}+)?""")
    // a capital letter in the middle of a sentence: a name (or a place, or a month — those are left out)
    private val NAME = Regex("""(?<=[\p{Ll},;] )\p{Lu}\p{Ll}{2,}""")
    private val NOT_NAMES = ("monday tuesday wednesday thursday friday saturday sunday january february march april may june july august " +
        "september october november december english american french german russian spanish italian christmas easter god lord sir madam miss " +
        "project gutenberg van count king queen prince princess aunt uncle don saint mister mrs doctor professor captain chapter the and but his her she they you what when where then there this that well yes " +
        "бог боже господи господин госпожа глава россия русский английский").split(' ').toHashSet()

    private val MARKS: Map<Genre, List<String>> = mapOf(
        Genre.HORROR to words("vampire coffin blood terror horror corpse ghost scream grave undead nightmare monster haunted demon вампир гроб кровь ужас труп призрак могила кошмар мертвец чудовище демон крик"),
        Genre.FANTASY to words("dragon wizard magic sword elf dwarf kingdom spell quest goblin sorcerer throne prophecy дракон волшебник магия меч эльф гном королевство заклинание маг трон пророчество рыцарь"),
        Genre.SCIFI to words("spaceship planet robot galaxy alien orbit spacecraft android laser starship reactor colony космос планета робот галактика корабль орбита андроид лазер звездолёт реактор скафандр инопланетянин"),
        Genre.DETECTIVE to words("murder detective inspector clue suspect witness evidence crime police alibi victim investigation убийство детектив следователь улика подозреваемый свидетель преступление полиция инспектор алиби сыщик"),
        Genre.ROMANCE to words("love kiss marry marriage heart lover wedding beloved passion engaged romance любовь поцелуй свадьба сердце возлюбленный страсть замуж невеста жених роман"),
        Genre.LITRPG to words("level loot dungeon boss skill stats inventory player quest mob experience achievement уровень лут подземелье босс навык статы инвентарь игрок квест моб опыт интерфейс"),
        Genre.ADVENTURE to words("ship captain sail island pirate treasure sea crew voyage desert jungle expedition корабль капитан парус остров пират сокровище море команда плавание пустыня экспедиция матрос"),
        Genre.BUSINESS to words("company customer market product manager business team strategy requirements process project stakeholder компания клиент рынок продукт менеджер бизнес команда стратегия требования процесс проект"),
        Genre.TALE to words("once king princess prince fairy witch castle forest beast rose queen царь царевна принц фея ведьма замок лес зверь королева избушка сказка"))
    private fun words(s: String) = s.split(' ')

    private fun same(base: String, w: String): Boolean {
        val b = if (base.length > 3 && base.last() in "аяыиеуюоёйь") base.dropLast(1) else base
        return w.startsWith(b) && w.length - base.length <= 3
    }

    /** [chapters]: titles (may be null) and texts, in order. [common]: words every reader meets anywhere. */
    fun analyze(chapters: List<Pair<String?, String>>, common: Set<String>): BookTraits? {
        val total = chapters.sumOf { it.second.length }
        if (total < 500) return null
        val low = HashMap<String, Int>(); val caps = HashMap<String, Int>(); val firstAt = HashMap<String, Int>()
        var tokens = 0; var latin = 0; var base = 0
        for ((_, text) in chapters) {
            WORD.each(text) { m ->
                tokens++
                val w = m.group()
                if (w[0] in 'a'..'z' || w[0] in 'A'..'Z') latin++
                if (w[0].isLowerCase()) low[w] = (low[w] ?: 0) + 1
            }
            NAME.each(text) { m ->
                val w = m.group()
                caps[w] = (caps[w] ?: 0) + 1
                if (w !in firstAt) firstAt[w] = base + m.start()
            }
            base += text.length
        }
        val english = latin * 2 > tokens
        // a Russian name stands in its cases: «Марина», «Марину», «Мариной» — one person, known by the shortest form
        val bases = ArrayList<String>()
        if (!english) for (w in caps.keys.sortedWith(compareBy({ it.length }, { -(caps[it] ?: 0) }))) {
            if (bases.none { b -> same(b, w) }) bases.add(w)
        }
        fun stem(w: String) = if (english) w else bases.first { same(it, w) }
        val names = caps.entries.filter { (w, n) -> w.lowercase() !in NOT_NAMES && n > 3 * (low[w.lowercase()] ?: 0) }
            .groupBy { stem(it.key) }.values
            .map { g -> Triple(if (english) g.maxBy { it.value }.key else stem(g.first().key), g.sumOf { it.value }, g.minOf { firstAt.getValue(it.key) }) }
            .filter { it.second >= (tokens / 6000).coerceIn(3, 12) && it.third < total * 0.9 }
            .sortedByDescending { it.second }.take(6)
            .map { it.first to it.third.toFloat() / total }
        val lowNames = caps.keys.map { it.lowercase() }.toHashSet()
        val own = if (!english) emptyList() else low.entries
            .filter { (w, n) -> n >= (if (tokens < 8000) 2 else 4) && w.length >= 5 && '\'' !in w && '’' !in w && w !in common && w !in lowNames && !w.endsWith("ly") && !w.endsWith("ed") && !w.endsWith("ing") &&
                !(w.endsWith("s") && w.dropLast(1) in common) && !(w.endsWith("s") && w.dropLast(1) in low) }
            .sortedWith(compareBy({ -it.value }, { it.key })).take(12).map { it.key }
        val score = MARKS.mapValues { (_, ws) ->
            // (the beginnings of Russian words: «вампира», «вампиром»)
            if (english) ws.sumOf { w -> minOf((low[w] ?: 0) + (low[w + "s"] ?: 0), tokens / 300 + 3) }
            else { val st = ws.filter { it[0] > 'z' }.map { it.take(maxOf(4, it.length - 2)) }
                low.entries.sumOf { (w, n) -> if (st.any { w.startsWith(it) }) minOf(n, tokens / 300 + 3) else 0 } }
        }
        val best = score.maxByOrNull { it.value }
        val genre = if (best != null && best.value * 1000 >= tokens * 2) best.key else Genre.NOVEL
        var at = 0
        val marks = chapters.map { (t, x) -> (at.toFloat() / total to (t ?: "")).also { at += x.length } }
        return BookTraits(total, genre, english, names, own, marks)
    }

    // ------------------------------------------------------------------ kept on the phone

    private fun file(c: Context, book: String) = File(File(c.filesDir, "booklook").apply { mkdirs() }, Integer.toHexString(book.hashCode()) + ".json")

    fun cached(c: Context, book: String): BookTraits? = try {
        val o = JSONObject(file(c, book).readText())
        if (o.optInt("v") != VERSION) null else {
            fun pairs(k: String) = o.getJSONArray(k).let { a -> (0 until a.length()).map { a.getJSONArray(it) } }
            BookTraits(o.getInt("chars"), Genre.valueOf(o.getString("genre")), o.getBoolean("en"),
                pairs("names").map { it.getString(0) to it.getDouble(1).toFloat() },
                o.getJSONArray("own").let { a -> (0 until a.length()).map { a.getString(it) } },
                pairs("ch").map { it.getDouble(0).toFloat() to it.getString(1) })
        }
    } catch (_: Exception) { null }

    /** The book looked through now if it was not yet (a second or two); null — it has no text here (a PDF). */
    @Synchronized
    fun get(c: Context, path: String): BookTraits? {
        val book = File(path).name
        cached(c, book)?.let { return it }
        return try {
            val chapters = kotlinx.coroutines.runBlocking { BookSession.chaptersWithTitles(c, path) }.map { it.title to it.text }
            val common = c.assets.open("ach/common_en.txt").bufferedReader().useLines { it.toHashSet() }
            val i = analyze(chapters, common) ?: return null
            val ch = JSONArray(); i.chapters.forEach { ch.put(JSONArray().put(it.first.toDouble()).put(it.second)) }
            val nm = JSONArray(); i.names.forEach { nm.put(JSONArray().put(it.first).put(it.second.toDouble())) }
            file(c, book).writeText(JSONObject().put("v", VERSION).put("chars", i.chars).put("genre", i.genre.name).put("en", i.english)
                .put("names", nm).put("own", JSONArray(i.own)).put("ch", ch).toString())
            i
        } catch (e: Throwable) { Log.w("BookLook", "not looked through: ${e.message}"); null }
    }
}
